package com.colegio.shuji.usuario.infrastructure.adapter;

import com.colegio.shuji.usuario.application.port.out.ExpedienteEmpleadoStoragePort;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Adaptador de almacenamiento privado en Supabase Storage para documentos del expediente
 * de empleados fuera del perfil local-docker.
 */
@Component
@Profile("!local-docker | prod")
public final class SupabaseExpedienteEmpleadoStorageAdapter
    implements ExpedienteEmpleadoStoragePort {

  private final String url;
  private final String serviceRoleKey;
  private final String bucket;
  private final int signedUrlSeconds;
  private final RestClient client = RestClient.builder().build();

  public SupabaseExpedienteEmpleadoStorageAdapter(
      @Value("${supabase.storage.url:}") String url,
      @Value("${supabase.storage.service-role-key:}") String serviceRoleKey,
      @Value("${supabase.storage.expedientes-bucket:expedientes-empleados}") String bucket,
      @Value("${supabase.storage.signed-url-seconds:60}") int signedUrlSeconds) {
    String baseUrl = url == null ? "" : url.trim();
    while (baseUrl.endsWith("/")) {
      baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
    }
    this.url = baseUrl;
    this.serviceRoleKey = serviceRoleKey == null ? "" : serviceRoleKey.trim();
    this.bucket = bucket == null ? "" : bucket.trim();
    this.signedUrlSeconds = Math.max(30, Math.min(600, signedUrlSeconds));
  }

  @Override
  public void guardar(String rutaObjeto, byte[] contenido) {
    validarRuta(rutaObjeto);
    validarConfiguracion();
    asegurarBucketPrivado();
    try {
      client
          .post()
          .uri(url + "/storage/v1/object/" + bucket + "/" + rutaObjeto)
          .header("apikey", serviceRoleKey)
          .header("Authorization", "Bearer " + serviceRoleKey)
          .header("x-upsert", "false")
          .contentType(MediaType.APPLICATION_PDF)
          .body(contenido)
          .retrieve()
          .toBodilessEntity();
    } catch (RestClientException ex) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "No se pudo guardar el documento en almacenamiento privado");
    }
  }

  @Override
  public void eliminar(String rutaObjeto) {
    if (rutaObjeto == null || rutaObjeto.isBlank() || url.isBlank() || serviceRoleKey.isBlank()) {
      return;
    }
    validarRuta(rutaObjeto);
    try {
      client
          .method(HttpMethod.DELETE)
          .uri(url + "/storage/v1/object/" + bucket)
          .header("apikey", serviceRoleKey)
          .header("Authorization", "Bearer " + serviceRoleKey)
          .contentType(MediaType.APPLICATION_JSON)
          .body(Map.of("prefixes", List.of(rutaObjeto)))
          .retrieve()
          .toBodilessEntity();
    } catch (RestClientException ex) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "No se pudo eliminar el documento del almacenamiento privado");
    }
  }

  @Override
  public String urlFirmada(String rutaObjeto) {
    validarRuta(rutaObjeto);
    validarConfiguracion();
    asegurarBucketPrivado();
    final JsonNode response;
    try {
      response =
          client
              .post()
              .uri(url + "/storage/v1/object/sign/" + bucket + "/" + rutaObjeto)
              .header("apikey", serviceRoleKey)
              .header("Authorization", "Bearer " + serviceRoleKey)
              .contentType(MediaType.APPLICATION_JSON)
              .body(Map.of("expiresIn", signedUrlSeconds))
              .retrieve()
              .body(JsonNode.class);
    } catch (RestClientException ex) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "No se pudo generar el enlace temporal del documento");
    }
    String path = response == null ? null : response.path("signedURL").asText(null);
    if (path == null || !path.startsWith("/object/sign/")) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "Supabase no devolvió un enlace temporal válido");
    }
    return url + "/storage/v1" + path;
  }

  private void validarConfiguracion() {
    if (url.isBlank() || serviceRoleKey.isBlank() || !bucket.matches("[a-z0-9-]{3,63}")) {
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE,
          "El almacenamiento privado de expedientes requiere SUPABASE_URL y SUPABASE_SERVICE_ROLE_KEY");
    }
  }

  private void validarRuta(String rutaObjeto) {
    if (rutaObjeto == null
        || !rutaObjeto.matches("expedientes/[1-9][0-9]{0,18}/[a-z0-9_]+/[0-9a-fA-F-]{36}\\.pdf")) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "No existe el documento del expediente solicitado");
    }
  }

  private void asegurarBucketPrivado() {
    try {
      JsonNode info =
          client
              .get()
              .uri(url + "/storage/v1/bucket/" + bucket)
              .header("apikey", serviceRoleKey)
              .header("Authorization", "Bearer " + serviceRoleKey)
              .retrieve()
              .body(JsonNode.class);
      if (info == null || !info.has("public") || info.path("public").asBoolean(true)) {
        throw new ResponseStatusException(
            HttpStatus.SERVICE_UNAVAILABLE,
            "El bucket de expedientes debe existir y ser privado");
      }
    } catch (RestClientResponseException ex) {
      if (ex.getStatusCode().value() == 404) {
        try {
          JsonNode creado =
              client
                  .post()
                  .uri(url + "/storage/v1/bucket")
                  .header("apikey", serviceRoleKey)
                  .header("Authorization", "Bearer " + serviceRoleKey)
                  .contentType(MediaType.APPLICATION_JSON)
                  .body(
                      Map.of(
                          "id",
                          bucket,
                          "name",
                          bucket,
                          "public",
                          false,
                          "fileSizeLimit",
                          10L * 1024 * 1024,
                          "allowedMimeTypes",
                          List.of("application/pdf")))
                  .retrieve()
                  .body(JsonNode.class);
          if (creado != null
              && creado.has("public")
              && !creado.path("public").asBoolean(true)) {
            return;
          }
        } catch (RestClientException createError) {
          throw new ResponseStatusException(
              HttpStatus.SERVICE_UNAVAILABLE,
              "No se pudo crear el bucket privado de expedientes");
        }
      }
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE,
          "No se pudo verificar el bucket privado de expedientes");
    } catch (RestClientException ex) {
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE,
          "No se pudo verificar el bucket privado de expedientes");
    }
  }
}

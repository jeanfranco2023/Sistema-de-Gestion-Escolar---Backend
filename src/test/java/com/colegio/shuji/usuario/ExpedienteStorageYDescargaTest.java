package com.colegio.shuji.usuario;

import static org.junit.jupiter.api.Assertions.*;

import com.colegio.shuji.usuario.infrastructure.adapter.SupabaseExpedienteEmpleadoStorageAdapter;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class ExpedienteStorageYDescargaTest {

  private HttpServer server;
  private boolean bucketPrivado = true;
  private String ultimoMetodo;
  private String ultimaRuta;

  @BeforeEach
  void setUp() throws Exception {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/",
        exchange -> {
          ultimoMetodo = exchange.getRequestMethod();
          ultimaRuta = exchange.getRequestURI().getPath();
          String body;
          if (ultimaRuta.startsWith("/storage/v1/bucket/")) {
            body = "{\"id\":\"expedientes-empleados\",\"public\":" + !bucketPrivado + "}";
          } else if (ultimaRuta.startsWith("/storage/v1/object/sign/")) {
            body = "{\"signedURL\":\"/object/sign/expedientes-empleados/doc.pdf?token=abc\"}";
          } else {
            body = "{}";
          }
          byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().set("Content-Type", "application/json");
          exchange.sendResponseHeaders(200, bytes.length);
          try (var out = exchange.getResponseBody()) {
            out.write(bytes);
          }
        });
    server.start();
  }

  @AfterEach
  void tearDown() {
    server.stop(0);
  }

  @Test
  @DisplayName("D-08 - SupabaseExpedienteEmpleadoStorageAdapter guarda, firma URL y elimina documento")
  void guardaFirmaYEliminaConSupabaseMock() {
    String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    var adapter =
        new SupabaseExpedienteEmpleadoStorageAdapter(
            baseUrl, "service-role-secret", "expedientes-empleados", 60);

    String ruta = "expedientes/7/cv/11111111-1111-1111-1111-111111111111.pdf";
    adapter.guardar(ruta, "%PDF-1.4".getBytes(StandardCharsets.UTF_8));
    assertEquals("POST", ultimoMetodo);
    assertEquals("/storage/v1/object/expedientes-empleados/" + ruta, ultimaRuta);

    String firmada = adapter.urlFirmada(ruta);
    assertEquals(baseUrl + "/storage/v1/object/sign/expedientes-empleados/doc.pdf?token=abc", firmada);

    adapter.eliminar(ruta);
    assertEquals("DELETE", ultimoMetodo);
    assertEquals("/storage/v1/object/expedientes-empleados", ultimaRuta);
  }

  @Test
  @DisplayName("D-08 - Rechaza configuracion faltante o ruta invalida con estado HTTP claro")
  void rechazaConfiguracionFaltanteORutaInvalida() {
    var sinConfig =
        new SupabaseExpedienteEmpleadoStorageAdapter("", "", "expedientes-empleados", 60);
    String ruta = "expedientes/7/cv/11111111-1111-1111-1111-111111111111.pdf";

    ResponseStatusException exConfig =
        assertThrows(ResponseStatusException.class, () -> sinConfig.urlFirmada(ruta));
    assertEquals(503, exConfig.getStatusCode().value());

    ResponseStatusException exRuta =
        assertThrows(ResponseStatusException.class, () -> sinConfig.urlFirmada("../secreto.pdf"));
    assertEquals(404, exRuta.getStatusCode().value());
  }
}

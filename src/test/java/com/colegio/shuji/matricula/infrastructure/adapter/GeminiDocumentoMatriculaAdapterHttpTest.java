package com.colegio.shuji.matricula.infrastructure.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.colegio.shuji.matricula.domain.enums.TipoDocumentoSolicitud;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class GeminiDocumentoMatriculaAdapterHttpTest {
  @Test
  void servidorLocalSimulaRespuestaAprobadaYRechazada() throws Exception {
    var json = new ObjectMapper();
    var llamadas = new AtomicInteger();
    var claveRecibida = new AtomicReference<String>();
    var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/v1beta/models/modelo-prueba:generateContent", exchange -> {
      claveRecibida.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
      boolean coincide = llamadas.getAndIncrement() == 0;
      String resultado = "{\"tipoCorrecto\":true,\"legible\":true,\"identidadCoincide\":"
          + coincide + ",\"observacion\":\"Resultado sintético\",\"vinculoParentalCoincide\":true,"
          + "\"nombrePadre\":\"\",\"dniPadre\":\"\",\"nombreMadre\":\"\",\"dniMadre\":\"\"}";
      byte[] body = json.writeValueAsBytes(Map.of("candidates", List.of(
          Map.of("content", Map.of("parts", List.of(Map.of("text", resultado)))))));
      exchange.getResponseHeaders().set("Content-Type", "application/json");
      exchange.sendResponseHeaders(200, body.length);
      try (var output = exchange.getResponseBody()) { output.write(body); }
    });
    server.start();
    try {
      String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
      var adapter = new GeminiDocumentoMatriculaAdapter(
          "clave-sintetica-de-prueba", "", "modelo-prueba", "", json, baseUrl);
      var aprobado = adapter.validar(TipoDocumentoSolicitud.RECIBO_SERVICIO,
          "%PDF-1.7 PRUEBA-PROY".getBytes(StandardCharsets.UTF_8), "application/pdf",
          "PRUEBA-PROY Estudiante", "00000000", null);
      var rechazado = adapter.validar(TipoDocumentoSolicitud.RECIBO_SERVICIO,
          "%PDF-1.7 PRUEBA-PROY".getBytes(StandardCharsets.UTF_8), "application/pdf",
          "PRUEBA-PROY Estudiante", "00000000", null);

      assertTrue(aprobado.valido());
      assertTrue(aprobado.disponible());
      assertFalse(rechazado.valido());
      assertTrue(rechazado.disponible());
      assertEquals(2, llamadas.get());
      assertEquals("clave-sintetica-de-prueba", claveRecibida.get());
    } finally {
      server.stop(0);
    }
  }
}
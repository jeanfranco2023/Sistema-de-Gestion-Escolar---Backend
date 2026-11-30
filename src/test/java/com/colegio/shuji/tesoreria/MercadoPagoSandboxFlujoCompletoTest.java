package com.colegio.shuji.tesoreria;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.colegio.shuji.academico.application.port.out.AnioLectivoRepositoryPort;
import com.colegio.shuji.matricula.application.port.in.GestionarPagoMatriculaPublicaUseCase;
import com.colegio.shuji.matricula.application.port.out.ApoderadoRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.EstudianteApoderadoRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.EstudianteRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort;
import com.colegio.shuji.shared.application.port.out.ActorActualPort;
import com.colegio.shuji.shared.domain.exception.BusinessException;
import com.colegio.shuji.tesoreria.application.dto.in.CobroExtraordinarioRequest;
import com.colegio.shuji.tesoreria.application.dto.in.CrearPreferenciaMercadoPagoDto;
import com.colegio.shuji.tesoreria.application.dto.in.ProcesarPagoWebhookRequestDto;
import com.colegio.shuji.tesoreria.application.dto.out.PreferenciaMercadoPagoResponseDto;
import com.colegio.shuji.tesoreria.application.dto.out.TransaccionResponseDto;
import com.colegio.shuji.tesoreria.application.mapper.TesoreriaMapper;
import com.colegio.shuji.tesoreria.application.port.in.EmitirComprobanteUseCase;
import com.colegio.shuji.tesoreria.application.port.out.ConceptoCobroRepositoryPort;
import com.colegio.shuji.tesoreria.application.port.out.MercadoPagoPort;
import com.colegio.shuji.tesoreria.application.port.out.ObligacionRepositoryPort;
import com.colegio.shuji.tesoreria.application.port.out.PagoRepositoryPort;
import com.colegio.shuji.tesoreria.application.port.out.VerificarPagoPort;
import com.colegio.shuji.tesoreria.application.service.TesoreriaService;
import com.colegio.shuji.tesoreria.domain.enums.EstadoObligacion;
import com.colegio.shuji.tesoreria.domain.enums.EstadoPago;
import com.colegio.shuji.tesoreria.domain.enums.MetodoPago;
import com.colegio.shuji.tesoreria.domain.enums.PasarelaProveedor;
import com.colegio.shuji.tesoreria.domain.enums.TipoComprobante;
import com.colegio.shuji.tesoreria.domain.enums.TipoConcepto;
import com.colegio.shuji.tesoreria.domain.model.ConceptoCobro;
import com.colegio.shuji.tesoreria.domain.model.ObligacionPago;
import com.colegio.shuji.tesoreria.domain.model.PagoTransaccion;
import com.colegio.shuji.tesoreria.infrastructure.controller.rest.WebhookController;
import com.colegio.shuji.tesoreria.infrastructure.security.MercadoPagoWebhookSignatureValidator;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class MercadoPagoSandboxFlujoCompletoTest {

  private final TesoreriaMapper mapper = mock(TesoreriaMapper.class);
  private final ObligacionRepositoryPort obligaciones = mock(ObligacionRepositoryPort.class);
  private final PagoRepositoryPort pagos = mock(PagoRepositoryPort.class);
  private final ConceptoCobroRepositoryPort conceptos = mock(ConceptoCobroRepositoryPort.class);
  private final MatriculaRepositoryPort matriculas = mock(MatriculaRepositoryPort.class);
  private final MercadoPagoPort mercadoPago = mock(MercadoPagoPort.class);
  private final EmitirComprobanteUseCase comprobantes = mock(EmitirComprobanteUseCase.class);
  private final ActorActualPort actor = mock(ActorActualPort.class);

  private TesoreriaService service;

  @BeforeEach
  void setUp() {
    service =
        new TesoreriaService(
            mapper,
            obligaciones,
            pagos,
            conceptos,
            matriculas,
            mock(EstudianteRepositoryPort.class),
            mock(AnioLectivoRepositoryPort.class),
            mock(VerificarPagoPort.class),
            mercadoPago,
            comprobantes,
            actor,
            mock(ApoderadoRepositoryPort.class),
            mock(EstudianteApoderadoRepositoryPort.class),
            mock(GestionarPagoMatriculaPublicaUseCase.class));
    ReflectionTestUtils.setField(service, "mercadoPagoSandbox", true);
    when(actor.tieneRol(anyString())).thenReturn(false);
    when(pagos.guardar(any(PagoTransaccion.class)))
        .thenAnswer(
            inv -> {
              PagoTransaccion p = inv.getArgument(0);
              p.setId(888L);
              return p;
            });
    when(mapper.toResponse(any(PagoTransaccion.class)))
        .thenAnswer(
            inv -> {
              PagoTransaccion p = inv.getArgument(0);
              return new TransaccionResponseDto(
                  p.getId(),
                  p.getObligacionPagoId(),
                  p.getPasarelaProveedor(),
                  p.getPasarelaTransaccionId(),
                  p.getMetodoPago(),
                  p.getMontoPagado(),
                  p.getFechaPago(),
                  p.getEstadoPago(),
                  p.getPayloadWebhook());
            });
  }

  @Test
  @DisplayName("RF22 - Flujo sandbox individual: preferencia, webhook firmado idempotente y conciliación")
  void flujoSandboxIndividualPreferenciaWebhookEIdempotencia() throws Exception {
    ObligacionPago obligacion =
        ObligacionPago.builder()
            .id(40L)
            .matriculaId(30L)
            .conceptoId((short) 2)
            .tipoConcepto(TipoConcepto.PENSION)
            .numeroCuota((short) 3)
            .fechaVencimiento(LocalDate.now().plusDays(15))
            .montoBase(new BigDecimal("350.00"))
            .montoMora(BigDecimal.ZERO)
            .montoDescuento(BigDecimal.ZERO)
            .totalPagado(BigDecimal.ZERO)
            .saldoPendiente(new BigDecimal("350.00"))
            .estado(EstadoObligacion.PENDIENTE)
            .build();
    when(obligaciones.buscarPorId(40L)).thenReturn(Optional.of(obligacion));
    when(obligaciones.bloquearPorId(40L)).thenReturn(Optional.of(obligacion));
    when(conceptos.buscarPorId((short) 2))
        .thenReturn(Optional.of(ConceptoCobro.builder().id((short) 2).nombre("Pensión").build()));

    var prefSandbox =
        new PreferenciaMercadoPagoResponseDto(
            "pref-sbx-40",
            "https://www.mercadopago.com.pe/checkout/v1/redirect?pref_id=pref-sbx-40",
            "https://sandbox.mercadopago.com.pe/checkout/v1/redirect?pref_id=pref-sbx-40",
            "TEST-pub-key");
    when(mercadoPago.crearPreferencia(eq(obligacion), anyString(), isNull(), isNull()))
        .thenReturn(prefSandbox);

    PreferenciaMercadoPagoResponseDto prefObtenida =
        service.crearPreferenciaMercadoPago(new CrearPreferenciaMercadoPagoDto(40L, null, null));
    assertEquals("pref-sbx-40", prefObtenida.preferenceId());
    assertTrue(prefObtenida.sandboxInitPoint().contains("sandbox.mercadopago.com"));

    // Webhook firmado con HMAC-SHA256 válido
    Instant ahora = Instant.parse("2026-11-30T03:00:00Z");
    Clock clockFijo = Clock.fixed(ahora, ZoneOffset.UTC);
    String secret = "whsec_test_shuji_2026";
    String dataId = "MP-PAY-9001";
    String reqId = "req-abc-123";
    String ts = String.valueOf(ahora.getEpochSecond());
    String signature = firmarWebhook(secret, dataId, reqId, ts);

    var validator = new MercadoPagoWebhookSignatureValidator(secret, "", Optional.of(clockFijo));
    var controller = new WebhookController(service, validator);

    var pagoVerificado =
        new VerificarPagoPort.PagoVerificado(
            dataId,
            40L,
            new BigDecimal("350.00"),
            "PEN",
            MetodoPago.YAPE,
            true,
            "40");
    when(mercadoPago.consultarPago(dataId)).thenReturn(pagoVerificado);
    List<PagoTransaccion> almacenPagos = new ArrayList<>();
    when(pagos.buscarPorPasarelaTransaccionId(dataId)).thenAnswer(inv -> List.copyOf(almacenPagos));
    when(pagos.guardar(any(PagoTransaccion.class)))
        .thenAnswer(
            inv -> {
              PagoTransaccion p = inv.getArgument(0);
              p.setId(888L);
              almacenPagos.add(p);
              return p;
            });

    var resp1 =
        controller.webhookMercadoPago(
            dataId, null, null, "payment.updated", null, signature, reqId, Map.of("type", "payment"));
    assertEquals(200, resp1.getStatusCode().value());
    assertEquals(1, almacenPagos.size());
    assertEquals(EstadoPago.APROBADO, almacenPagos.getFirst().getEstadoPago());
    assertEquals(0, new BigDecimal("350.00").compareTo(almacenPagos.getFirst().getMontoPagado()));
    verify(comprobantes, times(1)).emitirAutomaticoParaPago(888L, TipoComprobante.BOLETA, "B001");

    // Replay idempotente del mismo webhook: no duplica pago en almacenamiento
    var resp2 =
        controller.webhookMercadoPago(
            dataId, null, null, "payment.updated", null, signature, reqId, Map.of("type", "payment"));
    assertEquals(200, resp2.getStatusCode().value());
    assertEquals(1, almacenPagos.size());

    // Conciliación explícita de una obligación pendiente vía confirmarPagoMercadoPago
    ObligacionPago otra =
        ObligacionPago.builder()
            .id(41L)
            .matriculaId(30L)
            .conceptoId((short) 2)
            .tipoConcepto(TipoConcepto.PENSION)
            .numeroCuota((short) 4)
            .montoBase(new BigDecimal("350.00"))
            .montoMora(BigDecimal.ZERO)
            .montoDescuento(BigDecimal.ZERO)
            .totalPagado(BigDecimal.ZERO)
            .saldoPendiente(new BigDecimal("350.00"))
            .estado(EstadoObligacion.PENDIENTE)
            .build();
    when(obligaciones.buscarPorId(41L)).thenReturn(Optional.of(otra));
    when(obligaciones.bloquearPorId(41L)).thenReturn(Optional.of(otra));
    when(mercadoPago.buscarPagoAprobado("41"))
        .thenReturn(
            Optional.of(
                new VerificarPagoPort.PagoVerificado(
                    "MP-CONC-41",
                    41L,
                    new BigDecimal("350.00"),
                    "PEN",
                    MetodoPago.YAPE,
                    true,
                    "41")));
    when(pagos.buscarPorPasarelaTransaccionId("MP-CONC-41")).thenReturn(List.of());
    TransaccionResponseDto conciliada = service.confirmarPagoMercadoPago(41L);
    assertNotNull(conciliada);
    assertEquals(EstadoPago.APROBADO, conciliada.estadoPago());
    assertEquals(41L, conciliada.obligacionPagoId());
  }

  @Test
  @DisplayName("RF22 - Fallback sandbox de preferencia cuando no hay token remoto y conciliación ADELANTO")
  void fallbackSandboxYAdelantoMultiCuota() {
    ObligacionPago o1 =
        ObligacionPago.builder()
            .id(101L)
            .matriculaId(30L)
            .conceptoId((short) 2)
            .tipoConcepto(TipoConcepto.PENSION)
            .numeroCuota((short) 4)
            .montoBase(new BigDecimal("350.00"))
            .montoMora(BigDecimal.ZERO)
            .montoDescuento(BigDecimal.ZERO)
            .totalPagado(BigDecimal.ZERO)
            .saldoPendiente(new BigDecimal("350.00"))
            .estado(EstadoObligacion.PENDIENTE)
            .build();
    ObligacionPago o2 =
        ObligacionPago.builder()
            .id(102L)
            .matriculaId(30L)
            .conceptoId((short) 2)
            .tipoConcepto(TipoConcepto.PENSION)
            .numeroCuota((short) 5)
            .montoBase(new BigDecimal("350.00"))
            .montoMora(BigDecimal.ZERO)
            .montoDescuento(BigDecimal.ZERO)
            .totalPagado(BigDecimal.ZERO)
            .saldoPendiente(new BigDecimal("350.00"))
            .estado(EstadoObligacion.PENDIENTE)
            .build();

    when(obligaciones.buscarPorId(101L)).thenReturn(Optional.of(o1));
    when(obligaciones.buscarPorId(102L)).thenReturn(Optional.of(o2));
    when(obligaciones.bloquearPorId(101L)).thenReturn(Optional.of(o1));
    when(obligaciones.bloquearPorId(102L)).thenReturn(Optional.of(o2));
    when(mercadoPago.crearPreferenciaResumen(anyString(), any(BigDecimal.class), anyString(), any(), any()))
        .thenThrow(new BusinessException("Token de pasarela no configurado"));

    PreferenciaMercadoPagoResponseDto prefAdelanto =
        service.crearPreferenciaAdelantoMercadoPago(
            new CobroExtraordinarioRequest.PreferenciaAdelanto(List.of(101L, 102L), null, null));
    assertEquals("SIM-PREF-ADELANTO-101-102", prefAdelanto.preferenceId());
    assertTrue(prefAdelanto.sandboxInitPoint().contains("ADELANTO-101-102"));

    // Conciliación de adelanto vía buscarPagoAprobado("ADELANTO-101-102")
    var pagoAdelanto =
        new VerificarPagoPort.PagoVerificado(
            "MP-ADV-777",
            null,
            new BigDecimal("700.00"),
            "PEN",
            MetodoPago.TARJETA_CREDITO,
            true,
            "ADELANTO-101-102");
    when(mercadoPago.buscarPagoAprobado("ADELANTO-101-102")).thenReturn(Optional.of(pagoAdelanto));
    when(pagos.buscarPorPasarelaTransaccionId(anyString())).thenReturn(List.of());

    List<TransaccionResponseDto> conciliadas =
        service.confirmarPagoAdelantoMercadoPago(List.of(101L, 102L));
    assertEquals(2, conciliadas.size());
    assertEquals(EstadoPago.APROBADO, conciliadas.get(0).estadoPago());
    assertEquals(EstadoPago.APROBADO, conciliadas.get(1).estadoPago());
    assertEquals(101L, conciliadas.get(0).obligacionPagoId());
    assertEquals(102L, conciliadas.get(1).obligacionPagoId());
    verify(comprobantes, times(2)).emitirAutomaticoParaPago(888L, TipoComprobante.BOLETA, "B001");
  }

  private static String firmarWebhook(String secret, String dataId, String requestId, String ts)
      throws Exception {
    String manifest =
        "id:"
            + dataId.toLowerCase(java.util.Locale.ROOT)
            + ";request-id:"
            + requestId
            + ";ts:"
            + ts
            + ";";
    Mac hmac = Mac.getInstance("HmacSHA256");
    hmac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
    String v1 = HexFormat.of().formatHex(hmac.doFinal(manifest.getBytes(StandardCharsets.UTF_8)));
    return "ts=" + ts + ",v1=" + v1;
  }
}

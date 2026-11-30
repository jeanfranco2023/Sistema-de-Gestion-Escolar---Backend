package com.colegio.shuji.tesoreria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.colegio.shuji.academico.application.port.out.AnioLectivoRepositoryPort;
import com.colegio.shuji.matricula.application.port.in.GestionarPagoMatriculaPublicaUseCase;
import com.colegio.shuji.matricula.application.port.out.ApoderadoRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.EstudianteApoderadoRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.EstudianteRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort;
import com.colegio.shuji.matricula.domain.model.Estudiante;
import com.colegio.shuji.matricula.domain.model.Matricula;
import com.colegio.shuji.shared.application.port.out.ActorActualPort;
import com.colegio.shuji.tesoreria.application.dto.out.ComprobanteMatriculaPdfDto;
import com.colegio.shuji.tesoreria.application.dto.out.ObligacionResponseDto;
import com.colegio.shuji.tesoreria.application.mapper.TesoreriaMapper;
import com.colegio.shuji.tesoreria.application.port.in.EmitirComprobanteUseCase;
import com.colegio.shuji.tesoreria.application.port.out.ConceptoCobroRepositoryPort;
import com.colegio.shuji.tesoreria.application.port.out.MercadoPagoPort;
import com.colegio.shuji.tesoreria.application.port.out.ObligacionRepositoryPort;
import com.colegio.shuji.tesoreria.application.port.out.PagoRepositoryPort;
import com.colegio.shuji.tesoreria.application.port.out.VerificarPagoPort;
import com.colegio.shuji.tesoreria.application.service.ActualizacionMoraDescuentoJob;
import com.colegio.shuji.tesoreria.application.service.TesoreriaService;
import com.colegio.shuji.tesoreria.domain.enums.EstadoObligacion;
import com.colegio.shuji.tesoreria.domain.enums.TipoConcepto;
import com.colegio.shuji.tesoreria.domain.model.ObligacionPago;
import com.colegio.shuji.tesoreria.domain.model.PoliticaMoraDescuento;
import com.colegio.shuji.tesoreria.infrastructure.adapter.ComprobanteMatriculaPdfAdapter;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TesoreriaMoraDescuentoTest {
  private final TesoreriaMapper mapper = mock(TesoreriaMapper.class);
  private final ObligacionRepositoryPort obligaciones = mock(ObligacionRepositoryPort.class);
  private final PagoRepositoryPort pagos = mock(PagoRepositoryPort.class);
  private final ConceptoCobroRepositoryPort conceptos = mock(ConceptoCobroRepositoryPort.class);
  private final MatriculaRepositoryPort matriculas = mock(MatriculaRepositoryPort.class);
  private final EstudianteRepositoryPort estudiantes = mock(EstudianteRepositoryPort.class);
  private final AnioLectivoRepositoryPort anios = mock(AnioLectivoRepositoryPort.class);
  private final VerificarPagoPort verificador = mock(VerificarPagoPort.class);
  private final MercadoPagoPort mercadoPago = mock(MercadoPagoPort.class);
  private final EmitirComprobanteUseCase comprobantes = mock(EmitirComprobanteUseCase.class);
  private final ActorActualPort actor = mock(ActorActualPort.class);
  private final ApoderadoRepositoryPort apoderados = mock(ApoderadoRepositoryPort.class);
  private final EstudianteApoderadoRepositoryPort vinculos = mock(EstudianteApoderadoRepositoryPort.class);
  private final GestionarPagoMatriculaPublicaUseCase matriculasPublicas =
      mock(GestionarPagoMatriculaPublicaUseCase.class);

  private final TesoreriaService service = new TesoreriaService(
      mapper, obligaciones, pagos, conceptos, matriculas, estudiantes, anios, verificador,
      mercadoPago, comprobantes, actor, apoderados, vinculos, matriculasPublicas);

  @BeforeEach
  void setupMapper() {
    when(mapper.toResponse(org.mockito.ArgumentMatchers.any(ObligacionPago.class)))
        .thenAnswer(inv -> {
          ObligacionPago o = inv.getArgument(0);
          return new ObligacionResponseDto(
              o.getId(), o.getMatriculaId(), o.getConceptoId(), o.getTipoConcepto(),
              o.getNumeroCuota(), o.getDescripcion(), o.getFechaVencimiento(),
              o.getMontoBase(), o.getMontoMora(), o.getMontoDescuento(),
              o.getTotalPagado(), o.saldo(), o.getEstado(), null);
        });
  }

  @Test
  void politicaAplicaMoraConTopeYDescuentoProntoPagoDeFormaIdempotente() {
    LocalDate hoy = LocalDate.of(2026, 11, 29);
    PoliticaMoraDescuento politica = PoliticaMoraDescuento.builder().build();

    ObligacionPago vencida = ObligacionPago.builder()
        .id(1L).matriculaId(10L).conceptoId((short) 2).tipoConcepto(TipoConcepto.PENSION)
        .numeroCuota((short) 8).fechaVencimiento(hoy.minusDays(10))
        .montoBase(new BigDecimal("400.00")).montoMora(BigDecimal.ZERO)
        .montoDescuento(BigDecimal.ZERO).totalPagado(BigDecimal.ZERO)
        .estado(EstadoObligacion.PENDIENTE).build();

    assertTrue(politica.recalcular(vencida, hoy));
    assertEquals(new BigDecimal("20.00"), vencida.getMontoMora());
    assertEquals(new BigDecimal("0.00"), vencida.getMontoDescuento());
    assertEquals(new BigDecimal("420.00"), vencida.saldo());

    // Segunda ejecución en el mismo día: idempotente, no vuelve a modificar ni duplicar
    assertFalse(politica.recalcular(vencida, hoy));
    assertEquals(new BigDecimal("20.00"), vencida.getMontoMora());
    assertEquals(new BigDecimal("420.00"), vencida.saldo());

    // Tope de 20% con 120 días de atraso: max 80.00 sobre 400.00
    vencida.setFechaVencimiento(hoy.minusDays(120));
    assertTrue(politica.recalcular(vencida, hoy));
    assertEquals(new BigDecimal("80.00"), vencida.getMontoMora());
    assertEquals(new BigDecimal("480.00"), vencida.saldo());

    // Pronto pago (vence en 10 días >= 5 días antes): 5% sobre 400.00 = 20.00
    ObligacionPago adelantada = ObligacionPago.builder()
        .id(2L).matriculaId(10L).conceptoId((short) 2).tipoConcepto(TipoConcepto.PENSION)
        .numeroCuota((short) 10).fechaVencimiento(hoy.plusDays(10))
        .montoBase(new BigDecimal("400.00")).montoMora(BigDecimal.ZERO)
        .montoDescuento(BigDecimal.ZERO).totalPagado(BigDecimal.ZERO)
        .estado(EstadoObligacion.PENDIENTE).build();

    assertTrue(politica.recalcular(adelantada, hoy));
    assertEquals(new BigDecimal("20.00"), adelantada.getMontoDescuento());
    assertEquals(new BigDecimal("0.00"), adelantada.getMontoMora());
    assertEquals(new BigDecimal("380.00"), adelantada.saldo());
    assertFalse(politica.recalcular(adelantada, hoy));
  }

  @Test
  void estadoCuentaAplicaMoraYDescuentoAlConsultarYNoDuplicaAlReconsultar() {
    LocalDate hoy = LocalDate.now(ZoneId.of("America/Lima"));
    ObligacionPago vencida = ObligacionPago.builder()
        .id(101L).matriculaId(50L).conceptoId((short) 2).tipoConcepto(TipoConcepto.PENSION)
        .numeroCuota((short) 5).descripcion("Pensión Agosto").fechaVencimiento(hoy.minusDays(4))
        .montoBase(new BigDecimal("400.00")).montoMora(BigDecimal.ZERO)
        .montoDescuento(BigDecimal.ZERO).totalPagado(BigDecimal.ZERO)
        .estado(EstadoObligacion.PENDIENTE).build();
    ObligacionPago prontoPago = ObligacionPago.builder()
        .id(102L).matriculaId(50L).conceptoId((short) 2).tipoConcepto(TipoConcepto.PENSION)
        .numeroCuota((short) 10).descripcion("Pensión Diciembre").fechaVencimiento(hoy.plusDays(15))
        .montoBase(new BigDecimal("400.00")).montoMora(BigDecimal.ZERO)
        .montoDescuento(BigDecimal.ZERO).totalPagado(BigDecimal.ZERO)
        .estado(EstadoObligacion.PENDIENTE).build();

    when(matriculas.buscarPorEstudianteId(7L))
        .thenReturn(List.of(Matricula.builder().id(50L).estudianteId(7L).build()));
    when(matriculas.buscarPorIds(anyCollection()))
        .thenReturn(List.of(Matricula.builder().id(50L).estudianteId(7L).build()));
    when(estudiantes.buscarPorIds(anyCollection()))
        .thenReturn(List.of(Estudiante.builder().id(7L).nombres("Luis").apellidoPaterno("Soto").apellidoMaterno("Paz").build()));
    when(obligaciones.buscarPorMatriculaIds(List.of(50L)))
        .thenReturn(List.of(vencida, prontoPago));
    when(obligaciones.guardarTodos(anyCollection()))
        .thenAnswer(inv -> List.copyOf(inv.getArgument(0)));

    var primera = service.estadoCuenta(7L);
    assertEquals(2, primera.obligaciones().size());
    assertTrue(primera.obligaciones().get(0).montoMora().compareTo(BigDecimal.ZERO) > 0);
    assertEquals(new BigDecimal("8.00"), primera.obligaciones().get(0).montoMora());
    assertEquals(EstadoObligacion.VENCIDO, primera.obligaciones().get(0).estado());
    assertTrue(primera.obligaciones().get(1).montoDescuento().compareTo(BigDecimal.ZERO) > 0);
    assertEquals(new BigDecimal("20.00"), primera.obligaciones().get(1).montoDescuento());
    // Saldo total: (400 + 8) + (400 - 20) = 788.00
    assertEquals(new BigDecimal("788.00"), primera.saldoTotal());
    verify(obligaciones, times(1)).guardarTodos(anyCollection());

    // Segunda consulta: no vuelve a guardar ni cambia importes
    var segunda = service.estadoCuenta(7L);
    assertEquals(new BigDecimal("788.00"), segunda.saldoTotal());
    verify(obligaciones, times(1)).guardarTodos(anyCollection());
  }

  @Test
  void jobDiarioActualizaMasivamenteYRespetaIdempotencia() {
    LocalDate hoy = LocalDate.now(ZoneId.of("America/Lima"));
    ObligacionPago vencida = ObligacionPago.builder()
        .id(201L).matriculaId(60L).conceptoId((short) 2).tipoConcepto(TipoConcepto.PENSION)
        .numeroCuota((short) 6).fechaVencimiento(hoy.minusDays(2))
        .montoBase(new BigDecimal("300.00")).montoMora(BigDecimal.ZERO)
        .montoDescuento(BigDecimal.ZERO).totalPagado(BigDecimal.ZERO)
        .estado(EstadoObligacion.PENDIENTE).build();
    when(obligaciones.buscarPorEstados(anyCollection())).thenReturn(List.of(vencida));
    when(obligaciones.guardarTodos(anyCollection())).thenReturn(List.of(vencida));

    ActualizacionMoraDescuentoJob job = new ActualizacionMoraDescuentoJob(service);
    job.ejecutarActualizacionDiaria();
    assertEquals(new BigDecimal("3.00"), vencida.getMontoMora());
    verify(obligaciones, times(1)).guardarTodos(anyCollection());

    job.ejecutarActualizacionDiaria();
    assertEquals(new BigDecimal("3.00"), vencida.getMontoMora());
    verify(obligaciones, times(1)).guardarTodos(anyCollection());
  }

  @Test
  void pdfIncluyeDesgloseDeMoraYDescuentoCuandoAplican() throws IOException {
    var dto = new ComprobanteMatriculaPdfDto(
        "B001-00000123", "BOLETA", OffsetDateTime.now(), "EFECTIVO", "OP-1",
        "Ana Torres", "12345678", "ana@test.com", "999888777", "Av. Lima 100",
        "Camila Torres", "87654321", "3° Primaria - A", "MAT-1",
        new BigDecimal("415.00"), "Pensión Septiembre",
        new BigDecimal("400.00"), new BigDecimal("25.00"), new BigDecimal("10.00"));
    byte[] pdfBytes = new ComprobanteMatriculaPdfAdapter().generarPdf(dto);
    try (var doc = Loader.loadPDF(pdfBytes)) {
      String texto = new PDFTextStripper().getText(doc);
      assertTrue(texto.contains("Monto base"));
      assertTrue(texto.contains("Mora (+)"));
      assertTrue(texto.contains("25.00"));
      assertTrue(texto.contains("Descuento (-)"));
      assertTrue(texto.contains("10.00"));
      assertTrue(texto.contains("415.00"));
    }
    verify(obligaciones, never()).listar();
  }
}

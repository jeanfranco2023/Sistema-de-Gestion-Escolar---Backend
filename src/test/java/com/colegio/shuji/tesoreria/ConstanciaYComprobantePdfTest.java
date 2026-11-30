package com.colegio.shuji.tesoreria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.colegio.shuji.academico.application.port.out.AnioLectivoRepositoryPort;
import com.colegio.shuji.academico.application.port.out.GradoRepositoryPort;
import com.colegio.shuji.academico.application.port.out.NivelRepositoryPort;
import com.colegio.shuji.academico.application.port.out.SeccionRepositoryPort;
import com.colegio.shuji.academico.domain.model.AnioLectivo;
import com.colegio.shuji.academico.domain.model.Grado;
import com.colegio.shuji.academico.domain.model.Nivel;
import com.colegio.shuji.academico.domain.model.Seccion;
import com.colegio.shuji.matricula.application.dto.out.ApoderadoFichaResponseDto;
import com.colegio.shuji.matricula.application.dto.out.ApoderadoResponseDto;
import com.colegio.shuji.matricula.application.dto.out.EstadoPagoMatriculaFicha;
import com.colegio.shuji.matricula.application.dto.out.EstudianteResponseDto;
import com.colegio.shuji.matricula.application.dto.out.FichaMatriculaResponseDto;
import com.colegio.shuji.matricula.application.dto.out.MatriculaResponseDto;
import com.colegio.shuji.matricula.application.port.in.GestionarPagoMatriculaPublicaUseCase;
import com.colegio.shuji.matricula.application.port.in.LiberarReservasVencidasUseCase;
import com.colegio.shuji.matricula.application.port.in.ProcesarMatriculaUseCase;
import com.colegio.shuji.matricula.application.port.out.ApoderadoRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.EstudianteApoderadoRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.EstudianteRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort;
import com.colegio.shuji.matricula.domain.enums.EstadoMatricula;
import com.colegio.shuji.matricula.domain.enums.Genero;
import com.colegio.shuji.matricula.domain.enums.OrigenRegistro;
import com.colegio.shuji.matricula.domain.enums.Parentesco;
import com.colegio.shuji.matricula.domain.enums.TipoDocumento;
import com.colegio.shuji.matricula.domain.model.Apoderado;
import com.colegio.shuji.matricula.domain.model.Estudiante;
import com.colegio.shuji.matricula.domain.model.EstudianteApoderado;
import com.colegio.shuji.matricula.domain.model.Matricula;
import com.colegio.shuji.matricula.infrastructure.adapter.ConstanciaMatriculaPdfAdapter;
import com.colegio.shuji.matricula.infrastructure.controller.rest.MatriculaController;
import com.colegio.shuji.matricula.infrastructure.service.ConstanciaMatriculaService;
import com.colegio.shuji.matricula.infrastructure.service.MatriculaPresencialService;
import com.colegio.shuji.shared.application.port.out.ActorActualPort;
import com.colegio.shuji.tesoreria.application.dto.out.ComprobanteResponseDto;
import com.colegio.shuji.tesoreria.application.mapper.TesoreriaMapper;
import com.colegio.shuji.tesoreria.application.port.in.EmitirComprobanteUseCase;
import com.colegio.shuji.tesoreria.application.port.out.ConceptoCobroRepositoryPort;
import com.colegio.shuji.tesoreria.application.port.out.MercadoPagoPort;
import com.colegio.shuji.tesoreria.application.port.out.ObligacionRepositoryPort;
import com.colegio.shuji.tesoreria.application.port.out.PagoRepositoryPort;
import com.colegio.shuji.tesoreria.application.port.out.VerificarPagoPort;
import com.colegio.shuji.tesoreria.application.service.TesoreriaService;
import com.colegio.shuji.tesoreria.domain.enums.EstadoComprobante;
import com.colegio.shuji.tesoreria.domain.enums.EstadoObligacion;
import com.colegio.shuji.tesoreria.domain.enums.EstadoPago;
import com.colegio.shuji.tesoreria.domain.enums.MetodoPago;
import com.colegio.shuji.tesoreria.domain.enums.TipoComprobante;
import com.colegio.shuji.tesoreria.domain.enums.TipoConcepto;
import com.colegio.shuji.tesoreria.domain.model.ObligacionPago;
import com.colegio.shuji.tesoreria.domain.model.PagoTransaccion;
import com.colegio.shuji.tesoreria.infrastructure.adapter.ComprobanteMatriculaPdfAdapter;
import com.colegio.shuji.tesoreria.infrastructure.controller.rest.ComprobanteController;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.access.ExceptionTranslationFilter;
import org.springframework.security.web.authentication.Http403ForbiddenEntryPoint;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ConstanciaYComprobantePdfTest {

  @Test
  void apoderadoDescargaConstanciaPropiaYEsBloqueadoEnOtrasFamilias() throws Exception {
    ProcesarMatriculaUseCase matriculas = mock(ProcesarMatriculaUseCase.class);
    ActorActualPort actor = mock(ActorActualPort.class);
    ApoderadoRepositoryPort apoderados = mock(ApoderadoRepositoryPort.class);
    AnioLectivoRepositoryPort anios = mock(AnioLectivoRepositoryPort.class);
    SeccionRepositoryPort secciones = mock(SeccionRepositoryPort.class);
    GradoRepositoryPort grados = mock(GradoRepositoryPort.class);
    NivelRepositoryPort niveles = mock(NivelRepositoryPort.class);

    var ficha = new FichaMatriculaResponseDto(
        new MatriculaResponseDto(101L, (short) 1, 50L, 12, OffsetDateTime.now(),
            EstadoMatricula.MATRICULADO, null, null, EstadoPagoMatriculaFicha.PAGADO),
        new EstudianteResponseDto(50L, null, TipoDocumento.DNI, "70001234", "Camila", "Quispe", "Luna",
            LocalDate.of(2015, 5, 1), Genero.F, null, true, OrigenRegistro.RENIEC_API,
            null, null, true, "ACTIVO", OffsetDateTime.now()),
        List.of(new ApoderadoFichaResponseDto(
            new ApoderadoResponseDto(20L, 900L, TipoDocumento.DNI, "40001234", "María", "Luna", "Paz",
                "999111222", "maria@test.pe", "Av. Sol 123", null, true, OrigenRegistro.RENIEC_API, OffsetDateTime.now()),
            Parentesco.MADRE, true)),
        EstadoPagoMatriculaFicha.PAGADO);

    when(matriculas.ficha(101L)).thenReturn(ficha);
    when(anios.buscarPorId((short) 1)).thenReturn(Optional.of(AnioLectivo.builder().id((short) 1).anio((short) 2026).build()));
    when(secciones.buscarPorId(12)).thenReturn(Optional.of(Seccion.builder().id(12).nivelId((short) 2).gradoId((short) 5).letra("B").build()));
    when(niveles.buscarPorId((short) 2)).thenReturn(Optional.of(Nivel.builder().id((short) 2).nombre("Primaria").build()));
    when(grados.buscarPorId((short) 5)).thenReturn(Optional.of(Grado.builder().id((short) 5).nombre("5° Primaria").build()));

    var service = new ConstanciaMatriculaService(
        matriculas, actor, apoderados, anios, secciones, grados, niveles,
        new ConstanciaMatriculaPdfAdapter());

    // Apoderado propietario (usuarioId=900)
    when(actor.tieneRol("APODERADO")).thenReturn(true);
    when(actor.usuarioId()).thenReturn(900L);
    when(apoderados.buscarPorUsuarioId(900L)).thenReturn(List.of(Apoderado.builder().id(20L).usuarioId(900L).build()));

    byte[] pdf = service.generarConstanciaPdf(101L);
    assertTrue(new String(pdf, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));
    try (var doc = Loader.loadPDF(pdf)) {
      String txt = new PDFTextStripper().getText(doc);
      assertTrue(txt.contains("Camila Quispe Luna"));
      assertTrue(txt.contains("MAT-000101"));
      assertTrue(txt.contains("5° Primaria - B"));
    }

    // Otro apoderado (usuarioId=999) recibe AccessDeniedException
    when(actor.usuarioId()).thenReturn(999L);
    when(apoderados.buscarPorUsuarioId(999L)).thenReturn(List.of(Apoderado.builder().id(88L).usuarioId(999L).build()));
    assertThrows(AccessDeniedException.class, () -> service.generarConstanciaPdf(101L));
  }

  @Test
  void apoderadoDescargaComprobantePropioYNoDeOtrasFamilias() {
    ObligacionRepositoryPort obligaciones = mock(ObligacionRepositoryPort.class);
    PagoRepositoryPort pagos = mock(PagoRepositoryPort.class);
    MatriculaRepositoryPort matriculas = mock(MatriculaRepositoryPort.class);
    EstudianteRepositoryPort estudiantes = mock(EstudianteRepositoryPort.class);
    EmitirComprobanteUseCase comprobantes = mock(EmitirComprobanteUseCase.class);
    ActorActualPort actor = mock(ActorActualPort.class);
    ApoderadoRepositoryPort apoderados = mock(ApoderadoRepositoryPort.class);
    EstudianteApoderadoRepositoryPort vinculos = mock(EstudianteApoderadoRepositoryPort.class);

    var service = new TesoreriaService(
        mock(TesoreriaMapper.class), obligaciones, pagos, mock(ConceptoCobroRepositoryPort.class),
        matriculas, estudiantes, mock(AnioLectivoRepositoryPort.class),
        mock(VerificarPagoPort.class), mock(MercadoPagoPort.class), comprobantes,
        actor, apoderados, vinculos, mock(GestionarPagoMatriculaPublicaUseCase.class));

    var obligacion = ObligacionPago.builder()
        .id(301L).matriculaId(101L).conceptoId((short) 2).tipoConcepto(TipoConcepto.PENSION)
        .numeroCuota((short) 4).descripcion("Pensión Julio").montoBase(new BigDecimal("400.00"))
        .montoMora(new BigDecimal("10.00")).montoDescuento(BigDecimal.ZERO)
        .totalPagado(new BigDecimal("410.00")).estado(EstadoObligacion.PAGADO_TOTAL).build();
    var pago = PagoTransaccion.builder()
        .id(701L).obligacionPagoId(301L).metodoPago(MetodoPago.YAPE)
        .pasarelaTransaccionId("MP-701").montoPagado(new BigDecimal("410.00"))
        .estadoPago(EstadoPago.APROBADO).build();
    var comp = new ComprobanteResponseDto(
        801L, 701L, TipoComprobante.BOLETA, "B001", 45, OffsetDateTime.now(),
        new BigDecimal("410.00"), EstadoComprobante.EMITIDO, null, null, null);

    when(obligaciones.buscarPorId(301L)).thenReturn(Optional.of(obligacion));
    when(pagos.buscarPorObligacionPagoId(301L)).thenReturn(List.of(pago));
    when(pagos.buscarPorId(701L)).thenReturn(Optional.of(pago));
    when(comprobantes.emitirAutomaticoParaPago(701L, TipoComprobante.BOLETA, "B001")).thenReturn(comp);
    when(comprobantes.consultar(801L)).thenReturn(comp);
    when(matriculas.buscarPorId(101L)).thenReturn(Optional.of(Matricula.builder().id(101L).estudianteId(50L).build()));
    when(estudiantes.buscarPorId(50L)).thenReturn(Optional.of(
        Estudiante.builder().id(50L).numeroDocumento("70001234").nombres("Camila").apellidoPaterno("Quispe").apellidoMaterno("Luna").build()));
    when(vinculos.buscarPorEstudianteId(50L)).thenReturn(List.of(
        EstudianteApoderado.builder().estudianteId(50L).apoderadoId(20L).esResponsableEconomico(true).build()));
    when(apoderados.buscarPorId(20L)).thenReturn(Optional.of(
        Apoderado.builder().id(20L).usuarioId(900L).nombres("María").apellidoPaterno("Luna").apellidoMaterno("Paz").numeroDocumento("40001234").build()));

    // Apoderado propietario
    when(actor.tieneRol("APODERADO")).thenReturn(true);
    when(actor.usuarioId()).thenReturn(900L);
    when(apoderados.buscarPorUsuarioId(900L)).thenReturn(List.of(Apoderado.builder().id(20L).usuarioId(900L).build()));
    when(vinculos.buscarPorApoderadoId(20L)).thenReturn(List.of(
        EstudianteApoderado.builder().estudianteId(50L).apoderadoId(20L).esResponsableEconomico(true).build()));

    var dto = service.comprobantePdfPorId(801L);
    assertEquals("B001-00000045", dto.numeroComprobante());
    assertEquals("Camila Quispe Luna", dto.nombreEstudiante());
    assertEquals(new BigDecimal("10.00"), dto.montoMora());

    byte[] pdfBytes = new ComprobanteMatriculaPdfAdapter().generarComprobantePago(dto);
    assertTrue(new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));

    // Otro apoderado (usuarioId=999) bloqueado
    when(actor.usuarioId()).thenReturn(999L);
    when(apoderados.buscarPorUsuarioId(999L)).thenReturn(List.of(Apoderado.builder().id(88L).usuarioId(999L).build()));
    when(vinculos.buscarPorApoderadoId(88L)).thenReturn(List.of());
    assertThrows(AccessDeniedException.class, () -> service.comprobantePdfPorObligacion(301L));
    assertThrows(AccessDeniedException.class, () -> service.comprobantePdfPorId(801L));
  }

  @Nested
  @ExtendWith(SpringExtension.class)
  @ContextConfiguration(classes = SeguridadPdfEndpointsTest.SecurityTestConfig.class)
  class SeguridadPdfEndpointsTest {
    @Autowired private ApplicationContext context;
    @Autowired private ConstanciaMatriculaService constanciaService;
    @Autowired private TesoreriaService tesoreriaService;
    private MockMvc mvc;

    @BeforeEach
    void initMvc() {
      reset(constanciaService, tesoreriaService);
      when(constanciaService.generarConstanciaPdf(101L)).thenReturn("%PDF-1.4\n".getBytes(StandardCharsets.US_ASCII));
      when(tesoreriaService.comprobantePdfPorId(801L)).thenReturn(
          new com.colegio.shuji.tesoreria.application.dto.out.ComprobanteMatriculaPdfDto(
              "B001-00000045", "BOLETA", OffsetDateTime.now(), "YAPE", "MP-1",
              "María Luna", "40001234", null, null, null, "Camila Quispe", "70001234",
              "5° Primaria - B", "MAT-000101", new BigDecimal("410.00"), "Pensión Julio"));
      mvc = MockMvcBuilders.standaloneSetup(
              context.getBean(MatriculaController.class),
              context.getBean(ComprobanteController.class))
          .addFilters(new ExceptionTranslationFilter(new Http403ForbiddenEntryPoint()))
          .build();
    }

    @Test
    @WithMockUser(roles = "APODERADO")
    void apoderadoTieneAccesoAlEndpointPdfDeConstanciaYComprobante() throws Exception {
      mvc.perform(get("/api/v1/matriculas/101/constancia"))
          .andExpect(status().isOk())
          .andExpect(content().contentType(MediaType.APPLICATION_PDF));

      mvc.perform(get("/api/v1/comprobantes/801/pdf"))
          .andExpect(status().isOk())
          .andExpect(content().contentType(MediaType.APPLICATION_PDF));
    }

    @Test
    @WithMockUser(roles = "DOCENTE")
    void docenteNoPuedeDescargarConstanciaNiComprobante() throws Exception {
      mvc.perform(get("/api/v1/matriculas/101/constancia")).andExpect(status().isForbidden());
      mvc.perform(get("/api/v1/comprobantes/801/pdf")).andExpect(status().isForbidden());
    }

    @Configuration
    @EnableMethodSecurity
    static class SecurityTestConfig {
      @Bean ConstanciaMatriculaService constanciaService() { return mock(ConstanciaMatriculaService.class); }
      @Bean TesoreriaService tesoreriaService() { return mock(TesoreriaService.class); }
      @Bean ComprobanteMatriculaPdfAdapter pdfAdapter() { return new ComprobanteMatriculaPdfAdapter(); }
      @Bean MatriculaController matriculaController(ConstanciaMatriculaService c) {
        return new MatriculaController(
            mock(ProcesarMatriculaUseCase.class),
            mock(LiberarReservasVencidasUseCase.class),
            mock(MatriculaPresencialService.class),
            c);
      }
      @Bean ComprobanteController comprobanteController(TesoreriaService t, ComprobanteMatriculaPdfAdapter p) {
        return new ComprobanteController(mock(EmitirComprobanteUseCase.class), t, p);
      }
    }
  }
}

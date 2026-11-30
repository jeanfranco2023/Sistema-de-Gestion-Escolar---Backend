package com.colegio.shuji.tesoreria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.colegio.shuji.academico.application.port.out.AnioLectivoRepositoryPort;
import com.colegio.shuji.academico.application.port.out.GradoRepositoryPort;
import com.colegio.shuji.academico.application.port.out.NivelRepositoryPort;
import com.colegio.shuji.academico.application.port.out.SeccionRepositoryPort;
import com.colegio.shuji.academico.domain.model.AnioLectivo;
import com.colegio.shuji.academico.domain.model.Grado;
import com.colegio.shuji.academico.domain.model.Nivel;
import com.colegio.shuji.academico.domain.model.Seccion;
import com.colegio.shuji.matricula.application.port.in.GestionarPagoMatriculaPublicaUseCase;
import com.colegio.shuji.matricula.application.port.out.ApoderadoRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.EstudianteApoderadoRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.EstudianteRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort;
import com.colegio.shuji.matricula.domain.enums.EstadoMatricula;
import com.colegio.shuji.matricula.domain.model.Estudiante;
import com.colegio.shuji.matricula.domain.model.Matricula;
import com.colegio.shuji.shared.application.port.out.ActorActualPort;
import com.colegio.shuji.tesoreria.application.dto.in.CobroExtraordinarioRequest;
import com.colegio.shuji.tesoreria.application.dto.out.MorosoResponseDto;
import com.colegio.shuji.tesoreria.application.dto.out.PaginaMorososResponseDto;
import com.colegio.shuji.tesoreria.application.dto.out.ResumenSaldosResponseDto;
import com.colegio.shuji.tesoreria.application.mapper.TesoreriaMapper;
import com.colegio.shuji.tesoreria.application.port.in.EmitirComprobanteUseCase;
import com.colegio.shuji.tesoreria.application.port.in.ConsultarSaldosAgregadosUseCase;
import com.colegio.shuji.tesoreria.application.port.in.GenerarCronogramaPensionesUseCase;
import com.colegio.shuji.tesoreria.application.port.in.ProcesarPagoPasarelaUseCase;
import com.colegio.shuji.tesoreria.application.port.in.RevertirPagoUseCase;
import com.colegio.shuji.tesoreria.application.port.out.ConceptoCobroRepositoryPort;
import com.colegio.shuji.tesoreria.application.port.out.MercadoPagoPort;
import com.colegio.shuji.tesoreria.application.port.out.ObligacionRepositoryPort;
import com.colegio.shuji.tesoreria.application.port.out.PagoRepositoryPort;
import com.colegio.shuji.tesoreria.application.port.out.VerificarPagoPort;
import com.colegio.shuji.tesoreria.application.service.TesoreriaService;
import com.colegio.shuji.tesoreria.domain.enums.EstadoObligacion;
import com.colegio.shuji.tesoreria.domain.enums.TipoConcepto;
import com.colegio.shuji.tesoreria.domain.model.ConceptoCobro;
import com.colegio.shuji.tesoreria.domain.model.ObligacionPago;
import com.colegio.shuji.tesoreria.infrastructure.adapter.ComprobanteMatriculaPdfAdapter;
import com.colegio.shuji.tesoreria.infrastructure.controller.rest.TesoreriaController;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.access.ExceptionTranslationFilter;
import org.springframework.security.web.authentication.Http403ForbiddenEntryPoint;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class TesoreriaMorososYMasivoTest {

  @Nested
  @ExtendWith(SpringExtension.class)
  @ContextConfiguration(classes = SeguridadMorososTest.SecurityTestConfig.class)
  class SeguridadMorososTest {
    @Autowired private ApplicationContext context;
    @Autowired private TesoreriaService tesoreriaService;
    @Autowired private ConsultarSaldosAgregadosUseCase saldos;
    private MockMvc mvc;

    @BeforeEach
    void initMvc() {
      reset(tesoreriaService);
      reset(saldos);
      when(saldos.consultar(any(), any(), any())).thenReturn(new ResumenSaldosResponseDto(
          (short) 2026, null, null, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
          BigDecimal.ZERO, BigDecimal.ZERO, List.of()));
      when(tesoreriaService.listarMorosos(any(), any(), any(), any(), any(Integer.class), any(Integer.class)))
          .thenReturn(new PaginaMorososResponseDto(
              List.of(new MorosoResponseDto(
                  7L, 50L, "Ana Pérez", "70000001", 2026, (short) 2, "Primaria",
                  (short) 5, "3° Primaria", 11, "A", 2, 18,
                  new BigDecimal("800.00"), new BigDecimal("72.00"),
                  new BigDecimal("872.00"), LocalDate.now().minusDays(18))),
              0, 20, 1, 1, new BigDecimal("872.00")));
      mvc = MockMvcBuilders.standaloneSetup(context.getBean(TesoreriaController.class))
          .addFilters(new ExceptionTranslationFilter(new Http403ForbiddenEntryPoint()))
          .build();
    }

    @Test
    @WithMockUser(roles = "SECRETARIA")
    void secretariaPuedeConsultarMorosos() throws Exception {
      mvc.perform(get("/api/v1/tesoreria/morosos").param("page", "0").param("size", "20"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.totalElements").value(1))
          .andExpect(jsonPath("$.items[0].nombreEstudiante").value("Ana Pérez"))
          .andExpect(jsonPath("$.items[0].diasAtrasoMaximo").value(18));
    }

    @Test
    @WithMockUser(roles = "DIRECCION")
    void direccionPuedeConsultarMorosos() throws Exception {
      mvc.perform(get("/api/v1/tesoreria/morosos"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.deudaTotalGeneral").value(872.0));
    }

    @Test
    @WithMockUser(roles = "ADMINISTRADOR")
    void administradorPuedeConsultarMorosos() throws Exception {
      mvc.perform(get("/api/v1/tesoreria/morosos"))
          .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "DOCENTE")
    void docenteNoPuedeConsultarMorosos() throws Exception {
      mvc.perform(get("/api/v1/tesoreria/morosos"))
          .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "APODERADO")
    void apoderadoNoPuedeConsultarMorosos() throws Exception {
      mvc.perform(get("/api/v1/tesoreria/morosos"))
          .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "AUXILIAR")
    void auxiliarNoPuedeConsultarMorosos() throws Exception {
      mvc.perform(get("/api/v1/tesoreria/morosos"))
          .andExpect(status().isForbidden());
    }


    @Test
    @WithMockUser(roles = "DIRECCION")
    void direccionConsultaSaldosAgregados() throws Exception {
      mvc.perform(get("/api/v1/tesoreria/resumen-saldos").param("anioLectivoId", "2026"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.anioLectivoId").value(2026))
          .andExpect(jsonPath("$.saldoPendiente").value(0));
      verify(saldos).consultar((short) 2026, null, null);
    }

    @Test
    @WithMockUser(roles = "APODERADO")
    void apoderadoNoConsultaSaldosInstitucionales() throws Exception {
      mvc.perform(get("/api/v1/tesoreria/resumen-saldos"))
          .andExpect(status().isForbidden());
      verifyNoInteractions(saldos);
    }
    @Configuration
    @EnableMethodSecurity
    static class SecurityTestConfig {
      @Bean GenerarCronogramaPensionesUseCase cronograma() { return mock(GenerarCronogramaPensionesUseCase.class); }
      @Bean ProcesarPagoPasarelaUseCase pagos() { return mock(ProcesarPagoPasarelaUseCase.class); }
      @Bean RevertirPagoUseCase reversiones() { return mock(RevertirPagoUseCase.class); }
      @Bean TesoreriaService extraordinarios() { return mock(TesoreriaService.class); }
      @Bean ConsultarSaldosAgregadosUseCase saldos() { return mock(ConsultarSaldosAgregadosUseCase.class); }
      @Bean ComprobanteMatriculaPdfAdapter pdf() { return mock(ComprobanteMatriculaPdfAdapter.class); }
      @Bean TesoreriaController tesoreriaController(
          GenerarCronogramaPensionesUseCase cronograma,
          ProcesarPagoPasarelaUseCase pagos,
          RevertirPagoUseCase reversiones,
          ConsultarSaldosAgregadosUseCase saldos,
          TesoreriaService extraordinarios,
          ComprobanteMatriculaPdfAdapter pdf) {
        return new TesoreriaController(cronograma, pagos, reversiones, saldos, extraordinarios, pdf);
      }
    }
  }

  @Nested
  class LogicaMorososYMasivoTest {
    private final TesoreriaMapper mapper = mock(TesoreriaMapper.class);
    private final ObligacionRepositoryPort obligaciones = mock(ObligacionRepositoryPort.class);
    private final PagoRepositoryPort pagos = mock(PagoRepositoryPort.class);
    private final ConceptoCobroRepositoryPort conceptos = mock(ConceptoCobroRepositoryPort.class);
    private final MatriculaRepositoryPort matriculas = mock(MatriculaRepositoryPort.class);
    private final EstudianteRepositoryPort estudiantes = mock(EstudianteRepositoryPort.class);
    private final AnioLectivoRepositoryPort anios = mock(AnioLectivoRepositoryPort.class);
    private final SeccionRepositoryPort secciones = mock(SeccionRepositoryPort.class);
    private final GradoRepositoryPort grados = mock(GradoRepositoryPort.class);
    private final NivelRepositoryPort niveles = mock(NivelRepositoryPort.class);
    private TesoreriaService service;

    @BeforeEach
    void setUp() {
      service = new TesoreriaService(
          mapper, obligaciones, pagos, conceptos, matriculas, estudiantes, anios,
          mock(VerificarPagoPort.class), mock(MercadoPagoPort.class), mock(EmitirComprobanteUseCase.class),
          mock(ActorActualPort.class), mock(ApoderadoRepositoryPort.class),
          mock(EstudianteApoderadoRepositoryPort.class), mock(GestionarPagoMatriculaPublicaUseCase.class));
      ReflectionTestUtils.setField(service, "secciones", secciones);
      ReflectionTestUtils.setField(service, "grados", grados);
      ReflectionTestUtils.setField(service, "niveles", niveles);
    }

    @Test
    void listarMorososFiltraAgrupaOrdenaYPaginaConMora() {
      LocalDate hoy = LocalDate.now(ZoneId.of("America/Lima"));
      var ob1 = ObligacionPago.builder().id(1L).matriculaId(100L).conceptoId((short) 2)
          .tipoConcepto(TipoConcepto.PENSION).numeroCuota((short) 5).fechaVencimiento(hoy.minusDays(10))
          .montoBase(new BigDecimal("400.00")).montoMora(BigDecimal.ZERO).montoDescuento(BigDecimal.ZERO)
          .totalPagado(BigDecimal.ZERO).estado(EstadoObligacion.PENDIENTE).build();
      var ob2 = ObligacionPago.builder().id(2L).matriculaId(100L).conceptoId((short) 2)
          .tipoConcepto(TipoConcepto.PENSION).numeroCuota((short) 6).fechaVencimiento(hoy.minusDays(4))
          .montoBase(new BigDecimal("400.00")).montoMora(BigDecimal.ZERO).montoDescuento(BigDecimal.ZERO)
          .totalPagado(BigDecimal.ZERO).estado(EstadoObligacion.PAGADO_PARCIAL).build();
      var ob3 = ObligacionPago.builder().id(3L).matriculaId(200L).conceptoId((short) 2)
          .tipoConcepto(TipoConcepto.PENSION).numeroCuota((short) 5).fechaVencimiento(hoy.minusDays(20))
          .montoBase(new BigDecimal("500.00")).montoMora(BigDecimal.ZERO).montoDescuento(BigDecimal.ZERO)
          .totalPagado(BigDecimal.ZERO).estado(EstadoObligacion.VENCIDO).build();
      var noVencida = ObligacionPago.builder().id(4L).matriculaId(200L).conceptoId((short) 2)
          .tipoConcepto(TipoConcepto.PENSION).numeroCuota((short) 10).fechaVencimiento(hoy.plusDays(5))
          .montoBase(new BigDecimal("500.00")).montoMora(BigDecimal.ZERO).montoDescuento(BigDecimal.ZERO)
          .totalPagado(BigDecimal.ZERO).estado(EstadoObligacion.PENDIENTE).build();

      when(obligaciones.buscarPorEstados(anyCollection())).thenReturn(List.of(ob1, ob2, ob3, noVencida));
      when(matriculas.buscarPorIds(anyCollection())).thenReturn(List.of(
          Matricula.builder().id(100L).estudianteId(10L).anioLectivoId((short) 1).seccionId(11).estadoMatricula(EstadoMatricula.MATRICULADO).build(),
          Matricula.builder().id(200L).estudianteId(20L).anioLectivoId((short) 1).seccionId(12).estadoMatricula(EstadoMatricula.MATRICULADO).build()));
      when(estudiantes.buscarPorIds(anyCollection())).thenReturn(List.of(
          Estudiante.builder().id(10L).numeroDocumento("70000010").nombres("Carlos").apellidoPaterno("Díaz").apellidoMaterno("Ruiz").build(),
          Estudiante.builder().id(20L).numeroDocumento("70000020").nombres("Lucía").apellidoPaterno("Vega").apellidoMaterno("Sol").build()));
      when(anios.listar()).thenReturn(List.of(AnioLectivo.builder().id((short) 1).anio((short) 2026).abierto(true).build()));
      when(niveles.listar()).thenReturn(List.of(
          Nivel.builder().id((short) 2).nombre("Primaria").build(),
          Nivel.builder().id((short) 3).nombre("Secundaria").build()));
      when(grados.listar()).thenReturn(List.of(
          Grado.builder().id((short) 5).nivelId((short) 2).nombre("3° Primaria").build(),
          Grado.builder().id((short) 9).nivelId((short) 3).nombre("1° Secundaria").build()));
      when(secciones.listar()).thenReturn(List.of(
          Seccion.builder().id(11).anioLectivoId((short) 1).nivelId((short) 2).gradoId((short) 5).letra("A").build(),
          Seccion.builder().id(12).anioLectivoId((short) 1).nivelId((short) 3).gradoId((short) 9).letra("B").build()));

      var pagina = service.listarMorosos((short) 1, null, null, null, 0, 1);
      assertEquals(2, pagina.totalElements());
      assertEquals(2, pagina.totalPages());
      assertEquals(1, pagina.items().size());
      // Mayor atraso primero: Lucía (20 días, 500 + 50 mora = 550)
      assertEquals("Lucía Vega Sol", pagina.items().getFirst().nombreEstudiante());
      assertEquals(20, pagina.items().getFirst().diasAtrasoMaximo());
      assertEquals(new BigDecimal("550.00"), pagina.items().getFirst().saldoVencidoTotal());

      // Filtro por nivel Primaria (id=2): solo Carlos (2 cuotas vencidas, 800 + 28 = 828)
      var filtrado = service.listarMorosos((short) 1, (short) 2, (short) 5, 11, 0, 20);
      assertEquals(1, filtrado.totalElements());
      assertEquals("Carlos Díaz Ruiz", filtrado.items().getFirst().nombreEstudiante());
      assertEquals(2, filtrado.items().getFirst().cuotasVencidas());
      assertEquals(new BigDecimal("828.00"), filtrado.items().getFirst().saldoVencidoTotal());
    }

    @Test
    void cobroMasivoValidoGeneraObligacionesSinDuplicarAlReejecutar() {
      var anio = AnioLectivo.builder().id((short) 2).anio((short) 2027).abierto(true).build();
      var concepto = ConceptoCobro.builder().id((short) 9).codigo("EXTRA_LIB").nombre("Agenda Escolar")
          .tipoConcepto(TipoConcepto.OTRO).montoSugerido(new BigDecimal("45.00")).activo(true).build();
      var mat1 = Matricula.builder().id(301L).anioLectivoId((short) 2).seccionId(21).estadoMatricula(EstadoMatricula.MATRICULADO).build();
      var mat2 = Matricula.builder().id(302L).anioLectivoId((short) 2).seccionId(21).estadoMatricula(EstadoMatricula.MATRICULADO).build();
      var sec = Seccion.builder().id(21).anioLectivoId((short) 2).nivelId((short) 2).gradoId((short) 5).letra("A").build();

      when(anios.buscarPorId((short) 2)).thenReturn(Optional.of(anio));
      when(conceptos.bloquearPorId((short) 9)).thenReturn(Optional.of(concepto));
      when(matriculas.buscarPorAnioLectivoId((short) 2)).thenReturn(List.of(mat1, mat2));
      when(secciones.buscarPorAnioLectivoId((short) 2)).thenReturn(List.of(sec));

      List<ObligacionPago> persistidas = new ArrayList<>();
      when(obligaciones.buscarPorMatriculaIds(anyCollection())).thenAnswer(inv -> List.copyOf(persistidas));
      when(obligaciones.guardarTodos(anyCollection())).thenAnswer(inv -> {
        List<ObligacionPago> nuevas = new ArrayList<>(inv.getArgument(0));
        persistidas.addAll(nuevas);
        return nuevas;
      });

      var req = new CobroExtraordinarioRequest.Masivo(
          "EXTRAORDINARIO", (short) 9, "SECCION", (short) 2, (short) 2, (short) 5, 21, null, LocalDate.of(2027, 4, 15));

      var primera = service.generarObligacionesMasivas(req);
      assertEquals(2, primera.generadas());
      assertEquals(0, primera.omitidas());
      assertEquals(2, primera.totalEvaluadas());
      assertEquals(2, persistidas.size());
      assertTrue(persistidas.stream().allMatch(o -> o.getMontoBase().compareTo(new BigDecimal("45.00")) == 0));

      var segunda = service.generarObligacionesMasivas(req);
      assertEquals(0, segunda.generadas());
      assertEquals(2, segunda.omitidas());
      assertEquals(2, segunda.totalEvaluadas());
      verify(obligaciones, times(1)).guardarTodos(anyCollection());
    }
  }
}

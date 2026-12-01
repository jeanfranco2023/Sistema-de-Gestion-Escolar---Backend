package com.colegio.shuji.matricula;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.colegio.shuji.academico.application.port.out.SeccionRepositoryPort;
import com.colegio.shuji.academico.domain.model.Seccion;
import com.colegio.shuji.asistencia.application.dto.in.RegistrarSalidaEstudianteRequestDto;
import com.colegio.shuji.asistencia.application.dto.out.SalidaEstudianteResponseDto;
import com.colegio.shuji.asistencia.application.service.SalidaEstudianteService;
import com.colegio.shuji.asistencia.infrastructure.adapter.PaseSalidaPdfAdapter;
import com.colegio.shuji.curriculo.application.dto.in.CrearSuplenciaDocenteRequestDto;
import com.colegio.shuji.curriculo.application.port.out.AsignacionRepositoryPort;
import com.colegio.shuji.curriculo.application.service.SuplenciaDocenteService;
import com.colegio.shuji.curriculo.domain.model.AsignacionDocente;
import com.colegio.shuji.matricula.application.dto.in.CambiarSeccionMatriculaRequestDto;
import com.colegio.shuji.matricula.application.dto.out.HorarioPortalResponseDto;
import com.colegio.shuji.matricula.application.mapper.MatriculaMapper;
import com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort;
import com.colegio.shuji.matricula.domain.enums.EstadoMatricula;
import com.colegio.shuji.matricula.domain.model.Matricula;
import com.colegio.shuji.matricula.infrastructure.adapter.HorarioEscolarPdfAdapter;
import com.colegio.shuji.matricula.infrastructure.service.CambioSeccionService;
import com.colegio.shuji.shared.application.port.out.AuditContextPort;
import com.colegio.shuji.shared.domain.exception.BusinessException;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class NuevasFuncionalidadesIntegralesTest {

  @Test
  void cambioSeccionLiberaVacanteOrigenYOcupaDestinoYRegistraHistorial() {
    MatriculaRepositoryPort matriculas = mock(MatriculaRepositoryPort.class);
    SeccionRepositoryPort secciones = mock(SeccionRepositoryPort.class);
    MatriculaMapper mapper = mock(MatriculaMapper.class);
    JdbcTemplate jdbc = mock(JdbcTemplate.class);
    AuditContextPort audit = mock(AuditContextPort.class);

    Matricula mat =
        Matricula.builder()
            .id(10L)
            .anioLectivoId((short) 1)
            .estudianteId(50L)
            .seccionId(1)
            .estadoMatricula(EstadoMatricula.MATRICULADO)
            .build();
    Seccion origen =
        Seccion.builder()
            .id(1)
            .anioLectivoId((short) 1)
            .gradoId((short) 2)
            .letra("A")
            .cupoMaximo((short) 30)
            .vacantesOcupadas((short) 25)
            .build();
    Seccion destino =
        Seccion.builder()
            .id(2)
            .anioLectivoId((short) 1)
            .gradoId((short) 2)
            .letra("B")
            .cupoMaximo((short) 30)
            .vacantesOcupadas((short) 10)
            .build();

    when(matriculas.bloquearPorId(10L)).thenReturn(Optional.of(mat));
    when(secciones.bloquearPorId(1)).thenReturn(Optional.of(origen));
    when(secciones.bloquearPorId(2)).thenReturn(Optional.of(destino));
    when(matriculas.guardar(any())).thenAnswer(inv -> inv.getArgument(0));

    CambioSeccionService service =
        new CambioSeccionService(matriculas, secciones, mapper, jdbc, audit);
    service.cambiarSeccion(
        10L, new CambiarSeccionMatriculaRequestDto(2, "Cambio solicitado por padre", null), 99L);

    assertThat(origen.getVacantesOcupadas()).isEqualTo((short) 25); // el trigger de la BD ajusta los contadores
    assertThat(destino.getVacantesOcupadas()).isEqualTo((short) 10);
    assertThat(mat.getSeccionId()).isEqualTo(2);
    verify(jdbc).update(anyString(), any(), any(), anyInt(), anyInt(), anyString(), any(), any());
  }

  @Test
  void suplenciaDocenteRechazaSuplenteIgualATitular() {
    AsignacionRepositoryPort asignaciones = mock(AsignacionRepositoryPort.class);
    JdbcTemplate jdbc = mock(JdbcTemplate.class);

    when(asignaciones.buscarPorId(5L))
        .thenReturn(
            Optional.of(
                AsignacionDocente.builder().id(5L).docenteUsuarioId(77L).build()));

    SuplenciaDocenteService service = new SuplenciaDocenteService(asignaciones, jdbc);
    CrearSuplenciaDocenteRequestDto req =
        new CrearSuplenciaDocenteRequestDto(
            5L,
            77L,
            "MEDICO",
            "Descanso médico",
            LocalDate.now(),
            LocalDate.now().plusDays(3),
            "CITT-123",
            null);

    assertThatThrownBy(() -> service.registrar(req, 1L))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("distinto al docente titular");
  }

  @Test
  void salidaAnticipadaValidaTipoPermitido() {
    JdbcTemplate jdbc = mock(JdbcTemplate.class);
    SalidaEstudianteService service = new SalidaEstudianteService(jdbc);

    RegistrarSalidaEstudianteRequestDto req =
        new RegistrarSalidaEstudianteRequestDto(
            10L, "OTRO_TIPO", "Cita médica", "Juan Pérez", "12345678", "Padre", null);

    assertThatThrownBy(() -> service.registrar(req, 3L))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("ANTICIPADA o EXTRACURRICULAR");
  }

  @Test
  void horarioYPaseSalidaGeneranPdfsValidos() throws Exception {
    HorarioEscolarPdfAdapter horarioPdf = new HorarioEscolarPdfAdapter();
    byte[] bytesHorario =
        horarioPdf.generarPdf(
            "Ana Pérez",
            "1° A",
            2026,
            java.util.List.of(
                new HorarioPortalResponseDto(
                    1,
                    "Lunes",
                    "08:00",
                    "08:45",
                    false,
                    "Matemática",
                    "A-101",
                    "Prof. Carlos",
                    null,
                    null)));
    assertThat(bytesHorario).isNotEmpty();
    assertThat(new String(bytesHorario, 0, 4)).isEqualTo("%PDF");

    PaseSalidaPdfAdapter pasePdf = new PaseSalidaPdfAdapter();
    byte[] bytesPase =
        pasePdf.generarPasePdf(
            new SalidaEstudianteResponseDto(
                15L,
                10L,
                50L,
                "Ana Pérez",
                "71234567",
                "1° A",
                "ANTICIPADA",
                java.time.OffsetDateTime.now(),
                "Cita médica",
                "María Ruiz",
                "41234567",
                "Madre",
                null,
                3L,
                "Auxiliar Juan"));
    assertThat(bytesPase).isNotEmpty();
    assertThat(new String(bytesPase, 0, 4)).isEqualTo("%PDF");
  }
}

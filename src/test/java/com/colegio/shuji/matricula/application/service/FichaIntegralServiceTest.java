package com.colegio.shuji.matricula.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import com.colegio.shuji.asistencia.application.dto.out.AsistenciaAulaResponseDto;
import com.colegio.shuji.asistencia.domain.enums.EstadoAsistenciaAula;
import com.colegio.shuji.evaluacion.application.dto.out.CalificacionPortalResponseDto;
import com.colegio.shuji.evaluacion.domain.enums.CalificacionCualitativa;
import com.colegio.shuji.matricula.application.dto.out.EstadoPagoMatriculaFicha;
import com.colegio.shuji.matricula.application.dto.out.EstudianteResponseDto;
import com.colegio.shuji.matricula.application.dto.out.FichaIntegralResponseDto;
import com.colegio.shuji.matricula.application.dto.out.FichaMatriculaResponseDto;
import com.colegio.shuji.matricula.application.dto.out.MatriculaResponseDto;
import com.colegio.shuji.matricula.application.port.in.ProcesarMatriculaUseCase;
import com.colegio.shuji.matricula.application.port.in.RegistrarFichaFamiliarUseCase;
import com.colegio.shuji.matricula.application.port.out.ConsultaPortalDatosPort;
import com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort;
import com.colegio.shuji.matricula.domain.enums.EstadoMatricula;
import com.colegio.shuji.matricula.domain.enums.Genero;
import com.colegio.shuji.matricula.domain.enums.ModalidadIngreso;
import com.colegio.shuji.matricula.domain.enums.OrigenRegistro;
import com.colegio.shuji.matricula.domain.enums.TipoDocumento;
import com.colegio.shuji.matricula.domain.model.Matricula;
import com.colegio.shuji.tesoreria.application.dto.out.EstadoCuentaEstudianteResponseDto;
import com.colegio.shuji.tesoreria.application.port.in.ConsultarEstadoCuentaSoloLecturaUseCase;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FichaIntegralServiceTest {
  @Mock private RegistrarFichaFamiliarUseCase familias;
  @Mock private ProcesarMatriculaUseCase consultasMatricula;
  @Mock private MatriculaRepositoryPort matriculas;
  @Mock private ConsultaPortalDatosPort datos;
  @Mock private ConsultarEstadoCuentaSoloLecturaUseCase cuentas;
  @InjectMocks private FichaIntegralService servicio;

  @Test
  void reúneDatosDeMatrículaAsistenciaNotasYCuenta() {
    Long estudianteId = 41L;
    Long matriculaId = 82L;
    var estudiante = new EstudianteResponseDto(
        estudianteId, null, TipoDocumento.DNI, "00000000", "Alumno", "Sintético", "Prueba",
        LocalDate.of(2015, 1, 1), Genero.M, null, false, OrigenRegistro.MANUAL_CONTINGENCIA,
        null, null, true, OffsetDateTime.now());
    var matricula = Matricula.builder()
        .id(matriculaId).anioLectivoId((short) 2026).estudianteId(estudianteId).build();
    var respuestaMatricula = new MatriculaResponseDto(
        matriculaId, (short) 2026, estudianteId, 3, OffsetDateTime.now(),
        EstadoMatricula.MATRICULADO, null, null, EstadoPagoMatriculaFicha.PAGADO,
        ModalidadIngreso.REGULAR, null);
    var fichaMatricula = new FichaMatriculaResponseDto(
        respuestaMatricula, estudiante, List.of(), EstadoPagoMatriculaFicha.PAGADO);
    when(familias.consultarEstudiante(estudianteId)).thenReturn(estudiante);
    when(familias.listarApoderadosPorEstudiante(estudianteId)).thenReturn(List.of());
    when(matriculas.buscarPorEstudianteId(estudianteId)).thenReturn(List.of(matricula));
    when(consultasMatricula.ficha(matriculaId)).thenReturn(fichaMatricula);
    when(datos.asistencia(matriculaId)).thenReturn(List.of(
        new AsistenciaAulaResponseDto(1L, matriculaId, "Alumno Sintético", LocalDate.of(2026, 3, 2),
            LocalTime.NOON, EstadoAsistenciaAula.PRESENTE, 5L, false, null, false),
        new AsistenciaAulaResponseDto(2L, matriculaId, "Alumno Sintético", LocalDate.of(2026, 3, 3),
            LocalTime.NOON, EstadoAsistenciaAula.FALTA_JUSTIFICADA, 5L, true, "Salud", false)));
    when(datos.calificaciones(matriculaId)).thenReturn(List.of(
        new CalificacionPortalResponseDto((short) 1, "Área", (short) 2, "Competencia",
            (short) 1, "Periodo 1", CalificacionCualitativa.AD, null),
        new CalificacionPortalResponseDto((short) 1, "Área", (short) 3, "Competencia 2",
            (short) 1, "Periodo 1", CalificacionCualitativa.A, null)));
    var cuenta = new EstadoCuentaEstudianteResponseDto(estudianteId, List.of(), new BigDecimal("0.00"));
    when(cuentas.consultarEstadoCuenta(estudianteId)).thenReturn(cuenta);

    FichaIntegralResponseDto resultado = servicio.consultar(estudianteId);

    assertEquals(estudianteId, resultado.estudiante().id());
    assertEquals(1, resultado.matriculas().size());
    assertEquals(EstadoPagoMatriculaFicha.PAGADO, resultado.matriculas().getFirst().estadoPagoMatricula());
    assertEquals(2, resultado.matriculas().getFirst().asistencia().sesiones());
    assertEquals(1, resultado.matriculas().getFirst().asistencia().presentes());
    assertEquals(1, resultado.matriculas().getFirst().asistencia().faltasJustificadas());
    assertEquals(2, resultado.matriculas().getFirst().calificaciones().calificaciones());
    assertEquals(1L, resultado.matriculas().getFirst().calificaciones().porNivel()
        .get(CalificacionCualitativa.AD));
    assertEquals(1L, resultado.matriculas().getFirst().calificaciones().porNivel()
        .get(CalificacionCualitativa.A));
    assertEquals(cuenta, resultado.estadoCuenta());
  }
}
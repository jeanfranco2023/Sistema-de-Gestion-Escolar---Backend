package com.colegio.shuji.matricula.application.service;

import com.colegio.shuji.asistencia.application.dto.out.AsistenciaAulaResponseDto;
import com.colegio.shuji.asistencia.domain.enums.EstadoAsistenciaAula;
import com.colegio.shuji.evaluacion.application.dto.out.CalificacionPortalResponseDto;
import com.colegio.shuji.evaluacion.domain.enums.CalificacionCualitativa;
import com.colegio.shuji.matricula.application.dto.out.FichaIntegralResponseDto;
import com.colegio.shuji.matricula.application.dto.out.MatriculaFichaIntegralResponseDto;
import com.colegio.shuji.matricula.application.dto.out.ResumenAsistenciaFichaDto;
import com.colegio.shuji.matricula.application.dto.out.ResumenCalificacionesFichaDto;
import com.colegio.shuji.matricula.application.port.in.ConsultarFichaIntegralUseCase;
import com.colegio.shuji.matricula.application.port.in.ProcesarMatriculaUseCase;
import com.colegio.shuji.matricula.application.port.in.RegistrarFichaFamiliarUseCase;
import com.colegio.shuji.matricula.application.port.out.ConsultaPortalDatosPort;
import com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort;
import com.colegio.shuji.tesoreria.application.port.in.ConsultarEstadoCuentaSoloLecturaUseCase;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FichaIntegralService implements ConsultarFichaIntegralUseCase {
  private final RegistrarFichaFamiliarUseCase familias;
  private final ProcesarMatriculaUseCase consultasMatricula;
  private final MatriculaRepositoryPort matriculas;
  private final ConsultaPortalDatosPort datos;
  private final ConsultarEstadoCuentaSoloLecturaUseCase cuentas;

  @Override
  public FichaIntegralResponseDto consultar(Long estudianteId) {
    var estudiante = familias.consultarEstudiante(estudianteId);
    var apoderados = familias.listarApoderadosPorEstudiante(estudianteId);
    var registros = matriculas.buscarPorEstudianteId(estudianteId).stream()
        .sorted(Comparator.comparing(
            com.colegio.shuji.matricula.domain.model.Matricula::getAnioLectivoId,
            Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(
                com.colegio.shuji.matricula.domain.model.Matricula::getId,
                Comparator.nullsLast(Comparator.reverseOrder())))
        .toList();

    var detalle = registros.stream().map(matricula -> {
      var ficha = consultasMatricula.ficha(matricula.getId());
      var asistencias = datos.asistencia(matricula.getId());
      var notas = datos.calificaciones(matricula.getId());
      return new MatriculaFichaIntegralResponseDto(
          ficha.matricula(),
          ficha.estadoPagoMatricula(),
          resumirAsistencia(asistencias),
          resumirCalificaciones(notas));
    }).toList();

    return new FichaIntegralResponseDto(
        estudiante, apoderados, detalle, cuentas.consultarEstadoCuenta(estudianteId));
  }

  private ResumenAsistenciaFichaDto resumirAsistencia(List<AsistenciaAulaResponseDto> filas) {
    var registros = filas == null ? List.<AsistenciaAulaResponseDto>of() : filas;
    return new ResumenAsistenciaFichaDto(
        registros.size(),
        contarAsistencia(registros, EstadoAsistenciaAula.PRESENTE),
        contarAsistencia(registros, EstadoAsistenciaAula.TARDANZA),
        contarAsistencia(registros, EstadoAsistenciaAula.FALTA_JUSTIFICADA),
        contarAsistencia(registros, EstadoAsistenciaAula.FALTA_INJUSTIFICADA));
  }

  private long contarAsistencia(List<AsistenciaAulaResponseDto> filas, EstadoAsistenciaAula estado) {
    return filas.stream().filter(f -> f.estado() == estado).count();
  }

  private ResumenCalificacionesFichaDto resumirCalificaciones(List<CalificacionPortalResponseDto> filas) {
    var registros = filas == null ? List.<CalificacionPortalResponseDto>of() : filas;
    var porNivel = new EnumMap<CalificacionCualitativa, Long>(CalificacionCualitativa.class);
    for (var nivel : CalificacionCualitativa.values()) porNivel.put(nivel, 0L);
    registros.stream()
        .map(CalificacionPortalResponseDto::nota)
        .filter(java.util.Objects::nonNull)
        .forEach(nota -> porNivel.merge(nota, 1L, Long::sum));
    return new ResumenCalificacionesFichaDto(registros.size(), Map.copyOf(porNivel));
  }
}
package com.colegio.shuji.tesoreria.application.service;

import com.colegio.shuji.matricula.application.port.out.EstudianteRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort;
import com.colegio.shuji.tesoreria.application.dto.out.EstadoCuentaEstudianteResponseDto;
import com.colegio.shuji.tesoreria.application.dto.out.ObligacionResponseDto;
import com.colegio.shuji.tesoreria.application.mapper.TesoreriaMapper;
import com.colegio.shuji.tesoreria.application.port.in.ConsultarEstadoCuentaSoloLecturaUseCase;
import com.colegio.shuji.tesoreria.application.port.out.ObligacionRepositoryPort;
import com.colegio.shuji.tesoreria.domain.enums.EstadoObligacion;
import com.colegio.shuji.tesoreria.domain.enums.TipoConcepto;
import com.colegio.shuji.tesoreria.domain.model.ObligacionPago;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EstadoCuentaSoloLecturaService implements ConsultarEstadoCuentaSoloLecturaUseCase {
  private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");

  private final MatriculaRepositoryPort matriculas;
  private final EstudianteRepositoryPort estudiantes;
  private final ObligacionRepositoryPort obligaciones;
  private final TesoreriaMapper mapper;

  @Override
  public EstadoCuentaEstudianteResponseDto consultarEstadoCuenta(Long estudianteId) {
    var idsMatricula = matriculas.buscarPorEstudianteId(estudianteId).stream()
        .map(com.colegio.shuji.matricula.domain.model.Matricula::getId)
        .filter(java.util.Objects::nonNull)
        .toList();
    if (idsMatricula.isEmpty()) {
      return new EstadoCuentaEstudianteResponseDto(estudianteId, List.of(), BigDecimal.ZERO);
    }

    var deudas = obligaciones.buscarPorMatriculaIds(idsMatricula);
    var matriculasPorId = matriculas.buscarPorIds(idsMatricula).stream()
        .collect(Collectors.toMap(
            com.colegio.shuji.matricula.domain.model.Matricula::getId, Function.identity()));
    var estudiantesPorId = estudiantes.buscarPorIds(matriculasPorId.values().stream()
        .map(com.colegio.shuji.matricula.domain.model.Matricula::getEstudianteId)
        .distinct()
        .toList())
        .stream()
        .collect(Collectors.toMap(
            com.colegio.shuji.matricula.domain.model.Estudiante::getId,
            com.colegio.shuji.matricula.domain.model.Estudiante::nombreCompleto));

    var hoy = LocalDate.now(ZONA_LIMA);
    var filas = deudas.stream()
        .map(obligacion -> respuesta(obligacion, matriculasPorId, estudiantesPorId, hoy))
        .toList();
    var saldoTotal = deudas.stream()
        .filter(o -> o.getEstado() != EstadoObligacion.CANCELADO_POR_TRASLADO)
        .map(ObligacionPago::saldo)
        .reduce(BigDecimal.ZERO, BigDecimal::add);

    return new EstadoCuentaEstudianteResponseDto(estudianteId, filas, saldoTotal);
  }

  private ObligacionResponseDto respuesta(
      ObligacionPago obligacion,
      Map<Long, com.colegio.shuji.matricula.domain.model.Matricula> matriculasPorId,
      Map<Long, String> estudiantesPorId,
      LocalDate hoy) {
    var fila = mapper.toResponse(obligacion);
    var matricula = matriculasPorId.get(obligacion.getMatriculaId());
    var nombre = matricula == null ? null : estudiantesPorId.get(matricula.getEstudianteId());
    var estado = estadoParaConsulta(obligacion, hoy);
    return new ObligacionResponseDto(
        fila.id(), fila.matriculaId(), fila.conceptoId(), fila.tipoConcepto(), fila.numeroCuota(),
        fila.descripcion(), fila.fechaVencimiento(), fila.montoBase(), fila.montoMora(),
        fila.montoDescuento(), fila.totalPagado(), obligacion.saldo(), estado,
        nombre == null ? "Estudiante sin datos" : nombre);
  }

  private EstadoObligacion estadoParaConsulta(ObligacionPago obligacion, LocalDate hoy) {
    if (obligacion.getTipoConcepto() == TipoConcepto.PENSION
        && (obligacion.getEstado() == EstadoObligacion.PENDIENTE
            || obligacion.getEstado() == EstadoObligacion.PAGADO_PARCIAL)
        && obligacion.getFechaVencimiento() != null
        && obligacion.getFechaVencimiento().isBefore(hoy)
        && obligacion.saldo().signum() > 0) {
      return EstadoObligacion.VENCIDO;
    }
    return obligacion.getEstado();
  }
}
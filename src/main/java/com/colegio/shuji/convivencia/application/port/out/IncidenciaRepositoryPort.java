package com.colegio.shuji.convivencia.application.port.out;

import com.colegio.shuji.convivencia.application.dto.out.IncidenciaResponseDto;
import com.colegio.shuji.convivencia.domain.enums.EstadoIncidencia;
import com.colegio.shuji.convivencia.domain.model.IncidenciaConductual;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface IncidenciaRepositoryPort {
  IncidenciaConductual guardar(IncidenciaConductual valor);

  Optional<IncidenciaConductual> buscarPorId(Long id);

  Optional<IncidenciaConductual> bloquearPorId(Long id);

  List<IncidenciaConductual> listar();

  List<IncidenciaConductual> buscarPorMatriculaId(Long valor);

  List<IncidenciaConductual> buscarPorMatriculaIds(Collection<Long> ids);

  List<IncidenciaConductual> buscarPorReportadoPorUsuarioId(Long valor);

  List<IncidenciaConductual> buscarPorEstado(EstadoIncidencia valor);

  default Optional<List<IncidenciaResponseDto>> listarDetalleVista(Collection<Long> matriculaIds) {
    return Optional.empty();
  }
}

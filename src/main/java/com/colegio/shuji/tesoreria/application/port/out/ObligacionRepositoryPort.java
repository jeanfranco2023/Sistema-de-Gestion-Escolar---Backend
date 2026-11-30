package com.colegio.shuji.tesoreria.application.port.out;

import com.colegio.shuji.tesoreria.domain.enums.EstadoObligacion;
import com.colegio.shuji.tesoreria.domain.model.ObligacionPago;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ObligacionRepositoryPort {
  ObligacionPago guardar(ObligacionPago valor);

  default List<ObligacionPago> guardarTodos(Collection<ObligacionPago> valores) {
    if (valores == null || valores.isEmpty()) return List.of();
    return valores.stream().map(this::guardar).toList();
  }

  Optional<ObligacionPago> buscarPorId(Long id);

  Optional<ObligacionPago> bloquearPorId(Long id);

  List<ObligacionPago> listar();

  List<ObligacionPago> buscarPorMatriculaId(Long valor);

  List<ResumenSaldoPorGrupoEstado> resumirPorNivelSeccionConcepto(Short anioLectivoId, Short nivelId, Integer seccionId);

  List<ObligacionPago> buscarPorMatriculaIds(Collection<Long> ids);


  List<ObligacionPago> buscarPorConceptoId(Short valor);

  List<ObligacionPago> buscarPorEstado(EstadoObligacion valor);

  default List<ObligacionPago> buscarPorEstados(Collection<EstadoObligacion> estados) {
    if (estados == null || estados.isEmpty()) return List.of();
    return listar().stream().filter(o -> estados.contains(o.getEstado())).toList();
  }
}

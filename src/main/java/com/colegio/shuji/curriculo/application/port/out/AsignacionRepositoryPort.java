package com.colegio.shuji.curriculo.application.port.out;

import com.colegio.shuji.curriculo.application.dto.out.AsignacionDocenteDetalleDto;
import com.colegio.shuji.curriculo.domain.model.AsignacionDocente;
import java.util.List;
import java.util.Optional;

public interface AsignacionRepositoryPort {
  AsignacionDocente guardar(AsignacionDocente valor);

  Optional<AsignacionDocente> buscarPorId(Long id);

  Optional<AsignacionDocente> bloquearPorId(Long id);

  List<AsignacionDocente> listar();

  List<AsignacionDocente> buscarPorDocenteUsuarioId(Long valor);

  List<AsignacionDocente> buscarPorSeccionId(Integer valor);

  List<AsignacionDocente> buscarPorAnioLectivoId(Short valor);

  List<AsignacionDocente> buscarPorNivelId(Short valor);

  List<AsignacionDocente> buscarPorAreaCurricularId(Short valor);

  default Optional<List<AsignacionDocenteDetalleDto>> listarDetalleVista(
      Short anioId, Long docenteUsuarioId) {
    return Optional.empty();
  }
}

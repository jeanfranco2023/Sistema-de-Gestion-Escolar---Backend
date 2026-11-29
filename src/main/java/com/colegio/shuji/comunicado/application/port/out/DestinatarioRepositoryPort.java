package com.colegio.shuji.comunicado.application.port.out;

import com.colegio.shuji.comunicado.domain.model.ComunicadoDestinatario;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DestinatarioRepositoryPort {
  ComunicadoDestinatario guardar(ComunicadoDestinatario valor);

  default void guardarLote(Long comunicadoId, Collection<Long> apoderadoIds) {
    if (apoderadoIds == null || apoderadoIds.isEmpty()) return;
    for (Long id : apoderadoIds) {
      guardar(
          ComunicadoDestinatario.builder()
              .comunicadoId(comunicadoId)
              .apoderadoId(id)
              .leido(false)
              .acuseConfirmado(false)
              .build());
    }
  }

  Optional<ComunicadoDestinatario> buscarPorId(Long id);

  Optional<ComunicadoDestinatario> bloquearPorId(Long id);

  List<ComunicadoDestinatario> listar();

  List<ComunicadoDestinatario> buscarPorComunicadoId(Long valor);

  List<ComunicadoDestinatario> buscarPorApoderadoId(Long valor);
}

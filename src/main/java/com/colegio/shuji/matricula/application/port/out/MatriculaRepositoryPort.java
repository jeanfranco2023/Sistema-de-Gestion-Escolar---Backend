package com.colegio.shuji.matricula.application.port.out;

import com.colegio.shuji.matricula.domain.enums.EstadoMatricula;
import com.colegio.shuji.matricula.domain.model.Matricula;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MatriculaRepositoryPort {
  Matricula guardar(Matricula valor);

  Optional<Matricula> buscarPorId(Long id);

  Optional<Matricula> bloquearPorId(Long id);

  List<Matricula> listar();

  List<Matricula> buscarPorAnioLectivoId(Short valor);

  List<Matricula> buscarPorEstudianteId(Long valor);

  List<Matricula> buscarPorEstudianteIds(Collection<Long> ids);

  boolean existePorEstudianteIdYAnioLectivoId(Long estudianteId, Short anioLectivoId);

  List<Long> buscarEstudianteIdsPorAnioLectivoId(Short anioLectivoId);

  List<Matricula> buscarPorSeccionId(Integer valor);

  List<ExpedienteBusqueda> buscarExpedientes(String nombre, String dni, EstadoMatricula estado,
      Short anioLectivoId, Integer seccionId, int page, int size);

  default List<Matricula> buscarMatriculadasPorSeccionYAnio(Integer seccionId, Short anioId) {
    return buscarPorSeccionId(seccionId).stream()
        .filter(
            m ->
                m.getEstadoMatricula() == EstadoMatricula.MATRICULADO
                    && java.util.Objects.equals(m.getAnioLectivoId(), anioId))
        .toList();
  }

  List<Matricula> buscarPorSeccionIds(Collection<Integer> ids);

  List<Matricula> buscarPorEstadoMatricula(EstadoMatricula valor);

  List<Matricula> buscarPorIds(Collection<Long> ids);

  List<Matricula> bloquearPorIds(Collection<Long> ids);

  record ResumenMatriculaDashboard(Long id, Long estudianteId, Integer seccionId) {}

  record ExpedienteBusqueda(Long matriculaId, Short anioLectivoId, Long estudianteId,
      String numeroDocumento, String nombres, String apellidoPaterno, String apellidoMaterno,
      Integer seccionId, EstadoMatricula estadoMatricula, java.time.OffsetDateTime fechaMatricula) {}

  default Optional<List<ResumenMatriculaDashboard>> listarMatriculadasResumenPorAnio(Short anioId) {
    return Optional.empty();
  }
}

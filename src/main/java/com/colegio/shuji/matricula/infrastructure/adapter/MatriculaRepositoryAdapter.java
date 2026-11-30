package com.colegio.shuji.matricula.infrastructure.adapter;

import com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort;
import com.colegio.shuji.matricula.domain.enums.EstadoMatricula;
import com.colegio.shuji.matricula.domain.model.Matricula;
import com.colegio.shuji.matricula.infrastructure.repository.JpaMatriculaRepository;
import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Transactional
public class MatriculaRepositoryAdapter implements MatriculaRepositoryPort {
  private final JpaMatriculaRepository repository;
  private final MatriculaPersistenceMapper mapper;
  private final EntityManager entityManager;
  private final com.colegio.shuji.config.persistence.SupabaseAuditInterceptor auditoria;

  public Matricula guardar(Matricula valor) {
    auditoria.syncCurrentUserFromSecurityContext();
    var entity =
        valor.getId() == null
            ? mapper.toEntity(valor)
            : repository
                .findById(valor.getId())
                .orElseThrow(
                    () ->
                        new com.colegio.shuji.shared.domain.exception.BusinessException(
                            "Registro no encontrado"));
    mapper.actualizar(valor, entity);
    repository.saveAndFlush(entity);
    entityManager.refresh(entity);
    return mapper.toDomain(entity);
  }

  public Optional<Matricula> buscarPorId(Long id) {
    return repository.findById(id).map(mapper::toDomain);
  }

  public Optional<Matricula> bloquearPorId(Long id) {
    return repository
        .bloquearPorId(id)
        .map(
            e -> {
              entityManager.refresh(e);
              return mapper.toDomain(e);
            });
  }

  public List<Matricula> listar() {
    return repository.findAll(org.springframework.data.domain.Sort.by("id")).stream()
        .map(mapper::toDomain)
        .toList();
  }

  public List<Matricula> buscarPorAnioLectivoId(Short valor) {
    return repository.buscarPorAnioLectivoId(valor).stream().map(mapper::toDomain).toList();
  }

  public List<Matricula> buscarPorEstudianteId(Long valor) {
    return repository.buscarPorEstudianteId(valor).stream().map(mapper::toDomain).toList();
  }

  public List<Matricula> buscarPorEstudianteIds(Collection<Long> ids) {
    if (ids == null || ids.isEmpty()) return List.of();
    return repository.buscarPorEstudianteIds(ids).stream().map(mapper::toDomain).toList();
  }

  public boolean existePorEstudianteIdYAnioLectivoId(Long estudianteId, Short anioLectivoId) {
    return repository.existsByEstudianteIdAndAnioLectivoId(estudianteId, anioLectivoId);
  }

  public List<Long> buscarEstudianteIdsPorAnioLectivoId(Short anioLectivoId) {
    return repository.buscarEstudianteIdsPorAnioLectivoId(anioLectivoId);
  }

  public List<Matricula> buscarPorSeccionId(Integer valor) {
    return repository.buscarPorSeccionId(valor).stream().map(mapper::toDomain).toList();
  }

  @Override
  @Transactional(readOnly = true)
  public List<MatriculaRepositoryPort.ExpedienteBusqueda> buscarExpedientes(
      String nombre, String dni, EstadoMatricula estado, Short anioLectivoId,
      Integer seccionId, int page, int size) {
    var pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
        Sort.by(Sort.Order.desc("fechaMatricula"), Sort.Order.desc("id")));
    return repository.buscarExpedientes(nombre, dni, estado, anioLectivoId, seccionId, pageable)
        .getContent();
  }

  @Override
  @Transactional(readOnly = true)
  public List<Matricula> buscarMatriculadasPorSeccionYAnio(Integer seccionId, Short anioId) {
    return repository.buscarMatriculadasPorSeccionYAnio(seccionId, anioId).stream()
        .map(mapper::toDomain)
        .toList();
  }

  public List<Matricula> buscarPorSeccionIds(Collection<Integer> ids) {
    if (ids == null || ids.isEmpty()) return List.of();
    return repository.buscarPorSeccionIds(ids).stream().map(mapper::toDomain).toList();
  }

  public List<Matricula> buscarPorEstadoMatricula(EstadoMatricula valor) {
    return repository.buscarPorEstadoMatricula(valor).stream().map(mapper::toDomain).toList();
  }

  public List<Matricula> buscarPorIds(Collection<Long> ids) {
    if (ids == null || ids.isEmpty()) return List.of();
    return repository.buscarPorIds(ids).stream().map(mapper::toDomain).toList();
  }

  public List<Matricula> bloquearPorIds(Collection<Long> ids) {
    if (ids == null || ids.isEmpty()) return List.of();
    return repository.bloquearPorIds(ids).stream().map(mapper::toDomain).toList();
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<List<ResumenMatriculaDashboard>> listarMatriculadasResumenPorAnio(Short anioId) {
    if (anioId == null) return Optional.of(List.of());
    return Optional.of(repository.listarMatriculadasResumenPorAnio(anioId));
  }
}

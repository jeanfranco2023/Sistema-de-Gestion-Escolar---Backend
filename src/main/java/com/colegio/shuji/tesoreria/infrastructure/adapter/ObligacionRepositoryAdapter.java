package com.colegio.shuji.tesoreria.infrastructure.adapter;

import com.colegio.shuji.tesoreria.application.port.out.ObligacionRepositoryPort;
import com.colegio.shuji.tesoreria.domain.enums.EstadoObligacion;
import com.colegio.shuji.tesoreria.domain.model.ObligacionPago;
import com.colegio.shuji.tesoreria.infrastructure.repository.JpaObligacionRepository;
import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Transactional
public class ObligacionRepositoryAdapter implements ObligacionRepositoryPort {
  private final JpaObligacionRepository repository;
  private final ObligacionPagoPersistenceMapper mapper;
  private final EntityManager entityManager;
  private final com.colegio.shuji.config.persistence.SupabaseAuditInterceptor auditoria;

  public ObligacionPago guardar(ObligacionPago valor) {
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

  @Override
  public List<ObligacionPago> guardarTodos(Collection<ObligacionPago> valores) {
    if (valores == null || valores.isEmpty()) return List.of();
    auditoria.syncCurrentUserFromSecurityContext();
    var idsExistentes = valores.stream().map(ObligacionPago::getId).filter(java.util.Objects::nonNull).toList();
    var entidadesPorId = idsExistentes.isEmpty()
        ? java.util.Map.<Long, com.colegio.shuji.tesoreria.infrastructure.entity.ObligacionPagoEntity>of()
        : repository.findAllById(idsExistentes).stream()
            .collect(java.util.stream.Collectors.toMap(
                com.colegio.shuji.tesoreria.infrastructure.entity.ObligacionPagoEntity::getId,
                java.util.function.Function.identity()));
    var entidades = valores.stream().map(valor -> {
      if (valor.getId() != null && entidadesPorId.containsKey(valor.getId())) {
        var existente = entidadesPorId.get(valor.getId());
        mapper.actualizar(valor, existente);
        return existente;
      }
      return mapper.toEntity(valor);
    }).toList();
    var guardadas = repository.saveAll(entidades);
    repository.flush();
    return guardadas.stream().map(mapper::toDomain).toList();
  }

  public Optional<ObligacionPago> buscarPorId(Long id) {
    return repository.findById(id).map(mapper::toDomain);
  }

  public Optional<ObligacionPago> bloquearPorId(Long id) {
    return repository
        .bloquearPorId(id)
        .map(
            e -> {
              entityManager.refresh(e);
              return mapper.toDomain(e);
            });
  }

  public List<ObligacionPago> listar() {
    return repository.findAll(org.springframework.data.domain.Sort.by("id")).stream()
        .map(mapper::toDomain)
        .toList();
  }

  public List<ObligacionPago> buscarPorMatriculaId(Long valor) {
    return repository.buscarPorMatriculaId(valor).stream().map(mapper::toDomain).toList();
  }

  public List<ObligacionPago> buscarPorMatriculaIds(Collection<Long> ids) {
    if (ids == null || ids.isEmpty()) return List.of();
    return repository.buscarPorMatriculaIds(ids).stream().map(mapper::toDomain).toList();
  }

  public List<ObligacionPago> buscarPorConceptoId(Short valor) {
    return repository.buscarPorConceptoId(valor).stream().map(mapper::toDomain).toList();
  }

  public List<ObligacionPago> buscarPorEstado(EstadoObligacion valor) {
    return repository.buscarPorEstado(valor).stream().map(mapper::toDomain).toList();
  }

  @Override
  public List<ObligacionPago> buscarPorEstados(Collection<EstadoObligacion> estados) {
    if (estados == null || estados.isEmpty()) return List.of();
    return repository.buscarPorEstados(estados).stream().map(mapper::toDomain).toList();
  }

  @Override
  @Transactional(readOnly = true)
  public List<com.colegio.shuji.tesoreria.application.port.out.ResumenSaldoPorGrupoEstado> resumirPorNivelSeccionConcepto(
      Short anioLectivoId, Short nivelId, Integer seccionId) {
    return repository.resumirSaldosPorNivelSeccionConcepto(anioLectivoId, nivelId, seccionId);
  }
}

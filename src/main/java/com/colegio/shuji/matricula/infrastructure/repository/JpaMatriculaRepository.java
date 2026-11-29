package com.colegio.shuji.matricula.infrastructure.repository;

import com.colegio.shuji.matricula.domain.enums.EstadoMatricula;
import com.colegio.shuji.matricula.infrastructure.entity.MatriculaEntity;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaMatriculaRepository extends JpaRepository<MatriculaEntity, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from MatriculaEntity e where e.id = :id")
  Optional<MatriculaEntity> bloquearPorId(@Param("id") Long id);

  @Query("select e from MatriculaEntity e where e.anioLectivoId = :valor order by e.id")
  List<MatriculaEntity> buscarPorAnioLectivoId(@Param("valor") Short valor);

  @Query("select e from MatriculaEntity e where e.estudianteId = :valor order by e.id")
  List<MatriculaEntity> buscarPorEstudianteId(@Param("valor") Long valor);

  @Query("select e from MatriculaEntity e where e.estudianteId in :ids order by e.estudianteId, e.id")
  List<MatriculaEntity> buscarPorEstudianteIds(@Param("ids") Collection<Long> ids);

  boolean existsByEstudianteIdAndAnioLectivoId(Long estudianteId, Short anioLectivoId);

  @Query("select distinct e.estudianteId from MatriculaEntity e where e.anioLectivoId = :valor")
  List<Long> buscarEstudianteIdsPorAnioLectivoId(@Param("valor") Short anioLectivoId);

  @Query("select e from MatriculaEntity e where e.seccionId = :valor order by e.id")
  List<MatriculaEntity> buscarPorSeccionId(@Param("valor") Integer valor);

  @Query("""
      select e from MatriculaEntity e
      where e.seccionId = :seccionId
        and e.anioLectivoId = :anioId
        and e.estadoMatricula = com.colegio.shuji.matricula.domain.enums.EstadoMatricula.MATRICULADO
      order by e.id
      """)
  List<MatriculaEntity> buscarMatriculadasPorSeccionYAnio(
      @Param("seccionId") Integer seccionId, @Param("anioId") Short anioId);

  @Query("select e from MatriculaEntity e where e.seccionId in :ids order by e.id")
  List<MatriculaEntity> buscarPorSeccionIds(@Param("ids") Collection<Integer> ids);

  @Query("select e from MatriculaEntity e where e.estadoMatricula = :valor order by e.id")
  List<MatriculaEntity> buscarPorEstadoMatricula(@Param("valor") EstadoMatricula valor);

  @Query("select e from MatriculaEntity e where e.id in :ids order by e.id")
  List<MatriculaEntity> buscarPorIds(@Param("ids") Collection<Long> ids);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from MatriculaEntity e where e.id in :ids order by e.id")
  List<MatriculaEntity> bloquearPorIds(@Param("ids") Collection<Long> ids);

  @Query("""
      select new com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort$ResumenMatriculaDashboard(
          e.id, e.estudianteId, e.seccionId)
      from MatriculaEntity e
      where e.anioLectivoId = :anioId
        and e.estadoMatricula = com.colegio.shuji.matricula.domain.enums.EstadoMatricula.MATRICULADO
      order by e.id
      """)
  List<com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort.ResumenMatriculaDashboard>
      listarMatriculadasResumenPorAnio(@Param("anioId") Short anioId);
}

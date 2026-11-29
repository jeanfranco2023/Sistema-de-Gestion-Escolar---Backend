package com.colegio.shuji.evaluacion.infrastructure.repository;

import com.colegio.shuji.evaluacion.infrastructure.entity.CalificacionCnebEntity;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaCalificacionRepository extends JpaRepository<CalificacionCnebEntity, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from CalificacionCnebEntity e where e.id = :id")
  Optional<CalificacionCnebEntity> bloquearPorId(@Param("id") Long id);

  @Query("select e from CalificacionCnebEntity e where e.matriculaId = :valor order by e.id")
  List<CalificacionCnebEntity> buscarPorMatriculaId(@Param("valor") Long valor);

  @Query("select e from CalificacionCnebEntity e where e.matriculaId in :ids order by e.matriculaId, e.id")
  List<CalificacionCnebEntity> buscarPorMatriculaIds(@Param("ids") Collection<Long> matriculaIds);

  @Query("select e from CalificacionCnebEntity e where e.anioLectivoId = :valor order by e.id")
  List<CalificacionCnebEntity> buscarPorAnioLectivoId(@Param("valor") Short valor);

  @Query("select e from CalificacionCnebEntity e where e.seccionId = :valor order by e.id")
  List<CalificacionCnebEntity> buscarPorSeccionId(@Param("valor") Integer valor);

  @Query("select e from CalificacionCnebEntity e where e.periodoAcademicoId = :valor order by e.id")
  List<CalificacionCnebEntity> buscarPorPeriodoAcademicoId(@Param("valor") Short valor);

  @Query(
      "select e from CalificacionCnebEntity e where e.asignacionDocenteId = :valor order by e.id")
  List<CalificacionCnebEntity> buscarPorAsignacionDocenteId(@Param("valor") Long valor);

  @Query("select e from CalificacionCnebEntity e where e.areaCurricularId = :valor order by e.id")
  List<CalificacionCnebEntity> buscarPorAreaCurricularId(@Param("valor") Short valor);

  @Query("select e from CalificacionCnebEntity e where e.docenteUsuarioId = :valor order by e.id")
  List<CalificacionCnebEntity> buscarPorDocenteUsuarioId(@Param("valor") Long valor);

  @Query("select e from CalificacionCnebEntity e where e.competenciaId = :valor order by e.id")
  List<CalificacionCnebEntity> buscarPorCompetenciaId(@Param("valor") Short valor);

  @Query("select e from CalificacionCnebEntity e where e.asignacionDocenteId = :asigId and e.periodoAcademicoId = :periodoId order by e.id")
  List<CalificacionCnebEntity> buscarPorAsignacionYPeriodo(@Param("asigId") Long asigId, @Param("periodoId") Short periodoId);

  @Query("select e from CalificacionCnebEntity e where e.asignacionDocenteId = :asigId and e.periodoAcademicoId = :periodoId and e.competenciaId = :compId order by e.id")
  List<CalificacionCnebEntity> buscarPorAsignacionPeriodoYCompetencia(
      @Param("asigId") Long asigId,
      @Param("periodoId") Short periodoId,
      @Param("compId") Short compId);

  @Query("select e from CalificacionCnebEntity e where e.anioLectivoId = :anioId and e.periodoAcademicoId = :periodoId order by e.id")
  List<CalificacionCnebEntity> buscarPorAnioYPeriodo(@Param("anioId") Short anioId, @Param("periodoId") Short periodoId);

  @Query("select e from CalificacionCnebEntity e where e.anioLectivoId = :anioId and e.calificacionCualitativa in ('B', 'C') order by e.id")
  List<CalificacionCnebEntity> buscarRiesgosPorAnio(@Param("anioId") Short anioId);

  @Query("select e from CalificacionCnebEntity e where e.anioLectivoId = :anioId and e.periodoAcademicoId = :periodoId and e.calificacionCualitativa in ('B', 'C') order by e.id")
  List<CalificacionCnebEntity> buscarRiesgosPorAnioYPeriodo(@Param("anioId") Short anioId, @Param("periodoId") Short periodoId);

  @Query("select e from CalificacionCnebEntity e where e.periodoAcademicoId = :periodoId and e.calificacionCualitativa in ('B', 'C') order by e.id")
  List<CalificacionCnebEntity> buscarRiesgosPorPeriodo(@Param("periodoId") Short periodoId);

  @Query("""
      select new com.colegio.shuji.evaluacion.application.port.out.CalificacionRepositoryPort$ResumenNotaDashboard(
          e.matriculaId, e.periodoAcademicoId, e.calificacionCualitativa)
      from CalificacionCnebEntity e
      where e.anioLectivoId = :anioId
      """)
  List<com.colegio.shuji.evaluacion.application.port.out.CalificacionRepositoryPort.ResumenNotaDashboard>
      listarResumenPorAnio(@Param("anioId") Short anioId);

  @Query("""
      select new com.colegio.shuji.evaluacion.application.port.out.CalificacionRepositoryPort$ResumenNotaDashboard(
          e.matriculaId, e.periodoAcademicoId, e.calificacionCualitativa)
      from CalificacionCnebEntity e
      where e.anioLectivoId = :anioId
        and e.periodoAcademicoId = :periodoId
      """)
  List<com.colegio.shuji.evaluacion.application.port.out.CalificacionRepositoryPort.ResumenNotaDashboard>
      listarResumenPorAnioYPeriodo(@Param("anioId") Short anioId, @Param("periodoId") Short periodoId);
}

package com.colegio.shuji.tesoreria.infrastructure.repository;

import com.colegio.shuji.tesoreria.domain.enums.EstadoObligacion;
import com.colegio.shuji.tesoreria.infrastructure.entity.ObligacionPagoEntity;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaObligacionRepository extends JpaRepository<ObligacionPagoEntity, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from ObligacionPagoEntity e where e.id = :id")
  Optional<ObligacionPagoEntity> bloquearPorId(@Param("id") Long id);

  @Query("select e from ObligacionPagoEntity e where e.matriculaId = :valor order by e.id")
  List<ObligacionPagoEntity> buscarPorMatriculaId(@Param("valor") Long valor);

  @Query("select e from ObligacionPagoEntity e where e.matriculaId in :ids order by e.id")
  List<ObligacionPagoEntity> buscarPorMatriculaIds(@Param("ids") Collection<Long> ids);

  @Query("select e from ObligacionPagoEntity e where e.conceptoId = :valor order by e.id")
  List<ObligacionPagoEntity> buscarPorConceptoId(@Param("valor") Short valor);

  @Query("select e from ObligacionPagoEntity e where e.estado = :valor order by e.id")
  List<ObligacionPagoEntity> buscarPorEstado(@Param("valor") EstadoObligacion valor);

  @Query("select e from ObligacionPagoEntity e where e.estado in :estados order by e.id")
  List<ObligacionPagoEntity> buscarPorEstados(@Param("estados") Collection<EstadoObligacion> estados);

  @Query("""
      select new com.colegio.shuji.tesoreria.application.port.out.ResumenSaldoPorGrupoEstado(
        m.anioLectivoId, seccion.nivelId, nivel.nombre, seccion.gradoId, grado.nombre,
        m.seccionId, seccion.letra, op.conceptoId, concepto.nombre, op.estado, count(op.id),
        sum(op.montoBase), sum(op.montoMora), sum(op.montoDescuento), sum(op.totalPagado),
        sum(op.saldoPendiente))
      from ObligacionPagoEntity op
      join op.relacion0 m
      left join m.relacion1 seccion
      left join com.colegio.shuji.academico.infrastructure.entity.NivelEntity nivel
        on nivel.id = seccion.nivelId
      left join com.colegio.shuji.academico.infrastructure.entity.GradoEntity grado
        on grado.id = seccion.gradoId and grado.nivelId = seccion.nivelId
      left join op.relacion1 concepto
      where (:anioLectivoId is null or m.anioLectivoId = :anioLectivoId)
        and (:nivelId is null or seccion.nivelId = :nivelId)
        and (:seccionId is null or m.seccionId = :seccionId)
      group by m.anioLectivoId, seccion.nivelId, nivel.nombre, seccion.gradoId,
        grado.nombre, m.seccionId, seccion.letra, op.conceptoId, concepto.nombre, op.estado
      order by m.anioLectivoId, seccion.nivelId, seccion.gradoId, m.seccionId,
        op.conceptoId, op.estado
      """)
  List<com.colegio.shuji.tesoreria.application.port.out.ResumenSaldoPorGrupoEstado>
      resumirSaldosPorNivelSeccionConcepto(
          @Param("anioLectivoId") Short anioLectivoId,
          @Param("nivelId") Short nivelId,
          @Param("seccionId") Integer seccionId);
}

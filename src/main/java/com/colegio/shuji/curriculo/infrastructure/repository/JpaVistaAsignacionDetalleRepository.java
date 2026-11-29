package com.colegio.shuji.curriculo.infrastructure.repository;

import com.colegio.shuji.curriculo.application.dto.out.AsignacionDocenteDetalleDto;
import com.colegio.shuji.curriculo.infrastructure.entity.VistaAsignacionDocenteDetalleEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaVistaAsignacionDetalleRepository
    extends JpaRepository<VistaAsignacionDocenteDetalleEntity, Long> {
  @Query("""
      select new com.colegio.shuji.curriculo.application.dto.out.AsignacionDocenteDetalleDto(
          v.id, v.anioLectivoId, v.anio, v.nivelId, v.codigoNivel, v.nivelNombre,
          v.gradoId, v.numeroGrado, v.gradoNombre, v.seccionId, v.seccionLetra,
          v.aulaCodigo, v.areaCurricularId, v.areaNombre, v.docenteUsuarioId, v.docenteNombre)
      from VistaAsignacionDocenteDetalleEntity v
      where (:anioId is null or v.anioLectivoId = :anioId)
        and (:docenteId is null or v.docenteUsuarioId = :docenteId)
      order by v.anio desc, v.nivelId asc, v.numeroGrado asc, v.seccionLetra asc, v.areaNombre asc
      """)
  List<AsignacionDocenteDetalleDto> listarDetalle(
      @Param("anioId") Short anioId, @Param("docenteId") Long docenteId);
}

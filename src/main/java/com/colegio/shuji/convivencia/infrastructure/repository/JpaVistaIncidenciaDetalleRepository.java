package com.colegio.shuji.convivencia.infrastructure.repository;

import com.colegio.shuji.convivencia.application.dto.out.IncidenciaResponseDto;
import com.colegio.shuji.convivencia.infrastructure.entity.VistaIncidenciaDetalleEntity;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaVistaIncidenciaDetalleRepository
    extends JpaRepository<VistaIncidenciaDetalleEntity, Long> {
  @Query("""
      select new com.colegio.shuji.convivencia.application.dto.out.IncidenciaResponseDto(
          v.id, v.matriculaId, v.fechaIncidencia, v.tipoFalta, v.descripcion,
          v.reportadoPorUsuarioId, v.requiereCitacion, v.estado, v.fechaCreacion,
          v.nombreEstudiante, v.anioLectivoId, v.anio, v.nivelId, v.nivelNombre,
          v.gradoId, v.gradoNombre, v.seccionId, v.seccionLetra)
      from VistaIncidenciaDetalleEntity v
      order by v.id
      """)
  List<IncidenciaResponseDto> listarTodas();

  @Query("""
      select new com.colegio.shuji.convivencia.application.dto.out.IncidenciaResponseDto(
          v.id, v.matriculaId, v.fechaIncidencia, v.tipoFalta, v.descripcion,
          v.reportadoPorUsuarioId, v.requiereCitacion, v.estado, v.fechaCreacion,
          v.nombreEstudiante, v.anioLectivoId, v.anio, v.nivelId, v.nivelNombre,
          v.gradoId, v.gradoNombre, v.seccionId, v.seccionLetra)
      from VistaIncidenciaDetalleEntity v
      where v.matriculaId in :matriculaIds
      order by v.id
      """)
  List<IncidenciaResponseDto> listarPorMatriculaIds(@Param("matriculaIds") Collection<Long> matriculaIds);
}

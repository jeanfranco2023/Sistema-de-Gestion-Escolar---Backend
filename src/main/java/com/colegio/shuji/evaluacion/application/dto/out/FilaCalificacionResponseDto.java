package com.colegio.shuji.evaluacion.application.dto.out;

import com.colegio.shuji.evaluacion.domain.enums.CalificacionCualitativa;

public record FilaCalificacionResponseDto(
    Long matriculaId,
    String nombreEstudiante,
    Short competenciaId,
    CalificacionCualitativa calificacionCualitativa,
    String conclusionDescriptiva,
    Boolean requiereRefuerzo,
    Boolean sugerenciaIaUtilizada) {
  public FilaCalificacionResponseDto(
      Long matriculaId,
      String nombreEstudiante,
      Short competenciaId,
      CalificacionCualitativa calificacionCualitativa,
      String conclusionDescriptiva,
      Boolean requiereRefuerzo) {
    this(
        matriculaId,
        nombreEstudiante,
        competenciaId,
        calificacionCualitativa,
        conclusionDescriptiva,
        requiereRefuerzo,
        false);
  }
}

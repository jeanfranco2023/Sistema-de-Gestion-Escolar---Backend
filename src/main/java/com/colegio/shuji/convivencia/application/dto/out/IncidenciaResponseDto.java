package com.colegio.shuji.convivencia.application.dto.out;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.colegio.shuji.convivencia.domain.enums.EstadoIncidencia;
import com.colegio.shuji.convivencia.domain.enums.TipoFalta;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record IncidenciaResponseDto(
    Long id,
    Long matriculaId,
    LocalDate fechaIncidencia,
    TipoFalta tipoFalta,
    String descripcion,
    Long reportadoPorUsuarioId,
    Boolean requiereCitacion,
    EstadoIncidencia estado,
    @JsonProperty("createdAt") OffsetDateTime fechaCreacion,
    String nombreEstudiante,
    Short anioLectivoId,
    Short anio,
    Short nivelId,
    String nivelNombre,
    Short gradoId,
    String gradoNombre,
    Integer seccionId,
    String seccionLetra) {
  public IncidenciaResponseDto(
      Long id,
      Long matriculaId,
      LocalDate fechaIncidencia,
      TipoFalta tipoFalta,
      String descripcion,
      Long reportadoPorUsuarioId,
      Boolean requiereCitacion,
      EstadoIncidencia estado,
      OffsetDateTime fechaCreacion,
      String nombreEstudiante) {
    this(
        id,
        matriculaId,
        fechaIncidencia,
        tipoFalta,
        descripcion,
        reportadoPorUsuarioId,
        requiereCitacion,
        estado,
        fechaCreacion,
        nombreEstudiante,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }
}

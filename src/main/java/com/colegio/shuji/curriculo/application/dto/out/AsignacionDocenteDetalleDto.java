package com.colegio.shuji.curriculo.application.dto.out;

public record AsignacionDocenteDetalleDto(
    Long id,
    Short anioLectivoId,
    Short anio,
    Short nivelId,
    String codigoNivel,
    String nivelNombre,
    Short gradoId,
    Short numeroGrado,
    String gradoNombre,
    Integer seccionId,
    String seccionLetra,
    String aulaCodigo,
    Short areaCurricularId,
    String areaNombre,
    Long docenteUsuarioId,
    String docenteNombre) {}

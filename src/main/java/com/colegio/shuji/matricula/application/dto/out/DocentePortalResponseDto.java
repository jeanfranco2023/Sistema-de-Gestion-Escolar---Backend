package com.colegio.shuji.matricula.application.dto.out;

public record DocentePortalResponseDto(
    Long asignacionDocenteId,
    String cursoNombre,
    String aulaCodigo,
    Long docenteTitularId,
    String docenteTitularNombre,
    String docenteTitularCorreo,
    String docenteSuplenteNombre,
    String suplenciaTipo,
    String suplenciaHasta
) {}

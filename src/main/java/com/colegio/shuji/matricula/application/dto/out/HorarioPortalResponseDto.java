package com.colegio.shuji.matricula.application.dto.out;

public record HorarioPortalResponseDto(
    Integer diaSemana,
    String diaNombre,
    String horaInicio,
    String horaFin,
    boolean esRecreo,
    String cursoNombre,
    String aulaCodigo,
    String docenteTitularNombre,
    String docenteSuplenteNombre,
    String motivoSuplencia
) {}

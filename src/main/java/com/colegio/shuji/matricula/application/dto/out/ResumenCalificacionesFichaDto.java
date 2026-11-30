package com.colegio.shuji.matricula.application.dto.out;

import com.colegio.shuji.evaluacion.domain.enums.CalificacionCualitativa;
import java.util.Map;

public record ResumenCalificacionesFichaDto(
    int calificaciones,
    Map<CalificacionCualitativa, Long> porNivel) {}
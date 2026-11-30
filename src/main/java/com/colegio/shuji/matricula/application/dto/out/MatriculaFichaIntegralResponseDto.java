package com.colegio.shuji.matricula.application.dto.out;

public record MatriculaFichaIntegralResponseDto(
    MatriculaResponseDto matricula,
    EstadoPagoMatriculaFicha estadoPagoMatricula,
    ResumenAsistenciaFichaDto asistencia,
    ResumenCalificacionesFichaDto calificaciones) {}
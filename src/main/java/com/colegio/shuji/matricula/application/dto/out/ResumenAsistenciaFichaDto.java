package com.colegio.shuji.matricula.application.dto.out;

public record ResumenAsistenciaFichaDto(
    int sesiones,
    long presentes,
    long tardanzas,
    long faltasJustificadas,
    long faltasInjustificadas) {}
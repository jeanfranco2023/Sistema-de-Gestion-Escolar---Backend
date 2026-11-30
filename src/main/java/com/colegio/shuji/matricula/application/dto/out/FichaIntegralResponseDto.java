package com.colegio.shuji.matricula.application.dto.out;

import com.colegio.shuji.tesoreria.application.dto.out.EstadoCuentaEstudianteResponseDto;
import java.util.List;

public record FichaIntegralResponseDto(
    EstudianteResponseDto estudiante,
    List<ApoderadoFichaResponseDto> apoderados,
    List<MatriculaFichaIntegralResponseDto> matriculas,
    EstadoCuentaEstudianteResponseDto estadoCuenta) {}
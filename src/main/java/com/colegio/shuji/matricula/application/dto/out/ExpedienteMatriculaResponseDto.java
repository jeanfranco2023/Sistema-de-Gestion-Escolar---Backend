package com.colegio.shuji.matricula.application.dto.out;

import com.colegio.shuji.matricula.domain.enums.EstadoMatricula;
import java.time.OffsetDateTime;

public record ExpedienteMatriculaResponseDto(Long matriculaId, Short anioLectivoId,
    Long estudianteId, String numeroDocumento, String nombres, String apellidoPaterno,
    String apellidoMaterno, Integer seccionId, EstadoMatricula estadoMatricula,
    OffsetDateTime fechaMatricula) {}

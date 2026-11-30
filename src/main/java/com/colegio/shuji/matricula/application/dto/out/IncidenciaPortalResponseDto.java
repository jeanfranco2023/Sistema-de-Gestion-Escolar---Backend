package com.colegio.shuji.matricula.application.dto.out;

import java.time.OffsetDateTime;

public record IncidenciaPortalResponseDto(
    Long id,
    String tipoIncidencia,
    String gravedad,
    String descripcion,
    String medidasAdoptadas,
    String estadoCaso,
    boolean requiereCitacionFamiliar,
    OffsetDateTime fechaOcurrencia
) {}

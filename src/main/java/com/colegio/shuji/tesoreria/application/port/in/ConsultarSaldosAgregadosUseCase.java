package com.colegio.shuji.tesoreria.application.port.in;

import com.colegio.shuji.tesoreria.application.dto.out.ResumenSaldosResponseDto;

public interface ConsultarSaldosAgregadosUseCase {
  ResumenSaldosResponseDto consultar(Short anioLectivoId, Short nivelId, Integer seccionId);
}
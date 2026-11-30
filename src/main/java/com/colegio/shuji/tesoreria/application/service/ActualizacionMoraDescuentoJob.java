package com.colegio.shuji.tesoreria.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tarea programada diaria para recalcular mora y descuento por pronto pago sobre obligaciones activas.
 */
@Slf4j
@Component
@Transactional
@RequiredArgsConstructor
public class ActualizacionMoraDescuentoJob {
  private final TesoreriaService tesoreriaService;

  @Scheduled(cron = "${app.tesoreria.mora.cron:0 5 0 * * *}", zone = "America/Lima")
  public void ejecutarActualizacionDiaria() {
    try {
      int actualizadas = tesoreriaService.actualizarMoraYDescuentoMasivo();
      if (actualizadas > 0) {
        log.info("Mora/descuento diario aplicado en {} obligaciones", actualizadas);
      }
    } catch (Exception ex) {
      log.warn("No se pudo completar el recálculo diario de mora y descuento: {}", ex.getMessage());
    }
  }
}

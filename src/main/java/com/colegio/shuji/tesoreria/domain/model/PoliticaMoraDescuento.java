package com.colegio.shuji.tesoreria.domain.model;

import com.colegio.shuji.tesoreria.domain.enums.EstadoObligacion;
import com.colegio.shuji.tesoreria.domain.enums.TipoConcepto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PoliticaMoraDescuento {
  @Builder.Default private boolean moraHabilitada = true;
  @Builder.Default private boolean soloPensiones = true;
  @Builder.Default private BigDecimal tasaDiariaPorcentaje = new BigDecimal("0.5");
  @Builder.Default private BigDecimal topePorcentaje = new BigDecimal("20.0");
  @Builder.Default private int diasGracia = 0;
  @Builder.Default private boolean descuentoHabilitado = true;
  @Builder.Default private int prontoPagoDiasAntes = 5;
  @Builder.Default private BigDecimal prontoPagoPorcentaje = new BigDecimal("5.0");

  /**
   * Recalcula mora y descuento de forma determinística e idempotente para la fecha indicada.
   *
   * @return true si el monto de mora o el monto de descuento cambió respecto al estado actual.
   */
  public boolean recalcular(ObligacionPago obligacion, LocalDate hoy) {
    if (obligacion == null || hoy == null) {
      return false;
    }
    EstadoObligacion estado = obligacion.getEstado();
    if (estado == EstadoObligacion.PAGADO_TOTAL
        || estado == EstadoObligacion.CANCELADO_POR_TRASLADO) {
      return false;
    }
    if (soloPensiones && obligacion.getTipoConcepto() != TipoConcepto.PENSION) {
      return false;
    }
    BigDecimal base = obligacion.getMontoBase();
    if (base == null || base.signum() <= 0 || obligacion.getFechaVencimiento() == null) {
      return false;
    }

    BigDecimal moraActual =
        obligacion.getMontoMora() == null ? BigDecimal.ZERO : obligacion.getMontoMora();
    BigDecimal descActual =
        obligacion.getMontoDescuento() == null ? BigDecimal.ZERO : obligacion.getMontoDescuento();

    LocalDate limiteSinMora = obligacion.getFechaVencimiento().plusDays(Math.max(0, diasGracia));
    BigDecimal nuevaMora = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    BigDecimal nuevoDescuento = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    if (moraHabilitada && hoy.isAfter(limiteSinMora)) {
      long diasAtraso = ChronoUnit.DAYS.between(limiteSinMora, hoy);
      BigDecimal tasa =
          tasaDiariaPorcentaje == null ? BigDecimal.ZERO : tasaDiariaPorcentaje.max(BigDecimal.ZERO);
      BigDecimal topePct =
          topePorcentaje == null ? BigDecimal.ZERO : topePorcentaje.max(BigDecimal.ZERO);
      BigDecimal moraBruta =
          base.multiply(tasa)
              .multiply(BigDecimal.valueOf(diasAtraso))
              .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
      BigDecimal tope =
          base.multiply(topePct).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
      nuevaMora = moraBruta.min(tope).max(BigDecimal.ZERO);
    } else if (!hoy.isAfter(obligacion.getFechaVencimiento())
        && descuentoHabilitado
        && estado == EstadoObligacion.PENDIENTE
        && (obligacion.getTotalPagado() == null || obligacion.getTotalPagado().signum() == 0)) {
      LocalDate fechaLimiteProntoPago =
          obligacion.getFechaVencimiento().minusDays(Math.max(0, prontoPagoDiasAntes));
      if (!hoy.isAfter(fechaLimiteProntoPago)) {
        BigDecimal pctDesc =
            prontoPagoPorcentaje == null
                ? BigDecimal.ZERO
                : prontoPagoPorcentaje.max(BigDecimal.ZERO);
        nuevoDescuento =
            base.multiply(pctDesc)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                .min(base)
                .max(BigDecimal.ZERO);
      }
    }

    boolean cambioMora = moraActual.compareTo(nuevaMora) != 0;
    boolean cambioDesc = descActual.compareTo(nuevoDescuento) != 0;
    if (!cambioMora && !cambioDesc) {
      return false;
    }

    obligacion.aplicarMora(nuevaMora);
    obligacion.aplicarDescuento(nuevoDescuento);
    return true;
  }
}

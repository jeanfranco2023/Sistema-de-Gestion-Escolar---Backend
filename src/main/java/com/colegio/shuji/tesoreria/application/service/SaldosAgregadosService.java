package com.colegio.shuji.tesoreria.application.service;

import com.colegio.shuji.tesoreria.application.dto.out.ResumenSaldosResponseDto;
import com.colegio.shuji.tesoreria.application.dto.out.SaldoAgrupadoResponseDto;
import com.colegio.shuji.tesoreria.application.port.in.ConsultarSaldosAgregadosUseCase;
import com.colegio.shuji.tesoreria.application.port.out.ObligacionRepositoryPort;
import com.colegio.shuji.tesoreria.domain.enums.EstadoObligacion;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SaldosAgregadosService implements ConsultarSaldosAgregadosUseCase {
  private final ObligacionRepositoryPort obligaciones;

  @Override
  public ResumenSaldosResponseDto consultar(Short anioLectivoId, Short nivelId, Integer seccionId) {
    Map<ClaveGrupo, Acumulado> grupos = new LinkedHashMap<>();
    for (var fila : obligaciones.resumirPorNivelSeccionConcepto(anioLectivoId, nivelId, seccionId)) {
      var clave = new ClaveGrupo(
          fila.anioLectivoId(), fila.nivelId(), fila.nivel(), fila.gradoId(), fila.grado(),
          fila.seccionId(), fila.letraSeccion(), fila.conceptoId(), fila.concepto());
      var acumulado = grupos.computeIfAbsent(clave, ignorado -> new Acumulado());
      acumulado.cantidadObligaciones += cero(fila.cantidadObligaciones());
      acumulado.montoBase = acumulado.montoBase.add(cero(fila.montoBase()));
      acumulado.montoMora = acumulado.montoMora.add(cero(fila.montoMora()));
      acumulado.montoDescuento = acumulado.montoDescuento.add(cero(fila.montoDescuento()));
      acumulado.recaudadoAcumulado = acumulado.recaudadoAcumulado.add(cero(fila.recaudadoAcumulado()));
      if (fila.estado() != EstadoObligacion.CANCELADO_POR_TRASLADO) {
        acumulado.saldoPendiente = acumulado.saldoPendiente.add(cero(fila.saldoPendiente()));
      }
    }

    var respuestaGrupos = grupos.entrySet().stream()
        .map(entry -> mapear(entry.getKey(), entry.getValue()))
        .toList();
    var total = grupos.values().stream().reduce(new Acumulado(), Acumulado::sumar);
    return new ResumenSaldosResponseDto(
        anioLectivoId, nivelId, seccionId, total.cantidadObligaciones, total.montoBase,
        total.montoMora, total.montoDescuento, total.recaudadoAcumulado,
        total.saldoPendiente, respuestaGrupos);
  }

  private SaldoAgrupadoResponseDto mapear(ClaveGrupo clave, Acumulado acumulado) {
    String seccion = clave.letraSeccion() == null || clave.letraSeccion().isBlank()
        ? "Sin sección"
        : clave.letraSeccion();
    return new SaldoAgrupadoResponseDto(
        clave.anioLectivoId(), clave.nivelId(), texto(clave.nivel(), "Sin nivel"),
        clave.gradoId(), texto(clave.grado(), "Sin grado"), clave.seccionId(), seccion,
        clave.conceptoId(), texto(clave.concepto(), "Sin concepto"),
        acumulado.cantidadObligaciones, acumulado.montoBase, acumulado.montoMora,
        acumulado.montoDescuento, acumulado.recaudadoAcumulado, acumulado.saldoPendiente);
  }

  private static BigDecimal cero(BigDecimal valor) {
    return valor == null ? BigDecimal.ZERO : valor;
  }

  private static long cero(Long valor) {
    return valor == null ? 0 : valor;
  }

  private static String texto(String valor, String predeterminado) {
    return valor == null || valor.isBlank() ? predeterminado : valor;
  }

  private record ClaveGrupo(
      Short anioLectivoId,
      Short nivelId,
      String nivel,
      Short gradoId,
      String grado,
      Integer seccionId,
      String letraSeccion,
      Short conceptoId,
      String concepto) {}

  private static final class Acumulado {
    private long cantidadObligaciones;
    private BigDecimal montoBase = BigDecimal.ZERO;
    private BigDecimal montoMora = BigDecimal.ZERO;
    private BigDecimal montoDescuento = BigDecimal.ZERO;
    private BigDecimal recaudadoAcumulado = BigDecimal.ZERO;
    private BigDecimal saldoPendiente = BigDecimal.ZERO;

    private Acumulado sumar(Acumulado otro) {
      cantidadObligaciones += otro.cantidadObligaciones;
      montoBase = montoBase.add(otro.montoBase);
      montoMora = montoMora.add(otro.montoMora);
      montoDescuento = montoDescuento.add(otro.montoDescuento);
      recaudadoAcumulado = recaudadoAcumulado.add(otro.recaudadoAcumulado);
      saldoPendiente = saldoPendiente.add(otro.saldoPendiente);
      return this;
    }
  }
}
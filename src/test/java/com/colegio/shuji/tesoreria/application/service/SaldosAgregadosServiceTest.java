package com.colegio.shuji.tesoreria.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.colegio.shuji.tesoreria.application.port.out.ObligacionRepositoryPort;
import com.colegio.shuji.tesoreria.application.port.out.ResumenSaldoPorGrupoEstado;
import com.colegio.shuji.tesoreria.domain.enums.EstadoObligacion;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SaldosAgregadosServiceTest {
  @Mock private ObligacionRepositoryPort obligaciones;
  @InjectMocks private SaldosAgregadosService servicio;

  @Test
  void agrupaPorNivelSeccionConceptoYExcluyeSaldoCanceladoSinPerderRecaudacion() {
    when(obligaciones.resumirPorNivelSeccionConcepto((short) 26, (short) 2, 9)).thenReturn(List.of(
        fila(EstadoObligacion.PENDIENTE, 2L, "200.00", "10.00", "5.00", "25.00", "180.00"),
        fila(EstadoObligacion.CANCELADO_POR_TRASLADO, 1L, "50.00", "0.00", "0.00", "10.00", "40.00")));

    var resultado = servicio.consultar((short) 26, (short) 2, 9);

    assertEquals((short) 26, resultado.anioLectivoId());
    assertEquals(3, resultado.cantidadObligaciones());
    assertEquals(new BigDecimal("35.00"), resultado.recaudadoAcumulado());
    assertEquals(new BigDecimal("180.00"), resultado.saldoPendiente());
    assertEquals(1, resultado.grupos().size());
    assertEquals("Primaria", resultado.grupos().getFirst().nivel());
    assertEquals("Tercer grado", resultado.grupos().getFirst().grado());
    assertEquals("A", resultado.grupos().getFirst().seccion());
    assertEquals(new BigDecimal("180.00"), resultado.grupos().getFirst().saldoPendiente());
    verify(obligaciones).resumirPorNivelSeccionConcepto((short) 26, (short) 2, 9);
  }

  private ResumenSaldoPorGrupoEstado fila(
      EstadoObligacion estado, Long cantidad, String base, String mora,
      String descuento, String recaudado, String saldo) {
    return new ResumenSaldoPorGrupoEstado(
        (short) 26, (short) 2, "Primaria", (short) 3, "Tercer grado",
        9, "A", (short) 4, "Pensión", estado, cantidad,
        new BigDecimal(base), new BigDecimal(mora), new BigDecimal(descuento),
        new BigDecimal(recaudado), new BigDecimal(saldo));
  }
}
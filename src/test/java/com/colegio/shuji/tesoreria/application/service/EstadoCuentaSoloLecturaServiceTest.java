package com.colegio.shuji.tesoreria.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.colegio.shuji.matricula.application.port.out.EstudianteRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort;
import com.colegio.shuji.matricula.domain.model.Estudiante;
import com.colegio.shuji.matricula.domain.model.Matricula;
import com.colegio.shuji.tesoreria.application.dto.out.ObligacionResponseDto;
import com.colegio.shuji.tesoreria.application.mapper.TesoreriaMapper;
import com.colegio.shuji.tesoreria.application.port.out.ObligacionRepositoryPort;
import com.colegio.shuji.tesoreria.domain.enums.EstadoObligacion;
import com.colegio.shuji.tesoreria.domain.enums.TipoConcepto;
import com.colegio.shuji.tesoreria.domain.model.ObligacionPago;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EstadoCuentaSoloLecturaServiceTest {
  @Mock private MatriculaRepositoryPort matriculas;
  @Mock private EstudianteRepositoryPort estudiantes;
  @Mock private ObligacionRepositoryPort obligaciones;
  @Mock private TesoreriaMapper mapper;
  @InjectMocks private EstadoCuentaSoloLecturaService servicio;

  @Test
  void resumeSaldosSinGuardarCambiosYCalculaVencimientoEnMemoria() {
    Long estudianteId = 41L;
    var matricula = Matricula.builder().id(82L).estudianteId(estudianteId).build();
    var obligacion = ObligacionPago.builder()
        .id(7L).matriculaId(82L).tipoConcepto(TipoConcepto.PENSION).numeroCuota((short) 1)
        .descripcion("PRUEBA-PROY cuota")
        .fechaVencimiento(LocalDate.now(java.time.ZoneId.of("America/Lima")).minusDays(1))
        .montoBase(new BigDecimal("100.00")).montoMora(new BigDecimal("10.00"))
        .montoDescuento(new BigDecimal("5.00")).totalPagado(new BigDecimal("20.00"))
        .saldoPendiente(new BigDecimal("85.00")).estado(EstadoObligacion.PENDIENTE).build();
    when(matriculas.buscarPorEstudianteId(estudianteId)).thenReturn(List.of(matricula));
    when(matriculas.buscarPorIds(List.of(82L))).thenReturn(List.of(matricula));
    when(estudiantes.buscarPorIds(List.of(estudianteId))).thenReturn(List.of(
        Estudiante.builder().id(estudianteId).nombres("Alumno").apellidoPaterno("Sintético")
            .apellidoMaterno("PRUEBA-PROY").build()));
    when(obligaciones.buscarPorMatriculaIds(List.of(82L))).thenReturn(List.of(obligacion));
    when(mapper.toResponse(obligacion)).thenReturn(new ObligacionResponseDto(
        7L, 82L, (short) 3, TipoConcepto.PENSION, (short) 1, "PRUEBA-PROY cuota",
        obligacion.getFechaVencimiento(), new BigDecimal("100.00"), new BigDecimal("10.00"),
        new BigDecimal("5.00"), new BigDecimal("20.00"), new BigDecimal("85.00"),
        EstadoObligacion.PENDIENTE, null));

    var resultado = servicio.consultarEstadoCuenta(estudianteId);

    assertEquals(new BigDecimal("85.00"), resultado.saldoTotal());
    assertEquals(EstadoObligacion.VENCIDO, resultado.obligaciones().getFirst().estado());
    assertEquals(new BigDecimal("85.00"), resultado.obligaciones().getFirst().saldoPendiente());
    assertEquals("Alumno Sintético PRUEBA-PROY", resultado.obligaciones().getFirst().nombreEstudiante());
    verify(obligaciones, never()).guardar(any(ObligacionPago.class));
  }

  @Test
  void estudianteSinMatrículasTieneCuentaVacía() {
    when(matriculas.buscarPorEstudianteId(99L)).thenReturn(List.of());

    var resultado = servicio.consultarEstadoCuenta(99L);

    assertEquals(0, resultado.obligaciones().size());
    assertEquals(BigDecimal.ZERO, resultado.saldoTotal());
    verify(obligaciones, never()).buscarPorMatriculaIds(any());
  }
}
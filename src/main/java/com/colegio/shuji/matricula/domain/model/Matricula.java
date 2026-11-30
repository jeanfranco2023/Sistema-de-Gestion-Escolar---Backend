package com.colegio.shuji.matricula.domain.model;

import com.colegio.shuji.matricula.domain.enums.EstadoMatricula;
import com.colegio.shuji.matricula.domain.enums.ModalidadIngreso;
import com.colegio.shuji.shared.domain.exception.BusinessException;
import java.time.OffsetDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Matricula {
  private Long id;
  private Short anioLectivoId;
  private Long estudianteId;
  private Integer seccionId;
  private OffsetDateTime fechaMatricula;
  private EstadoMatricula estadoMatricula;
  private OffsetDateTime fechaExpiracionReserva;
  private String observaciones;
  private ModalidadIngreso modalidadIngreso;
  private String colegioProcedencia;

  public void reservar(OffsetDateTime vencimiento) {
    if (estadoMatricula != EstadoMatricula.SOLICITADA
        || !vencimiento.isAfter(OffsetDateTime.now())) {
      throw new BusinessException("Reserva inválida");
    }
    this.estadoMatricula = EstadoMatricula.RESERVADA_TEMPORAL;
    this.fechaExpiracionReserva = vencimiento;
  }

  public void confirmar(OffsetDateTime ahora) {
    if (estadoMatricula == EstadoMatricula.MATRICULADO) return;
    if (estadoMatricula == EstadoMatricula.RESERVADA_TEMPORAL && !fechaExpiracionReserva.isAfter(ahora)) {
      throw new com.colegio.shuji.matricula.domain.exception.ReservaExpiradaException(
          "La reserva expiró");
    }
    if (estadoMatricula != EstadoMatricula.SOLICITADA
        && estadoMatricula != EstadoMatricula.RESERVADA_TEMPORAL) {
      throw new BusinessException("No se puede confirmar este estado");
    }
    this.estadoMatricula = EstadoMatricula.MATRICULADO;
    this.fechaExpiracionReserva = null;
  }

  public boolean liberarSiVencida(OffsetDateTime ahora) {
    if (estadoMatricula == EstadoMatricula.RESERVADA_TEMPORAL && !fechaExpiracionReserva.isAfter(ahora)) {
      this.estadoMatricula = EstadoMatricula.CANCELADA;
      this.fechaExpiracionReserva = null;
      return true;
    }
    return false;
  }

  public void cancelar(String motivo) {
    this.estadoMatricula = EstadoMatricula.CANCELADA;
    this.fechaExpiracionReserva = null;
    this.observaciones = motivo;
  }

  public void trasladar(String motivo) {
    this.estadoMatricula = EstadoMatricula.TRASLADADO;
    this.fechaExpiracionReserva = null;
    this.observaciones = motivo;
  }

  public void retirar(String motivo) {
    this.estadoMatricula = EstadoMatricula.RETIRADO;
    this.fechaExpiracionReserva = null;
    this.observaciones = motivo;
  }

  public void reactivar(String motivo) {
    if (estadoMatricula != EstadoMatricula.RETIRADO) {
      throw new BusinessException("Solo una matrícula retirada puede reactivarse");
    }
    if (motivo == null || motivo.isBlank()) {
      throw new BusinessException("El motivo de la reactivación es obligatorio");
    }
    this.estadoMatricula = EstadoMatricula.MATRICULADO;
    this.fechaExpiracionReserva = null;
    this.observaciones = motivo.trim();
  }

  public void cambiarSeccion(Integer nuevaSeccionId) {
    this.seccionId = nuevaSeccionId;
  }

  public boolean estaMatriculado() {
    return this.estadoMatricula == EstadoMatricula.MATRICULADO;
  }

  public void iniciarSolicitud() {
    if (id != null || estadoMatricula != null)
      throw new BusinessException("La matrícula ya tiene estado");
    estadoMatricula = EstadoMatricula.SOLICITADA;
    fechaExpiracionReserva = null;
  }
}

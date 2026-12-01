package com.colegio.shuji.academico.infrastructure.controller.rest;

import com.colegio.shuji.academico.application.service.GestionEscolarIntegralService;
import com.colegio.shuji.config.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/gestion-escolar")
@RequiredArgsConstructor
@Tag(name = "Gestión Escolar Integral", description = "Justificaciones, citas, salud, calendario, parámetros y cumplimiento")
public class GestionEscolarIntegralController {

  private final GestionEscolarIntegralService service;

  public record CrearJustificacionDto(Long matriculaId, LocalDate fechaInasistencia, String motivo, String detalle) {}

  public record ResolverJustificacionDto(String estado, String respuesta) {}

  public record CrearCitaDto(Long matriculaId, String destinatarioRol, Long docenteUsuarioId, OffsetDateTime fechaPropuesta, String motivo) {}

  public record ActualizarActaCitaDto(String estado, String acuerdosActa) {}

  public record CrearEventoCalendarioDto(Short anioLectivoId, String titulo, String tipoEvento, LocalDate fechaInicio, LocalDate fechaFin, String descripcion) {}

  @GetMapping("/justificaciones")
  @PreAuthorize("hasAnyRole('APODERADO','AUXILIAR','SECRETARIA','DIRECCION','ADMINISTRADOR','TUTOR')")
  @Operation(summary = "Listar justificaciones de inasistencia enviadas por padres")
  public List<Map<String, Object>> listarJustificaciones(
      @RequestParam(required = false) Long matriculaId,
      @RequestParam(required = false) String estado) {
    return service.listarJustificaciones(matriculaId, estado);
  }

  @PostMapping("/justificaciones")
  @PreAuthorize("hasAnyRole('APODERADO','SECRETARIA','DIRECCION','ADMINISTRADOR')")
  @Operation(summary = "Registrar justificación de inasistencia desde el portal")
  public Map<String, Object> crearJustificacion(
      @RequestBody CrearJustificacionDto dto,
      @AuthenticationPrincipal UserPrincipal principal) {
    return service.crearJustificacion(
        dto.matriculaId(), dto.fechaInasistencia(), dto.motivo(), dto.detalle(),
        principal != null ? principal.getId() : null);
  }

  @PatchMapping("/justificaciones/{id}/resolver")
  @PreAuthorize("hasAnyRole('AUXILIAR','SECRETARIA','DIRECCION','ADMINISTRADOR','TUTOR')")
  @Operation(summary = "Aprobar o rechazar justificación de apoderado")
  public Map<String, Object> resolverJustificacion(
      @PathVariable Long id,
      @RequestBody ResolverJustificacionDto dto,
      @AuthenticationPrincipal UserPrincipal principal) {
    return service.resolverJustificacion(
        id, dto.estado(), dto.respuesta(), principal != null ? principal.getId() : null);
  }

  @GetMapping("/citas")
  @PreAuthorize("hasAnyRole('APODERADO','DOCENTE','TUTOR','DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Listar citas y entrevistas escolares")
  public List<Map<String, Object>> listarCitas(@RequestParam(required = false) Long matriculaId) {
    return service.listarCitas(matriculaId);
  }

  @PostMapping("/citas")
  @PreAuthorize("hasAnyRole('APODERADO','DOCENTE','TUTOR','DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Solicitar o agendar cita/entrevista escolar")
  public Map<String, Object> crearCita(
      @RequestBody CrearCitaDto dto,
      @AuthenticationPrincipal UserPrincipal principal) {
    return service.crearCita(
        dto.matriculaId(), dto.destinatarioRol(), dto.docenteUsuarioId(), dto.fechaPropuesta(),
        dto.motivo(), principal != null ? principal.getId() : null);
  }

  @PatchMapping("/citas/{id}/acta")
  @PreAuthorize("hasAnyRole('DOCENTE','TUTOR','DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Actualizar estado o acta de entrevista")
  public Map<String, Object> actualizarActaCita(
      @PathVariable Long id, @RequestBody ActualizarActaCitaDto dto) {
    return service.actualizarActaCita(id, dto.estado(), dto.acuerdosActa());
  }

  @GetMapping("/salud/{estudianteId}")
  @PreAuthorize("hasAnyRole('APODERADO','AUXILIAR','TUTOR','DOCENTE','DIRECCION','SECRETARIA','ADMINISTRADOR')")
  @Operation(summary = "Obtener ficha de salud y emergencias del estudiante")
  public Map<String, Object> obtenerFichaSalud(@PathVariable Long estudianteId) {
    return service.obtenerFichaSalud(estudianteId);
  }

  @PutMapping("/salud/{estudianteId}")
  @PreAuthorize("hasAnyRole('APODERADO','SECRETARIA','DIRECCION','ADMINISTRADOR')")
  @Operation(summary = "Guardar ficha de salud y emergencias del estudiante")
  public Map<String, Object> guardarFichaSalud(
      @PathVariable Long estudianteId, @RequestBody Map<String, String> body) {
    return service.guardarFichaSalud(estudianteId, body);
  }

  @GetMapping("/calendario")
  @PreAuthorize("hasAnyRole('APODERADO','DOCENTE','TUTOR','AUXILIAR','SECRETARIA','DIRECCION','ADMINISTRADOR')")
  @Operation(summary = "Listar eventos del calendario escolar")
  public List<Map<String, Object>> listarCalendario(@RequestParam(required = false) Short anioLectivoId) {
    return service.listarCalendario(anioLectivoId);
  }

  @PostMapping("/calendario")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Crear evento en el calendario escolar")
  public Map<String, Object> crearEventoCalendario(
      @RequestBody CrearEventoCalendarioDto dto,
      @AuthenticationPrincipal UserPrincipal principal) {
    return service.crearEventoCalendario(
        dto.anioLectivoId(), dto.titulo(), dto.tipoEvento(), dto.fechaInicio(), dto.fechaFin(),
        dto.descripcion(), principal != null ? principal.getId() : null);
  }

  @DeleteMapping("/calendario/{id}")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Eliminar evento del calendario escolar")
  public void eliminarEventoCalendario(@PathVariable Long id) {
    service.eliminarEventoCalendario(id);
  }

  @GetMapping("/parametros")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Listar parámetros institucionales")
  public List<Map<String, Object>> listarParametros() {
    return service.listarParametros();
  }

  @PutMapping("/parametros")
  @PreAuthorize("hasRole('ADMINISTRADOR')")
  @Operation(summary = "Actualizar parámetros institucionales")
  public List<Map<String, Object>> actualizarParametros(@RequestBody Map<String, String> body) {
    return service.actualizarParametros(body);
  }

  @GetMapping("/cumplimiento-notas")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR')")
  @Operation(summary = "Consultar cumplimiento docente de registro de notas desde vista SQL rápida")
  public List<Map<String, Object>> cumplimientoNotas(@RequestParam(required = false) Short anioLectivoId) {
    return service.listarCumplimientoNotas(anioLectivoId);
  }
}

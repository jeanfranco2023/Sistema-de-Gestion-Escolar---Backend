package com.colegio.shuji.matricula.infrastructure.controller.rest;

import com.colegio.shuji.matricula.application.port.in.ConsultarPortalFamiliarUseCase;
import com.colegio.shuji.matricula.application.dto.out.HijoPortalResponseDto;
import com.colegio.shuji.asistencia.application.dto.out.AsistenciaAulaResponseDto;
import com.colegio.shuji.academico.application.dto.out.PeriodoResponseDto;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/portal-familiar")
@RequiredArgsConstructor
public class PortalFamiliarController {
  private final ConsultarPortalFamiliarUseCase consulta;
  private final com.colegio.shuji.academico.application.port.in.GestionarAnioLectivoUseCase calendario;
  private final com.colegio.shuji.matricula.application.service.PortalFamiliarDetalleService detalleService;

  @GetMapping("/periodos-seguimiento")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','TUTOR','AUXILIAR')")
  public List<PeriodoResponseDto> periodosSeguimiento(@org.springframework.web.bind.annotation.RequestParam Short anioId) {
    return consulta.periodosSeguimiento(anioId);
  }
  @GetMapping("/hijos-propios")
  @PreAuthorize("hasRole('APODERADO')")
  public List<HijoPortalResponseDto> hijosPropios() { return consulta.hijosPropios(); }

  @GetMapping("/matriculas/{id}/calificaciones")
  @PreAuthorize("hasRole('APODERADO')")
  public List<com.colegio.shuji.evaluacion.application.dto.out.CalificacionPortalResponseDto> calificaciones(@PathVariable Long id) {
    return consulta.calificaciones(id);
  }
  @GetMapping("/hijos")
  @PreAuthorize("hasRole('APODERADO')")
  public List<HijoPortalResponseDto> hijos() { return consulta.hijos(); }

  @GetMapping("/alumnos-seguimiento")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','TUTOR','AUXILIAR')")
  public List<HijoPortalResponseDto> seguimiento() { return consulta.alumnosSeguimiento(); }

  @GetMapping("/seguimiento/riesgo-calificaciones")
  @PreAuthorize("hasRole('TUTOR')")
  public List<com.colegio.shuji.evaluacion.application.dto.out.CalificacionRiesgoTutorResponseDto>
      calificacionesRiesgoTutor() {
    return consulta.calificacionesRiesgoTutor();
  }

  @GetMapping("/matriculas/{id}/asistencia")
  @PreAuthorize("hasRole('APODERADO')")
  public List<AsistenciaAulaResponseDto> asistencia(@PathVariable Long id) { return consulta.asistencia(id); }

  @GetMapping("/matriculas/{id}/periodos")
  @PreAuthorize("hasRole('APODERADO')")
  public List<PeriodoResponseDto> periodos(@PathVariable Long id) { return consulta.periodos(id); }

  @GetMapping("/hijos/{matriculaId}/horario")
  @PreAuthorize("hasAnyRole('APODERADO','DIRECCION','ADMINISTRADOR')")
  public List<com.colegio.shuji.matricula.application.dto.out.HorarioPortalResponseDto> horarioHijo(
      @PathVariable Long matriculaId) {
    return detalleService.horarioHijo(matriculaId);
  }

  @GetMapping("/hijos/{matriculaId}/docentes")
  @PreAuthorize("hasAnyRole('APODERADO','DIRECCION','ADMINISTRADOR')")
  public List<com.colegio.shuji.matricula.application.dto.out.DocentePortalResponseDto> docentesHijo(
      @PathVariable Long matriculaId) {
    return detalleService.docentesHijo(matriculaId);
  }

  @GetMapping("/hijos/{matriculaId}/incidencias")
  @PreAuthorize("hasAnyRole('APODERADO','DIRECCION','ADMINISTRADOR')")
  public List<com.colegio.shuji.matricula.application.dto.out.IncidenciaPortalResponseDto> incidenciasHijo(
      @PathVariable Long matriculaId) {
    return detalleService.incidenciasHijo(matriculaId);
  }

  @GetMapping("/hijos/{matriculaId}/salidas")
  @PreAuthorize("hasAnyRole('APODERADO','DIRECCION','ADMINISTRADOR')")
  public List<com.colegio.shuji.asistencia.application.dto.out.SalidaEstudianteResponseDto> salidasHijo(
      @PathVariable Long matriculaId) {
    return detalleService.salidasHijo(matriculaId);
  }

  @GetMapping(value = "/hijos/{matriculaId}/horario-pdf", produces = org.springframework.http.MediaType.APPLICATION_PDF_VALUE)
  @PreAuthorize("hasAnyRole('APODERADO','DIRECCION','ADMINISTRADOR')")
  public org.springframework.http.ResponseEntity<byte[]> horarioPdf(@PathVariable Long matriculaId) {
    byte[] bytes = detalleService.generarHorarioPdf(matriculaId);
    return org.springframework.http.ResponseEntity.ok()
        .contentType(org.springframework.http.MediaType.APPLICATION_PDF)
        .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=horario-escolar-" + matriculaId + ".pdf")
        .header(org.springframework.http.HttpHeaders.CACHE_CONTROL, "private, no-store")
        .body(bytes);
  }

  @org.springframework.web.bind.annotation.PostMapping("/hijos/{matriculaId}/enviar-resumen-semanal")
  @PreAuthorize("hasAnyRole('APODERADO','DIRECCION','ADMINISTRADOR')")
  public java.util.Map<String, String> enviarResumenSemanal(
      @PathVariable Long matriculaId,
      @org.springframework.web.bind.annotation.RequestParam(required = false) String seccion) {
    return java.util.Map.of("mensaje", detalleService.enviarResumenSemanalCorreo(matriculaId, seccion));
  }
}

package com.colegio.shuji.asistencia.infrastructure.controller.rest;

import com.colegio.shuji.asistencia.application.dto.in.RegistrarSalidaEstudianteRequestDto;
import com.colegio.shuji.asistencia.application.dto.out.SalidaEstudianteResponseDto;
import com.colegio.shuji.asistencia.application.service.SalidaEstudianteService;
import com.colegio.shuji.asistencia.infrastructure.adapter.PaseSalidaPdfAdapter;
import com.colegio.shuji.config.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/asistencia/salidas")
@Validated
@RequiredArgsConstructor
@Tag(name = "Asistencia", description = "Registro de salidas anticipadas y extracurriculares por Auxiliar")
public class SalidaEstudianteController {

  private final SalidaEstudianteService salidas;
  private final PaseSalidaPdfAdapter paseSalidaPdfAdapter;

  @GetMapping
  @PreAuthorize("hasAnyRole('AUXILIAR','DIRECCION','ADMINISTRADOR','SECRETARIA','TUTOR')")
  @Operation(summary = "Listar salidas anticipadas y extracurriculares")
  public List<SalidaEstudianteResponseDto> listar(
      @RequestParam(name = "fecha", required = false) LocalDate fecha,
      @RequestParam(name = "tipoSalida", required = false) String tipoSalida,
      @RequestParam(name = "matriculaId", required = false) Long matriculaId) {
    return salidas.listar(fecha, tipoSalida, matriculaId);
  }

  @GetMapping("/autorizados/{matriculaId}")
  @PreAuthorize("hasAnyRole('AUXILIAR','DIRECCION','ADMINISTRADOR','SECRETARIA','TUTOR')")
  @Operation(summary = "Listar personas autorizadas (apoderados y suplentes) para recoger al estudiante")
  public List<java.util.Map<String, Object>> listarAutorizados(
      @org.springframework.web.bind.annotation.PathVariable Long matriculaId) {
    return salidas.listarAutorizadosRecojo(matriculaId);
  }

  @GetMapping(value = "/{id}/pase-pdf", produces = MediaType.APPLICATION_PDF_VALUE)
  @PreAuthorize("hasAnyRole('AUXILIAR','DIRECCION','ADMINISTRADOR','SECRETARIA','APODERADO')")
  @Operation(summary = "Descargar pase oficial de salida en PDF")
  public ResponseEntity<byte[]> descargarPasePdf(@PathVariable Long id) {
    SalidaEstudianteResponseDto salida =
        salidas.listar(null, null, null).stream()
            .filter(s -> java.util.Objects.equals(s.id(), id))
            .findFirst()
            .orElseThrow(
                () ->
                    new com.colegio.shuji.shared.domain.exception.ResourceNotFoundException(
                        "Salida no encontrada: " + id));
    byte[] bytes = paseSalidaPdfAdapter.generarPasePdf(salida);
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=pase-salida-" + id + ".pdf")
        .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
        .body(bytes);
  }

  @PostMapping
  @PreAuthorize("hasAnyRole('AUXILIAR','DIRECCION','ADMINISTRADOR')")
  @Operation(summary = "Registrar salida anticipada o extracurricular de estudiante")
  public SalidaEstudianteResponseDto registrar(
      @Valid @RequestBody RegistrarSalidaEstudianteRequestDto request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return salidas.registrar(request, principal != null ? principal.getId() : null);
  }
}

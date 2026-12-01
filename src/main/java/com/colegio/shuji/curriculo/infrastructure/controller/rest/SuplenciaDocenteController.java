package com.colegio.shuji.curriculo.infrastructure.controller.rest;

import com.colegio.shuji.config.security.UserPrincipal;
import com.colegio.shuji.curriculo.application.dto.in.CrearSuplenciaDocenteRequestDto;
import com.colegio.shuji.curriculo.application.dto.out.SuplenciaDocenteResponseDto;
import com.colegio.shuji.curriculo.application.service.SuplenciaDocenteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/suplencias-docentes")
@Validated
@RequiredArgsConstructor
@Tag(name = "Curriculo", description = "Gestión de suplencias docentes por faltas justificadas")
public class SuplenciaDocenteController {

  private final SuplenciaDocenteService suplenciaService;

  @GetMapping
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA','DOCENTE')")
  @Operation(summary = "Listar suplencias docentes registradas")
  public List<SuplenciaDocenteResponseDto> listar(
      @RequestParam(name = "anioLectivoId", required = false) Short anioLectivoId,
      @RequestParam(name = "estado", required = false) String estado) {
    return suplenciaService.listar(anioLectivoId, estado);
  }

  @PostMapping
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Registrar suplencia docente por falta justificada")
  public SuplenciaDocenteResponseDto registrar(
      @Valid @RequestBody CrearSuplenciaDocenteRequestDto request,
      @AuthenticationPrincipal UserPrincipal principal) {
    return suplenciaService.registrar(request, principal != null ? principal.getId() : null);
  }

  @PatchMapping("/{id}/estado")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Actualizar estado de una suplencia docente")
  public SuplenciaDocenteResponseDto cambiarEstado(
      @PathVariable @Positive Long id,
      @RequestBody Map<String, String> body) {
    return suplenciaService.cambiarEstado(id, body != null ? body.get("estado") : null);
  }
}

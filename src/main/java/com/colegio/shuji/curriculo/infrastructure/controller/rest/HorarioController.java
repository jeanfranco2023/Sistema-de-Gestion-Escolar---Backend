package com.colegio.shuji.curriculo.infrastructure.controller.rest;

import com.colegio.shuji.curriculo.application.dto.in.ProgramarHorarioRequestDto;
import com.colegio.shuji.curriculo.application.dto.in.ProgramarMallaHorariaGradoRequestDto;
import com.colegio.shuji.curriculo.application.dto.out.HorarioSeccionResponseDto;
import com.colegio.shuji.curriculo.application.dto.out.MallaHorariaResponseDto;
import com.colegio.shuji.curriculo.application.dto.out.MallaHorariaGradoResponseDto;
import com.colegio.shuji.curriculo.application.port.in.GenerarMallaHorariaUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/horarios")
@Validated
@RequiredArgsConstructor
@Tag(name = "Curriculo")
public class HorarioController {
  private final GenerarMallaHorariaUseCase horarios;
  private final com.colegio.shuji.curriculo.application.port.in.ConsultarCatalogoHorariosUseCase catalogo;
  @GetMapping("/catalogo")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA','DOCENTE')")
  public java.util.List<com.colegio.shuji.curriculo.application.dto.out.AsignacionHorarioOpcionDto> catalogo() {
    return catalogo.catalogo();
  }

  @PostMapping("")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR')")
  @Operation(summary = "horarios.programar")
  public HorarioSeccionResponseDto programarHorario(@Valid @RequestBody ProgramarHorarioRequestDto r) {
    return horarios.programar(r);
  }

  @PutMapping("/{id}")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR')")
  @Operation(summary = "horarios.actualizar")
  public HorarioSeccionResponseDto actualizarHorario(
      @PathVariable @Positive Long id, @Valid @RequestBody ProgramarHorarioRequestDto r) {
    return horarios.actualizar(id, r);
  }

  @DeleteMapping("/{id}")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR')")
  @Operation(summary = "horarios.retirar")
  public HorarioSeccionResponseDto retirarHorario(@PathVariable @Positive Long id) {
    return horarios.retirar(id);
  }

  @GetMapping("/seccion/{id}")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','DOCENTE')")
  @Operation(summary = "horarios.porSeccion")
  public MallaHorariaResponseDto consultarPorSeccion(
      @PathVariable @Positive Integer id, @RequestParam Short anioId) {
    return horarios.porSeccion(id, anioId);
  }

  @GetMapping("/docente/{id}")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','DOCENTE')")
  @Operation(summary = "horarios.porDocente")
  public MallaHorariaResponseDto consultarPorDocente(
      @PathVariable @Positive Long id, @RequestParam Short anioId) {
    return horarios.porDocente(id, anioId);
  }

  @GetMapping("/grado/{id}")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA','DOCENTE')")
  public java.util.List<MallaHorariaGradoResponseDto> consultarPorGrado(
      @PathVariable @Positive Short id, @RequestParam @Positive Short anioId) {
    return horarios.porGrado(id, anioId);
  }

  @PostMapping("/grado")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR')")
  public MallaHorariaGradoResponseDto programarPorGrado(
      @Valid @RequestBody ProgramarMallaHorariaGradoRequestDto request) {
    return horarios.programarGrado(request);
  }

  @PutMapping("/grado/{id}")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR')")
  public MallaHorariaGradoResponseDto actualizarPorGrado(
      @PathVariable @Positive Long id, @Valid @RequestBody ProgramarMallaHorariaGradoRequestDto request) {
    return horarios.actualizarGrado(id, request);
  }

  @DeleteMapping("/grado/{id}")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR')")
  public MallaHorariaGradoResponseDto retirarPorGrado(@PathVariable @Positive Long id) {
    return horarios.retirarGrado(id);
  }
}

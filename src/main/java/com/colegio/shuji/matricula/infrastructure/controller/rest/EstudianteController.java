package com.colegio.shuji.matricula.infrastructure.controller.rest;

import com.colegio.shuji.matricula.application.dto.in.CambiarEstadoEstudianteRequestDto;
import com.colegio.shuji.matricula.application.dto.in.RegistrarEstudianteRequestDto;
import com.colegio.shuji.matricula.application.dto.in.VincularApoderadoRequestDto;
import com.colegio.shuji.matricula.application.dto.out.ApoderadoFichaResponseDto;
import com.colegio.shuji.matricula.application.dto.out.EstudianteApoderadoResponseDto;
import com.colegio.shuji.matricula.application.dto.out.EstudianteResponseDto;
import com.colegio.shuji.matricula.application.dto.out.FichaIntegralResponseDto;
import com.colegio.shuji.matricula.application.port.in.ConsultarFichaIntegralUseCase;
import com.colegio.shuji.matricula.application.port.in.RegistrarFichaFamiliarUseCase;
import com.colegio.shuji.matricula.application.port.out.ReniecServicePort.Identidad;
import com.colegio.shuji.usuario.application.dto.in.CorregirDniRequestDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/estudiantes")
@Validated
@RequiredArgsConstructor
@Tag(name = "Matricula")
public class EstudianteController {
  private final RegistrarFichaFamiliarUseCase familias;
  private final ConsultarFichaIntegralUseCase fichaIntegral;

  @PostMapping("")
  @PreAuthorize("hasAnyRole('SECRETARIA','DIRECCION','ADMINISTRADOR')")
  @Operation(summary = "familias.registrarEstudiante")
  public EstudianteResponseDto registrarEstudiante(@Valid @RequestBody RegistrarEstudianteRequestDto r) {
    return familias.registrarEstudiante(r);
  }

  @GetMapping("")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "familias.listarEstudiantes")
  public List<EstudianteResponseDto> listarEstudiantes() {
    return familias.listarEstudiantes();
  }

  @GetMapping("/dni/{dni}")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Consultar nombres y apellidos por DNI en proveedor externo")
  public Identidad consultarDni(@PathVariable String dni) {
    return familias.consultarDni(dni)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
            "No se encontraron nombres y apellidos para este DNI o el proveedor no está disponible"));
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "familias.consultarEstudiante")
  public EstudianteResponseDto consultarEstudiante(@PathVariable @Positive Long id) {
    return familias.consultarEstudiante(id);
  }

  @GetMapping("/{id}/ficha-integral")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Consultar ficha integral del estudiante")
  public FichaIntegralResponseDto consultarFichaIntegral(@PathVariable @Positive Long id) {
    return fichaIntegral.consultar(id);
  }

  @PatchMapping("/{id}/dni")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Corregir DNI del estudiante con auditoría")
  public EstudianteResponseDto corregirDni(
      @PathVariable @Positive Long id,
      @Valid @RequestBody CorregirDniRequestDto request) {
    return familias.corregirDniEstudiante(id, request);
  }

  @PatchMapping("/{id}/estado")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Cambiar estado de estudiante (borrado lógico formal)")
  public EstudianteResponseDto cambiarEstado(
      @PathVariable @Positive Long id,
      @Valid @RequestBody CambiarEstadoEstudianteRequestDto request) {
    return familias.cambiarEstadoEstudiante(id, request);
  }

  @GetMapping("/{id}/apoderados")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "familias.listarApoderadosPorEstudiante")
  public List<ApoderadoFichaResponseDto> listarApoderadosPorEstudiante(@PathVariable @Positive Long id) {
    return familias.listarApoderadosPorEstudiante(id);
  }

  @PostMapping("/apoderados")
  @PreAuthorize("hasAnyRole('SECRETARIA','DIRECCION','ADMINISTRADOR')")
  @Operation(summary = "familias.vincular")
  public EstudianteApoderadoResponseDto vincularApoderado(
      @Valid @RequestBody VincularApoderadoRequestDto r) {
    return familias.vincular(r);
  }
}

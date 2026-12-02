package com.colegio.shuji.matricula.infrastructure.controller.rest;

import com.colegio.shuji.matricula.application.dto.in.ConfirmarMatriculaRequestDto;
import com.colegio.shuji.matricula.application.dto.in.CambiarEstadoMatriculaRequestDto;
import com.colegio.shuji.matricula.application.dto.in.SolicitarMatriculaRequestDto;
import com.colegio.shuji.matricula.application.dto.out.FichaMatriculaResponseDto;
import com.colegio.shuji.matricula.application.dto.out.ExpedienteMatriculaResponseDto;
import com.colegio.shuji.matricula.domain.enums.EstadoMatricula;
import com.colegio.shuji.matricula.application.dto.out.MatriculaResponseDto;
import com.colegio.shuji.matricula.application.port.in.LiberarReservasVencidasUseCase;
import com.colegio.shuji.matricula.application.port.in.ProcesarMatriculaUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/matriculas")
@Validated
@Tag(name = "Matricula")
public class MatriculaController {
  private final ProcesarMatriculaUseCase matriculas;
  private final LiberarReservasVencidasUseCase reservas;
  private final com.colegio.shuji.matricula.infrastructure.service.MatriculaPresencialService presencialService;
  private final com.colegio.shuji.matricula.infrastructure.service.ConstanciaMatriculaService constanciaService;
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private com.colegio.shuji.matricula.infrastructure.service.CambioSeccionService cambioSeccionService;

  @org.springframework.beans.factory.annotation.Autowired
  public MatriculaController(
      ProcesarMatriculaUseCase matriculas,
      LiberarReservasVencidasUseCase reservas,
      com.colegio.shuji.matricula.infrastructure.service.MatriculaPresencialService presencialService,
      com.colegio.shuji.matricula.infrastructure.service.ConstanciaMatriculaService constanciaService,
      com.colegio.shuji.matricula.infrastructure.service.CambioSeccionService cambioSeccionService) {
    this.matriculas = matriculas;
    this.reservas = reservas;
    this.presencialService = presencialService;
    this.constanciaService = constanciaService;
    this.cambioSeccionService = cambioSeccionService;
  }

  public MatriculaController(
      ProcesarMatriculaUseCase matriculas,
      LiberarReservasVencidasUseCase reservas,
      com.colegio.shuji.matricula.infrastructure.service.MatriculaPresencialService presencialService,
      com.colegio.shuji.matricula.infrastructure.service.ConstanciaMatriculaService constanciaService) {
    this(matriculas, reservas, presencialService, constanciaService, null);
  }

  @GetMapping(value = "/{id}/constancia", produces = org.springframework.http.MediaType.APPLICATION_PDF_VALUE)
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA','APODERADO')")
  @Operation(summary = "Descargar constancia oficial de matrícula en PDF")
  public org.springframework.http.ResponseEntity<byte[]> descargarConstancia(@PathVariable @Positive Long id) {
    byte[] bytes = constanciaService.generarConstanciaPdf(id);
    return org.springframework.http.ResponseEntity.ok()
        .contentType(org.springframework.http.MediaType.APPLICATION_PDF)
        .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=constancia-matricula-" + id + ".pdf")
        .header(org.springframework.http.HttpHeaders.CACHE_CONTROL, "private, no-store")
        .body(bytes);
  }

  @GetMapping(value = "/{id}/constancia-tipo", produces = org.springframework.http.MediaType.APPLICATION_PDF_VALUE)
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA','APODERADO')")
  @Operation(summary = "Descargar constancia oficial por tipo (ESTUDIOS, VACANTE, NO_ADEUDO)")
  public org.springframework.http.ResponseEntity<byte[]> descargarConstanciaPorTipo(
      @PathVariable @Positive Long id,
      @RequestParam(name = "tipo", defaultValue = "ESTUDIOS") String tipo) {
    byte[] bytes = constanciaService.generarConstanciaPorTipoPdf(id, tipo);
    String slug = tipo == null ? "estudios" : tipo.trim().toLowerCase(java.util.Locale.ROOT);
    return org.springframework.http.ResponseEntity.ok()
        .contentType(org.springframework.http.MediaType.APPLICATION_PDF)
        .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=constancia-" + slug + "-" + id + ".pdf")
        .header(org.springframework.http.HttpHeaders.CACHE_CONTROL, "private, no-store")
        .body(bytes);
  }

  @GetMapping(value = "/{id}/ficha-pdf", produces = org.springframework.http.MediaType.APPLICATION_PDF_VALUE)
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Descargar ficha completa de matrícula en PDF")
  public org.springframework.http.ResponseEntity<byte[]> descargarFichaPdf(@PathVariable @Positive Long id) {
    byte[] bytes = constanciaService.generarFichaPdf(id);
    return org.springframework.http.ResponseEntity.ok()
        .contentType(org.springframework.http.MediaType.APPLICATION_PDF)
        .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=ficha-matricula-" + id + ".pdf")
        .header(org.springframework.http.HttpHeaders.CACHE_CONTROL, "private, no-store")
        .body(bytes);
  }

  @GetMapping("/presencial/importe")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  public java.math.BigDecimal importeEfectivoPresencial() {
    return presencialService.importeEfectivo();
  }

  @PostMapping(value = "/presencial", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Registrar matrícula presencial con evidencias y pago en efectivo")
  public com.colegio.shuji.matricula.application.dto.out.MatriculaPresencialResponseDto registrarMatriculaPresencial(
      @Valid @org.springframework.web.bind.annotation.ModelAttribute com.colegio.shuji.matricula.application.dto.in.RegistrarMatriculaPresencialRequestDto r) {
    return presencialService.registrar(r);
  }

  @PostMapping(value = "/presencial/pago-en-linea", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  public com.colegio.shuji.matricula.infrastructure.service.MatriculaPresencialService.PagoEnLinea iniciarPagoEnLinea(
      @Valid @org.springframework.web.bind.annotation.ModelAttribute com.colegio.shuji.matricula.application.dto.in.RegistrarMatriculaPresencialRequestDto r) {
    return presencialService.iniciarPagoEnLinea(r);
  }

  @PostMapping("/presencial/{id}/verificar-pago")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  public com.colegio.shuji.matricula.infrastructure.service.MatriculaPresencialService.EstadoPagoPresencial estadoPago(
      @PathVariable java.util.UUID id) {
    return presencialService.estadoPago(id);
  }

  @PostMapping("/presencial/{id}/simular-pago")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  public com.colegio.shuji.matricula.infrastructure.service.MatriculaPresencialService.EstadoPagoPresencial simularPagoEnLinea(
      @PathVariable java.util.UUID id,
      @Valid @RequestBody com.colegio.shuji.tesoreria.application.dto.in.SimularPagoRequestDto request) {
    return presencialService.simularPagoEnLinea(id, request.metodoPago(), request.referenciaOperacion());
  }

  @PostMapping("")
  @PreAuthorize("hasAnyRole('SECRETARIA','DIRECCION','ADMINISTRADOR')")
  @Operation(summary = "matriculas.solicitar")
  public MatriculaResponseDto solicitarMatricula(@Valid @RequestBody SolicitarMatriculaRequestDto r) {
    return matriculas.solicitar(r);
  }

  @PostMapping("/confirmacion")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "matriculas.confirmar")
  public MatriculaResponseDto confirmarMatricula(@Valid @RequestBody ConfirmarMatriculaRequestDto r) {
    return matriculas.confirmar(r);
  }

  @PatchMapping("/{id}/estado")
  @PreAuthorize("hasAnyRole('DIRECCION','SECRETARIA','ADMINISTRADOR')")
  @Operation(summary = "matriculas.cambiarEstado")
  public MatriculaResponseDto cambiarEstado(
      @PathVariable @Positive Long id,
      @Valid @RequestBody CambiarEstadoMatriculaRequestDto r) {
    return matriculas.cambiarEstado(id, r);
  }

  @GetMapping("/buscar")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "matriculas.buscarExpedientes")
  public List<ExpedienteMatriculaResponseDto> buscarExpedientes(
      @RequestParam(required = false) @Size(max = 120) String nombre,
      @RequestParam(required = false) @Pattern(regexp = "[0-9]{0,8}") String dni,
      @RequestParam(required = false) EstadoMatricula estado,
      @RequestParam(name = "anioLectivoId", required = false) @Positive Short anioLectivoId,
      @RequestParam(name = "seccionId", required = false) @Positive Integer seccionId,
      @RequestParam(name = "page", defaultValue = "0") @PositiveOrZero int page,
      @RequestParam(name = "size", defaultValue = "20") @Positive @Max(100) int size) {
    return matriculas.buscarExpedientes(nombre, dni, estado, anioLectivoId, seccionId, page, size);
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "matriculas.ficha")
  public FichaMatriculaResponseDto consultarFicha(@PathVariable @Positive Long id) {
    return matriculas.ficha(id);
  }

  @GetMapping("/seccion/{seccionId}")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "matriculas.listarPorSeccion")
  public List<MatriculaResponseDto> listarPorSeccion(
      @PathVariable @Positive Integer seccionId,
      @RequestParam(name = "page", defaultValue = "0") @PositiveOrZero int page,
      @RequestParam(name = "size", defaultValue = "20") @Positive @Max(100) int size) {
    return matriculas.listarPorSeccion(seccionId, page, size);
  }

  @GetMapping("/anio/{anioLectivoId}/registros")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "matriculas.listarPorAnio")
  public List<MatriculaResponseDto> listarPorAnio(@PathVariable @Positive Short anioLectivoId) {
    return matriculas.listarPorAnio(anioLectivoId);
  }

  @GetMapping("/anio/{anioLectivoId}/estudiantes-matriculados")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "matriculas.listarEstudianteIdsMatriculados")
  public List<Long> listarEstudianteIdsMatriculados(@PathVariable @Positive Short anioLectivoId) {
    return matriculas.listarEstudianteIdsMatriculados(anioLectivoId);
  }

  @PostMapping("/{id}/cambiar-seccion")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Cambiar internamente de sección/aula liberando vacante y registrando historial")
  public MatriculaResponseDto cambiarSeccion(
      @PathVariable @Positive Long id,
      @Valid @RequestBody com.colegio.shuji.matricula.application.dto.in.CambiarSeccionMatriculaRequestDto r,
      @org.springframework.security.core.annotation.AuthenticationPrincipal
          com.colegio.shuji.config.security.UserPrincipal principal) {
    return cambioSeccionService.cambiarSeccion(id, r, principal != null ? principal.getId() : null);
  }

  @GetMapping("/{id}/historial-secciones")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Listar historial de cambios internos de sección para una matrícula")
  public List<com.colegio.shuji.matricula.application.dto.out.HistorialCambioSeccionResponseDto>
      historialSeccionesPorMatricula(@PathVariable @Positive Long id) {
    return cambioSeccionService.listarHistorial(id);
  }

  @GetMapping("/historial-secciones")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "Listar historial general de cambios internos de sección")
  public List<com.colegio.shuji.matricula.application.dto.out.HistorialCambioSeccionResponseDto>
      historialSeccionesGeneral() {
    return cambioSeccionService.listarHistorial(null);
  }

  @PostMapping("/reservas/liberar")
  @PreAuthorize("hasAnyRole('SECRETARIA','ADMINISTRADOR')")
  @Operation(summary = "reservas.liberarVencidas")
  public int liberarReservasVencidas() {
    return reservas.liberarVencidas();
  }
}

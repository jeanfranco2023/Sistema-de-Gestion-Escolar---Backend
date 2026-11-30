package com.colegio.shuji.tesoreria.infrastructure.controller.rest;

import com.colegio.shuji.tesoreria.application.dto.in.EmitirComprobanteRequestDto;
import com.colegio.shuji.tesoreria.application.dto.out.ComprobanteResponseDto;
import com.colegio.shuji.tesoreria.application.port.in.EmitirComprobanteUseCase;
import com.colegio.shuji.tesoreria.application.service.TesoreriaService;
import com.colegio.shuji.tesoreria.infrastructure.adapter.ComprobanteMatriculaPdfAdapter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/comprobantes")
@Validated
@RequiredArgsConstructor
@Tag(name = "Tesoreria")
public class ComprobanteController {
  private final EmitirComprobanteUseCase comprobantes;
  private final TesoreriaService tesoreriaService;
  private final ComprobanteMatriculaPdfAdapter pdf;

  @PostMapping("")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "comprobantes.emitir")
  public ComprobanteResponseDto emitirComprobante(@Valid @RequestBody EmitirComprobanteRequestDto r) {
    return comprobantes.emitir(r);
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA')")
  @Operation(summary = "comprobantes.consultar")
  public ComprobanteResponseDto consultarComprobante(@PathVariable @Positive Long id) {
    return comprobantes.consultar(id);
  }

  @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
  @PreAuthorize("hasAnyRole('DIRECCION','ADMINISTRADOR','SECRETARIA','APODERADO')")
  @Operation(summary = "Descargar comprobante de pago en PDF")
  public ResponseEntity<byte[]> descargarPdf(@PathVariable @Positive Long id) {
    var datos = tesoreriaService.comprobantePdfPorId(id);
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=comprobante-" + datos.numeroComprobante() + ".pdf")
        .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
        .body(pdf.generarComprobantePago(datos));
  }
}

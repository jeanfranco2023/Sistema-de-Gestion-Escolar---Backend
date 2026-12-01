package com.colegio.shuji.matricula;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.colegio.shuji.academico.infrastructure.entity.AnioLectivoEntity;
import com.colegio.shuji.academico.infrastructure.entity.SeccionEntity;
import com.colegio.shuji.academico.infrastructure.repository.JpaAnioLectivoRepository;
import com.colegio.shuji.academico.infrastructure.repository.JpaSeccionRepository;
import com.colegio.shuji.matricula.application.dto.in.CrearSolicitudMatriculaPublicaRequestDto;
import com.colegio.shuji.matricula.application.dto.in.RegistrarMatriculaPresencialRequestDto;
import com.colegio.shuji.matricula.application.dto.out.ApoderadoFichaResponseDto;
import com.colegio.shuji.matricula.application.dto.out.ApoderadoResponseDto;
import com.colegio.shuji.matricula.application.dto.out.EstadoPagoMatriculaFicha;
import com.colegio.shuji.matricula.application.dto.out.EstudianteResponseDto;
import com.colegio.shuji.matricula.application.dto.out.FichaMatriculaResponseDto;
import com.colegio.shuji.matricula.application.dto.out.MatriculaResponseDto;
import com.colegio.shuji.matricula.domain.enums.EstadoMatricula;
import com.colegio.shuji.matricula.domain.enums.Genero;
import com.colegio.shuji.matricula.domain.enums.ModalidadIngreso;
import com.colegio.shuji.matricula.domain.enums.OrigenRegistro;
import com.colegio.shuji.matricula.domain.enums.Parentesco;
import com.colegio.shuji.matricula.domain.enums.TipoDocumento;
import com.colegio.shuji.matricula.infrastructure.adapter.FichaMatriculaPdfAdapter;
import com.colegio.shuji.matricula.infrastructure.adapter.FichaMatriculaPdfAdapter.DatosAcademicosFicha;
import com.colegio.shuji.matricula.infrastructure.repository.JpaApoderadoRepository;
import com.colegio.shuji.matricula.infrastructure.repository.JpaDocumentoMatriculaVersionRepository;
import com.colegio.shuji.matricula.infrastructure.repository.JpaEstudianteApoderadoRepository;
import com.colegio.shuji.matricula.infrastructure.repository.JpaEstudianteRepository;
import com.colegio.shuji.matricula.infrastructure.repository.JpaMatriculaRepository;
import com.colegio.shuji.matricula.infrastructure.repository.JpaSolicitudMatriculaDocumentoRepository;
import com.colegio.shuji.matricula.infrastructure.repository.JpaSolicitudMatriculaPublicaRepository;
import com.colegio.shuji.matricula.infrastructure.service.MatriculaPresencialService;
import com.colegio.shuji.matricula.infrastructure.service.SolicitudMatriculaPublicaService;
import com.colegio.shuji.shared.domain.exception.BusinessException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class FichaMatriculaPdfAdapterTest {

  private final FichaMatriculaPdfAdapter adapter = new FichaMatriculaPdfAdapter();

  @Test
  void generaPdfRealConDatosDeEstudianteMatriculaYApoderados() throws Exception {
    var estudiante = new EstudianteResponseDto(
        15L, null, TipoDocumento.DNI, "76543210", "Camila", "Quispe", "Salazar",
        LocalDate.of(2016, 5, 14), Genero.F, "COD-2026-015", true, OrigenRegistro.RENIEC_API,
        "O+", null, true, "ACTIVO", OffsetDateTime.now(), true);
    var matricula = new MatriculaResponseDto(
        42L, (short) 2, 15L, 9, OffsetDateTime.now(), EstadoMatricula.MATRICULADO,
        null, "Traslado regular verificado sin observaciones.", EstadoPagoMatriculaFicha.PAGADO,
        ModalidadIngreso.REGULAR, null);
    var apoderado = new ApoderadoFichaResponseDto(
        new ApoderadoResponseDto(
            7L, 30L, TipoDocumento.DNI, "41234567", "Rosa", "Salazar", "Mendoza",
            "987654321", "rosa.salazar@example.com", "Av. Los Alamos 450, Lima",
            "150101", true, OrigenRegistro.RENIEC_API, OffsetDateTime.now()),
        Parentesco.MADRE, true);
    var ficha = new FichaMatriculaResponseDto(
        matricula, estudiante, List.of(apoderado), EstadoPagoMatriculaFicha.PAGADO);

    byte[] pdf = adapter.generarPdf(
        ficha, new DatosAcademicosFicha(2026, "Primaria", "4° Primaria", "A", "A-204"));

    assertTrue(pdf.length > 500);
    assertTrue(new String(pdf, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));
    try (var doc = Loader.loadPDF(pdf)) {
      assertEquals(1, doc.getNumberOfPages());
      String texto = new PDFTextStripper().getText(doc);
      assertTrue(texto.contains("MAT-000042"));
      assertTrue(texto.contains("76543210"));
      assertTrue(texto.contains("41234567"));
      assertTrue(texto.contains("A-204"));
    }
  }

  @Test
  void generaPdfValidoSinApoderados() throws Exception {
    var estudiante = new EstudianteResponseDto(
        16L, null, TipoDocumento.DNI, "71112223", "Mateo", "Lopez", "Diaz",
        LocalDate.of(2017, 2, 10), Genero.M, null, false, OrigenRegistro.MANUAL_CONTINGENCIA,
        null, null, true, "ACTIVO", OffsetDateTime.now(), false);
    var matricula = new MatriculaResponseDto(
        43L, (short) 2, 16L, 10, OffsetDateTime.now(), EstadoMatricula.RESERVADA_TEMPORAL,
        null, null, EstadoPagoMatriculaFicha.PENDIENTE);
    var ficha = new FichaMatriculaResponseDto(
        matricula, estudiante, List.of(), EstadoPagoMatriculaFicha.PENDIENTE);

    byte[] pdf = adapter.generarPdf(ficha, null);
    try (var doc = Loader.loadPDF(pdf)) {
      String texto = new PDFTextStripper().getText(doc);
      assertTrue(texto.contains("No hay apoderados asociados"));
    }
  }

  @Test
  void rechazaSolicitudPublicaCuandoDniApoderadoEsIgualAlDelEstudiante() {
    var anios = mock(JpaAnioLectivoRepository.class);
    var secciones = mock(JpaSeccionRepository.class);
    var anio = new AnioLectivoEntity();
    anio.setId((short) 1);
    anio.setAnio((short) 2027);
    anio.setAbierto(true);
    when(anios.findById((short) 1)).thenReturn(Optional.of(anio));

    var sec = new SeccionEntity();
    sec.setId(5);
    sec.setAnioLectivoId((short) 1);
    sec.setGradoId((short) 3);
    sec.setCupoMaximo((short) 30);
    sec.setVacantesOcupadas((short) 5);
    when(secciones.buscarPorAnioLectivoId((short) 1)).thenReturn(List.of(sec));

    var service = new SolicitudMatriculaPublicaService(
        mock(JpaSolicitudMatriculaPublicaRepository.class),
        mock(JpaSolicitudMatriculaDocumentoRepository.class),
        mock(JpaDocumentoMatriculaVersionRepository.class),
        anios,
        secciones,
        mock(JpaEstudianteRepository.class),
        mock(JpaApoderadoRepository.class),
        mock(JpaEstudianteApoderadoRepository.class),
        mock(JpaMatriculaRepository.class),
        null,
        null,
        null);

    var request = new CrearSolicitudMatriculaPublicaRequestDto(
        (short) 1, (short) 3,
        "76543210", "Camila", "Quispe", "Salazar",
        LocalDate.of(2017, 5, 14), Genero.F,
        "76543210", "Rosa", "Salazar", "Mendoza",
        "987654321", "rosa@example.com", "Av. Lima 123", "150101",
        Parentesco.MADRE, true, ModalidadIngreso.REGULAR, null);

    var ex = assertThrows(ResponseStatusException.class, () -> service.crear(request));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    assertTrue(ex.getReason() != null && ex.getReason().contains("igual"));
  }

  @Test
  void rechazaMatriculaPresencialCuandoDniApoderadoEsIgualAlDelEstudiante() {
    var service = new MatriculaPresencialService(
        null, null, null, null, null, null, null, null, null, null,
        null, null, null, null, null, null, null, null);

    var req = new RegistrarMatriculaPresencialRequestDto();
    req.setNumeroDocumentoEstudiante("76543210");
    req.setNumeroDocumentoApoderado("76543210");

    var ex = assertThrows(BusinessException.class, () -> service.registrar(req));
    assertTrue(ex.getMessage().contains("igual"));

    var exPago = assertThrows(BusinessException.class, () -> service.iniciarPagoEnLinea(req));
    assertTrue(exPago.getMessage().contains("igual"));
  }
}

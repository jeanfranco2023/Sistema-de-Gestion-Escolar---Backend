package com.colegio.shuji.shared;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.colegio.shuji.academico.infrastructure.repository.JpaAnioLectivoRepository;
import com.colegio.shuji.academico.infrastructure.repository.JpaSeccionRepository;
import com.colegio.shuji.matricula.infrastructure.entity.SolicitudMatriculaPublicaEntity;
import com.colegio.shuji.matricula.infrastructure.repository.JpaApoderadoRepository;
import com.colegio.shuji.matricula.infrastructure.repository.JpaDocumentoMatriculaVersionRepository;
import com.colegio.shuji.matricula.infrastructure.repository.JpaEstudianteApoderadoRepository;
import com.colegio.shuji.matricula.infrastructure.repository.JpaEstudianteRepository;
import com.colegio.shuji.matricula.infrastructure.repository.JpaMatriculaRepository;
import com.colegio.shuji.matricula.infrastructure.repository.JpaSolicitudMatriculaDocumentoRepository;
import com.colegio.shuji.matricula.infrastructure.repository.JpaSolicitudMatriculaPublicaRepository;
import com.colegio.shuji.matricula.infrastructure.service.SolicitudMatriculaPublicaService;
import com.colegio.shuji.matricula.application.port.out.GeminiDocumentoMatriculaPort;
import com.colegio.shuji.shared.application.port.out.AuditContextPort;
import com.colegio.shuji.shared.domain.exception.ResourceNotFoundException;
import com.colegio.shuji.shared.infrastructure.controller.exception.GlobalExceptionHandler;
import com.colegio.shuji.tesoreria.application.port.in.RegistrarCobroMatriculaUseCase;
import com.colegio.shuji.tesoreria.application.port.out.MercadoPagoPort;
import com.colegio.shuji.usuario.application.port.out.ExpedienteEmpleadoRepositoryPort;
import com.colegio.shuji.usuario.application.port.out.ExpedienteEmpleadoStoragePort;
import com.colegio.shuji.usuario.application.port.out.UserRepositoryPort;
import com.colegio.shuji.usuario.application.port.out.ValidadorDocumentoEmpleadoPort;
import com.colegio.shuji.usuario.application.service.ExpedienteEmpleadoService;
import com.colegio.shuji.matricula.domain.enums.EstadoSolicitudMatriculaPublica;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

class DefectosHttpStatusTest {

  @Test
  @DisplayName("D-02 - ConstraintViolationException (libreta id negativo) retorna HTTP 400 Bad Request")
  void constraintViolationRetorna400() {
    GlobalExceptionHandler handler = new GlobalExceptionHandler();
    @SuppressWarnings("unchecked")
    ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
    Path path = mock(Path.class);
    when(path.toString()).thenReturn("descargarLibretaPdf.matriculaId");
    when(violation.getPropertyPath()).thenReturn(path);
    when(violation.getMessage()).thenReturn("debe ser mayor que 0");

    var ex = new ConstraintViolationException(Set.of(violation));
    var req = new MockHttpServletRequest("GET", "/api/v1/evaluacion/libreta/-1/pdf");

    var resp = handler.handleConstraintViolationException(ex, req);
    assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
    assertEquals(400, resp.getBody().getStatus());
  }

  @Test
  @DisplayName("D-03 - Repetir darVistoBuenoAdmin cuando ya fue validado retorna HTTP 409 Conflict")
  void repetirVistoBuenoRetorna409Conflict() {
    JpaSolicitudMatriculaPublicaRepository solicitudes =
        mock(JpaSolicitudMatriculaPublicaRepository.class);
    SolicitudMatriculaPublicaService service =
        new SolicitudMatriculaPublicaService(
            solicitudes,
            mock(JpaSolicitudMatriculaDocumentoRepository.class),
            mock(JpaDocumentoMatriculaVersionRepository.class),
            mock(JpaAnioLectivoRepository.class),
            mock(JpaSeccionRepository.class),
            mock(JpaEstudianteRepository.class),
            mock(JpaApoderadoRepository.class),
            mock(JpaEstudianteApoderadoRepository.class),
            mock(JpaMatriculaRepository.class),
            mock(GeminiDocumentoMatriculaPort.class),
            mock(MercadoPagoPort.class),
            mock(RegistrarCobroMatriculaUseCase.class));

    UUID id = UUID.randomUUID();
    SolicitudMatriculaPublicaEntity entity = mock(SolicitudMatriculaPublicaEntity.class);
    when(entity.getEstado()).thenReturn(EstadoSolicitudMatriculaPublica.DOCUMENTOS_VALIDADOS);
    when(solicitudes.bloquearPorId(id)).thenReturn(Optional.of(entity));

    ResponseStatusException ex =
        assertThrows(
            ResponseStatusException.class, () -> service.darVistoBuenoAdmin(id, "Reintento", 1L));
    assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
  }

  @Test
  @DisplayName("D-05 - Listar documentos de usuario inexistente lanza ResourceNotFoundException (404)")
  void listarDocumentosUsuarioInexistenteLanza404() {
    UserRepositoryPort userRepo = mock(UserRepositoryPort.class);
    when(userRepo.findById(999999L)).thenReturn(Optional.empty());

    ExpedienteEmpleadoService service =
        new ExpedienteEmpleadoService(
            mock(ExpedienteEmpleadoRepositoryPort.class),
            mock(ExpedienteEmpleadoStoragePort.class),
            mock(ValidadorDocumentoEmpleadoPort.class),
            userRepo,
            mock(AuditContextPort.class),
            new ObjectMapper());

    assertThrows(ResourceNotFoundException.class, () -> service.listarDocumentos(999999L));
  }
}

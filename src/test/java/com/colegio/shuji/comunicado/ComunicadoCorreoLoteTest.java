package com.colegio.shuji.comunicado;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.colegio.shuji.academico.application.port.out.AnioLectivoRepositoryPort;
import com.colegio.shuji.academico.application.port.out.SeccionRepositoryPort;
import com.colegio.shuji.academico.domain.model.AnioLectivo;
import com.colegio.shuji.academico.domain.model.Seccion;
import com.colegio.shuji.comunicado.application.dto.in.EmitirComunicadoRequestDto;
import com.colegio.shuji.comunicado.application.dto.out.ComunicadoResponseDto;
import com.colegio.shuji.comunicado.application.mapper.ComunicadoMapper;
import com.colegio.shuji.comunicado.application.port.out.ComunicadoCorreoPort;
import com.colegio.shuji.comunicado.application.port.out.ComunicadoCorreoPort.ResultadoEnvioLote;
import com.colegio.shuji.comunicado.application.port.out.ComunicadoRepositoryPort;
import com.colegio.shuji.comunicado.application.port.out.DestinatarioRepositoryPort;
import com.colegio.shuji.comunicado.application.service.ComunicadoService;
import com.colegio.shuji.comunicado.domain.model.ComunicadoOficial;
import com.colegio.shuji.comunicado.infrastructure.adapter.ComunicadoCorreoAdapter;
import com.colegio.shuji.matricula.application.port.out.ApoderadoRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.EstudianteApoderadoRepositoryPort;
import com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort;
import com.colegio.shuji.matricula.domain.enums.EstadoMatricula;
import com.colegio.shuji.matricula.domain.model.Apoderado;
import com.colegio.shuji.matricula.domain.model.EstudianteApoderado;
import com.colegio.shuji.matricula.domain.model.Matricula;
import com.colegio.shuji.matricula.infrastructure.adapter.SeguimientoSolicitudCorreoAdapter;
import com.colegio.shuji.shared.application.port.out.ActorActualPort;
import com.colegio.shuji.usuario.infrastructure.adapter.SolicitudCambioCorreoAdapter;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

class ComunicadoCorreoLoteTest {

  @Test
  @DisplayName("RF36 - ComunicadoCorreoAdapter envía por lotes y tolera fallos individuales")
  void enviaEnLotesYToleraFallosIndividuales() {
    JavaMailSender mailSender = Mockito.mock(JavaMailSender.class);
    when(mailSender.createMimeMessage())
        .thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));
    doNothing()
        .doThrow(new MailSendException("SMTP error simulado"))
        .doNothing()
        .when(mailSender)
        .send(any(MimeMessage.class));

    ComunicadoCorreoAdapter adapter =
        new ComunicadoCorreoAdapter(
            mailSender, "smtp-user", "smtp-pass", "no-reply@shuji.test", 2);

    ResultadoEnvioLote resultado =
        adapter.enviarComunicadoEnLote(
            15L,
            "Reunión de padres",
            "Se convoca a reunión general el viernes a las 18:00.",
            List.of(
                "APODERADO1@test.pe",
                "apoderado1@test.pe", // duplicado
                "invalido",
                "   ",
                "apoderado2@test.pe",
                "apoderado3@test.pe"));

    assertTrue(resultado.smtpConfigurado());
    assertEquals(3, resultado.totalDestinatarios());
    assertEquals(2, resultado.enviados());
    assertEquals(1, resultado.fallidos());
    verify(mailSender, times(3)).send(any(MimeMessage.class));
  }

  @Test
  @DisplayName("RF36 - Degradación segura cuando SMTP no tiene credenciales o mailSender es null")
  void degradacionSeguraSinSmtp() {
    JavaMailSender mailSender = Mockito.mock(JavaMailSender.class);
    ComunicadoCorreoAdapter sinCredenciales =
        new ComunicadoCorreoAdapter(mailSender, "", "", "no-reply@shuji.test", 50);

    ResultadoEnvioLote res =
        sinCredenciales.enviarComunicadoEnLote(
            20L, "Aviso", "Contenido", List.of("a@test.pe", "b@test.pe"));

    assertFalse(res.smtpConfigurado());
    assertEquals(2, res.totalDestinatarios());
    assertEquals(0, res.enviados());
    assertEquals(0, res.fallidos());
    verifyNoInteractions(mailSender);

    ComunicadoCorreoAdapter sinBean =
        new ComunicadoCorreoAdapter(null, "user", "pass", "no-reply@shuji.test", 50);
    ResultadoEnvioLote resSinBean =
        sinBean.enviarComunicadoEnLote(21L, "Aviso", "Contenido", List.of("a@test.pe"));
    assertFalse(resSinBean.smtpConfigurado());
    assertEquals(0, resSinBean.enviados());
  }

  @Test
  @DisplayName("RF36 - ComunicadoService invoca envío de correo en lote tras publicar destinatarios")
  void comunicadoServiceEnviaCorreosEnLote() {
    ComunicadoMapper mapper = Mockito.mock(ComunicadoMapper.class);
    ComunicadoRepositoryPort comunicados = Mockito.mock(ComunicadoRepositoryPort.class);
    DestinatarioRepositoryPort destinatarios = Mockito.mock(DestinatarioRepositoryPort.class);
    ApoderadoRepositoryPort apoderados = Mockito.mock(ApoderadoRepositoryPort.class);
    EstudianteApoderadoRepositoryPort vinculos =
        Mockito.mock(EstudianteApoderadoRepositoryPort.class);
    MatriculaRepositoryPort matriculas = Mockito.mock(MatriculaRepositoryPort.class);
    SeccionRepositoryPort secciones = Mockito.mock(SeccionRepositoryPort.class);
    AnioLectivoRepositoryPort anios = Mockito.mock(AnioLectivoRepositoryPort.class);
    ActorActualPort actor = Mockito.mock(ActorActualPort.class);
    ComunicadoCorreoPort correoPort = Mockito.mock(ComunicadoCorreoPort.class);

    ComunicadoService service =
        new ComunicadoService(
            mapper,
            comunicados,
            destinatarios,
            apoderados,
            vinculos,
            matriculas,
            secciones,
            anios,
            actor);
    ReflectionTestUtils.setField(service, "correoPort", correoPort);

    EmitirComunicadoRequestDto req =
        new EmitirComunicadoRequestDto("Suspensión de clases", "Jornada docente", true, (short) 1, null, null);
    ComunicadoOficial dominio =
        ComunicadoOficial.builder()
            .titulo(req.titulo())
            .contenido(req.contenido())
            .requiereAcuse(true)
            .anioLectivoId((short) 1)
            .build();
    ComunicadoOficial guardado =
        ComunicadoOficial.builder()
            .id(99L)
            .titulo(req.titulo())
            .contenido(req.contenido())
            .requiereAcuse(true)
            .anioLectivoId((short) 1)
            .fechaPublicacion(OffsetDateTime.now())
            .build();

    when(anios.buscarPorId((short) 1)).thenReturn(Optional.of(AnioLectivo.builder().id((short) 1).build()));
    when(actor.usuarioId()).thenReturn(7L);
    when(mapper.toDomain(req)).thenReturn(dominio);
    when(comunicados.guardar(any())).thenReturn(guardado);
    when(matriculas.buscarPorAnioLectivoId((short) 1))
        .thenReturn(
            List.of(
                Matricula.builder()
                    .id(501L)
                    .estudianteId(100L)
                    .seccionId(10)
                    .estadoMatricula(EstadoMatricula.MATRICULADO)
                    .build()));
    when(secciones.buscarPorAnioLectivoId((short) 1))
        .thenReturn(List.of(Seccion.builder().id(10).anioLectivoId((short) 1).nivelId((short) 2).build()));
    when(vinculos.buscarPorEstudianteIds(List.of(100L)))
        .thenReturn(
            List.of(
                EstudianteApoderado.builder()
                    .estudianteId(100L)
                    .apoderadoId(300L)
                    .tieneCustodia(true)
                    .build()));
    when(apoderados.buscarPorIds(anyCollection()))
        .thenReturn(
            List.of(
                Apoderado.builder().id(300L).email("familia1@test.pe").build(),
                Apoderado.builder().id(301L).email("  ").build()));
    when(mapper.toResponse(guardado))
        .thenReturn(new ComunicadoResponseDto(99L, req.titulo(), req.contenido(), 7L, guardado.getFechaPublicacion(), true));

    ComunicadoResponseDto response = service.publicar(req);

    assertEquals(99L, response.id());
    verify(destinatarios).guardarLote(eq(99L), anyCollection());
    verify(correoPort)
        .enviarComunicadoEnLote(99L, "Suspensión de clases", "Jornada docente", List.of("familia1@test.pe"));
  }

  @Test
  @DisplayName("RF36 - Adaptadores de solicitudes y seguimiento degradan de forma segura sin SMTP y envían con mock")
  void adaptadoresSolicitudesYSeguimientoSmtp() {
    JavaMailSender mockSender = Mockito.mock(JavaMailSender.class);
    when(mockSender.createMimeMessage())
        .thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));

    SolicitudCambioCorreoAdapter cambioSinSmtp =
        new SolicitudCambioCorreoAdapter(mockSender, "", "", "http://localhost:4200", "");
    assertDoesNotThrow(
        () ->
            cambioSinSmtp.enviarNotificacionSolicitudCambio(
                "docente@shuji.test", "SC-1", "Cambio horario", "PENDIENTE", "Asunto", "Resumen"));
    verifyNoInteractions(mockSender);

    SolicitudCambioCorreoAdapter cambioConSmtp =
        new SolicitudCambioCorreoAdapter(
            mockSender, "smtp-user", "smtp-pass", "http://localhost:4200", "no-reply@shuji.test");
    cambioConSmtp.enviarNotificacionSolicitudCambio(
        "docente@shuji.test", "SC-1", "Cambio horario", "PENDIENTE", "Asunto", "Resumen");
    verify(mockSender, times(1)).send(any(MimeMessage.class));

    SeguimientoSolicitudCorreoAdapter segSinSmtp =
        new SeguimientoSolicitudCorreoAdapter(mockSender, "", "", "http://localhost:4200", "");
    assertDoesNotThrow(
        () -> segSinSmtp.enviarEnlaceSeguimiento("familia@test.pe", UUID.randomUUID(), "tok123"));
    verify(mockSender, times(1)).send(any(MimeMessage.class));

    SeguimientoSolicitudCorreoAdapter segConSmtp =
        new SeguimientoSolicitudCorreoAdapter(
            mockSender, "smtp-user", "smtp-pass", "http://localhost:4200", "no-reply@shuji.test");
    segConSmtp.enviarEnlaceSeguimiento("familia@test.pe", UUID.randomUUID(), "tok123");
    verify(mockSender, times(2)).send(any(MimeMessage.class));
  }
}

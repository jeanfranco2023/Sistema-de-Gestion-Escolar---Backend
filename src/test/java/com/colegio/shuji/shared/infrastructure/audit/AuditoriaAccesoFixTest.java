package com.colegio.shuji.shared.infrastructure.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.colegio.shuji.config.security.AuditoriaAccesoFilter;
import com.colegio.shuji.shared.application.port.out.ActorActualPort;
import com.colegio.shuji.usuario.application.dto.in.LoginRequestDto;
import com.colegio.shuji.usuario.application.port.in.CambiarPasswordInicialUseCase;
import com.colegio.shuji.usuario.application.port.in.LoginUseCase;
import com.colegio.shuji.usuario.application.port.in.LogoutUseCase;
import com.colegio.shuji.usuario.application.port.in.RefreshTokenUseCase;
import com.colegio.shuji.usuario.application.port.in.RegisterUserUseCase;
import com.colegio.shuji.usuario.domain.exception.InvalidCredentialsException;
import com.colegio.shuji.usuario.infrastructure.controller.rest.AuthController;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class AuditoriaAccesoFixTest {

  @Test
  void loginFallidoConservaUsuarioIntentadoEnLugarDeAnonimo() throws Exception {
    var repository = mock(AuditoriaAccesoRepository.class);
    var auditoriaService = new AuditoriaAccesoService(repository);
    var filter = new AuditoriaAccesoFilter(auditoriaService);

    var loginUseCase = mock(LoginUseCase.class);
    when(loginUseCase.login(any(), any(), any())).thenThrow(new InvalidCredentialsException());
    var authController = new AuthController(
        loginUseCase,
        mock(RegisterUserUseCase.class),
        mock(RefreshTokenUseCase.class),
        mock(CambiarPasswordInicialUseCase.class),
        mock(LogoutUseCase.class),
        mock(ActorActualPort.class));

    var req = new MockHttpServletRequest("POST", "/api/v1/auth/login");
    var res = new MockHttpServletResponse();

    assertThrows(InvalidCredentialsException.class, () ->
        filter.doFilter(req, res, (r, s) -> {
          ((MockHttpServletResponse) s).setStatus(401);
          authController.login(new LoginRequestDto("docente.fallido", "malaClave"), (MockHttpServletRequest) r);
        }));

    var captor = ArgumentCaptor.forClass(AuditoriaAccesoEntity.class);
    verify(repository, timeout(2000)).save(captor.capture());
    assertEquals("docente.fallido", captor.getValue().getUsuarioNombre());
    assertEquals("ANONIMO", captor.getValue().getRoles());
  }

  @Test
  @SuppressWarnings("unchecked")
  void listarConFiltrosNulosUsaSpecificationSinError500() {
    var repository = mock(AuditoriaAccesoRepository.class);
    var service = new AuditoriaAccesoService(repository);
    var pageable = PageRequest.of(0, 20);
    var esperado = new PageImpl<>(List.<AuditoriaAccesoEntity>of());
    when(repository.findAll(any(Specification.class), eq(pageable))).thenReturn(esperado);

    Page<AuditoriaAccesoEntity> res1 = service.listar(null, "GET", null, pageable);
    Page<AuditoriaAccesoEntity> res2 = service.listar("admin", null, null, pageable);

    assertEquals(0, res1.getTotalElements());
    assertEquals(0, res2.getTotalElements());
    verify(repository, org.mockito.Mockito.times(2)).findAll(any(Specification.class), eq(pageable));
  }
}

package com.colegio.shuji.matricula.infrastructure.controller.rest;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.colegio.shuji.matricula.application.dto.out.FichaIntegralResponseDto;
import com.colegio.shuji.matricula.application.port.in.ConsultarFichaIntegralUseCase;
import com.colegio.shuji.matricula.application.port.in.RegistrarFichaFamiliarUseCase;
import com.colegio.shuji.tesoreria.application.dto.out.EstadoCuentaEstudianteResponseDto;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.access.ExceptionTranslationFilter;
import org.springframework.security.web.authentication.Http403ForbiddenEntryPoint;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = FichaIntegralControllerRolesTest.ConfiguracionRoles.class)
class FichaIntegralControllerRolesTest {
  @Autowired private ApplicationContext context;
  @Autowired private ConsultarFichaIntegralUseCase ficha;
  private MockMvc mvc;

  @BeforeEach
  void configurar() {
    when(ficha.consultar(41L)).thenReturn(new FichaIntegralResponseDto(
        null, List.of(), List.of(), new EstadoCuentaEstudianteResponseDto(41L, List.of(), BigDecimal.ZERO)));
    mvc = MockMvcBuilders.standaloneSetup(context.getBean(EstudianteController.class))
        .addFilters(new ExceptionTranslationFilter(new Http403ForbiddenEntryPoint()))
        .build();
  }

  @Test
  @WithMockUser(roles = "SECRETARIA")
  void secretariaPuedeConsultarLaFichaIntegral() throws Exception {
    mvc.perform(get("/api/v1/estudiantes/41/ficha-integral"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.matriculas.length()").value(0))
        .andExpect(jsonPath("$.estadoCuenta.saldoTotal").value(0));
    verify(ficha).consultar(41L);
  }

  @Test
  @WithMockUser(roles = "DOCENTE")
  void docenteNoPuedeConsultarLaFichaIntegralInstitucional() throws Exception {
    mvc.perform(get("/api/v1/estudiantes/41/ficha-integral")).andExpect(status().isForbidden());
    verifyNoInteractions(ficha);
  }

  @Configuration
  @EnableMethodSecurity
  static class ConfiguracionRoles {
    @Bean RegistrarFichaFamiliarUseCase familias() { return mock(RegistrarFichaFamiliarUseCase.class); }
    @Bean ConsultarFichaIntegralUseCase ficha() { return mock(ConsultarFichaIntegralUseCase.class); }
    @Bean EstudianteController controller(
        RegistrarFichaFamiliarUseCase familias, ConsultarFichaIntegralUseCase ficha) {
      return new EstudianteController(familias, ficha);
    }
  }
}
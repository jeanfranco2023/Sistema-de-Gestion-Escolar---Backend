package com.colegio.shuji.matricula.infrastructure.controller.rest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.colegio.shuji.matricula.application.dto.out.MatriculaResponseDto;
import com.colegio.shuji.matricula.application.port.in.LiberarReservasVencidasUseCase;
import com.colegio.shuji.matricula.application.port.in.ProcesarMatriculaUseCase;
import com.colegio.shuji.matricula.domain.enums.EstadoMatricula;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.access.ExceptionTranslationFilter;
import org.springframework.security.web.authentication.Http403ForbiddenEntryPoint;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = MatriculaControllerRolesTest.ConfiguracionRoles.class)
class MatriculaControllerRolesTest {
  @Autowired private ApplicationContext context;
  @Autowired private ProcesarMatriculaUseCase matriculas;
  private MockMvc mvc;

  @BeforeEach
  void configurar() {
    reset(matriculas);
    when(matriculas.buscarExpedientes(any(), any(), any(), any(), any(), anyInt(), anyInt()))
        .thenReturn(List.of());
    mvc = MockMvcBuilders.standaloneSetup(context.getBean(MatriculaController.class))
        .addFilters(new ExceptionTranslationFilter(new Http403ForbiddenEntryPoint()))
        .build();
  }

  @Test
  @WithMockUser(roles = "SECRETARIA")
  void secretariaBuscaExpedientesConFiltros() throws Exception {
    mvc.perform(get("/api/v1/matriculas/buscar")
            .param("nombre", "Ana Torres").param("dni", "12345678")
            .param("estado", "MATRICULADO").param("anioLectivoId", "2027")
            .param("seccionId", "7"))
        .andExpect(status().isOk());
    verify(matriculas).buscarExpedientes(
        "Ana Torres", "12345678", EstadoMatricula.MATRICULADO, (short) 2027, 7, 0, 20);
  }

  @Test
  @WithMockUser(roles = "APODERADO")
  void apoderadoNoPuedeBuscarExpedientesInstitucionales() throws Exception {
    mvc.perform(get("/api/v1/matriculas/buscar")).andExpect(status().isForbidden());
  }

  @Test
  @WithMockUser(roles = "DIRECCION")
  void direccionPuedeCambiarEstadoDeMatricula() throws Exception {
    when(matriculas.cambiarEstado(any(), any())).thenReturn(mock(MatriculaResponseDto.class));
    mvc.perform(patch("/api/v1/matriculas/15/estado")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"estado\":\"RETIRADO\",\"motivo\":\"Retiro solicitado por apoderado\"}"))
        .andExpect(status().isOk());
    verify(matriculas).cambiarEstado(any(), any());
  }

  @Test
  @WithMockUser(roles = "APODERADO")
  void apoderadoNoPuedeCambiarEstadoDeMatricula() throws Exception {
    mvc.perform(patch("/api/v1/matriculas/15/estado")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"estado\":\"RETIRADO\",\"motivo\":\"Intento no autorizado\"}"))
        .andExpect(status().isForbidden());
  }

  @Configuration
  @EnableMethodSecurity
  static class ConfiguracionRoles {
    @Bean ProcesarMatriculaUseCase matriculas() { return mock(ProcesarMatriculaUseCase.class); }
    @Bean LiberarReservasVencidasUseCase reservas() { return mock(LiberarReservasVencidasUseCase.class); }
    @Bean com.colegio.shuji.matricula.infrastructure.service.MatriculaPresencialService presencial() {
      return mock(com.colegio.shuji.matricula.infrastructure.service.MatriculaPresencialService.class);
    }
    @Bean com.colegio.shuji.matricula.infrastructure.service.ConstanciaMatriculaService constancias() {
      return mock(com.colegio.shuji.matricula.infrastructure.service.ConstanciaMatriculaService.class);
    }
    @Bean MatriculaController controller(ProcesarMatriculaUseCase matriculas,
        LiberarReservasVencidasUseCase reservas,
        com.colegio.shuji.matricula.infrastructure.service.MatriculaPresencialService presencial,
        com.colegio.shuji.matricula.infrastructure.service.ConstanciaMatriculaService constancias) {
      return new MatriculaController(matriculas, reservas, presencial, constancias);
    }
  }
}

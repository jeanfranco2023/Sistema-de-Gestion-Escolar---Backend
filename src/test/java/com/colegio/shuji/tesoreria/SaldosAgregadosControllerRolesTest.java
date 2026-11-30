package com.colegio.shuji.tesoreria;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.colegio.shuji.tesoreria.application.dto.out.ResumenSaldosResponseDto;
import com.colegio.shuji.tesoreria.application.port.in.ConsultarSaldosAgregadosUseCase;
import com.colegio.shuji.tesoreria.application.port.in.GenerarCronogramaPensionesUseCase;
import com.colegio.shuji.tesoreria.application.port.in.ProcesarPagoPasarelaUseCase;
import com.colegio.shuji.tesoreria.application.port.in.RevertirPagoUseCase;
import com.colegio.shuji.tesoreria.application.service.TesoreriaService;
import com.colegio.shuji.tesoreria.infrastructure.adapter.ComprobanteMatriculaPdfAdapter;
import com.colegio.shuji.tesoreria.infrastructure.controller.rest.TesoreriaController;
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
@ContextConfiguration(classes = SaldosAgregadosControllerRolesTest.Config.class)
class SaldosAgregadosControllerRolesTest {
  @Autowired private ApplicationContext context;
  @Autowired private ConsultarSaldosAgregadosUseCase saldos;
  private MockMvc mvc;

  @BeforeEach
  void setUp() {
    reset(saldos);
    when(saldos.consultar(any(), any(), any())).thenReturn(new ResumenSaldosResponseDto(
        (short) 2026, null, null, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
        BigDecimal.ZERO, BigDecimal.ZERO, List.of()));
    mvc = MockMvcBuilders.standaloneSetup(context.getBean(TesoreriaController.class))
        .addFilters(new ExceptionTranslationFilter(new Http403ForbiddenEntryPoint()))
        .build();
  }

  @Test
  @WithMockUser(roles = "DIRECCION")
  void direccionPuedeConsultarResumenDeSaldos() throws Exception {
    mvc.perform(get("/api/v1/tesoreria/resumen-saldos").param("anioLectivoId", "2026"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.anioLectivoId").value(2026))
        .andExpect(jsonPath("$.saldoPendiente").value(0));
    verify(saldos).consultar((short) 2026, null, null);
  }

  @Test
  @WithMockUser(roles = "APODERADO")
  void apoderadoRecibe403() throws Exception {
    mvc.perform(get("/api/v1/tesoreria/resumen-saldos")).andExpect(status().isForbidden());
    verifyNoInteractions(saldos);
  }

  @Configuration
  @EnableMethodSecurity
  static class Config {
    @Bean GenerarCronogramaPensionesUseCase cronograma() { return mock(GenerarCronogramaPensionesUseCase.class); }
    @Bean ProcesarPagoPasarelaUseCase pagos() { return mock(ProcesarPagoPasarelaUseCase.class); }
    @Bean RevertirPagoUseCase reversiones() { return mock(RevertirPagoUseCase.class); }
    @Bean ConsultarSaldosAgregadosUseCase saldos() { return mock(ConsultarSaldosAgregadosUseCase.class); }
    @Bean TesoreriaService extraordinarios() { return mock(TesoreriaService.class); }
    @Bean ComprobanteMatriculaPdfAdapter pdf() { return mock(ComprobanteMatriculaPdfAdapter.class); }
    @Bean TesoreriaController controller(
        GenerarCronogramaPensionesUseCase cronograma,
        ProcesarPagoPasarelaUseCase pagos,
        RevertirPagoUseCase reversiones,
        ConsultarSaldosAgregadosUseCase saldos,
        TesoreriaService extraordinarios,
        ComprobanteMatriculaPdfAdapter pdf) {
      return new TesoreriaController(cronograma, pagos, reversiones, saldos, extraordinarios, pdf);
    }
  }
}
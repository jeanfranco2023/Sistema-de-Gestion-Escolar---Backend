package com.colegio.shuji.tesoreria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.colegio.shuji.tesoreria.application.dto.out.ResumenSaldosResponseDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {
    "spring.flyway.schemas=public",
    "spring.flyway.default-schema=public",
    "spring.flyway.create-schemas=false",
    "spring.flyway.locations=classpath:db/migration",
    "spring.jpa.properties.hibernate.default_schema=public",
    "spring.jpa.hibernate.ddl-auto=validate",
    "integraciones.reniec.url=",
    "integraciones.reniec.fallback-publico-habilitado=false",
    "app.matricula-publica.reserva-limpieza-ms=86400000",
    "app.tesoreria.mora.cron=0 0 0 1 1 *"
})
@AutoConfigureMockMvc
@Transactional(readOnly = true)
@EnabledIfEnvironmentVariable(named = "RUN_MUTATING_POSTGRES_TESTS", matches = "true")
class TesoreriaSaldosPostgresTest {
  @Autowired private JdbcTemplate jdbc;
  @Autowired private MockMvc mvc;
  @Autowired private ObjectMapper objectMapper;

  @DynamicPropertySource
  static void configurarBase(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", () -> System.getenv().getOrDefault(
        "TEST_DB_URL", "jdbc:postgresql://127.0.0.1:55439/shuji_audit"));
    registry.add("spring.datasource.username", () -> System.getenv().getOrDefault(
        "TEST_DB_USERNAME", "postgres"));
    registry.add("spring.datasource.password", () -> System.getenv().getOrDefault(
        "TEST_DB_PASSWORD", ""));
  }

  @Test
  @WithMockUser(roles = "DIRECCION")
  void conciliaRecaudacionYSaldosAgrupadosConConsultasSql() throws Exception {
    Short anioId = jdbc.queryForObject(
        "select id from anios_lectivos where anio = 2026", Short.class);
    assertNotNull(anioId, "La base aislada debe contener el año lectivo 2026.");

    Map<String, Object> sql = jdbc.queryForMap("""
        select count(o.id) as obligaciones,
          coalesce(sum(o.monto_base), 0) as monto_base,
          coalesce(sum(o.monto_mora), 0) as monto_mora,
          coalesce(sum(o.monto_descuento), 0) as monto_descuento,
          coalesce(sum(o.total_pagado), 0) as recaudado,
          coalesce(sum(case when o.estado = 'CANCELADO_POR_TRASLADO'
                            then 0 else o.saldo_pendiente end), 0) as saldo
        from obligaciones_pago o
        join matriculas m on m.id = o.matricula_id
        where m.anio_lectivo_id = ?
        """, anioId);
    Integer gruposSql = jdbc.queryForObject("""
        select count(*) from (
          select m.anio_lectivo_id, s.nivel_id, nivel.nombre_nivel, s.grado_id, grado.nombre_grado,
                 m.seccion_id, s.letra, o.concepto_id, concepto.nombre_concepto
          from obligaciones_pago o
          join matriculas m on m.id = o.matricula_id
          left join secciones s on s.id = m.seccion_id
            and s.anio_lectivo_id = m.anio_lectivo_id
          left join niveles nivel on nivel.id = s.nivel_id
          left join grados grado on grado.id = s.grado_id and grado.nivel_id = s.nivel_id
          left join conceptos_cobro concepto
            on concepto.id = o.concepto_id and concepto.tipo_concepto = o.tipo_concepto
          where m.anio_lectivo_id = ?
          group by m.anio_lectivo_id, s.nivel_id, nivel.nombre_nivel, s.grado_id, grado.nombre_grado,
                   m.seccion_id, s.letra, o.concepto_id, concepto.nombre_concepto
        ) grupos
        """, Integer.class, anioId);

    var result = mvc.perform(get("/api/v1/tesoreria/resumen-saldos")
            .param("anioLectivoId", anioId.toString()))
        .andExpect(status().isOk())
        .andReturn();
    var respuesta = objectMapper.readValue(
        result.getResponse().getContentAsByteArray(), ResumenSaldosResponseDto.class);

    assertEquals(((Number) sql.get("obligaciones")).longValue(), respuesta.cantidadObligaciones());
    assertEquals(new BigDecimal(sql.get("monto_base").toString()), respuesta.montoBase());
    assertEquals(new BigDecimal(sql.get("monto_mora").toString()), respuesta.montoMora());
    assertEquals(new BigDecimal(sql.get("monto_descuento").toString()), respuesta.montoDescuento());
    assertEquals(new BigDecimal(sql.get("recaudado").toString()), respuesta.recaudadoAcumulado());
    assertEquals(new BigDecimal(sql.get("saldo").toString()), respuesta.saldoPendiente());
    assertEquals(gruposSql, respuesta.grupos().size());
  }
}
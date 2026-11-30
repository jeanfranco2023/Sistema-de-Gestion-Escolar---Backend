package com.colegio.shuji.shared.infrastructure.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {
    "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:55439/shuji_audit}",
    "spring.datasource.username=${TEST_DB_USERNAME:postgres}",
    "spring.datasource.password=${TEST_DB_PASSWORD:}",
    "spring.flyway.schemas=${TEST_DB_SCHEMA:public}",
    "spring.flyway.default-schema=${TEST_DB_SCHEMA:public}",
    "spring.flyway.create-schemas=false",
    "spring.flyway.locations=${TEST_DB_FLYWAY_LOCATIONS:classpath:db/migration}",
    "spring.jpa.properties.hibernate.default_schema=${TEST_DB_SCHEMA:public}",
    "spring.jpa.hibernate.ddl-auto=validate",
    "integraciones.reniec.url=",
    "integraciones.reniec.fallback-publico-habilitado=false"
})
@Transactional(readOnly = true)
@EnabledIfEnvironmentVariable(named = "RUN_MUTATING_POSTGRES_TESTS", matches = "true")
class DashboardMetricasPostgresTest {
  private static final ZoneId LIMA = ZoneId.of("America/Lima");

  @Autowired private DashboardController dashboard;
  @Autowired private JdbcTemplate jdbc;

  private record PeriodoDato(short id, short numero, LocalDate inicio, LocalDate fin,
      boolean cerrado, boolean activo) {}

  @Test
  @WithMockUser(roles = "DIRECCION")
  void conciliaIndicadoresDeDashboardConConsultasSqlDeSoloLectura() {
    LocalDate hoy = LocalDate.now(LIMA);
    short anio = (short) hoy.getYear();
    Short anioId = jdbc.queryForObject(
        "select id from anios_lectivos where anio = ?", Short.class, anio);
    assertNotNull(anioId, "La copia debe incluir el año lectivo actual para medir el dashboard.");

    List<PeriodoDato> periodos = jdbc.query("""
        select id, numero_periodo, fecha_inicio, fecha_fin, cerrado, activo
        from periodos_academicos where anio_lectivo_id = ? order by numero_periodo, id
        """, (rs, row) -> new PeriodoDato(rs.getShort("id"), rs.getShort("numero_periodo"),
        rs.getObject("fecha_inicio", LocalDate.class), rs.getObject("fecha_fin", LocalDate.class),
        rs.getBoolean("cerrado"), rs.getBoolean("activo")), anioId);
    PeriodoDato periodo = seleccionarPeriodo(periodos, hoy);
    assertNotNull(periodo, "La copia debe incluir un periodo para reconciliar asistencia y desempeño.");

    Map<String, Object> sqlDesempeno = jdbc.queryForMap(SQL_DESEMPENO, periodo.id(), anioId);
    Map<String, Object> sqlAsistencia = jdbc.queryForMap(SQL_ASISTENCIA,
        anioId, periodo.inicio(), periodo.fin());
    Map<String, Object> sqlResumen = jdbc.queryForMap(SQL_RESUMEN_ASISTENCIA, hoy);
    Map<String, Object> sqlVacantes = jdbc.queryForMap(SQL_VACANTES, anioId, anioId);

    LocalDate primerDiaMes = hoy.withDayOfMonth(1);
    OffsetDateTime desde = primerDiaMes.atStartOfDay(LIMA).toOffsetDateTime();
    OffsetDateTime hasta = primerDiaMes.plusMonths(1).atStartOfDay(LIMA).toOffsetDateTime();
    BigDecimal recaudacionSql = jdbc.queryForObject("""
        select coalesce(sum(monto_pagado), 0) from pagos_transacciones
        where estado_pago = 'APROBADO' and fecha_pago >= ? and fecha_pago < ?
        """, BigDecimal.class, desde, hasta);
    Long riesgoSql = jdbc.queryForObject("""
        select count(distinct matricula_id) from calificaciones_cneb
        where anio_lectivo_id = ? and periodo_academico_id = ? and calificacion_cualitativa = 'C'
        """, Long.class, anioId, periodo.id());
    Long matriculadosResumenSql = jdbc.queryForObject("""
        select count(*) from matriculas where anio_lectivo_id = ? and estado_matricula = 'MATRICULADO'
        """, Long.class, anioId);

    long indicadorInicio = System.nanoTime();
    var indicadores = dashboard.indicadores((long) anioId, (long) periodo.id(), null, null, null);
    double indicadoresFrioMs = milisegundos(System.nanoTime() - indicadorInicio);
    List<Double> indicadoresCalientes = new ArrayList<>();
    for (int i = 0; i < 9; i++) {
      indicadorInicio = System.nanoTime();
      dashboard.indicadores((long) anioId, (long) periodo.id(), null, null, null);
      indicadoresCalientes.add(milisegundos(System.nanoTime() - indicadorInicio));
    }

    Authentication direccion = SecurityContextHolder.getContext().getAuthentication();
    long resumenInicio = System.nanoTime();
    var resumen = dashboard.resumen(direccion);
    double resumenFrioMs = milisegundos(System.nanoTime() - resumenInicio);
    List<Double> resumenCaliente = new ArrayList<>();
    for (int i = 0; i < 9; i++) {
      resumenInicio = System.nanoTime();
      dashboard.resumen(direccion);
      resumenCaliente.add(milisegundos(System.nanoTime() - resumenInicio));
    }

    assertEquals(num(sqlDesempeno, "matriculados"), indicadores.desempeno().totalMatriculados());
    assertEquals(num(sqlDesempeno, "evaluados"), indicadores.desempeno().totalEvaluados());
    assertEquals(num(sqlDesempeno, "destacados"), indicadores.desempeno().destacados());
    assertEquals(num(sqlDesempeno, "logro_esperado"), indicadores.desempeno().logroEsperado());
    assertEquals(num(sqlDesempeno, "en_proceso"), indicadores.desempeno().enProceso());
    assertEquals(num(sqlDesempeno, "requieren"), indicadores.desempeno().requierenAcompanamiento());
    assertEquals(num(sqlDesempeno, "sin_evaluacion"), indicadores.desempeno().sinEvaluacion());
    assertEquals(num(sqlDesempeno, "evaluados"), indicadores.cobertura().evaluados());
    assertEquals(num(sqlDesempeno, "matriculados"), indicadores.cobertura().matriculados());
    assertEquals(num(sqlDesempeno, "sin_evaluacion"), indicadores.cobertura().sinEvaluacion());
    assertEquals(num(sqlDesempeno, "porcentaje_cobertura"),
        indicadores.cobertura().porcentajeCobertura(), 0.0001);

    assertEquals(num(sqlAsistencia, "presentes"), indicadores.asistenciaCupos().presentes());
    assertEquals(num(sqlAsistencia, "tardanzas"), indicadores.asistenciaCupos().tardanzas());
    assertEquals(num(sqlAsistencia, "faltas_justificadas"),
        indicadores.asistenciaCupos().faltasJustificadas());
    assertEquals(num(sqlAsistencia, "faltas_injustificadas"),
        indicadores.asistenciaCupos().faltasInjustificadas());
    assertEquals(num(sqlAsistencia, "inasistencias"), indicadores.asistenciaCupos().inasistencias());
    assertEquals(num(sqlVacantes, "vacantes"), indicadores.asistenciaCupos().totalVacantesAlcance());

    assertEquals(anio, resumen.anio());
    assertEquals(matriculadosResumenSql.longValue(), resumen.totalEstudiantes());
    long registrosHoy = num(sqlResumen, "total");
    long asistenciasHoy = num(sqlResumen, "asistencias");
    int porcentajeHoy = registrosHoy == 0 ? 0 : (int) Math.round(100.0 * asistenciasHoy / registrosHoy);
    assertEquals(porcentajeHoy, resumen.asistenciaHoy());
    assertEquals(recaudacionSql.compareTo(resumen.recaudacionMes()), 0);
    assertEquals(riesgoSql.longValue(), resumen.alumnosRiesgo());

    System.out.printf(Locale.ROOT,
        "A5_SQL_MATCH year=%d period=%d matriculas=%d evaluados=%d cobertura=%.1f "
            + "AD=%d A=%d B=%d C=%d sinEvaluacion=%d asistencia=%d/%d faltas=%d vacantes=%d "
            + "recaudacionMes=%s riesgo=%d asistenciaHoy=%d%%%n",
        anio, periodo.numero(), indicadores.cobertura().matriculados(),
        indicadores.cobertura().evaluados(), indicadores.cobertura().porcentajeCobertura(),
        indicadores.desempeno().destacados(), indicadores.desempeno().logroEsperado(),
        indicadores.desempeno().enProceso(), indicadores.desempeno().requierenAcompanamiento(),
        indicadores.cobertura().sinEvaluacion(), indicadores.asistenciaCupos().presentes()
            + indicadores.asistenciaCupos().tardanzas(),
        indicadores.asistenciaCupos().presentes() + indicadores.asistenciaCupos().tardanzas()
            + indicadores.asistenciaCupos().inasistencias(),
        indicadores.asistenciaCupos().inasistencias(), indicadores.asistenciaCupos().totalVacantesAlcance(),
        resumen.recaudacionMes(), resumen.alumnosRiesgo(), resumen.asistenciaHoy());
    System.out.printf(Locale.ROOT,
        "A5_TIMING endpoint=dashboard/indicadores methodInvocation n=10 cold_ms=%.3f warm_n=9 "
            + "warm_p50_ms=%.3f warm_p95_ms=%.3f warm_max_ms=%.3f%n",
        indicadoresFrioMs, percentile(indicadoresCalientes, 0.50),
        percentile(indicadoresCalientes, 0.95), indicadoresCalientes.stream().mapToDouble(Double::doubleValue).max().orElse(0));
    System.out.printf(Locale.ROOT,
        "A5_TIMING endpoint=dashboard/resumen methodInvocation n=10 cold_ms=%.3f warm_n=9 "
            + "warm_p50_ms=%.3f warm_p95_ms=%.3f warm_max_ms=%.3f%n",
        resumenFrioMs, percentile(resumenCaliente, 0.50), percentile(resumenCaliente, 0.95),
        resumenCaliente.stream().mapToDouble(Double::doubleValue).max().orElse(0));
  }

  private static PeriodoDato seleccionarPeriodo(List<PeriodoDato> periodos, LocalDate hoy) {
    if (periodos.isEmpty()) return null;
    List<PeriodoDato> vigentes = periodos.stream()
        .filter(p -> !p.cerrado() && p.activo())
        .toList();
    return vigentes.stream()
        .filter(p -> !hoy.isBefore(p.inicio()) && !hoy.isAfter(p.fin()))
        .findFirst()
        .orElseGet(() -> vigentes.stream()
            .filter(p -> !hoy.isBefore(p.inicio()))
            .reduce((primero, siguiente) -> siguiente)
            .orElseGet(() -> vigentes.stream().findFirst().orElse(periodos.get(periodos.size() - 1))));
  }

  private static long num(Map<String, Object> row, String key) {
    return ((Number) row.get(key)).longValue();
  }

  private static double milisegundos(long nanos) {
    return nanos / 1_000_000.0;
  }

  private static double percentile(List<Double> values, double percentile) {
    List<Double> sorted = values.stream().sorted(Comparator.naturalOrder()).toList();
    int index = Math.max(0, (int) Math.ceil(percentile * sorted.size()) - 1);
    return sorted.get(index);
  }

  private static final String SQL_DESEMPENO = """
      with ponderacion as (
        select m.id,
          count(c.calificacion_cualitativa) as evaluaciones,
          bool_or(c.calificacion_cualitativa = 'C') as tiene_c,
          avg(case c.calificacion_cualitativa
            when 'AD' then 4.0 when 'A' then 3.0 when 'B' then 2.0 when 'C' then 1.0 end) as promedio
        from matriculas m
        join secciones s on s.id = m.seccion_id and s.anio_lectivo_id = m.anio_lectivo_id
        left join calificaciones_cneb c on c.matricula_id = m.id
          and c.anio_lectivo_id = m.anio_lectivo_id and c.periodo_academico_id = ?
        where m.anio_lectivo_id = ? and m.estado_matricula = 'MATRICULADO'
        group by m.id
      ), clasificado as (
        select case
          when evaluaciones = 0 then 'SIN_EVALUACION'
          when tiene_c and promedio < 2.5 then 'C'
          when promedio >= 3.5 then 'AD'
          when promedio >= 2.5 then 'A'
          when promedio >= 1.5 then 'B'
          else 'C'
        end as nivel
        from ponderacion
      )
      select
        count(*) filter (where nivel = 'AD') as destacados,
        count(*) filter (where nivel = 'A') as logro_esperado,
        count(*) filter (where nivel = 'B') as en_proceso,
        count(*) filter (where nivel = 'C') as requieren,
        count(*) filter (where nivel <> 'SIN_EVALUACION') as evaluados,
        count(*) filter (where nivel = 'SIN_EVALUACION') as sin_evaluacion,
        count(*) as matriculados,
        case when count(*) = 0 then 0.0
          else round((count(*) filter (where nivel <> 'SIN_EVALUACION')) * 1000.0 / count(*)) / 10.0
        end as porcentaje_cobertura
      from clasificado
      """;

  private static final String SQL_ASISTENCIA = """
      select
        count(*) filter (where a.estado = 'PRESENTE') as presentes,
        count(*) filter (where a.estado = 'TARDANZA') as tardanzas,
        count(*) filter (where a.estado = 'FALTA_JUSTIFICADA') as faltas_justificadas,
        count(*) filter (where a.estado = 'FALTA_INJUSTIFICADA') as faltas_injustificadas,
        count(*) filter (where a.estado in ('FALTA_JUSTIFICADA', 'FALTA_INJUSTIFICADA')) as inasistencias
      from asistencias_aula a
      join matriculas m on m.id = a.matricula_id
      where m.anio_lectivo_id = ? and m.estado_matricula = 'MATRICULADO'
        and a.fecha_sesion >= ? and a.fecha_sesion <= ?
      """;

  private static final String SQL_RESUMEN_ASISTENCIA = """
      select count(*) as total,
        count(*) filter (where estado in ('PRESENTE', 'TARDANZA')) as asistencias
      from asistencias_aula where fecha_sesion = ?
      """;

  private static final String SQL_VACANTES = """
      with activos as (
        select seccion_id, count(*) as matriculados from matriculas
        where anio_lectivo_id = ? and estado_matricula = 'MATRICULADO' and seccion_id is not null
        group by seccion_id
      )
      select coalesce(sum(greatest(0,
        coalesce(s.cupo_maximo, 0) - greatest(coalesce(s.vacantes_ocupadas::integer, coalesce(a.matriculados, 0)::integer),
        coalesce(a.matriculados, 0)::integer))), 0) as vacantes
      from secciones s left join activos a on a.seccion_id = s.id
      where s.anio_lectivo_id = ?
      """;
}
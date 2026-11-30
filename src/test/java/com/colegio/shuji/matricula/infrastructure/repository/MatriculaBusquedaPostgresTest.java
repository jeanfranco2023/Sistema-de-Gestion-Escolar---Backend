package com.colegio.shuji.matricula.infrastructure.repository;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort.ExpedienteBusqueda;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestConstructor;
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
class MatriculaBusquedaPostgresTest {
  @Autowired private JpaMatriculaRepository matriculas;

  @Test
  void filtraExpedientePorNombreDniEstadoAnioYSeccionEnPostgres() {
    var candidatos = matriculas.buscarExpedientes(
        null, null, null, null, null, PageRequest.of(0, 200)).getContent();
    ExpedienteBusqueda candidato = candidatos.stream()
        .filter(f -> f.seccionId() != null && f.numeroDocumento() != null)
        .findFirst().orElseThrow();
    String nombreCompleto = candidato.nombres() + " " + candidato.apellidoPaterno()
        + " " + candidato.apellidoMaterno();

    var resultado = matriculas.buscarExpedientes(
        nombreCompleto, candidato.numeroDocumento(), candidato.estadoMatricula(),
        candidato.anioLectivoId(), candidato.seccionId(), PageRequest.of(0, 10));

    assertTrue(resultado.getContent().stream()
        .anyMatch(f -> f.matriculaId().equals(candidato.matriculaId())));
  }
}

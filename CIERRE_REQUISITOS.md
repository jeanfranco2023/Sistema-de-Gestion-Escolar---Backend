# Cierre de Requisitos — Backend (`Sistema-de-Gestion-Escolar---Backend`)

- **Rama activa:** `feat/cierre-requisitos-20261129` (basada en `main` commit `6f712d4`)
- **Fecha:** 29/11/2026
- **Migraciones nuevas añadidas:** `V66__password_expiracion_usuarios.sql`, `V67__tokens_recuperacion_password.sql` (`V1`–`V65` intactas).

---

## 1. Tabla Resumen de Tareas y Requisitos

| ID | Requisito | Estado | Archivos tocados | Pruebas añadidas / verificadas | Cómo verificarlo manualmente |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **T1** | **RF28** Mora y descuento | **Hecho** | `PoliticaMoraDescuento.java`, `ObligacionPago.java`, `ObligacionRepositoryPort.java`, `JpaObligacionRepository.java`, `ObligacionRepositoryAdapter.java`, `TesoreriaService.java`, `ActualizacionMoraDescuentoJob.java`, `ComprobanteMatriculaPdfDto.java`, `ComprobanteMatriculaPdfAdapter.java`, `application.yml` | `TesoreriaMoraDescuentoTest.java` (4 pruebas) + suites de Tesorería (19/19) | `GET /api/v1/tesoreria/matriculas/{id}/estado-cuenta` y `GET /api/v1/tesoreria/apoderado/obligaciones` con pensión vencida (`montoMora > 0`) y cuota anticipada (`montoDescuento > 0`); repetir consulta y comprobar idempotencia y desglose en PDF. |
| **T2** | **RF33** Caducidad de contraseña a 90 días | **Hecho** | `V66__password_expiracion_usuarios.sql`, `Usuario.java`, `UsuarioEntity.java`, `UserMapper.java`, `AuthResponseDto.java`, `AuthService.java`, `AuthController.java`, `JwtAuthenticationFilter.java`, `application.yml` | `PasswordExpiracionTest.java` + `JwtAuthenticationFilterTest` (8/8) | Simular `fecha_ultimo_cambio_password = NOW() - INTERVAL '91 days'` en BD → login devuelve `passwordExpirada=true` y endpoints protegidos devuelven `403 PASSWORD_CHANGE_REQUIRED`; tras `POST /api/v1/auth/cambiar-password-inicial`, reinicia el plazo. Con 89 días accede normal. |
| **T3** | **RF24** Ruta de morosos y cobro masivo | **Hecho** | `MorosoResponseDto.java`, `PaginaMorososResponseDto.java`, `TesoreriaService.java`, `TesoreriaController.java` | `TesoreriaMorososYMasivoTest.java` + `EndpointAuthorizationTest` (10/10) | `GET /api/v1/tesoreria/morosos?anioLectivoId=...&page=0&size=20` con rol `ADMINISTRADOR`/`DIRECCION`/`SECRETARIA` → `200`; con `APODERADO` o `DOCENTE` → `403`. `POST /api/v1/tesoreria/obligaciones/masivo` genera cargos sin duplicar en reintento. |
| **T5** | **RNF08** Recuperación automática (Docker/Render) | **Parcial** *(sin daemon Docker local)* | `Dockerfile`, `docker-compose.yml`, `render.yaml` | Validación estructural de configuración (Docker Desktop no está iniciado en el host Windows) | En host con Docker: `docker compose up -d --build`, matar proceso Java o reiniciar contenedor (`docker exec ... pkill -9 java`) y comprobar con `curl -fsS http://localhost:8080/actuator/health/readiness` que recupera `200 UP` en ~20–35 s (medir en despliegue real). |
| **T6** | **RF32** Recuperación de cuenta | **Hecho** | `V67__tokens_recuperacion_password.sql`, `TokenRecuperacionPassword.java`, `TokenRecuperacionPasswordEntity.java`, `JpaTokenRecuperacionPasswordRepository.java`, `TokenRecuperacionPasswordRepositoryPort.java`, `TokenRecuperacionPasswordRepositoryAdapter.java`, `RecuperacionPasswordCorreoPort.java`, `RecuperacionPasswordCorreoAdapter.java`, `SolicitarRecuperacionRequestDto.java`, `RestablecerPasswordRequestDto.java`, `RecuperacionPasswordService.java`, `AuthController.java`, `application.yml` | `RecuperacionPasswordTest.java` + `EndpointAuthorizationTest` (6/6) | `POST /api/v1/auth/recuperar-password/solicitar` devuelve `200` genérico sin revelar existencia (en dev sin SMTP, enlace solo en log DEBUG); `POST /api/v1/auth/recuperar-password/restablecer` acepta token una sola vez y rechaza tokens expirados o reutilizados. |
| **T7** | **RF36** Correo por lotes en comunicados y solicitudes | **Hecho** | `ComunicadoCorreoPort.java`, `ComunicadoCorreoAdapter.java`, `ComunicadoService.java`, `SolicitudCambioCorreoAdapter.java`, `SeguimientoSolicitudCorreoAdapter.java`, `application.yml` | `ComunicadoCorreoLoteTest.java` (4/4 con `JavaMailSender` mockeado) | Publicar comunicado (`POST /api/v1/comunicados`) con `SMTP_USERNAME`/`SMTP_PASSWORD` vacíos → publica en bandeja y registra advertencia segura en log; con credenciales SMTP válidas envía en lotes de `app.comunicados.correo.lote-tamano`. |
| **T8** | **RF21 / RF27** Constancia PDF y comprobante apoderado | **Hecho** | `ConstanciaMatriculaPdfAdapter.java`, `ConstanciaMatriculaService.java`, `MatriculaController.java`, `ComprobanteMatriculaPdfAdapter.java`, `TesoreriaService.java`, `TesoreriaController.java`, `ComprobanteController.java` | `ConstanciaYComprobantePdfTest.java` + `EndpointAuthorizationTest` (6/6) | Con token de `APODERADO`, `GET /api/v1/matriculas/{id}/constancia`, `GET /api/v1/tesoreria/obligaciones/{id}/comprobante` y `GET /api/v1/comprobantes/{id}/pdf` devuelven `200 application/pdf` para su familia y `403` para otra familia. |
| **T9** | **RF20** Auditoría usuario intentado (D-07) y filtros nulos (D-04) | **Hecho** | `AuditoriaAccesoRepository.java`, `AuditoriaAccesoService.java`, `AuditoriaAccesoFilter.java`, `AuthController.java`, `.gitignore` | `AuditoriaAccesoFixTest.java`, `AuditoriaAccesoServiceTest.java`, `SecurityErrorDispatchTest.java` (7/7) | Intentar `POST /api/v1/auth/login` con clave errónea → fila en `auditoria_accesos` conserva el usuario intentado (no `ANONIMO`); `GET /api/v1/auditoria/accesos?desde=...` sin `usuario`/`resultado` devuelve `200`. |
| **T10** | **RF22** Flujo sandbox pasarela Mercado Pago | **Hecho** | `MercadoPagoSandboxFlujoCompletoTest.java` | `MercadoPagoSandboxFlujoCompletoTest.java` + `*MercadoPago*Test` (17/17 con mocks HTTP locales) | Crear preferencia (`POST /api/v1/tesoreria/mercadopago/preferencia`), simular webhook firmado HMAC (`POST /api/v1/pagos/webhook/mercadopago`) y verificar conciliación (`POST /api/v1/tesoreria/obligaciones/{id}/mercadopago/confirmar`) y flujo `ADELANTO-`. |
| **P3-1** | **D-01** Falla V60 en BD desde cero | **Parcial** *(script pre-V60)* | `src/main/resources/db/seed/bootstrap_catalogo_base_pre_v60.sql` | Diagnóstico verificado sobre `B49` + `V60`; no ejecutado contra Postgres vacío local porque Docker/PostgreSQL local no está levantado | En BD vacía nueva: aplicar hasta `V59`, ejecutar `bootstrap_catalogo_base_pre_v60.sql` (siembra `niveles` 1–3 y `areas_curriculares` 1..31 requeridas por `V60`) y continuar con `V60`–`V67`. No altera `V1`–`V65`. |
| **P3-2** | **D-02, D-03, D-05, D-06** Códigos HTTP 400/404/409 | **Hecho** | `GlobalExceptionHandler.java`, `SolicitudMatriculaPublicaService.java`, `ExpedienteEmpleadoService.java` | `DefectosHttpStatusTest.java` + `GlobalExceptionHandlerTest.java` (11/11) | `GET /api/v1/evaluacion/libreta/-1/pdf` → `400`; repetir `POST .../admin/{id}/dar-visto-bueno` → `409`; `GET /api/v1/usuarios/999999/documentos` → `404`; ruta inexistente → `404`. |
| **P3-3** | **D-08, D-09** Expedientes fuera de local y regla de descarga | **Hecho** | `SupabaseExpedienteEmpleadoStorageAdapter.java` (reemplaza `AlmacenamientoExpedienteNoConfiguradoAdapter.java`), `UsuarioController.java`, `application.yml` | `ExpedienteStorageYDescargaTest.java` + `UsuarioFase2Test.java` (corrige fallo base #6) + `EndpointAuthorizationTest` (29/29) | En perfil `render-test`/`prod` con `SUPABASE_URL` y `SUPABASE_SERVICE_ROLE_KEY`, subir y generar URL firmada en `POST/GET /api/v1/usuarios/{id}/documentos...`. Descarga firmada restringida a `DIRECCION`/`ADMINISTRADOR` (`SECRETARIA` recibe `403`). |
| **P3-4** | **D-10, DF-16, RNF03** Vacantes, registro público, RLS/HSTS | **Documentado** | Verificado sin cambios de esquema (`SecurityConfig.java`, `B49__esquema_consolidado.sql`, `JpaSeccionRepository.java`) | Verificado en suite general | HSTS activo en `SecurityConfig.java` (`maxAgeInSeconds(31536000)`, `includeSubDomains(true)`). Autorización controlada en backend RBAC; tablas sensibles nuevas (`solicitudes_cambio*`) usan RLS activo y el resto restringe acceso directo vía backend con `service_role`/PostgreSQL. |

---

## 2. SUPUESTOS (Reglas de Negocio y Valores por Defecto)

1. **RF28 — Reglas de Mora y Descuento (`application.yml` → `app.tesoreria.*`):**
   - `habilitada=true`, `solo-pensiones=true`: la mora diaria y el descuento por pronto pago aplican por defecto únicamente a conceptos `TipoConcepto.PENSION` (matrícula y cobros extraordinarios no acumulan mora ni pronto pago salvo cambio de configuración).
   - `tasa-diaria-porcentaje=0.5` (0.5 % por día de atraso sobre `montoBase`), `tope-porcentaje=20.0` (tope máximo del 20 % del `montoBase`), `dias-gracia=0`.
   - `descuento.habilitado=true`, `pronto-pago-dias-antes=5`, `pronto-pago-porcentaje=5.0` (5 % de descuento cuando se consulta/paga una pensión con >= 5 días de anticipación al vencimiento; el descuento se retira si la obligación entra en atraso o tiene mora).
   - Actualización al consultar estado de cuenta / obligaciones (`estadoCuenta`, `misObligaciones`, `obligacionesMatricula`) **y** mediante tarea diaria (`@Scheduled` cron `0 5 0 * * *`, zona `America/Lima`). El cálculo es idempotente: recalcula el monto exacto por fechas, no suma incrementalmente.
2. **RF33 — Caducidad de Contraseña (`app.security.password.expiracion-dias`):**
   - Valor por defecto: `90` días (`APP_PASSWORD_EXPIRACION_DIAS`).
   - La migración `V66` rellena `fecha_ultimo_cambio_password` de los usuarios existentes con `CURRENT_TIMESTAMP` para evitar bloqueos masivos al desplegar.
   - Si han transcurrido `> expiracionDias` desde `fecha_ultimo_cambio_password`, el login devuelve `passwordExpirada=true` y el filtro JWT bloquea endpoints distintos de cambio de clave/refresh/logout con HTTP `403 PASSWORD_CHANGE_REQUIRED`.
3. **RF32 — Tokens de Recuperación de Cuenta (`app.security.password-reset.*`):**
   - `expiracion-minutos=30` (`APP_PASSWORD_RESET_EXPIRACION_MINUTOS`) y `max-solicitudes-hora=5` (`APP_PASSWORD_RESET_MAX_SOLICITUDES_HORA`).
   - Los tokens se almacenan con hash SHA-256 en `tokens_recuperacion_password` (`V67`), son de un solo uso y no revelan si el correo existe. Sin SMTP configurado, el enlace se registra solo en nivel `DEBUG` para entorno de desarrollo.
4. **RF36 — Envío de Comunicados por Lote (`app.comunicados.correo.lote-tamano`):**
   - Tamaño de lote por defecto: `50` destinatarios (`APP_COMUNICADOS_CORREO_LOTE_TAMANO`).
   - Si faltan `SMTP_USERNAME`/`SMTP_PASSWORD`, los adaptadores de correo degradan de forma segura (no lanzan excepción ni bloquean la publicación o trámite).
5. **D-08 — Storage de Expedientes fuera de `local-docker`:**
   - Se utiliza el bucket privado de Supabase Storage configurado en `SUPABASE_EXPEDIENTES_BUCKET` (por defecto `expedientes-empleados`), consistente con el adaptador de justificaciones (`SupabaseJustificacionStorageAdapter`). Si faltan credenciales de Supabase, retorna `503` claro indicando las variables requeridas.
6. **D-09 — Regla de Descarga de Expedientes:**
   - Se alinea `UsuarioController.obtenerEnlaceDescargaDocumento` con su especificación ("Solo Dirección") y con la prueba de contrato `UsuarioFase2Test.descargaFirmadaRestringidaADireccion`: solo `DIRECCION` y `ADMINISTRADOR`.
7. **D-10 & DF-16:**
   - `vacantes_ocupadas` es mantenido por trigger de PostgreSQL en `B49` (`fn_actualizar_vacantes`) para estados `RESERVADA_TEMPORAL` y `MATRICULADO`; `JpaSeccionRepository.reservarVacante` no tiene invocadores Java activos, por lo que no hay doble conteo desde el servicio de asignación.
   - `DF-16`: el registro público de usuarios institucionales ya está deshabilitado (`AuthService` rechaza registro abierto y `POST /api/v1/usuarios` exige roles administrativos).

---

## 3. Resultado de la Suite de Pruebas (Antes y Después)

- **Línea base inicial (`main` `6f712d4`):**
  `Tests run: 392, Failures: 6, Errors: 2, Skipped: 20`
- **Resultado final (`feat/cierre-requisitos-20261129`):**
  `Tests run: 427, Failures: 5, Errors: 2, Skipped: 20`
  *(+35 pruebas nuevas ejecutándose y pasando; 0 regresiones; 1 fallo base resuelto por D-09).*

### Detalle de los 7 fallos/errores preexistentes restantes (requieren decisión del equipo o refactor mayor)

| Clase y Método | Tipo | Causa exacta | Recomendación / Decisión del equipo |
| :--- | :--- | :--- | :--- |
| `ArquitecturaTest.aplicacionNoImportaInfraestructuraYDominioNoImportaFrameworks:30` | Failure | `UsuarioService.java` importa `DocenteAreasJdbcAdapter` directamente en la capa de aplicación. | Extraer puerto `out` en `usuario/application/port/out/` en un refactor dedicado (no tocado para evitar riesgo de regresión). |
| `ArquitecturaTest.noExistenConsultasNativas:54` | Failure | `DocenteHabilitadoAdapter.java` contiene consultas SQL nativas restringidas por la regla AST de arquitectura. | Migrar consultas a JPQL/Criteria o permitir explícitamente el adaptador JDBC en `ArquitecturaTest`. |
| `ArquitecturaTest.serviciosSinComodinesNiSettersDeNegocio:43` | Failure | `TesoreriaService.java:114` llama al setter de entidad/dominio `concepto.setActivo(...)` en lugar de un método de dominio. | Reemplazar por método de comportamiento en `ConceptoCobro` (ej. `actualizarEstado(...)`). |
| `Fase3Y4Test.revocarRolBloqueaAutoRevocacionDireccion:436` | Failure | El test arma `SecurityContextHolder` con autoridades vacías (`List.of()`); el servicio valida permiso antes que la regla de negocio y lanza `AccessDeniedException` en vez de `ReglaNegocioException`. | Confirmar si el test debe incluir rol `DIRECCION` en el `Authentication` simulado o si el guard de RBAC va después. |
| `Fase3Y4Test.revocarRolBloqueaUltimoAdministrador:464` | Failure | Igual que el anterior: `Authentication` mock sin `GrantedAuthority` provoca `AccessDeniedException` antes de validar `ULTIMO_ADMINISTRADOR`. | Añadir `ROLE_DIRECCION` al mock del test si se mantiene el guard en el servicio. |
| `DominioCoberturaTest$AcademicoDomainTests.testAulaPrepararRegistro:143` | Error | `Aula.prepararRegistro()` exige capacidad entre `1` y `30`, mientras el test unitario antiguo construye un `Aula` con `capacidad = 35`. | Confirmar tope institucional de aula (30 vs >30) y ajustar el test o la regla de dominio. |
| `SolicitudMatriculaPublicaDocumentosTest.asignaSeccionDespuesDelPagoYCompletaLosEstados:393` | Error | `SolicitudMatriculaPublicaService.asignarSeccion` valida `anios.findById(2027)` y el mock de `JpaAnioLectivoRepository` en el test antiguo no está stubbeado (`409 CONFLICT "Año lectivo inexistente"`). | Agregar `when(anios.findById((short) 2027))` en el test cuando el equipo confirme el contrato de esa prueba heredada. |

---

## 4. Variables de Entorno Nuevas para Render (solo nombres)

> Ninguna variable es obligatoria para arrancar; todas cuentan con valor por defecto seguro o degradación controlada.

- `TESORERIA_MORA_HABILITADA` (default `true`)
- `TESORERIA_MORA_SOLO_PENSIONES` (default `true`)
- `TESORERIA_MORA_TASA_DIARIA` (default `0.5`)
- `TESORERIA_MORA_TOPE_PORCENTAJE` (default `20.0`)
- `TESORERIA_MORA_DIAS_GRACIA` (default `0`)
- `TESORERIA_MORA_CRON` (default `0 5 0 * * *`)
- `TESORERIA_DESCUENTO_HABILITADO` (default `true`)
- `TESORERIA_DESCUENTO_PRONTO_PAGO_DIAS` (default `5`)
- `TESORERIA_DESCUENTO_PRONTO_PAGO_PORCENTAJE` (default `5.0`)
- `APP_PASSWORD_EXPIRACION_DIAS` (default `90`)
- `APP_PASSWORD_RESET_EXPIRACION_MINUTOS` (default `30`)
- `APP_PASSWORD_RESET_MAX_SOLICITUDES_HORA` (default `5`)
- `APP_COMUNICADOS_CORREO_LOTE_TAMANO` (default `50`)
- `SUPABASE_EXPEDIENTES_BUCKET` (default `expedientes-empleados`)
- Recordatorio de existentes usadas en producción: `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_FROM`, `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`.

---

## 5. Riesgos para el Despliegue y Cómo Revertir

1. **Migraciones `V66` y `V67`:** Ambas son aditivas e idempotentes (`ADD COLUMN IF NOT EXISTS` / `CREATE TABLE IF NOT EXISTS`). `V66` inicializa a todos los usuarios existentes con la fecha actual, por lo que nadie queda bloqueado al desplegar.
   - *Rollback BD:* en caso extremo no rompe la app anterior porque son columnas/tablas toleradas; para revertir completamente en Postgres se puede eliminar el índice/tabla `tokens_recuperacion_password` y columna `fecha_ultimo_cambio_password` solo después de hacer rollback del código.
2. **Mora automática (`RF28`):** Al consultar estado de cuenta o a las 00:05 se actualizarán las cuotas de pensión vencidas existentes con mora hasta 20 %.
   - *Rollback inmediato sin código:* configurar `TESORERIA_MORA_HABILITADA=false` en Render.
3. **Storage de expedientes (`D-08`):** Si en Render falta `SUPABASE_SERVICE_ROLE_KEY`, los endpoints de carga/descarga firmada de expedientes devolverán `503` claro (sin caída del arranque).
4. **Revertir rama completa:** `git checkout main` (no se ha tocado ni fusionado `main`). En Render, redesplegar desde commit `6f712d4`.

---

## 6. Lista de Commits en `feat/cierre-requisitos-20261129`

- `3608298` — `feat(tesoreria): aplicar mora y descuento parametrizables e idempotentes (RF28)`
- `21e7a76` — `feat(auth): caducidad de contraseña parametrizable a 90 dias (RF33, V66)`
- `8e27663` — `feat(tesoreria): endpoint paginado de morosos y pruebas de cobro masivo (RF24)`
- `8477b9a` — `fix(infra): politica de reinicio, healthcheck liveness/readiness y ExitOnOutOfMemoryError (RNF08)`
- `cc068df` — `fix(auditoria): conservar usuario intentado en login fallido y corregir filtros nulos (RF20, D-04, D-07)`
- `2117ac6` — `test(auditoria): versionar AuditoriaAccesoFixTest (RF20)`
- `455d32b` — `feat(matricula,tesoreria): constancia de matricula PDF y descarga de comprobante para apoderado (RF21, RF27)`
- `026dcf4` — `feat(auth): recuperacion de cuenta con token de un solo uso y degradacion SMTP segura (RF32, V67)`
- `f63d1d8` — `feat(comunicados): envio de correos en lote y degradacion segura sin SMTP (RF36)`
- `b99494d` — `test(tesoreria): flujo sandbox preferencia, webhook y conciliacion (RF22)`
- `5cafc87` — `fix(api): codigos HTTP 400/404/409 en libreta, visto bueno y expedientes (D-02, D-03, D-05, D-06)`
- `b93229c` — `fix(usuarios): storage Supabase para expedientes y regla de descarga (D-08, D-09)`
- `f2108d4` — `docs(db): script bootstrap pre-V60 para inicializacion desde cero (D-01)`
- *(Pendiente de este último commit)* — `docs: agregar informe de cierre de requisitos`

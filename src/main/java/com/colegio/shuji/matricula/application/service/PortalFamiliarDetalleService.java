package com.colegio.shuji.matricula.application.service;

import com.colegio.shuji.asistencia.application.dto.out.SalidaEstudianteResponseDto;
import com.colegio.shuji.asistencia.application.service.SalidaEstudianteService;
import com.colegio.shuji.matricula.application.dto.out.DocentePortalResponseDto;
import com.colegio.shuji.matricula.application.dto.out.HorarioPortalResponseDto;
import com.colegio.shuji.matricula.application.dto.out.IncidenciaPortalResponseDto;
import com.colegio.shuji.matricula.application.port.out.AccesoFamiliarPort;
import com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort;
import com.colegio.shuji.matricula.domain.model.Matricula;
import com.colegio.shuji.matricula.infrastructure.adapter.HorarioEscolarPdfAdapter;
import com.colegio.shuji.shared.application.port.out.ActorActualPort;
import com.colegio.shuji.shared.domain.exception.ResourceNotFoundException;
import com.colegio.shuji.shared.infrastructure.mail.NotificacionCorreoRapidoService;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PortalFamiliarDetalleService {

  private final MatriculaRepositoryPort matriculas;
  private final AccesoFamiliarPort acceso;
  private final ActorActualPort actor;
  private final JdbcTemplate jdbcTemplate;
  private final SalidaEstudianteService salidasService;
  private final HorarioEscolarPdfAdapter horarioPdfAdapter;
  private final NotificacionCorreoRapidoService correoRapido;

  @Autowired
  public PortalFamiliarDetalleService(
      MatriculaRepositoryPort matriculas,
      AccesoFamiliarPort acceso,
      ActorActualPort actor,
      JdbcTemplate jdbcTemplate,
      SalidaEstudianteService salidasService,
      @Autowired(required = false) HorarioEscolarPdfAdapter horarioPdfAdapter,
      @Autowired(required = false) NotificacionCorreoRapidoService correoRapido) {
    this.matriculas = matriculas;
    this.acceso = acceso;
    this.actor = actor;
    this.jdbcTemplate = jdbcTemplate;
    this.salidasService = salidasService;
    this.horarioPdfAdapter =
        horarioPdfAdapter != null ? horarioPdfAdapter : new HorarioEscolarPdfAdapter();
    this.correoRapido = correoRapido;
  }

  private Matricula autorizarHijo(Long matriculaId) {
    Matricula matricula =
        matriculas
            .buscarPorId(matriculaId)
            .orElseThrow(() -> new ResourceNotFoundException("Matrícula no encontrada: " + matriculaId));
    boolean esGestion = actor.tieneRol("DIRECCION") || actor.tieneRol("ADMINISTRADOR");
    if (!esGestion && !acceso.tieneCustodia(matricula.getEstudianteId(), actor.usuarioId())) {
      throw new AccessDeniedException("La matrícula no corresponde a un estudiante bajo tu custodia.");
    }
    return matricula;
  }

  public List<HorarioPortalResponseDto> horarioHijo(Long matriculaId) {
    Matricula m = autorizarHijo(matriculaId);
    if (m.getSeccionId() == null || m.getAnioLectivoId() == null) {
      return List.of();
    }
    long seccionId = m.getSeccionId().longValue();
    long anioId = m.getAnioLectivoId().longValue();
    List<HorarioPortalResponseDto> filas = consultarHorarioSeccion(seccionId, anioId);
    if (!filas.isEmpty()) {
      return filas;
    }
    filas =
        resolverSeccionUniversalConHorario(seccionId)
            .map(ref -> consultarHorarioSeccion(ref[0], ref[1]))
            .orElse(List.of());
    if (!filas.isEmpty()) {
      return filas;
    }
    return consultarHorarioDesdeMallaUniversal(seccionId, anioId);
  }

  private List<HorarioPortalResponseDto> consultarHorarioDesdeMallaUniversal(
      Long seccionId, Long anioLectivoId) {
    return jdbcTemplate.query(
        """
        SELECT mg.dia_semana,
               bh.hora_inicio::text AS hora_inicio,
               bh.hora_fin::text AS hora_fin,
               COALESCE(bh.es_recreo, false) AS es_recreo,
               COALESCE(ac.nombre_area, '') AS curso_nombre,
               COALESCE(a.codigo_aula, '') AS aula_codigo,
               COALESCE(ut.nombre_completo, ut.nombre_usuario, 'Por asignar') AS docente_titular,
               COALESCE(us.nombre_completo, us.nombre_usuario) AS docente_suplente,
               sup.motivo AS motivo_suplencia
        FROM public.secciones s
        JOIN public.mallas_horarias_grado mg
          ON mg.grado_id = s.grado_id
         AND mg.anio_lectivo_id = COALESCE(
             (SELECT MAX(m2.anio_lectivo_id)
              FROM public.mallas_horarias_grado m2
              WHERE m2.grado_id = s.grado_id
                AND m2.anio_lectivo_id = ?
                AND COALESCE(m2.activo, true) = true),
             (SELECT MAX(m3.anio_lectivo_id)
              FROM public.mallas_horarias_grado m3
              WHERE m3.grado_id = s.grado_id
                AND COALESCE(m3.activo, true) = true)
         )
         AND COALESCE(mg.activo, true) = true
        JOIN public.bloques_horarios bh ON bh.id = mg.bloque_horario_id
        LEFT JOIN public.areas_curriculares ac ON ac.id = mg.area_curricular_id
        LEFT JOIN public.aulas a ON a.id = s.aula_id
        LEFT JOIN LATERAL (
            SELECT ad.id, ad.docente_usuario_id
            FROM public.asignaciones_docentes ad
            JOIN public.secciones sx ON sx.id = ad.seccion_id
            WHERE sx.grado_id = s.grado_id
              AND sx.letra = s.letra
              AND ad.area_curricular_id = mg.area_curricular_id
            ORDER BY (ad.anio_lectivo_id = ?) DESC, ad.anio_lectivo_id DESC
            LIMIT 1
        ) ad ON true
        LEFT JOIN public.usuarios ut ON ut.id = ad.docente_usuario_id
        LEFT JOIN LATERAL (
            SELECT sd.docente_suplente_id, sd.motivo
            FROM public.suplencias_docentes sd
            WHERE sd.asignacion_docente_id = ad.id
              AND sd.estado = 'ACTIVA'
              AND CURRENT_DATE BETWEEN sd.fecha_inicio AND sd.fecha_fin
            ORDER BY sd.id DESC
            LIMIT 1
        ) sup ON true
        LEFT JOIN public.usuarios us ON us.id = sup.docente_suplente_id
        WHERE s.id = ?
        ORDER BY mg.dia_semana ASC, bh.numero_bloque ASC
        """,
        (rs, rowNum) -> {
          int dia = rs.getInt("dia_semana");
          return new HorarioPortalResponseDto(
              dia,
              nombreDia(dia),
              recortarHora(rs.getString("hora_inicio")),
              recortarHora(rs.getString("hora_fin")),
              rs.getBoolean("es_recreo"),
              rs.getString("curso_nombre"),
              rs.getString("aula_codigo"),
              rs.getString("docente_titular"),
              rs.getString("docente_suplente"),
              rs.getString("motivo_suplencia"));
        },
        anioLectivoId,
        anioLectivoId,
        seccionId);
  }

  private List<HorarioPortalResponseDto> consultarHorarioSeccion(Long seccionId, Long anioLectivoId) {
    return jdbcTemplate.query(
        """
        SELECT hs.dia_semana,
               bh.hora_inicio::text AS hora_inicio,
               bh.hora_fin::text AS hora_fin,
               COALESCE(bh.es_recreo, false) AS es_recreo,
               COALESCE(ac.nombre_area, '') AS curso_nombre,
               COALESCE(a.codigo_aula, '') AS aula_codigo,
               COALESCE(ut.nombre_completo, ut.nombre_usuario, 'Por asignar') AS docente_titular,
               COALESCE(us.nombre_completo, us.nombre_usuario) AS docente_suplente,
               sup.motivo AS motivo_suplencia
        FROM public.horarios_seccion hs
        JOIN public.bloques_horarios bh ON bh.id = hs.bloque_horario_id
        LEFT JOIN public.asignaciones_docentes ad ON ad.id = hs.asignacion_docente_id
        LEFT JOIN public.areas_curriculares ac ON ac.id = ad.area_curricular_id
        LEFT JOIN public.secciones s ON s.id = hs.seccion_id
        LEFT JOIN public.aulas a ON a.id = s.aula_id
        LEFT JOIN public.usuarios ut ON ut.id = COALESCE(ad.docente_usuario_id, hs.docente_usuario_id)
        LEFT JOIN LATERAL (
            SELECT sd.docente_suplente_id, sd.motivo
            FROM public.suplencias_docentes sd
            WHERE sd.asignacion_docente_id = ad.id
              AND sd.estado = 'ACTIVA'
              AND CURRENT_DATE BETWEEN sd.fecha_inicio AND sd.fecha_fin
            ORDER BY sd.id DESC
            LIMIT 1
        ) sup ON true
        LEFT JOIN public.usuarios us ON us.id = sup.docente_suplente_id
        WHERE hs.seccion_id = ?
          AND hs.anio_lectivo_id = ?
          AND COALESCE(hs.activo, true) = true
        ORDER BY hs.dia_semana ASC, bh.numero_bloque ASC
        """,
        (rs, rowNum) -> {
          int dia = rs.getInt("dia_semana");
          return new HorarioPortalResponseDto(
              dia,
              nombreDia(dia),
              recortarHora(rs.getString("hora_inicio")),
              recortarHora(rs.getString("hora_fin")),
              rs.getBoolean("es_recreo"),
              rs.getString("curso_nombre"),
              rs.getString("aula_codigo"),
              rs.getString("docente_titular"),
              rs.getString("docente_suplente"),
              rs.getString("motivo_suplencia"));
        },
        seccionId,
        anioLectivoId);
  }

  public List<DocentePortalResponseDto> docentesHijo(Long matriculaId) {
    Matricula m = autorizarHijo(matriculaId);
    if (m.getSeccionId() == null || m.getAnioLectivoId() == null) {
      return List.of();
    }
    long seccionId = m.getSeccionId().longValue();
    long anioId = m.getAnioLectivoId().longValue();
    List<DocentePortalResponseDto> filas = consultarDocentesSeccion(seccionId, anioId);
    if (!filas.isEmpty()) {
      return filas;
    }
    return resolverSeccionUniversalConDocentes(seccionId)
        .map(ref -> consultarDocentesSeccion(ref[0], ref[1]))
        .orElse(List.of());
  }

  private List<DocentePortalResponseDto> consultarDocentesSeccion(Long seccionId, Long anioLectivoId) {
    return jdbcTemplate.query(
        """
        SELECT ad.id AS asignacion_id,
               COALESCE(ac.nombre_area, '') AS curso_nombre,
               COALESCE(a.codigo_aula, '') AS aula_codigo,
               ad.docente_usuario_id AS docente_titular_id,
               COALESCE(ut.nombre_completo, ut.nombre_usuario, 'Docente') AS docente_titular_nombre,
               ut.correo_electronico AS docente_titular_correo,
               COALESCE(us.nombre_completo, us.nombre_usuario) AS docente_suplente_nombre,
               sup.tipo_justificacion AS suplencia_tipo,
               sup.fecha_fin::text AS suplencia_hasta
        FROM public.asignaciones_docentes ad
        LEFT JOIN public.areas_curriculares ac ON ac.id = ad.area_curricular_id
        LEFT JOIN public.secciones s ON s.id = ad.seccion_id
        LEFT JOIN public.aulas a ON a.id = s.aula_id
        LEFT JOIN public.usuarios ut ON ut.id = ad.docente_usuario_id
        LEFT JOIN LATERAL (
            SELECT sd.docente_suplente_id, sd.tipo_justificacion, sd.fecha_fin
            FROM public.suplencias_docentes sd
            WHERE sd.asignacion_docente_id = ad.id
              AND sd.estado = 'ACTIVA'
              AND CURRENT_DATE BETWEEN sd.fecha_inicio AND sd.fecha_fin
            ORDER BY sd.id DESC
            LIMIT 1
        ) sup ON true
        LEFT JOIN public.usuarios us ON us.id = sup.docente_suplente_id
        WHERE ad.seccion_id = ?
          AND ad.anio_lectivo_id = ?
        ORDER BY ac.nombre_area ASC
        """,
        (rs, rowNum) ->
            new DocentePortalResponseDto(
                rs.getLong("asignacion_id"),
                rs.getString("curso_nombre"),
                rs.getString("aula_codigo"),
                rs.getLong("docente_titular_id"),
                rs.getString("docente_titular_nombre"),
                rs.getString("docente_titular_correo"),
                rs.getString("docente_suplente_nombre"),
                rs.getString("suplencia_tipo"),
                rs.getString("suplencia_hasta")),
        seccionId,
        anioLectivoId);
  }

  private java.util.Optional<long[]> resolverSeccionUniversalConHorario(Long seccionId) {
    List<long[]> encontrados =
        jdbcTemplate.query(
            """
            SELECT hs.seccion_id, hs.anio_lectivo_id
            FROM public.secciones base
            JOIN public.secciones alt ON alt.grado_id = base.grado_id AND alt.letra = base.letra
            JOIN public.horarios_seccion hs ON hs.seccion_id = alt.id AND COALESCE(hs.activo, true) = true
            WHERE base.id = ?
            GROUP BY hs.seccion_id, hs.anio_lectivo_id
            ORDER BY hs.anio_lectivo_id DESC
            LIMIT 1
            """,
            (rs, rowNum) -> new long[] {rs.getLong("seccion_id"), rs.getLong("anio_lectivo_id")},
            seccionId);
    return encontrados.stream().findFirst();
  }

  private java.util.Optional<long[]> resolverSeccionUniversalConDocentes(Long seccionId) {
    List<long[]> encontrados =
        jdbcTemplate.query(
            """
            SELECT ad.seccion_id, ad.anio_lectivo_id
            FROM public.secciones base
            JOIN public.secciones alt ON alt.grado_id = base.grado_id AND alt.letra = base.letra
            JOIN public.asignaciones_docentes ad ON ad.seccion_id = alt.id
            WHERE base.id = ?
            GROUP BY ad.seccion_id, ad.anio_lectivo_id
            ORDER BY ad.anio_lectivo_id DESC
            LIMIT 1
            """,
            (rs, rowNum) -> new long[] {rs.getLong("seccion_id"), rs.getLong("anio_lectivo_id")},
            seccionId);
    return encontrados.stream().findFirst();
  }

  public List<IncidenciaPortalResponseDto> incidenciasHijo(Long matriculaId) {
    autorizarHijo(matriculaId);
    return jdbcTemplate.query(
        """
        SELECT ic.id,
               COALESCE(ic.tipo_falta, 'CONVIVENCIA') AS tipo_incidencia,
               COALESCE(ic.tipo_falta, 'LEVE') AS gravedad,
               COALESCE(ic.descripcion, '') AS descripcion,
               NULL::text AS medidas_adoptadas,
               COALESCE(ic.estado, 'ABIERTA') AS estado_caso,
               COALESCE(ic.requiere_citacion, false) AS requiere_citacion,
               ic.fecha_incidencia AS fecha_ocurrencia
        FROM public.incidencias_conductuales ic
        WHERE ic.matricula_id = ?
        ORDER BY ic.fecha_incidencia DESC, ic.id DESC
        LIMIT 100
        """,
        (rs, rowNum) -> {
          Timestamp ts = rs.getTimestamp("fecha_ocurrencia");
          OffsetDateTime fecha = ts != null ? ts.toInstant().atOffset(ZoneOffset.UTC) : null;
          return new IncidenciaPortalResponseDto(
              rs.getLong("id"),
              rs.getString("tipo_incidencia"),
              rs.getString("gravedad"),
              rs.getString("descripcion"),
              rs.getString("medidas_adoptadas"),
              rs.getString("estado_caso"),
              rs.getBoolean("requiere_citacion"),
              fecha);
        },
        matriculaId);
  }

  public List<SalidaEstudianteResponseDto> salidasHijo(Long matriculaId) {
    autorizarHijo(matriculaId);
    return salidasService.listar(null, null, matriculaId);
  }

  public byte[] generarHorarioPdf(Long matriculaId) {
    Matricula m = autorizarHijo(matriculaId);
    List<HorarioPortalResponseDto> bloques = horarioHijo(matriculaId);
    var info =
        jdbcTemplate.queryForMap(
            """
            SELECT TRIM(COALESCE(e.nombres_estudiante,'') || ' ' || COALESCE(e.apellido_paterno_estudiante,'') || ' ' || COALESCE(e.apellido_materno_estudiante,'')) AS estudiante,
                   TRIM(COALESCE(g.nombre_grado,'') || ' ' || COALESCE(s.letra,'')) AS seccion,
                   al.anio
            FROM public.matriculas m
            JOIN public.estudiantes e ON e.id = m.estudiante_id
            LEFT JOIN public.secciones s ON s.id = m.seccion_id
            LEFT JOIN public.grados g ON g.id = s.grado_id
            LEFT JOIN public.anios_lectivos al ON al.id = m.anio_lectivo_id
            WHERE m.id = ?
            """,
            m.getId());
    Integer anio = info.get("anio") instanceof Number n ? n.intValue() : null;
    return horarioPdfAdapter.generarPdf(
        String.valueOf(info.getOrDefault("estudiante", "Estudiante")),
        String.valueOf(info.getOrDefault("seccion", "-")),
        anio,
        bloques);
  }

  public String enviarResumenSemanalCorreo(Long matriculaId) {
    return enviarResumenSemanalCorreo(matriculaId, null);
  }

  public String enviarResumenSemanalCorreo(Long matriculaId, String seccionSolicitada) {
    Matricula m = autorizarHijo(matriculaId);
    String seccion = PortalFamiliarCorreoHtmlBuilder.normalizarSeccion(seccionSolicitada);

    var cabecera =
        jdbcTemplate.queryForMap(
            """
            SELECT TRIM(COALESCE(e.nombres_estudiante,'') || ' ' || COALESCE(e.apellido_paterno_estudiante,'') || ' ' || COALESCE(e.apellido_materno_estudiante,'')) AS estudiante,
                   TRIM(COALESCE(g.nombre_grado,'') || ' ' || COALESCE(s.letra,'')) AS seccion_label,
                   COALESCE(al.anio::text, '') AS anio,
                   COALESCE(m.estado_matricula::text, '') AS estado_matricula
            FROM public.matriculas m
            JOIN public.estudiantes e ON e.id = m.estudiante_id
            LEFT JOIN public.secciones s ON s.id = m.seccion_id
            LEFT JOIN public.grados g ON g.id = s.grado_id
            LEFT JOIN public.anios_lectivos al ON al.id = m.anio_lectivo_id
            WHERE m.id = ?
            """,
            m.getId());

    String estudiante = String.valueOf(cabecera.getOrDefault("estudiante", "su hijo(a)"));
    String seccionLabel = String.valueOf(cabecera.getOrDefault("seccion_label", "—"));
    String anioLabel = String.valueOf(cabecera.getOrDefault("anio", "—"));
    String codigoMat = "MAT-" + anioLabel + "-" + m.getId();
    String estadoMat = String.valueOf(cabecera.getOrDefault("estado_matricula", "MATRICULADO"));
    var datosEst =
        new PortalFamiliarCorreoHtmlBuilder.DatosEstudiante(
            estudiante, seccionLabel, anioLabel, codigoMat);

    List<String> correos =
        jdbcTemplate.query(
            """
            SELECT DISTINCT COALESCE(NULLIF(TRIM(u.correo_electronico), ''), ap.correo_electronico) AS correo
            FROM public.estudiante_apoderados ea
            JOIN public.apoderados ap ON ap.id = ea.apoderado_id
            LEFT JOIN public.usuarios u ON u.id = ap.usuario_id
            WHERE ea.estudiante_id = ?
            """,
            (rs, rowNum) -> rs.getString("correo"),
            m.getEstudianteId());

    String asunto;
    String mensajeRespuesta;
    String html;

    switch (seccion) {
      case "HORARIO" -> {
        var horario = horarioHijo(matriculaId);
        var docentes = docentesHijo(matriculaId);
        asunto = "Horario Escolar y Plana Docente — " + estudiante;
        mensajeRespuesta = "Horario escolar y plana docente enviados a tu correo.";
        html =
            PortalFamiliarCorreoHtmlBuilder.construirPlantilla(
                datosEst,
                "Horario y Docentes",
                "Horario Escolar y Plana Docente",
                "Distribución semanal de clases, aulas, docentes titulares y suplencias activas.",
                PortalFamiliarCorreoHtmlBuilder.cuerpoHorarioYDocentes(horario, docentes));
      }
      case "NOTAS" -> {
        var calificaciones = consultarCalificacionesCorreo(m.getId());
        asunto = "Notas y Evolución Académica CNEB — " + estudiante;
        mensajeRespuesta = "Reporte de notas y evolución CNEB enviado a tu correo.";
        html =
            PortalFamiliarCorreoHtmlBuilder.construirPlantilla(
                datosEst,
                "Notas CNEB",
                "Notas y Evolución Académica",
                "Resumen de logros cualitativos (AD, A, B, C) y detalle por competencia.",
                PortalFamiliarCorreoHtmlBuilder.cuerpoNotas(calificaciones));
      }
      case "ASISTENCIA" -> {
        var kpis = consultarKpisAsistenciaYResumen(m.getId());
        var ultimas = consultarUltimasAsistenciasCorreo(m.getId());
        var salidas = salidasHijo(matriculaId);
        asunto = "Asistencia Escolar y Salidas — " + estudiante;
        mensajeRespuesta = "Reporte de asistencia y salidas enviado a tu correo.";
        html =
            PortalFamiliarCorreoHtmlBuilder.construirPlantilla(
                datosEst,
                "Asistencia y Salidas",
                "Asistencia Escolar y Salidas",
                "Control de asistencia en aula y registro de retiros autorizados.",
                PortalFamiliarCorreoHtmlBuilder.cuerpoAsistenciaYSalidas(
                    toLong(kpis.get("presentes")),
                    toLong(kpis.get("tardanzas")),
                    toLong(kpis.get("faltas")),
                    ultimas,
                    salidas));
      }
      case "INCIDENCIAS" -> {
        var incidencias = incidenciasHijo(matriculaId);
        asunto = "Reporte de Convivencia e Incidencias — " + estudiante;
        mensajeRespuesta = "Reporte de convivencia enviado a tu correo.";
        html =
            PortalFamiliarCorreoHtmlBuilder.construirPlantilla(
                datosEst,
                "Convivencia Escolar",
                "Reporte de Convivencia e Incidencias",
                "Seguimiento formativo e incidencias registradas para el estudiante.",
                PortalFamiliarCorreoHtmlBuilder.cuerpoIncidencias(incidencias));
      }
      case "TRAMITES" -> {
        var justificaciones = consultarJustificacionesCorreo(m.getId());
        var citas = consultarCitasCorreo(m.getId());
        asunto = "Justificaciones y Citas Programadas — " + estudiante;
        mensajeRespuesta = "Resumen de justificaciones y citas enviado a tu correo.";
        html =
            PortalFamiliarCorreoHtmlBuilder.construirPlantilla(
                datosEst,
                "Trámites y Citas",
                "Justificaciones y Citas Programadas",
                "Estado actualizado de solicitudes de justificación y entrevistas con el colegio.",
                PortalFamiliarCorreoHtmlBuilder.cuerpoTramites(justificaciones, citas));
      }
      case "CALENDARIO" -> {
        var eventos = consultarCalendarioCorreo(m.getAnioLectivoId());
        asunto = "Calendario Escolar Institucional — " + estudiante;
        mensajeRespuesta = "Calendario escolar enviado a tu correo.";
        html =
            PortalFamiliarCorreoHtmlBuilder.construirPlantilla(
                datosEst,
                "Calendario Escolar",
                "Agenda y Calendario Escolar",
                "Fechas oficiales de evaluaciones, reuniones de padres y actividades institucionales.",
                PortalFamiliarCorreoHtmlBuilder.cuerpoCalendario(eventos));
      }
      case "SALUD_CONSTANCIAS" -> {
        var fichaSalud = consultarFichaSaludCorreo(m.getEstudianteId());
        var kpis = consultarKpisAsistenciaYResumen(m.getId());
        asunto = "Ficha de Salud y Constancias — " + estudiante;
        mensajeRespuesta = "Ficha de salud y estado de constancias enviados a tu correo.";
        html =
            PortalFamiliarCorreoHtmlBuilder.construirPlantilla(
                datosEst,
                "Salud y Constancias",
                "Ficha de Salud y Estado de Constancias",
                "Información médica registrada y situación actual para emisión de constancias.",
                PortalFamiliarCorreoHtmlBuilder.cuerpoSaludYConstancias(
                    fichaSalud, estadoMat, toLong(kpis.get("cuotas_pendientes"))));
      }
      default -> {
        var kpis = consultarKpisAsistenciaYResumen(m.getId());
        asunto = "Resumen Escolar Integral — " + estudiante;
        mensajeRespuesta = "Resumen escolar enviado al correo del apoderado.";
        html =
            PortalFamiliarCorreoHtmlBuilder.construirPlantilla(
                datosEst,
                "Resumen Integral",
                "Resumen Escolar Integral",
                "Panorama general de asistencia, salidas, convivencia y situación de pagos.",
                PortalFamiliarCorreoHtmlBuilder.cuerpoResumenGeneral(
                    toLong(kpis.get("presentes")),
                    toLong(kpis.get("tardanzas")),
                    toLong(kpis.get("faltas")),
                    toLong(kpis.get("salidas")),
                    toLong(kpis.get("incidencias")),
                    toLong(kpis.get("cuotas_pendientes"))));
      }
    }

    if (correoRapido != null) {
      correoRapido.enviarLoteParalelo(correos, asunto, html);
    }
    return mensajeRespuesta;
  }

  private java.util.Map<String, Object> consultarKpisAsistenciaYResumen(Long matriculaId) {
    return jdbcTemplate.queryForMap(
        """
        SELECT (SELECT COUNT(1) FROM public.asistencias_aula aa WHERE aa.matricula_id = m.id AND aa.estado = 'PRESENTE') AS presentes,
               (SELECT COUNT(1) FROM public.asistencias_aula aa WHERE aa.matricula_id = m.id AND aa.estado = 'TARDANZA') AS tardanzas,
               (SELECT COUNT(1) FROM public.asistencias_aula aa WHERE aa.matricula_id = m.id AND aa.estado IN ('FALTA_JUSTIFICADA','FALTA_INJUSTIFICADA')) AS faltas,
               (SELECT COUNT(1) FROM public.salidas_estudiantes se WHERE se.matricula_id = m.id) AS salidas,
               (SELECT COUNT(1) FROM public.incidencias_conductuales ic WHERE ic.matricula_id = m.id) AS incidencias,
               (SELECT COUNT(1) FROM public.obligaciones_pago op WHERE op.matricula_id = m.id AND op.saldo_pendiente > 0) AS cuotas_pendientes
        FROM public.matriculas m
        WHERE m.id = ?
        """,
        matriculaId);
  }

  private List<java.util.Map<String, Object>> consultarCalificacionesCorreo(Long matriculaId) {
    return jdbcTemplate.queryForList(
        """
        SELECT COALESCE(p.nombre_periodo, 'Periodo') AS periodo,
               COALESCE(ac.nombre_area, '') AS area,
               COALESCE(c.nombre_competencia, '') AS competencia,
               cc.calificacion_cualitativa::text AS nota,
               COALESCE(cc.conclusion_descriptiva, '') AS conclusion
        FROM public.calificaciones_cneb cc
        LEFT JOIN public.periodos_academicos p ON p.id = cc.periodo_academico_id
        LEFT JOIN public.areas_curriculares ac ON ac.id = cc.area_curricular_id
        LEFT JOIN public.competencias c ON c.id = cc.competencia_id
        WHERE cc.matricula_id = ?
        ORDER BY COALESCE(p.numero_periodo, 99) ASC, ac.nombre_area ASC, c.numero_orden ASC
        LIMIT 120
        """,
        matriculaId);
  }

  private List<java.util.Map<String, Object>> consultarUltimasAsistenciasCorreo(Long matriculaId) {
    return jdbcTemplate.queryForList(
        """
        SELECT aa.fecha_sesion AS fecha,
               COALESCE(LEFT(aa.hora_registro::text, 5), '') AS hora,
               aa.estado::text AS estado,
               COALESCE(aa.motivo_justificacion, CASE WHEN aa.justificada THEN 'Justificada' ELSE '' END) AS motivo
        FROM public.asistencias_aula aa
        WHERE aa.matricula_id = ?
        ORDER BY aa.fecha_sesion DESC, aa.id DESC
        LIMIT 25
        """,
        matriculaId);
  }

  private List<java.util.Map<String, Object>> consultarJustificacionesCorreo(Long matriculaId) {
    return jdbcTemplate.queryForList(
        """
        SELECT fecha_inasistencia AS "fechaInasistencia",
               motivo,
               estado,
               respuesta_revision AS "respuestaRevision"
        FROM public.justificaciones_apoderado
        WHERE matricula_id = ?
        ORDER BY creado_en DESC, id DESC
        LIMIT 30
        """,
        matriculaId);
  }

  private List<java.util.Map<String, Object>> consultarCitasCorreo(Long matriculaId) {
    return jdbcTemplate.queryForList(
        """
        SELECT fecha_propuesta AS "fechaPropuesta",
               destinatario_rol AS "destinatarioRol",
               motivo,
               estado,
               acuerdos_acta AS "acuerdosActa"
        FROM public.citas_entrevistas
        WHERE matricula_id = ?
        ORDER BY fecha_propuesta DESC, id DESC
        LIMIT 30
        """,
        matriculaId);
  }

  private List<java.util.Map<String, Object>> consultarCalendarioCorreo(Short anioLectivoId) {
    String sql =
        """
        SELECT titulo,
               tipo_evento AS "tipoEvento",
               fecha_inicio AS "fechaInicio",
               fecha_fin AS "fechaFin",
               descripcion
        FROM public.eventos_calendario_escolar
        """;
    if (anioLectivoId != null) {
      var delAnio =
          jdbcTemplate.queryForList(
              sql + " WHERE anio_lectivo_id = ? ORDER BY fecha_inicio ASC, id ASC LIMIT 40",
              anioLectivoId);
      if (!delAnio.isEmpty()) {
        return delAnio;
      }
    }
    return jdbcTemplate.queryForList(sql + " ORDER BY fecha_inicio ASC, id ASC LIMIT 40");
  }

  private java.util.Map<String, Object> consultarFichaSaludCorreo(Long estudianteId) {
    var filas =
        jdbcTemplate.queryForList(
            """
            SELECT grupo_sanguineo AS "grupoSanguineo",
                   alergias,
                   medicamentos,
                   seguro_medico AS "seguroMedico",
                   contacto_emergencia_nombre AS "contactoEmergenciaNombre",
                   contacto_emergencia_telefono AS "contactoEmergenciaTelefono",
                   observaciones
            FROM public.ficha_salud_estudiante
            WHERE estudiante_id = ?
            """,
            estudianteId);
    return filas.isEmpty() ? java.util.Map.of() : filas.get(0);
  }

  private long toLong(Object val) {
    return val instanceof Number n ? n.longValue() : 0L;
  }

  private String recortarHora(String h) {
    if (h == null) return "";
    return h.length() >= 5 ? h.substring(0, 5) : h;
  }

  private String nombreDia(int dia) {
    return switch (dia) {
      case 1 -> "Lunes";
      case 2 -> "Martes";
      case 3 -> "Miércoles";
      case 4 -> "Jueves";
      case 5 -> "Viernes";
      case 6 -> "Sábado";
      default -> "Día " + dia;
    };
  }
}

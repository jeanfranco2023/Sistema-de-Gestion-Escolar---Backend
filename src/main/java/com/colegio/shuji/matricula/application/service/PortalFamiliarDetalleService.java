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
    Matricula m = autorizarHijo(matriculaId);
    var info =
        jdbcTemplate.queryForMap(
            """
            SELECT TRIM(COALESCE(e.nombres_estudiante,'') || ' ' || COALESCE(e.apellido_paterno_estudiante,'') || ' ' || COALESCE(e.apellido_materno_estudiante,'')) AS estudiante,
                   (SELECT COUNT(1) FROM public.asistencias_aula aa WHERE aa.matricula_id = m.id AND aa.estado = 'PRESENTE') AS presentes,
                   (SELECT COUNT(1) FROM public.asistencias_aula aa WHERE aa.matricula_id = m.id AND aa.estado = 'TARDANZA') AS tardanzas,
                   (SELECT COUNT(1) FROM public.asistencias_aula aa WHERE aa.matricula_id = m.id AND aa.estado IN ('FALTA_JUSTIFICADA','FALTA_INJUSTIFICADA')) AS faltas,
                   (SELECT COUNT(1) FROM public.salidas_estudiantes se WHERE se.matricula_id = m.id) AS salidas,
                   (SELECT COUNT(1) FROM public.incidencias_conductuales ic WHERE ic.matricula_id = m.id) AS incidencias,
                   (SELECT COUNT(1) FROM public.obligaciones_pago op WHERE op.matricula_id = m.id AND op.saldo_pendiente > 0) AS cuotas_pendientes
            FROM public.matriculas m
            JOIN public.estudiantes e ON e.id = m.estudiante_id
            WHERE m.id = ?
            """,
            m.getId());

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

    String estudiante = String.valueOf(info.getOrDefault("estudiante", "su hijo(a)"));
    if (correoRapido != null) {
      String html =
          "<h3>Resumen Escolar — "
              + estudiante
              + "</h3>"
              + "<ul>"
              + "<li><strong>Asistencias presentes:</strong> "
              + info.get("presentes")
              + "</li>"
              + "<li><strong>Tardanzas:</strong> "
              + info.get("tardanzas")
              + "</li>"
              + "<li><strong>Faltas registradas:</strong> "
              + info.get("faltas")
              + "</li>"
              + "<li><strong>Salidas anticipadas/extracurriculares:</strong> "
              + info.get("salidas")
              + "</li>"
              + "<li><strong>Incidencias de convivencia:</strong> "
              + info.get("incidencias")
              + "</li>"
              + "<li><strong>Cuotas pendientes:</strong> "
              + info.get("cuotas_pendientes")
              + "</li>"
              + "</ul>";
      correoRapido.enviarLoteParalelo(correos, "Resumen Escolar — " + estudiante, html);
    }
    return "Resumen escolar enviado al correo del apoderado.";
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

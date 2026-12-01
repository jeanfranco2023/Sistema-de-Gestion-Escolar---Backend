-- V71: Cierre de brechas profesionales, tablas operativas, índices de rendimiento y vistas SQL rápidas

CREATE TABLE IF NOT EXISTS public.justificaciones_apoderado (
    id BIGSERIAL PRIMARY KEY,
    matricula_id BIGINT NOT NULL,
    fecha_inasistencia DATE NOT NULL,
    motivo VARCHAR(300) NOT NULL,
    detalle TEXT,
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
    respuesta_revision VARCHAR(300),
    solicitado_por BIGINT,
    revisado_por BIGINT,
    creado_en TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    revisado_en TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_justificaciones_apoderado_matricula_estado
    ON public.justificaciones_apoderado (matricula_id, estado, creado_en DESC);

CREATE TABLE IF NOT EXISTS public.citas_entrevistas (
    id BIGSERIAL PRIMARY KEY,
    matricula_id BIGINT NOT NULL,
    solicitante_usuario_id BIGINT,
    destinatario_rol VARCHAR(30) NOT NULL,
    docente_usuario_id BIGINT,
    fecha_propuesta TIMESTAMPTZ NOT NULL,
    motivo VARCHAR(300) NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'SOLICITADA',
    acuerdos_acta TEXT,
    creado_en TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_citas_entrevistas_matricula_fecha
    ON public.citas_entrevistas (matricula_id, fecha_propuesta DESC);

CREATE TABLE IF NOT EXISTS public.ficha_salud_estudiante (
    estudiante_id BIGINT PRIMARY KEY,
    grupo_sanguineo VARCHAR(10),
    alergias VARCHAR(300),
    medicamentos VARCHAR(300),
    seguro_medico VARCHAR(120),
    contacto_emergencia_nombre VARCHAR(160),
    contacto_emergencia_telefono VARCHAR(20),
    observaciones TEXT,
    actualizado_en TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.eventos_calendario_escolar (
    id BIGSERIAL PRIMARY KEY,
    anio_lectivo_id SMALLINT,
    titulo VARCHAR(160) NOT NULL,
    tipo_evento VARCHAR(30) NOT NULL,
    fecha_inicio DATE NOT NULL,
    fecha_fin DATE,
    descripcion TEXT,
    creado_por BIGINT,
    creado_en TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_eventos_calendario_fecha
    ON public.eventos_calendario_escolar (fecha_inicio ASC, id DESC);

CREATE TABLE IF NOT EXISTS public.parametros_institucionales (
    clave VARCHAR(80) PRIMARY KEY,
    valor VARCHAR(500) NOT NULL,
    descripcion VARCHAR(200),
    actualizado_en TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO public.parametros_institucionales (clave, valor, descripcion) VALUES
    ('NOMBRE_COLEGIO', 'I.E.P. Shuji Kitamura', 'Nombre oficial de la institución educativa'),
    ('RUC', '20512345678', 'RUC institucional'),
    ('CODIGO_MODULAR', '0482910', 'Código modular MINEDU'),
    ('TOLERANCIA_TARDANZA_MIN', '10', 'Minutos de tolerancia antes de marcar tardanza'),
    ('MORA_DIARIA_SOLES', '1.00', 'Mora diaria referencial por pensión vencida'),
    ('CORREO_INSTITUCIONAL', 'secretaria@shujikitamura.edu.pe', 'Correo oficial para notificaciones y constancias')
ON CONFLICT (clave) DO NOTHING;

-- Índices compuestos para acelerar consultas de matrículas, asistencia, incidencias y comunicados
CREATE INDEX IF NOT EXISTS idx_matriculas_anio_estado_seccion
    ON public.matriculas (anio_lectivo_id, estado_matricula, seccion_id);

CREATE INDEX IF NOT EXISTS idx_asistencia_aula_fecha_matricula
    ON public.asistencias_aula (fecha_sesion, matricula_id);

CREATE INDEX IF NOT EXISTS idx_incidencias_matricula_fecha
    ON public.incidencias_conductuales (matricula_id, fecha_incidencia DESC);

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.tables
        WHERE table_schema = 'public' AND table_name = 'comunicados_destinatarios'
    ) THEN
        CREATE INDEX IF NOT EXISTS idx_comunicados_dest_usuario_leido
            ON public.comunicados_destinatarios (usuario_id, leido);
    END IF;
END $$;

-- Vistas rápidas (security_invoker = true) para eliminar N+1 y joins repetidos
CREATE OR REPLACE VIEW public.v_salidas_estudiantes_detalle
WITH (security_invoker = true) AS
SELECT
    se.id,
    se.matricula_id,
    se.estudiante_id,
    TRIM(COALESCE(e.apellido_paterno_estudiante,'') || ' ' || COALESCE(e.apellido_materno_estudiante,'') || ', ' || COALESCE(e.nombres_estudiante,'')) AS estudiante_nombre,
    e.numero_documento AS estudiante_dni,
    TRIM(COALESCE(g.nombre_grado,'') || ' ' || COALESCE(s.letra,'')) AS seccion_label,
    se.tipo_salida,
    se.fecha_hora_salida,
    (se.fecha_hora_salida AT TIME ZONE 'America/Lima')::date AS fecha_lima,
    se.motivo,
    se.persona_retira_nombre,
    se.persona_retira_dni,
    se.parentesco,
    se.observacion,
    se.registrado_por_usuario_id,
    COALESCE(u.nombre_completo, u.nombre_usuario, 'Auxiliar') AS registrado_por_nombre
FROM public.salidas_estudiantes se
JOIN public.estudiantes e ON e.id = se.estudiante_id
JOIN public.matriculas m ON m.id = se.matricula_id
LEFT JOIN public.secciones s ON s.id = m.seccion_id
LEFT JOIN public.grados g ON g.id = s.grado_id
LEFT JOIN public.usuarios u ON u.id = se.registrado_por_usuario_id;

CREATE OR REPLACE VIEW public.v_suplencias_docentes_detalle
WITH (security_invoker = true) AS
SELECT
    sd.id,
    sd.asignacion_docente_id,
    ad.anio_lectivo_id,
    ad.seccion_id,
    TRIM(COALESCE(g.nombre_grado,'') || ' ' || COALESCE(s.letra,'')) AS seccion_label,
    COALESCE(ac.nombre_area, '') AS curso_nombre,
    sd.docente_titular_id,
    COALESCE(ut.nombre_completo, ut.nombre_usuario, 'Titular') AS docente_titular_nombre,
    sd.docente_suplente_id,
    COALESCE(us.nombre_completo, us.nombre_usuario, 'Suplente') AS docente_suplente_nombre,
    sd.tipo_justificacion,
    sd.motivo,
    sd.fecha_inicio,
    sd.fecha_fin,
    sd.estado,
    sd.documento_referencia,
    sd.observacion,
    sd.registrado_por,
    sd.creado_en
FROM public.suplencias_docentes sd
JOIN public.asignaciones_docentes ad ON ad.id = sd.asignacion_docente_id
LEFT JOIN public.secciones s ON s.id = ad.seccion_id
LEFT JOIN public.grados g ON g.id = s.grado_id
LEFT JOIN public.areas_curriculares ac ON ac.id = ad.area_curricular_id
LEFT JOIN public.usuarios ut ON ut.id = sd.docente_titular_id
LEFT JOIN public.usuarios us ON us.id = sd.docente_suplente_id;

CREATE OR REPLACE VIEW public.v_autorizados_recojo_estudiante
WITH (security_invoker = true) AS
SELECT
    m.id AS matricula_id,
    m.estudiante_id,
    TRIM(COALESCE(ap.apellido_paterno_apoderado,'') || ' ' || COALESCE(ap.apellido_materno_apoderado,'') || ', ' || COALESCE(ap.nombres_apoderado,'')) AS nombre_completo,
    ap.numero_documento AS dni,
    COALESCE(ea.parentesco, 'APODERADO') AS parentesco,
    'APODERADO' AS tipo_autorizado,
    COALESCE(ea.permite_recojo, true) AS permite_recojo
FROM public.matriculas m
JOIN public.estudiante_apoderados ea ON ea.estudiante_id = m.estudiante_id
JOIN public.apoderados ap ON ap.id = ea.apoderado_id
UNION ALL
SELECT
    m.id AS matricula_id,
    m.estudiante_id,
    TRIM(COALESCE(sup.apellido_paterno_suplente,'') || ' ' || COALESCE(sup.apellido_materno_suplente,'') || ', ' || COALESCE(sup.nombres_suplente,'')) AS nombre_completo,
    sup.numero_documento_suplente AS dni,
    COALESCE(sup.parentesco_suplente, 'SUPLENTE') AS parentesco,
    'SUPLENTE' AS tipo_autorizado,
    true AS permite_recojo
FROM public.matriculas m
JOIN public.apoderados_suplentes sup ON sup.estudiante_id = m.estudiante_id
WHERE UPPER(COALESCE(sup.estado, '')) IN ('APROBADO', 'ACTIVO', 'VIGENTE');

CREATE OR REPLACE VIEW public.v_cumplimiento_notas_docente
WITH (security_invoker = true) AS
SELECT
    ad.id AS asignacion_docente_id,
    ad.anio_lectivo_id,
    ad.docente_usuario_id AS docente_id,
    COALESCE(u.nombre_completo, u.nombre_usuario, 'Docente') AS docente_nombre,
    COALESCE(ac.nombre_area, '') AS curso_nombre,
    TRIM(COALESCE(g.nombre_grado,'') || ' ' || COALESCE(s.letra,'')) AS seccion_label,
    COUNT(c.id)::bigint AS total_calificaciones
FROM public.asignaciones_docentes ad
LEFT JOIN public.usuarios u ON u.id = ad.docente_usuario_id
LEFT JOIN public.areas_curriculares ac ON ac.id = ad.area_curricular_id
LEFT JOIN public.secciones s ON s.id = ad.seccion_id
LEFT JOIN public.grados g ON g.id = s.grado_id
LEFT JOIN public.calificaciones_cneb c ON c.asignacion_docente_id = ad.id
GROUP BY ad.id, ad.anio_lectivo_id, ad.docente_usuario_id, u.nombre_completo, u.nombre_usuario, ac.nombre_area, g.nombre_grado, s.letra;

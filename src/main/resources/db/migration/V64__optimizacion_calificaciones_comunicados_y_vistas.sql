-- V64: Ampliación título comunicados, índice compuesto calificaciones CNEB y vistas optimizadas

-- 1. Ampliar límite de título de comunicados oficiales (antes VARCHAR(40) bloqueaba títulos normales)
ALTER TABLE public.comunicados_oficiales
  ALTER COLUMN titulo_comunicado TYPE character varying(150);

-- 2. Índice compuesto para consultas directas de matriz de calificaciones por asignación, periodo y competencia
CREATE INDEX IF NOT EXISTS idx_calificaciones_cneb_asig_per_comp
  ON public.calificaciones_cneb (asignacion_docente_id, periodo_academico_id, competencia_id);

-- 3. Vista optimizada de asignaciones docentes con todas sus etiquetas institucionales
CREATE OR REPLACE VIEW public.v_asignaciones_docente_detalle
WITH (security_invoker = true) AS
SELECT ad.id AS asignacion_id,
       al.id AS anio_lectivo_id,
       al.anio AS anio,
       n.id AS nivel_id,
       n.codigo_nivel::character varying(20) AS codigo_nivel,
       n.nombre_nivel::character varying(30) AS nivel_nombre,
       g.id AS grado_id,
       g.numero_grado AS numero_grado,
       g.nombre_grado::character varying(30) AS grado_nombre,
       s.id AS seccion_id,
       s.letra::character varying(1) AS seccion_letra,
       au.codigo_aula::character varying(30) AS aula_codigo,
       ac.id AS area_curricular_id,
       ac.nombre_area::character varying(60) AS area_nombre,
       u.id AS docente_usuario_id,
       COALESCE(u.nombre_completo, u.nombre_usuario)::character varying(200) AS docente_nombre
  FROM public.asignaciones_docentes ad
  JOIN public.anios_lectivos al ON al.id = ad.anio_lectivo_id
  JOIN public.secciones s ON s.id = ad.seccion_id
  JOIN public.grados g ON g.id = s.grado_id
  JOIN public.niveles n ON n.id = g.nivel_id
  JOIN public.areas_curriculares ac ON ac.id = ad.area_curricular_id
  JOIN public.usuarios u ON u.id = ad.docente_usuario_id
  LEFT JOIN public.aulas au ON au.id = s.aula_id;

-- 4. Vista optimizada de matriz de calificaciones CNEB
CREATE OR REPLACE VIEW public.v_matriz_calificaciones_cneb
WITH (security_invoker = true) AS
SELECT c.id AS calificacion_id,
       c.asignacion_docente_id,
       c.periodo_academico_id,
       c.competencia_id,
       c.matricula_id,
       m.estudiante_id,
       (e.nombres_estudiante || ' ' || e.apellido_paterno_estudiante || ' ' || e.apellido_materno_estudiante)::character varying(100) AS estudiante_nombre,
       c.calificacion_cualitativa::character varying(2) AS nota,
       c.conclusion_descriptiva,
       c.sugerencia_ia_utilizada,
       m.estado_matricula::character varying(25) AS estado_matricula
  FROM public.calificaciones_cneb c
  JOIN public.matriculas m ON m.id = c.matricula_id
  JOIN public.estudiantes e ON e.id = m.estudiante_id;

-- 5. Vista optimizada de incidencias conductuales con contexto académico completo
CREATE OR REPLACE VIEW public.v_incidencias_convivencia_detalle
WITH (security_invoker = true) AS
SELECT i.id AS incidencia_id,
       i.matricula_id,
       i.fecha_incidencia,
       i.tipo_falta::character varying(20) AS tipo_falta,
       i.descripcion,
       i.reportado_por_usuario_id,
       i.requiere_citacion,
       i.estado::character varying(20) AS estado,
       i.fecha_creacion,
       al.id AS anio_lectivo_id,
       al.anio AS anio,
       n.id AS nivel_id,
       n.nombre_nivel::character varying(30) AS nivel_nombre,
       g.id AS grado_id,
       g.nombre_grado::character varying(30) AS grado_nombre,
       s.id AS seccion_id,
       s.letra::character varying(1) AS seccion_letra,
       (e.nombres_estudiante || ' ' || e.apellido_paterno_estudiante || ' ' || e.apellido_materno_estudiante)::character varying(100) AS nombre_estudiante
  FROM public.incidencias_conductuales i
  JOIN public.matriculas m ON m.id = i.matricula_id
  JOIN public.estudiantes e ON e.id = m.estudiante_id
  JOIN public.anios_lectivos al ON al.id = m.anio_lectivo_id
  LEFT JOIN public.secciones s ON s.id = m.seccion_id
  LEFT JOIN public.grados g ON g.id = s.grado_id
  LEFT JOIN public.niveles n ON n.id = g.nivel_id;

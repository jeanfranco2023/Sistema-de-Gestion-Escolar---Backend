-- V72: Eventos iniciales del calendario escolar 2026 y 2027 (idempotente)

INSERT INTO public.eventos_calendario_escolar (anio_lectivo_id, titulo, tipo_evento, fecha_inicio, fecha_fin, descripcion)
SELECT al.id, 'Inicio del Año Escolar 2026', 'ACADEMICO', DATE '2026-03-02', DATE '2026-03-02', 'Apertura oficial de clases en Inicial, Primaria y Secundaria.'
FROM public.anios_lectivos al
WHERE al.anio = 2026
  AND NOT EXISTS (SELECT 1 FROM public.eventos_calendario_escolar e WHERE e.titulo = 'Inicio del Año Escolar 2026');

INSERT INTO public.eventos_calendario_escolar (anio_lectivo_id, titulo, tipo_evento, fecha_inicio, fecha_fin, descripcion)
SELECT al.id, 'Evaluaciones I Bimestre 2026', 'EVALUACION', DATE '2026-05-04', DATE '2026-05-08', 'Semana de evaluación formativa de competencias CNEB.'
FROM public.anios_lectivos al
WHERE al.anio = 2026
  AND NOT EXISTS (SELECT 1 FROM public.eventos_calendario_escolar e WHERE e.titulo = 'Evaluaciones I Bimestre 2026');

INSERT INTO public.eventos_calendario_escolar (anio_lectivo_id, titulo, tipo_evento, fecha_inicio, fecha_fin, descripcion)
SELECT al.id, 'Día del Logro y Entrega de Libretas', 'REUNION', DATE '2026-07-22', DATE '2026-07-22', 'Presentación de aprendizajes y entrega de libretas del II Bimestre.'
FROM public.anios_lectivos al
WHERE al.anio = 2026
  AND NOT EXISTS (SELECT 1 FROM public.eventos_calendario_escolar e WHERE e.titulo = 'Día del Logro y Entrega de Libretas');

INSERT INTO public.eventos_calendario_escolar (anio_lectivo_id, titulo, tipo_evento, fecha_inicio, fecha_fin, descripcion)
SELECT al.id, 'Evaluaciones Finales IV Bimestre 2026', 'EVALUACION', DATE '2026-12-07', DATE '2026-12-11', 'Cierre académico de competencias CNEB 2026.'
FROM public.anios_lectivos al
WHERE al.anio = 2026
  AND NOT EXISTS (SELECT 1 FROM public.eventos_calendario_escolar e WHERE e.titulo = 'Evaluaciones Finales IV Bimestre 2026');

INSERT INTO public.eventos_calendario_escolar (anio_lectivo_id, titulo, tipo_evento, fecha_inicio, fecha_fin, descripcion)
SELECT al.id, 'Clausura del Año Escolar 2026', 'INSTITUCIONAL', DATE '2026-12-18', DATE '2026-12-18', 'Ceremonia de clausura y entrega de libretas finales.'
FROM public.anios_lectivos al
WHERE al.anio = 2026
  AND NOT EXISTS (SELECT 1 FROM public.eventos_calendario_escolar e WHERE e.titulo = 'Clausura del Año Escolar 2026');

INSERT INTO public.eventos_calendario_escolar (anio_lectivo_id, titulo, tipo_evento, fecha_inicio, fecha_fin, descripcion)
SELECT al.id, 'Inicio del Año Escolar 2027', 'ACADEMICO', DATE '2027-03-01', DATE '2027-03-01', 'Apertura oficial de clases 2027.'
FROM public.anios_lectivos al
WHERE al.anio = 2027
  AND NOT EXISTS (SELECT 1 FROM public.eventos_calendario_escolar e WHERE e.titulo = 'Inicio del Año Escolar 2027');

INSERT INTO public.eventos_calendario_escolar (anio_lectivo_id, titulo, tipo_evento, fecha_inicio, fecha_fin, descripcion)
SELECT al.id, 'Primera Reunión de Padres de Familia 2027', 'REUNION', DATE '2027-03-12', DATE '2027-03-12', 'Bienvenida y lineamientos institucionales por aula.'
FROM public.anios_lectivos al
WHERE al.anio = 2027
  AND NOT EXISTS (SELECT 1 FROM public.eventos_calendario_escolar e WHERE e.titulo = 'Primera Reunión de Padres de Familia 2027');

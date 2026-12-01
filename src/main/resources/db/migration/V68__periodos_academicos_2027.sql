-- Genera los 4 bimestres académicos para el año lectivo 2027 de forma idempotente
INSERT INTO public.periodos_academicos (
  anio_lectivo_id,
  numero_periodo,
  nombre_periodo,
  fecha_inicio,
  fecha_fin,
  cerrado,
  activo
)
SELECT
  a.id,
  p.numero_periodo,
  p.nombre_periodo,
  p.fecha_inicio,
  p.fecha_fin,
  false,
  true
FROM public.anios_lectivos a
CROSS JOIN (
  VALUES
    (1::smallint, 'I Bimestre',   DATE '2027-03-01', DATE '2027-05-14'),
    (2::smallint, 'II Bimestre',  DATE '2027-05-17', DATE '2027-07-23'),
    (3::smallint, 'III Bimestre', DATE '2027-08-09', DATE '2027-10-15'),
    (4::smallint, 'IV Bimestre',  DATE '2027-10-18', DATE '2027-12-17')
) AS p(numero_periodo, nombre_periodo, fecha_inicio, fecha_fin)
WHERE a.anio = 2027
ON CONFLICT (anio_lectivo_id, numero_periodo) DO NOTHING;

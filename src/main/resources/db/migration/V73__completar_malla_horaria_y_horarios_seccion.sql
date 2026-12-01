-- V73: Completa bloques faltantes de malla horaria (incluyendo turno tarde 13:45-17:00)
-- y sincroniza horarios_seccion respetando unicidad de docente por bloque/día.

WITH anios_grados AS (
    SELECT DISTINCT s.anio_lectivo_id, s.grado_id, g.nivel_id
    FROM public.secciones s
    JOIN public.grados g ON g.id = s.grado_id
),
areas_numeradas AS (
    SELECT ac.id AS area_curricular_id,
           ac.nivel_id,
           ROW_NUMBER() OVER (PARTITION BY ac.nivel_id ORDER BY ac.id) AS rn,
           COUNT(*) OVER (PARTITION BY ac.nivel_id) AS total_areas
    FROM public.areas_curriculares ac
),
dias AS (
    SELECT d AS dia_semana FROM generate_series(1, 5) AS d
)
INSERT INTO public.mallas_horarias_grado
    (anio_lectivo_id, grado_id, area_curricular_id, dia_semana, bloque_horario_id, activo)
SELECT
    ag.anio_lectivo_id,
    ag.grado_id,
    an.area_curricular_id,
    d.dia_semana,
    bh.id AS bloque_horario_id,
    true
FROM anios_grados ag
CROSS JOIN dias d
CROSS JOIN public.bloques_horarios bh
JOIN areas_numeradas an
  ON an.nivel_id = ag.nivel_id
 AND an.rn = (((bh.numero_bloque + d.dia_semana - 2) % an.total_areas) + 1)
WHERE bh.es_recreo = false
  AND NOT EXISTS (
      SELECT 1
      FROM public.mallas_horarias_grado ex
      WHERE ex.anio_lectivo_id = ag.anio_lectivo_id
        AND ex.grado_id = ag.grado_id
        AND ex.dia_semana = d.dia_semana
        AND ex.bloque_horario_id = bh.id
        AND COALESCE(ex.activo, true) = true
  );

DO $$
DECLARE
    rec RECORD;
BEGIN
    FOR rec IN
        SELECT mg.anio_lectivo_id,
               s.id AS seccion_id,
               ad.docente_usuario_id,
               ad.id AS asignacion_docente_id,
               mg.dia_semana,
               mg.bloque_horario_id
        FROM public.mallas_horarias_grado mg
        JOIN public.secciones s
          ON s.anio_lectivo_id = mg.anio_lectivo_id
         AND s.grado_id = mg.grado_id
        JOIN public.asignaciones_docentes ad
          ON ad.anio_lectivo_id = s.anio_lectivo_id
         AND ad.seccion_id = s.id
         AND ad.area_curricular_id = mg.area_curricular_id
        WHERE COALESCE(mg.activo, true) = true
        ORDER BY mg.anio_lectivo_id, s.id, mg.dia_semana, mg.bloque_horario_id
    LOOP
        IF NOT EXISTS (
            SELECT 1
            FROM public.horarios_seccion hs
            WHERE hs.anio_lectivo_id = rec.anio_lectivo_id
              AND hs.seccion_id = rec.seccion_id
              AND hs.dia_semana = rec.dia_semana
              AND hs.bloque_horario_id = rec.bloque_horario_id
              AND COALESCE(hs.activo, true) = true
        ) AND NOT EXISTS (
            SELECT 1
            FROM public.horarios_seccion hs2
            WHERE hs2.anio_lectivo_id = rec.anio_lectivo_id
              AND hs2.docente_usuario_id = rec.docente_usuario_id
              AND hs2.dia_semana = rec.dia_semana
              AND hs2.bloque_horario_id = rec.bloque_horario_id
              AND COALESCE(hs2.activo, true) = true
        ) THEN
            INSERT INTO public.horarios_seccion
                (anio_lectivo_id, seccion_id, docente_usuario_id, asignacion_docente_id, dia_semana, bloque_horario_id, activo)
            VALUES
                (rec.anio_lectivo_id, rec.seccion_id, rec.docente_usuario_id, rec.asignacion_docente_id, rec.dia_semana, rec.bloque_horario_id, true);
        END IF;
    END LOOP;
END $$;

-- V65: Registro completo de notas 2026 (4 bimestres), cierre de periodos y año lectivo 2026,
-- e incidencias conductuales de muestra para Convivencia Escolar.

ALTER TABLE public.calificaciones_cneb DISABLE TRIGGER trg_auditar_calificaciones_cneb;

DO $$
DECLARE
  v_anio_2026_id smallint;
  v_per RECORD;
  v_inc_id bigint;
  v_tutor_id bigint;
  v_aux_id bigint;
  v_dir_id bigint;
  v_rep_id bigint;
  v_rep_user varchar(30);
  v_mat RECORD;
  v_idx integer := 0;
  v_tipos text[] := ARRAY['LEVE','GRAVE','MUY_GRAVE'];
  v_descripciones text[] := ARRAY[
    'Interrupción reiterada durante el desarrollo de la sesión de aprendizaje.',
    'Incumplimiento reiterado del uniforme escolar y normas de presentación en aula.',
    'Uso no autorizado de teléfono celular durante la evaluación escrita.',
    'Salida del aula sin autorización del docente al cambio de hora.',
    'Conflicto verbal con compañero en el patio durante el recreo.',
    'Deterioro accidental del mobiliario escolar por juego brusco en aula.',
    'Falta de respeto hacia indicaciones del auxiliar en formación general.',
    'Agresión verbal reiterada hacia compañeros en trabajo grupal.',
    'Copia comprobada y suplantación de actividad evaluada en curso de área.',
    'Inasistencia injustificada a tres bloques consecutivos dentro del plantel.',
    'Daño intencional a material educativo del laboratorio de ciencias.',
    'Reincidencia en conducta disruptiva que impide la convivencia pacífica.'
  ];
  v_tipo text;
  v_estado text;
  v_citacion boolean;
  v_fecha date;
BEGIN
  SELECT id INTO v_anio_2026_id
    FROM public.anios_lectivos
   WHERE anio = 2026
   LIMIT 1;

  IF v_anio_2026_id IS NULL THEN
    RAISE EXCEPTION 'No existe el año lectivo 2026 en public.anios_lectivos';
  END IF;

  -- 1. Registrar todas las calificaciones CNEB faltantes del año 2026 por bimestre
  FOR v_per IN
    SELECT id, numero_periodo
      FROM public.periodos_academicos
     WHERE anio_lectivo_id = v_anio_2026_id
     ORDER BY numero_periodo
  LOOP
    INSERT INTO public.calificaciones_cneb (
      matricula_id,
      anio_lectivo_id,
      seccion_id,
      periodo_academico_id,
      asignacion_docente_id,
      area_curricular_id,
      docente_usuario_id,
      competencia_id,
      calificacion_cualitativa,
      conclusion_descriptiva,
      sugerencia_ia_utilizada
    )
    SELECT
      m.id,
      v_anio_2026_id,
      m.seccion_id,
      v_per.id,
      ad.id,
      ad.area_curricular_id,
      ad.docente_usuario_id,
      comp.id,
      CASE
        WHEN ((m.id * 31 + comp.id * 17 + v_per.numero_periodo * 13 + ad.area_curricular_id * 7) % 100) < 22 THEN 'AD'
        WHEN ((m.id * 31 + comp.id * 17 + v_per.numero_periodo * 13 + ad.area_curricular_id * 7) % 100) < 78 THEN 'A'
        WHEN ((m.id * 31 + comp.id * 17 + v_per.numero_periodo * 13 + ad.area_curricular_id * 7) % 100) < 96 THEN 'B'
        ELSE 'C'
      END AS calificacion_cualitativa,
      CASE
        WHEN ((m.id * 31 + comp.id * 17 + v_per.numero_periodo * 13 + ad.area_curricular_id * 7) % 100) < 22
          THEN 'Demuestra desempeño sobresaliente y autonomía plena en la competencia evaluada durante el bimestre.'
        WHEN ((m.id * 31 + comp.id * 17 + v_per.numero_periodo * 13 + ad.area_curricular_id * 7) % 100) < 78
          THEN 'Alcanza el nivel esperado en el desarrollo de la competencia y cumple oportunamente las actividades.'
        WHEN ((m.id * 31 + comp.id * 17 + v_per.numero_periodo * 13 + ad.area_curricular_id * 7) % 100) < 96
          THEN 'Muestra progreso parcial en la competencia; requiere acompañamiento docente para consolidar aprendizajes.'
        ELSE 'Presenta dificultades en el logro previsto de la competencia; derivado a refuerzo pedagógico.'
      END AS conclusion_descriptiva,
      false
    FROM public.matriculas m
    JOIN public.asignaciones_docentes ad
      ON ad.seccion_id = m.seccion_id
     AND ad.anio_lectivo_id = m.anio_lectivo_id
    JOIN public.competencias comp
      ON comp.area_id = ad.area_curricular_id
    WHERE m.anio_lectivo_id = v_anio_2026_id
      AND m.estado_matricula = 'MATRICULADO'
      AND m.seccion_id IS NOT NULL
    ON CONFLICT (matricula_id, competencia_id, periodo_academico_id) DO NOTHING;
  END LOOP;

  -- 2. Cerrar los 4 bimestres de 2026 y cerrar el año lectivo 2026 (manteniendo 2027 abierto)
  UPDATE public.periodos_academicos
     SET cerrado = true
   WHERE anio_lectivo_id = v_anio_2026_id
     AND cerrado = false;

  UPDATE public.anios_lectivos
     SET abierto = false
   WHERE id = v_anio_2026_id
     AND abierto = true;

  -- 3. Poblar incidencias conductuales de muestra para 2026 si no existen registros
  IF NOT EXISTS (SELECT 1 FROM public.incidencias_conductuales) THEN
    SELECT u.id INTO v_tutor_id
      FROM public.usuarios u
      JOIN public.usuario_roles ur ON ur.usuario_id = u.id
      JOIN public.roles r ON r.id = ur.rol_id
     WHERE r.codigo_rol IN ('TUTOR', 'ROLE_TUTOR')
     ORDER BY u.id LIMIT 1;

    SELECT u.id INTO v_aux_id
      FROM public.usuarios u
      JOIN public.usuario_roles ur ON ur.usuario_id = u.id
      JOIN public.roles r ON r.id = ur.rol_id
     WHERE r.codigo_rol IN ('AUXILIAR', 'ROLE_AUXILIAR')
     ORDER BY u.id LIMIT 1;

    SELECT u.id INTO v_dir_id
      FROM public.usuarios u
      JOIN public.usuario_roles ur ON ur.usuario_id = u.id
      JOIN public.roles r ON r.id = ur.rol_id
     WHERE r.codigo_rol IN ('DIRECCION', 'ROLE_DIRECCION')
     ORDER BY u.id LIMIT 1;

    v_tutor_id := COALESCE(v_tutor_id, v_aux_id, v_dir_id, (SELECT MIN(id) FROM public.usuarios));
    v_aux_id   := COALESCE(v_aux_id, v_tutor_id, v_dir_id);
    v_dir_id   := COALESCE(v_dir_id, v_tutor_id);

    FOR v_mat IN (
      SELECT DISTINCT ON (g.id)
             m.id AS matricula_id,
             n.codigo_nivel,
             g.numero_grado
        FROM public.matriculas m
        JOIN public.secciones s ON s.id = m.seccion_id
        JOIN public.grados g ON g.id = s.grado_id
        JOIN public.niveles n ON n.id = g.nivel_id
       WHERE m.anio_lectivo_id = v_anio_2026_id
         AND m.estado_matricula = 'MATRICULADO'
       ORDER BY g.id, m.id
    )
    LOOP
      v_idx := v_idx + 1;
      v_tipo := CASE
        WHEN v_mat.codigo_nivel = 'INICIAL' THEN 'LEVE'
        WHEN v_idx % 5 = 0 THEN 'MUY_GRAVE'
        WHEN v_idx % 2 = 0 THEN 'GRAVE'
        ELSE 'LEVE'
      END;
      v_estado := CASE
        WHEN v_idx % 3 = 0 THEN 'ABIERTA'
        WHEN v_idx % 3 = 1 THEN 'ATENDIDA'
        ELSE 'CERRADA'
      END;
      v_citacion := (v_tipo IN ('GRAVE', 'MUY_GRAVE')) OR (v_idx % 4 = 0);
      v_fecha := DATE '2026-04-06' + ((v_idx * 13) % 210);
      IF v_idx % 2 = 0 THEN
        v_rep_id := v_tutor_id;
        v_rep_user := 'tutor';
      ELSE
        v_rep_id := v_aux_id;
        v_rep_user := 'auxiliar';
      END IF;

      INSERT INTO public.incidencias_conductuales (
        matricula_id, fecha_incidencia, tipo_falta, descripcion,
        reportado_por_usuario_id, requiere_citacion, estado
      ) VALUES (
        v_mat.matricula_id,
        v_fecha,
        v_tipo,
        v_descripciones[((v_idx - 1) % array_length(v_descripciones, 1)) + 1],
        v_rep_id,
        v_citacion,
        v_estado
      )
      RETURNING id INTO v_inc_id;

      IF v_estado = 'ATENDIDA' THEN
        INSERT INTO public.historial_estados_incidencia (
          incidencia_id, estado_anterior, estado_nuevo, usuario_id,
          nombre_usuario_snapshot, observacion_gestion
        ) VALUES (
          v_inc_id, 'ABIERTA', 'ATENDIDA', v_rep_id,
          v_rep_user, 'Entrevista formativa inicial realizada con el estudiante y registro en ficha de tutoría.'
        );
      ELSIF v_estado = 'CERRADA' THEN
        INSERT INTO public.historial_estados_incidencia (
          incidencia_id, estado_anterior, estado_nuevo, usuario_id,
          nombre_usuario_snapshot, observacion_gestion
        ) VALUES (
          v_inc_id, 'ABIERTA', 'ATENDIDA', v_rep_id,
          v_rep_user, 'Entrevista preventiva ejecutada y plan de mejora conductual acordado.'
        );
        INSERT INTO public.historial_estados_incidencia (
          incidencia_id, estado_anterior, estado_nuevo, usuario_id,
          nombre_usuario_snapshot, observacion_gestion,
          resultado_verificado, participantes, comunicacion_apoderado
        ) VALUES (
          v_inc_id, 'ATENDIDA', 'CERRADA', v_dir_id,
          'direccion', 'Seguimiento completado satisfactoriamente sin reincidencias reportadas.',
          'Compromiso conductual cumplido por el estudiante durante el bimestre.',
          'Tutoría, Dirección y Apoderado',
          'Notificado al apoderado vía cita presencial y plataforma.'
        );
      END IF;
    END LOOP;

    -- Completar hasta 20 incidencias con alumnos adicionales de Primaria y Secundaria
    FOR v_mat IN (
      SELECT m.id AS matricula_id, n.codigo_nivel
        FROM public.matriculas m
        JOIN public.secciones s ON s.id = m.seccion_id
        JOIN public.grados g ON g.id = s.grado_id
        JOIN public.niveles n ON n.id = g.nivel_id
       WHERE m.anio_lectivo_id = v_anio_2026_id
         AND m.estado_matricula = 'MATRICULADO'
         AND n.codigo_nivel IN ('PRIMARIA', 'SECUNDARIA')
       ORDER BY m.id DESC
       LIMIT 6
    )
    LOOP
      v_idx := v_idx + 1;
      v_tipo := v_tipos[((v_idx - 1) % 3) + 1];
      v_estado := CASE WHEN v_idx % 2 = 0 THEN 'ABIERTA' ELSE 'ATENDIDA' END;
      v_citacion := (v_tipo <> 'LEVE');
      v_fecha := DATE '2026-08-17' + ((v_idx * 9) % 90);

      INSERT INTO public.incidencias_conductuales (
        matricula_id, fecha_incidencia, tipo_falta, descripcion,
        reportado_por_usuario_id, requiere_citacion, estado
      ) VALUES (
        v_mat.matricula_id,
        v_fecha,
        v_tipo,
        v_descripciones[((v_idx - 1) % array_length(v_descripciones, 1)) + 1],
        v_tutor_id,
        v_citacion,
        v_estado
      )
      RETURNING id INTO v_inc_id;

      IF v_estado = 'ATENDIDA' THEN
        INSERT INTO public.historial_estados_incidencia (
          incidencia_id, estado_anterior, estado_nuevo, usuario_id,
          nombre_usuario_snapshot, observacion_gestion
        ) VALUES (
          v_inc_id, 'ABIERTA', 'ATENDIDA', v_tutor_id,
          'tutor', 'Atendido en coordinación de tutoría con compromiso firmado.'
        );
      END IF;
    END LOOP;
  END IF;

  -- Sincronizar secuencias
  PERFORM setval(pg_get_serial_sequence('public.calificaciones_cneb', 'id'), GREATEST((SELECT COALESCE(MAX(id), 1) FROM public.calificaciones_cneb), 1), true);
  PERFORM setval(pg_get_serial_sequence('public.incidencias_conductuales', 'id'), GREATEST((SELECT COALESCE(MAX(id), 1) FROM public.incidencias_conductuales), 1), true);
  PERFORM setval(pg_get_serial_sequence('public.historial_estados_incidencia', 'id'), GREATEST((SELECT COALESCE(MAX(id), 1) FROM public.historial_estados_incidencia), 1), true);
END $$;

ALTER TABLE public.calificaciones_cneb ENABLE TRIGGER trg_auditar_calificaciones_cneb;

ANALYZE public.calificaciones_cneb;
ANALYZE public.incidencias_conductuales;

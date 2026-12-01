-- V70: Historial de cambios internos de sección, suplencias de docentes por falta justificada y salidas anticipadas/extracurriculares

CREATE TABLE IF NOT EXISTS public.historial_cambios_seccion (
    id BIGSERIAL PRIMARY KEY,
    matricula_id BIGINT NOT NULL,
    estudiante_id BIGINT NOT NULL,
    seccion_origen_id BIGINT NOT NULL,
    seccion_destino_id BIGINT NOT NULL,
    motivo VARCHAR(300) NOT NULL,
    observacion TEXT,
    usuario_id BIGINT,
    fecha_cambio TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_historial_cambios_seccion_matricula
    ON public.historial_cambios_seccion (matricula_id, fecha_cambio DESC);

CREATE INDEX IF NOT EXISTS idx_historial_cambios_seccion_fecha
    ON public.historial_cambios_seccion (fecha_cambio DESC, id DESC);

CREATE TABLE IF NOT EXISTS public.suplencias_docentes (
    id BIGSERIAL PRIMARY KEY,
    asignacion_docente_id BIGINT NOT NULL,
    docente_titular_id BIGINT NOT NULL,
    docente_suplente_id BIGINT NOT NULL,
    tipo_justificacion VARCHAR(40) NOT NULL,
    motivo VARCHAR(300) NOT NULL,
    fecha_inicio DATE NOT NULL,
    fecha_fin DATE NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'ACTIVA',
    documento_referencia VARCHAR(200),
    observacion TEXT,
    registrado_por BIGINT,
    creado_en TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_suplencias_docentes_asignacion_estado
    ON public.suplencias_docentes (asignacion_docente_id, estado, fecha_inicio, fecha_fin);

CREATE INDEX IF NOT EXISTS idx_suplencias_docentes_fechas
    ON public.suplencias_docentes (fecha_inicio DESC, id DESC);

CREATE TABLE IF NOT EXISTS public.salidas_estudiantes (
    id BIGSERIAL PRIMARY KEY,
    matricula_id BIGINT NOT NULL,
    estudiante_id BIGINT NOT NULL,
    tipo_salida VARCHAR(30) NOT NULL,
    fecha_hora_salida TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    motivo VARCHAR(300) NOT NULL,
    persona_retira_nombre VARCHAR(160) NOT NULL,
    persona_retira_dni VARCHAR(12),
    parentesco VARCHAR(60),
    observacion TEXT,
    registrado_por_usuario_id BIGINT,
    creado_en TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_salidas_estudiantes_matricula_fecha
    ON public.salidas_estudiantes (matricula_id, fecha_hora_salida DESC);

CREATE INDEX IF NOT EXISTS idx_salidas_estudiantes_fecha
    ON public.salidas_estudiantes (fecha_hora_salida DESC, id DESC);

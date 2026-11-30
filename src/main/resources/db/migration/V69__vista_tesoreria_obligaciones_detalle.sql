-- Vista SQL con detalle de obligaciones de tesorería e índices para consultas paginadas rápidas
CREATE INDEX IF NOT EXISTS idx_obligaciones_pago_estado_venc_id
    ON public.obligaciones_pago (estado, fecha_vencimiento DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_obligaciones_pago_matricula_venc_id
    ON public.obligaciones_pago (matricula_id, fecha_vencimiento DESC, id DESC);

CREATE OR REPLACE VIEW public.v_tesoreria_obligaciones_detalle
WITH (security_invoker = true) AS
SELECT
    o.id,
    o.matricula_id,
    o.concepto_id,
    o.tipo_concepto,
    o.numero_cuota,
    o.descripcion,
    o.fecha_vencimiento,
    o.monto_base,
    o.monto_mora,
    o.monto_descuento,
    o.total_pagado,
    GREATEST(0::numeric(10,2), o.saldo_pendiente) AS saldo_pendiente,
    o.estado,
    m.anio_lectivo_id,
    al.anio AS anio_lectivo,
    s.nivel_id,
    s.grado_id,
    m.seccion_id,
    TRIM(
        COALESCE(e.apellido_paterno_estudiante, '') || ' ' ||
        COALESCE(e.apellido_materno_estudiante, '') || ', ' ||
        COALESCE(e.nombres_estudiante, '')
    ) AS nombre_estudiante,
    e.numero_documento AS dni_estudiante
FROM public.obligaciones_pago o
JOIN public.matriculas m ON m.id = o.matricula_id
JOIN public.estudiantes e ON e.id = m.estudiante_id
LEFT JOIN public.secciones s ON s.id = m.seccion_id
LEFT JOIN public.anios_lectivos al ON al.id = m.anio_lectivo_id;

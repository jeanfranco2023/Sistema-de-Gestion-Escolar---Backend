-- RNF03: habilitar seguridad por filas en las tablas creadas despues del esquema consolidado.
-- Mismo patron que B49: RLS activada sin politicas, de modo que solo el rol propietario
-- (el backend) accede; el acceso directo por la API publica de Supabase queda denegado.
-- flyway_schema_history se deja fuera a proposito: la administra Flyway.
ALTER TABLE IF EXISTS public.auditoria_accesos_api ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.citas_entrevistas ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.eventos_calendario_escolar ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.expedientes_empleados_documentos ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.ficha_salud_estudiante ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.historial_cambios_seccion ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.historial_estados_incidencia ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.justificaciones_apoderado ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.parametros_institucionales ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.password_reset_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.salidas_estudiantes ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.suplencias_docentes ENABLE ROW LEVEL SECURITY;

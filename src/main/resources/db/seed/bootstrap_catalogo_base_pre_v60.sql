-- Script de inicialización idempotente pre-V60 para entornos construidos desde cero.
-- No altera migraciones Flyway V1..V65 (solo debe ejecutarse manualmente antes de migrar
-- una base completamente vacía cuando B49 crea el esquema sin datos catálogo iniciales).

INSERT INTO public.niveles (id, codigo_nivel, nombre_nivel)
VALUES
  (1, 'INICIAL', 'Inicial'),
  (2, 'PRIMARIA', 'Primaria'),
  (3, 'SECUNDARIA', 'Secundaria')
ON CONFLICT (id) DO NOTHING;

SELECT setval(
  pg_get_serial_sequence('public.niveles', 'id'),
  GREATEST((SELECT COALESCE(MAX(id), 1) FROM public.niveles), 1),
  true
);

INSERT INTO public.areas_curriculares (id, nivel_id, codigo_area, nombre_area)
VALUES
  (1,  1, 'INI_COM', 'Comunicación'),
  (2,  1, 'INI_MAT', 'Matemática'),
  (3,  1, 'INI_PS',  'Personal Social'),
  (4,  1, 'INI_CYT', 'Ciencia y Tecnología'),
  (5,  1, 'INI_PSI', 'Psicomotricidad'),
  (6,  1, 'INI_ING', 'Inglés'),
  (7,  2, 'PRI_PS',  'Personal Social'),
  (10, 2, 'PRI_COM', 'Comunicación'),
  (14, 2, 'PRI_MAT', 'Matemática'),
  (15, 2, 'PRI_CYT', 'Ciencia y Tecnología'),
  (16, 3, 'SEC_CYT', 'Ciencia y Tecnología'),
  (17, 3, 'SEC_CCSS','Ciencias Sociales'),
  (21, 3, 'SEC_COM', 'Comunicación'),
  (25, 3, 'SEC_MAT', 'Matemática'),
  (26, 3, 'SEC_ART', 'Arte y Cultura'),
  (27, 2, 'PRI_ING', 'Inglés'),
  (28, 3, 'SEC_ING', 'Inglés'),
  (29, 1, 'INI_ART', 'Arte'),
  (30, 1, 'INI_REL', 'Educación Religiosa'),
  (31, 1, 'INI_EF',  'Educación Física')
ON CONFLICT (id) DO NOTHING;

SELECT setval(
  pg_get_serial_sequence('public.areas_curriculares', 'id'),
  GREATEST((SELECT COALESCE(MAX(id), 1) FROM public.areas_curriculares), 1),
  true
);

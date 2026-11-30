-- RF33: Caducidad de contraseña a 90 días (parametrizable)
ALTER TABLE public.usuarios
  ADD COLUMN IF NOT EXISTS fecha_ultimo_cambio_password timestamp with time zone;

UPDATE public.usuarios
SET fecha_ultimo_cambio_password = CURRENT_TIMESTAMP
WHERE fecha_ultimo_cambio_password IS NULL;

ALTER TABLE public.usuarios
  ALTER COLUMN fecha_ultimo_cambio_password SET DEFAULT CURRENT_TIMESTAMP;

ALTER TABLE public.usuarios
  ALTER COLUMN fecha_ultimo_cambio_password SET NOT NULL;

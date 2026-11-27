-- Fase 8: última conexión visible en los perfiles.
ALTER TABLE public.perfiles
    ADD COLUMN IF NOT EXISTS ultimo_acceso timestamptz;

-- La app actualiza únicamente el perfil de la sesión autenticada.
-- La política perfiles_propios_update de la migración de estados restringe esa escritura.

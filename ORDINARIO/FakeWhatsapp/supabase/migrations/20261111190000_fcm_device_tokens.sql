-- Fase 9: almacena un token FCM por dispositivo.
ALTER TABLE public.dispositivos
    ADD COLUMN IF NOT EXISTS token_push text;

CREATE INDEX IF NOT EXISTS dispositivos_token_push_idx
    ON public.dispositivos (token_push)
    WHERE token_push IS NOT NULL;

-- Los usuarios autenticados solo pueden registrar y actualizar sus dispositivos.
ALTER TABLE public.dispositivos ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public'
            AND tablename = 'dispositivos'
            AND policyname = 'dispositivos_propios'
    ) THEN
        CREATE POLICY dispositivos_propios ON public.dispositivos
            FOR ALL TO authenticated
            USING (perfil_id = auth.uid())
            WITH CHECK (perfil_id = auth.uid());
    END IF;
END $$;

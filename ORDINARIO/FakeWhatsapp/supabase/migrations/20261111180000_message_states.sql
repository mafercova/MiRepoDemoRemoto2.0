-- Fase 8: estados de mensajes, presencia y escritura.
ALTER TABLE public.mensajes
    ADD COLUMN IF NOT EXISTS recibido_en timestamptz,
    ADD COLUMN IF NOT EXISTS leido_en timestamptz;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'dispositivos'
            AND column_name = 'ultima_conexion'
    ) AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'dispositivos'
            AND column_name = 'ultimo_acceso'
    ) THEN
        ALTER TABLE public.dispositivos RENAME COLUMN ultima_conexion TO ultimo_acceso;
    ELSE
        ALTER TABLE public.dispositivos
            ADD COLUMN IF NOT EXISTS ultimo_acceso timestamptz;
    END IF;
END $$;

CREATE TABLE IF NOT EXISTS public.escribiendo (
    conversacion_id uuid NOT NULL REFERENCES public.conversaciones(id) ON DELETE CASCADE,
    perfil_id uuid NOT NULL REFERENCES public.perfiles(id) ON DELETE CASCADE,
    activo boolean NOT NULL DEFAULT false,
    actualizado_en timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (conversacion_id, perfil_id)
);

ALTER TABLE public.mensajes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.escribiendo ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.dispositivos ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.perfiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.conversaciones ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.conversaciones_miembros ENABLE ROW LEVEL SECURITY;

CREATE OR REPLACE FUNCTION public.es_miembro_conversacion(
    p_conversacion_id uuid,
    p_perfil_id uuid
) RETURNS boolean
LANGUAGE sql
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.conversaciones_miembros
        WHERE conversacion_id = p_conversacion_id
            AND perfil_id = p_perfil_id
    );
$$;

CREATE OR REPLACE FUNCTION public.es_creador_conversacion(
    p_conversacion_id uuid,
    p_perfil_id uuid
) RETURNS boolean
LANGUAGE sql
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.conversaciones
        WHERE id = p_conversacion_id
            AND creado_por = p_perfil_id
    );
$$;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'perfiles'
            AND policyname = 'perfiles_usuarios_autenticados'
    ) THEN
        CREATE POLICY perfiles_usuarios_autenticados ON public.perfiles
            FOR SELECT TO authenticated USING (true);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'perfiles'
            AND policyname = 'perfiles_propios_insert'
    ) THEN
        CREATE POLICY perfiles_propios_insert ON public.perfiles
            FOR INSERT TO authenticated WITH CHECK (id = auth.uid());
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'perfiles'
            AND policyname = 'perfiles_propios_update'
    ) THEN
        CREATE POLICY perfiles_propios_update ON public.perfiles
            FOR UPDATE TO authenticated USING (id = auth.uid())
            WITH CHECK (id = auth.uid());
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'conversaciones'
            AND policyname = 'conversaciones_miembros_select'
    ) THEN
        CREATE POLICY conversaciones_miembros_select ON public.conversaciones
            FOR SELECT TO authenticated USING (
                public.es_miembro_conversacion(conversaciones.id, auth.uid())
            );
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'conversaciones'
            AND policyname = 'conversaciones_propio_creador'
    ) THEN
        CREATE POLICY conversaciones_propio_creador ON public.conversaciones
            FOR INSERT TO authenticated WITH CHECK (creado_por = auth.uid());
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'conversaciones_miembros'
            AND policyname = 'miembros_conversacion_select'
    ) THEN
        CREATE POLICY miembros_conversacion_select ON public.conversaciones_miembros
            FOR SELECT TO authenticated USING (
                public.es_miembro_conversacion(conversacion_id, auth.uid())
            );
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'conversaciones_miembros'
            AND policyname = 'miembros_conversacion_insert'
    ) THEN
        CREATE POLICY miembros_conversacion_insert ON public.conversaciones_miembros
            FOR INSERT TO authenticated WITH CHECK (
                public.es_creador_conversacion(conversacion_id, auth.uid())
            );
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'mensajes'
            AND policyname = 'mensajes_select_miembros'
    ) THEN
        CREATE POLICY mensajes_select_miembros ON public.mensajes
            FOR SELECT USING (
                public.es_miembro_conversacion(mensajes.conversacion_id, auth.uid())
            );
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'mensajes'
            AND policyname = 'mensajes_insert_propios'
    ) THEN
        CREATE POLICY mensajes_insert_propios ON public.mensajes
            FOR INSERT WITH CHECK (
                remitente_id = auth.uid()
                AND public.es_miembro_conversacion(mensajes.conversacion_id, auth.uid())
            );
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'mensajes'
            AND policyname = 'mensajes_update_miembros'
    ) THEN
        CREATE POLICY mensajes_update_miembros ON public.mensajes
            FOR UPDATE USING (
                public.es_miembro_conversacion(mensajes.conversacion_id, auth.uid())
            ) WITH CHECK (
                public.es_miembro_conversacion(mensajes.conversacion_id, auth.uid())
            );
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'escribiendo'
            AND policyname = 'escribiendo_miembros'
    ) THEN
        CREATE POLICY escribiendo_miembros ON public.escribiendo
            FOR ALL USING (
                public.es_miembro_conversacion(escribiendo.conversacion_id, auth.uid())
            ) WITH CHECK (
                perfil_id = auth.uid()
                AND public.es_miembro_conversacion(escribiendo.conversacion_id, auth.uid())
            );
    END IF;

    IF NOT EXISTS (
            SELECT 1 FROM pg_policies
            WHERE schemaname = 'public' AND tablename = 'dispositivos'
                AND policyname = 'dispositivos_propios'
    ) THEN
            CREATE POLICY dispositivos_propios ON public.dispositivos
                FOR ALL USING (perfil_id = auth.uid())
                WITH CHECK (perfil_id = auth.uid());
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS mensajes_conversacion_estado_idx
    ON public.mensajes (conversacion_id, enviado_en);

CREATE INDEX IF NOT EXISTS dispositivos_ultimo_acceso_idx
    ON public.dispositivos (ultimo_acceso);

DO $$
BEGIN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.mensajes;
EXCEPTION
    WHEN duplicate_object THEN NULL;
END $$;

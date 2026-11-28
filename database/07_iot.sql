BEGIN;
SET LOCAL lock_timeout = '5s';
CREATE TABLE public.dispositivos_iot (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), usuario_id uuid NOT NULL REFERENCES public.usuarios(id),
 nombre varchar(80) NOT NULL CHECK (length(trim(nombre))>0), tipo varchar(40) NOT NULL,
 fecha_creacion timestamptz NOT NULL DEFAULT now(), fecha_desvinculacion timestamptz,
 UNIQUE(usuario_id,id), CHECK(fecha_desvinculacion IS NULL OR fecha_desvinculacion>=fecha_creacion)
);
CREATE TABLE public.lecturas_sensor (
 id uuid PRIMARY KEY, usuario_id uuid NOT NULL, dispositivo_id uuid NOT NULL,
 magnitud varchar(40) NOT NULL, unidad varchar(20) NOT NULL, valor double precision NOT NULL CHECK(valor > '-Infinity'::float8 AND valor < 'Infinity'::float8),
 fecha_medicion timestamptz NOT NULL, fecha_recepcion timestamptz NOT NULL DEFAULT now(),
 FOREIGN KEY(usuario_id,dispositivo_id) REFERENCES public.dispositivos_iot(usuario_id,id)
);
CREATE INDEX lecturas_dispositivo_fecha ON public.lecturas_sensor(usuario_id,dispositivo_id,fecha_medicion DESC,id);
CREATE TABLE public.alertas (
 id uuid PRIMARY KEY, usuario_id uuid NOT NULL REFERENCES public.usuarios(id),
 tipo varchar(40) NOT NULL, fecha timestamptz NOT NULL, fecha_reconocimiento timestamptz,
 CHECK(fecha_reconocimiento IS NULL OR fecha_reconocimiento>=fecha)
);
CREATE INDEX alertas_usuario_fecha ON public.alertas(usuario_id,fecha DESC,id);
CREATE TABLE public.episodios (
 id uuid PRIMARY KEY, usuario_id uuid NOT NULL REFERENCES public.usuarios(id),
 fecha_inicio timestamptz NOT NULL, fecha_fin timestamptz NOT NULL CHECK(fecha_fin>=fecha_inicio),
 tipo varchar(40) NOT NULL
);
CREATE INDEX episodios_usuario_fecha ON public.episodios(usuario_id,fecha_inicio DESC,id);
CREATE TABLE public.preferencias_usuario (
 usuario_id uuid PRIMARY KEY REFERENCES public.usuarios(id), tema varchar(10) NOT NULL DEFAULT 'CLARO' CHECK(tema IN ('CLARO','OSCURO')),
 actualizado_en timestamptz NOT NULL DEFAULT now()
);
REVOKE ALL ON public.dispositivos_iot,public.lecturas_sensor,public.alertas,public.episodios,public.preferencias_usuario FROM PUBLIC,narco_api;
GRANT SELECT ON public.dispositivos_iot,public.lecturas_sensor,public.alertas,public.episodios,public.preferencias_usuario TO narco_api;
GRANT INSERT(usuario_id,nombre,tipo), UPDATE(fecha_desvinculacion) ON public.dispositivos_iot TO narco_api;
GRANT INSERT(id,usuario_id,dispositivo_id,magnitud,unidad,valor,fecha_medicion) ON public.lecturas_sensor TO narco_api;
GRANT UPDATE(fecha_reconocimiento) ON public.alertas TO narco_api;
GRANT INSERT(usuario_id,tema), UPDATE(tema,actualizado_en) ON public.preferencias_usuario TO narco_api;
COMMIT;

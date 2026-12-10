-- Apply once before installing the app version that displays numero_muestra.
-- The timestamp prefix preserves capture-time order, including offline uploads.

alter table public.muestras
    add column if not exists numero_muestra text;

create sequence if not exists public.muestra_numero_sufijo_seq;

create or replace function public.asignar_numero_muestra()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    if new.numero_muestra is null and new.estado <> 'BORRADOR' then
        new.numero_muestra :=
            'M-' ||
            to_char(
                to_timestamp(new.fecha_hora::double precision / 1000.0)
                    at time zone 'America/Santiago',
                'YYYYMMDD-HH24MISS-MS'
            ) ||
            '-' ||
            lpad(nextval('public.muestra_numero_sufijo_seq')::text, 6, '0');
    end if;
    return new;
end;
$$;

revoke all on function public.asignar_numero_muestra() from public, anon, authenticated;

drop trigger if exists muestras_asignar_numero on public.muestras;
create trigger muestras_asignar_numero
before insert or update of estado on public.muestras
for each row execute function public.asignar_numero_muestra();

with numeradas as (
    select
        id,
        fecha_hora,
        row_number() over (order by fecha_hora, id) as sufijo
    from public.muestras
    where estado <> 'BORRADOR'
      and numero_muestra is null
)
update public.muestras as m
set numero_muestra =
    'M-' ||
    to_char(
        to_timestamp(n.fecha_hora::double precision / 1000.0)
            at time zone 'America/Santiago',
        'YYYYMMDD-HH24MISS-MS'
    ) ||
    '-' ||
    lpad(n.sufijo::text, 6, '0')
from numeradas as n
where m.id = n.id;

do $$
declare
    v_max_sufijo bigint;
begin
    select max(substring(numero_muestra from '([0-9]+)$')::bigint)
    into v_max_sufijo
    from public.muestras
    where numero_muestra is not null;

    perform setval(
        'public.muestra_numero_sufijo_seq',
        coalesce(v_max_sufijo, 1),
        v_max_sufijo is not null
    );
end;
$$;

create unique index if not exists muestras_numero_muestra_uidx
    on public.muestras (numero_muestra)
    where numero_muestra is not null;

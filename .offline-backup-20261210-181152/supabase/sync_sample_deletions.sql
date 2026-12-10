-- Apply after sync_samples.sql.
-- Deleted sample IDs are retained so each device can remove its local synced copy on its next sync.

create table if not exists public.muestras_eliminadas (
    muestra_id text primary key,
    propietario_supabase_id uuid,
    estado text not null,
    eliminada_en timestamptz not null default now()
);

alter table public.muestras_eliminadas enable row level security;
revoke all on table public.muestras_eliminadas from anon, authenticated;

create or replace function public.registrar_eliminacion_muestra()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    if old.estado is distinct from 'BORRADOR' then
        insert into public.muestras_eliminadas (
            muestra_id,
            propietario_supabase_id,
            estado,
            eliminada_en
        )
        values (
            old.id,
            old.propietario_supabase_id,
            old.estado,
            now()
        )
        on conflict (muestra_id) do update
        set propietario_supabase_id = excluded.propietario_supabase_id,
            estado = excluded.estado,
            eliminada_en = excluded.eliminada_en;
    end if;
    return old;
end;
$$;

create or replace function public.limpiar_eliminacion_muestra_reinsertada()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    delete from public.muestras_eliminadas
    where muestra_id = new.id;
    return new;
end;
$$;

revoke all on function public.registrar_eliminacion_muestra() from public, anon, authenticated;
revoke all on function public.limpiar_eliminacion_muestra_reinsertada() from public, anon, authenticated;

drop trigger if exists muestras_registrar_eliminacion on public.muestras;
create trigger muestras_registrar_eliminacion
after delete on public.muestras
for each row execute function public.registrar_eliminacion_muestra();

drop trigger if exists muestras_limpiar_eliminacion_reinsertada on public.muestras;
create trigger muestras_limpiar_eliminacion_reinsertada
after insert on public.muestras
for each row execute function public.limpiar_eliminacion_muestra_reinsertada();

create or replace function public.list_deleted_muestras_for_sync()
returns table (sample_id text)
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user_id uuid := auth.uid();
    v_role text;
begin
    if v_user_id is null then
        raise exception 'authentication_required' using errcode = '42501';
    end if;

    v_role := public.current_app_role();

    return query
    select e.muestra_id
    from public.muestras_eliminadas as e
    where e.estado <> 'BORRADOR'
      and (
          e.propietario_supabase_id = v_user_id
          or v_role = 'ADMINISTRADOR_ACADEMICO'
          or v_role = 'SUPERVISOR'
          or (v_role = 'ANALISTA' and e.estado = 'VALIDADO')
      );
end;
$$;

revoke all on function public.list_deleted_muestras_for_sync() from public, anon;
grant execute on function public.list_deleted_muestras_for_sync() to authenticated;

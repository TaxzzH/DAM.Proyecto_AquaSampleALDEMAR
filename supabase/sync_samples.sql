-- Apply after reviewing the current policies on public.muestras.
-- This migration uses RPCs for all client writes; direct table writes are revoked.

alter table public.muestras
    add column if not exists revision_version bigint not null default 0,
    add column if not exists ultima_revision_por uuid references auth.users(id),
    add column if not exists ultima_revision_en timestamptz;

create or replace function public.current_app_role()
returns text
language sql
stable
security definer
set search_path = ''
as $$
    select upper(trim(u.rol))
    from public.usuarios as u
    where u.id = (select auth.uid())::text
    limit 1;
$$;

revoke all on function public.current_app_role() from public, anon;
grant execute on function public.current_app_role() to authenticated;

create or replace function public.submit_operator_sample(
    p_expected_version bigint,
    p_sample jsonb
)
returns setof public.muestras
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user_id uuid := auth.uid();
    v_role text;
    v_id text;
    v_owner_id uuid;
    v_state text;
    v_current public.muestras%rowtype;
begin
    if v_user_id is null then
        raise exception 'authentication_required' using errcode = '42501';
    end if;

    v_role := public.current_app_role();
    if v_role is distinct from 'OPERADOR' then
        raise exception 'operator_role_required' using errcode = '42501';
    end if;

    v_id := p_sample ->> 'id';
    v_owner_id := nullif(p_sample ->> 'propietario_supabase_id', '')::uuid;
    v_state := p_sample ->> 'estado';

    if v_id is null or v_owner_id is distinct from v_user_id then
        raise exception 'sample_owner_mismatch' using errcode = '42501';
    end if;

    select *
    into v_current
    from public.muestras
    where id = v_id
    for update;

    if not found then
        if coalesce(p_expected_version, 0) <> 0 or v_state <> 'PENDIENTE' then
            raise exception 'revision_conflict' using errcode = '40001';
        end if;

        return query
        insert into public.muestras (
            id, fecha_hora, centro, tren, linea, tramo_cm, operador, conteo,
            calibre_mm, foto_url, observaciones, estado, comentario_supervisor,
            propietario_supabase_id, revision_version
        )
        values (
            v_id,
            (p_sample ->> 'fecha_hora')::bigint,
            p_sample ->> 'centro',
            p_sample ->> 'tren',
            p_sample ->> 'linea',
            (p_sample ->> 'tramo_cm')::integer,
            p_sample ->> 'operador',
            (p_sample ->> 'conteo')::integer,
            nullif(p_sample ->> 'calibre_mm', '')::double precision,
            nullif(p_sample ->> 'foto_url', ''),
            coalesce(p_sample ->> 'observaciones', ''),
            'PENDIENTE',
            coalesce(p_sample ->> 'comentario_supervisor', ''),
            v_user_id,
            1
        )
        returning *;
        return;
    end if;

    if v_current.propietario_supabase_id = v_user_id
       and v_current.revision_version = p_expected_version + 1
       and v_current.estado = v_state
       and v_current.fecha_hora = (p_sample ->> 'fecha_hora')::bigint
       and v_current.centro = p_sample ->> 'centro'
       and v_current.tren = p_sample ->> 'tren'
       and v_current.linea = p_sample ->> 'linea'
       and v_current.tramo_cm = (p_sample ->> 'tramo_cm')::integer
       and v_current.operador = p_sample ->> 'operador'
       and v_current.conteo = (p_sample ->> 'conteo')::integer
       and v_current.calibre_mm is not distinct from nullif(p_sample ->> 'calibre_mm', '')::double precision
       and v_current.foto_url is not distinct from nullif(p_sample ->> 'foto_url', '')
       and v_current.observaciones = coalesce(p_sample ->> 'observaciones', '')
       and v_current.comentario_supervisor = coalesce(p_sample ->> 'comentario_supervisor', '') then
        return query select * from public.muestras where id = v_id;
        return;
    end if;

    if v_current.propietario_supabase_id is distinct from v_user_id
       or v_current.estado <> 'OBSERVADO'
       or v_state <> 'CORREGIDO'
       or v_current.revision_version <> p_expected_version then
        raise exception 'revision_conflict' using errcode = '40001';
    end if;

    return query
    update public.muestras
    set fecha_hora = (p_sample ->> 'fecha_hora')::bigint,
        centro = p_sample ->> 'centro',
        tren = p_sample ->> 'tren',
        linea = p_sample ->> 'linea',
        tramo_cm = (p_sample ->> 'tramo_cm')::integer,
        operador = p_sample ->> 'operador',
        conteo = (p_sample ->> 'conteo')::integer,
        calibre_mm = nullif(p_sample ->> 'calibre_mm', '')::double precision,
        foto_url = nullif(p_sample ->> 'foto_url', ''),
        observaciones = coalesce(p_sample ->> 'observaciones', ''),
        estado = 'CORREGIDO',
        comentario_supervisor = coalesce(p_sample ->> 'comentario_supervisor', ''),
        revision_version = revision_version + 1,
        ultima_revision_por = null,
        ultima_revision_en = null
    where id = v_id
    returning *;
end;
$$;

create or replace function public.review_sample(
    p_sample_id text,
    p_expected_version bigint,
    p_new_state text,
    p_comment text
)
returns setof public.muestras
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user_id uuid := auth.uid();
    v_role text;
    v_current public.muestras%rowtype;
begin
    if v_user_id is null then
        raise exception 'authentication_required' using errcode = '42501';
    end if;

    v_role := public.current_app_role();
    if v_role is distinct from 'SUPERVISOR' then
        raise exception 'supervisor_role_required' using errcode = '42501';
    end if;

    if p_new_state not in ('OBSERVADO', 'VALIDADO') then
        raise exception 'invalid_review_state' using errcode = '22023';
    end if;

    if p_new_state = 'OBSERVADO' and char_length(trim(coalesce(p_comment, ''))) < 5 then
        raise exception 'observation_comment_too_short' using errcode = '22023';
    end if;

    select *
    into v_current
    from public.muestras
    where id = p_sample_id
    for update;

    if found
       and v_current.ultima_revision_por = v_user_id
       and v_current.revision_version = p_expected_version + 1
       and v_current.estado = p_new_state
       and (
            (p_new_state = 'OBSERVADO' and v_current.comentario_supervisor = trim(coalesce(p_comment, '')))
            or (p_new_state = 'VALIDADO' and v_current.comentario_supervisor = '')
       ) then
        return query select * from public.muestras where id = p_sample_id;
        return;
    end if;

    if not found
       or v_current.estado not in ('PENDIENTE', 'CORREGIDO')
       or v_current.revision_version <> p_expected_version then
        raise exception 'revision_conflict' using errcode = '40001';
    end if;

    return query
    update public.muestras
    set estado = p_new_state,
        comentario_supervisor = case
            when p_new_state = 'OBSERVADO' then trim(p_comment)
            else ''
        end,
        revision_version = revision_version + 1,
        ultima_revision_por = v_user_id,
        ultima_revision_en = now()
    where id = p_sample_id
    returning *;
end;
$$;

revoke all on function public.submit_operator_sample(bigint, jsonb) from public, anon;
revoke all on function public.review_sample(text, bigint, text, text) from public, anon;
grant execute on function public.submit_operator_sample(bigint, jsonb) to authenticated;
grant execute on function public.review_sample(text, bigint, text, text) to authenticated;

drop policy if exists "muestras_select_segun_rol" on public.muestras;
drop policy if exists "muestras_insert_operador_propietario" on public.muestras;
drop policy if exists "muestras_update_operador_propietario" on public.muestras;
drop policy if exists "sync_muestras_select_by_role" on public.muestras;

alter table public.muestras enable row level security;
revoke insert, update, delete on table public.muestras from anon, authenticated;
grant select on table public.muestras to authenticated;

create policy "sync_muestras_select_by_role"
on public.muestras
for select
to authenticated
using (
    propietario_supabase_id = (select auth.uid())
    or (select public.current_app_role()) = 'ADMINISTRADOR_ACADEMICO'
    or (
        (select public.current_app_role()) = 'SUPERVISOR'
        and estado <> 'BORRADOR'
    )
    or (
        (select public.current_app_role()) = 'ANALISTA'
        and estado = 'VALIDADO'
    )
);

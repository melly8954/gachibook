-- 운영 기록 (012 data-model). 대상이 지워진 뒤에도 남아야 하므로 외래 키를 두지 않는다 (012 research R3)

-- 작업 기록 (1장)
create table audit_log (
    id             bigint generated always as identity primary key,
    operator_id    bigint       not null,
    -- 처리할 때의 값 (012 FR-009)
    operator_name  varchar(50)  not null,
    operator_email varchar(254) not null,
    action         varchar(40)  not null,
    target_type    varchar(20)  not null check (target_type in
                       ('HOST', 'PROGRAM', 'CATEGORY', 'TERMS', 'PRICE_RANGE', 'BANNER', 'RECOMMENDATION', 'NOTICE',
                        'OPERATOR', 'AUDIT_MONTH')),
    target_id      bigint,
    target_name    varchar(320),
    -- 사유와 값에 정보가 있을 수 있는 회원
    member_id      bigint,
    reason         varchar(500) check (reason <> ''),
    changes        jsonb check (jsonb_typeof(changes) = 'array'),
    client_address varchar(64)  not null check (client_address <> ''),
    created_at     timestamptz  not null,
    -- 회원의 이름을 글로 남기지 않음 (012 research R5)
    constraint audit_log_host_target check (
        (target_type = 'HOST') = (target_name is null) and (target_type <> 'HOST' or target_id = member_id)),
    constraint audit_log_member check ((target_type in ('HOST', 'PROGRAM')) = (member_id is not null)),
    -- 회원의 개인정보를 지울 때만 비움
    constraint audit_log_erased check (changes is not null or (member_id is not null and reason is null))
);

create index audit_log_created_at on audit_log (created_at desc, id desc);
create index audit_log_operator_id on audit_log (operator_id, created_at desc);
create index audit_log_member_id on audit_log (member_id);

-- 접근 기록 (2장)
create table access_log (
    id                 bigint generated always as identity primary key,
    kind               varchar(15) not null check (kind in
                           ('DETAIL', 'LIST', 'SEARCH', 'EXPORT', 'LOGIN_SUCCESS', 'LOGIN_FAILURE')),
    actor_type         varchar(10) not null check (actor_type in ('OPERATOR', 'HOST')),
    operator_id        bigint,
    operator_name      varchar(50),
    operator_email     varchar(254),
    login_email        varchar(254),
    host_member_id     bigint,
    screen             varchar(4),
    subject_member_ids bigint[]    not null,
    conditions         jsonb       not null check (jsonb_typeof(conditions) = 'array'),
    result_count       integer check (result_count >= 0),
    original           boolean,
    reason             varchar(500) check (reason <> ''),
    client_address     varchar(64) not null check (client_address <> ''),
    created_at         timestamptz not null,
    constraint access_log_actor check (case
        when actor_type = 'HOST' then host_member_id is not null and kind in ('DETAIL', 'LIST', 'SEARCH')
             and num_nonnulls(operator_id, operator_name, operator_email) = 0
        -- 없는 이메일로 로그인하면 운영자를 알 수 없음
        when kind = 'LOGIN_FAILURE' then num_nonnulls(host_member_id, operator_name, operator_email) = 0
        else host_member_id is null and num_nonnulls(operator_id, operator_name, operator_email) = 3
        end),
    constraint access_log_login check (
        (kind in ('LOGIN_SUCCESS', 'LOGIN_FAILURE')) = (login_email is not null)
        and (login_email is null) = (screen is not null)),
    constraint access_log_list check (kind <> 'LIST' or actor_type = 'HOST'),
    constraint access_log_subjects check ((kind in ('DETAIL', 'LIST')) = (cardinality(subject_member_ids) > 0)),
    constraint access_log_conditions check (case
        when kind = 'SEARCH' then conditions <> '[]'
        when kind in ('LIST', 'EXPORT') then true
        else conditions = '[]'
        end),
    constraint access_log_export check (
        num_nonnulls(result_count, original) = case when kind = 'EXPORT' then 2 else 0 end
        and coalesce(original, false) = (reason is not null))
);

create index access_log_created_at on access_log (created_at desc, id desc);
create index access_log_operator_id on access_log (operator_id, created_at desc);
create index access_log_host_member_id on access_log (host_member_id, created_at desc);

-- 파기 기록 (3장)
create table purge_log (
    id           bigint generated always as identity primary key,
    member_id    bigint       not null,
    items        jsonb        not null check (jsonb_typeof(items) = 'array' and items <> '[]'),
    reason       varchar(100) not null check (reason <> ''),
    processed_by varchar(50)  not null check (processed_by <> ''),
    created_at   timestamptz  not null
);

create index purge_log_created_at on purge_log (created_at desc, id desc);
create index purge_log_member_id on purge_log (member_id);

-- 점검 표시 (4장)
create table audit_check (
    id             bigint generated always as identity primary key,
    -- 그 달의 1일
    month          date         not null check (extract(day from month) = 1),
    operator_id    bigint       not null,
    operator_name  varchar(50)  not null,
    operator_email varchar(254) not null,
    memo           varchar(500) check (memo <> ''),
    created_at     timestamptz  not null,
    -- 두 사람이 동시에 표시할 때 서버가 이 이름으로 이미 표시했는지 판단
    constraint audit_check_month_unique unique (month)
);

-- 고치거나 지울 수 없게 하는 규칙 (5장, 012 FR-007)
create function reject_audit_change() returns trigger language plpgsql as $$
begin
    raise exception '운영 기록은 고치거나 지울 수 없음: % %', tg_table_name, tg_op;
end $$;

-- 보관 기간이 지난 행의 삭제만 허용. 작업 기록은 대상이 운영자 계정이면 더 오래 둔다 (012 FR-008)
create function protect_audit_delete() returns trigger language plpgsql as $$
declare
    keep interval := interval '1 year';
begin
    -- 조건을 나눠야 target_type 열이 없는 테이블에서 읽지 않음
    if tg_table_name = 'audit_log' then
        if old.target_type = 'OPERATOR' then
            keep := interval '3 years';
        end if;
    end if;
    if old.created_at >= now() - keep then
        raise exception '운영 기록은 고치거나 지울 수 없음: % %', tg_table_name, tg_op;
    end if;
    return old;
end $$;

-- 회원의 개인정보를 지운 뒤 사유와 전후 값을 비우는 것만 허용 (012 FR-009)
create function protect_audit_log_update() returns trigger language plpgsql as $$
begin
    if new.reason is null and new.changes is null
       and to_jsonb(new) - 'reason' - 'changes' = to_jsonb(old) - 'reason' - 'changes'
       and exists (select 1 from member where id = old.member_id and status = 'DELETED') then
        return new;
    end if;
    raise exception '운영 기록은 고치거나 지울 수 없음: % %', tg_table_name, tg_op;
end $$;

create trigger audit_log_update before update on audit_log
    for each row execute function protect_audit_log_update();
create trigger access_log_update before update on access_log
    for each row execute function reject_audit_change();
create trigger purge_log_update before update on purge_log
    for each row execute function reject_audit_change();
create trigger audit_check_update before update on audit_check
    for each row execute function reject_audit_change();

create trigger audit_log_delete before delete on audit_log
    for each row execute function protect_audit_delete();
create trigger access_log_delete before delete on access_log
    for each row execute function protect_audit_delete();
create trigger purge_log_delete before delete on purge_log
    for each row execute function protect_audit_delete();
create trigger audit_check_delete before delete on audit_check
    for each row execute function protect_audit_delete();

create trigger audit_log_truncate before truncate on audit_log
    for each statement execute function reject_audit_change();
create trigger access_log_truncate before truncate on access_log
    for each statement execute function reject_audit_change();
create trigger purge_log_truncate before truncate on purge_log
    for each statement execute function reject_audit_change();
create trigger audit_check_truncate before truncate on audit_check
    for each statement execute function reject_audit_change();

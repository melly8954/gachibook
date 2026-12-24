-- 운영자 계정 (002 data-model 1장)
create table operator_account (
    id                       bigint generated always as identity primary key,
    -- 실행 환경과 관계없이 한글을 가나다순으로 정렬
    name                     varchar(50) collate "C" not null,
    email                    varchar(254) not null unique,
    password_hash            varchar(100) not null,
    password_change_required boolean      not null,
    temp_password_expires_at timestamptz,
    role_super_admin         boolean      not null,
    role_operations          boolean      not null,
    role_content             boolean      not null,
    active                   boolean      not null,
    otp_secret               bytea,
    otp_last_used_step       bigint,
    session_epoch            integer      not null,
    last_login_at            timestamptz,
    version                  bigint       not null,
    created_at               timestamptz  not null,
    updated_at               timestamptz  not null,
    -- 002 FR-001: 역할은 하나 이상이고 최고 관리자는 다른 역할과 함께 가질 수 없음
    constraint operator_account_roles check (role_super_admin <> (role_operations or role_content)),
    constraint operator_account_temp_password check (password_change_required = (temp_password_expires_at is not null))
);

-- 운영자 로그인 기록 (002 data-model 2장)
create table operator_session (
    id                 uuid primary key,
    operator_id        bigint      not null references operator_account (id),
    refresh_token_hash bytea       not null unique,
    session_epoch      integer     not null,
    otp_verified       boolean     not null,
    pending_otp_secret bytea,
    created_at         timestamptz not null,
    last_used_at       timestamptz not null,
    expires_at         timestamptz not null
);

-- 로그인 연속 실패. 회원 로그인도 함께 쓴다 (002 data-model 3장)
create table login_failure (
    principal_type varchar(10)  not null check (principal_type in ('MEMBER', 'OPERATOR')),
    email          varchar(254) not null,
    failure_count  integer      not null,
    last_failed_at timestamptz  not null,
    blocked_until  timestamptz,
    primary key (principal_type, email)
);

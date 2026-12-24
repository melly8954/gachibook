-- 회원 (004 data-model 1장). created_at이 가입 시각이다
create table member (
    id                    bigint generated always as identity primary key,
    email                 varchar(254),
    password_hash         varchar(100),
    -- 실행 환경과 관계없이 한글을 가나다순으로 정렬
    name                  varchar(50) collate "C" check (name <> ''),
    phone                 varchar(11) check (phone ~ '^[0-9]+$'),
    status                varchar(12) not null check (status in ('ACTIVE', 'WITHDRAWING', 'DELETED')),
    withdrawn_at          timestamptz,
    deletion_scheduled_at timestamptz,
    deleted_at            timestamptz,
    session_epoch         integer     not null,
    version               bigint      not null,
    created_at            timestamptz not null,
    updated_at            timestamptz not null,
    -- 동시에 가입할 때 서버가 이 이름으로 이미 가입한 이메일인지 판단
    constraint member_email_unique unique (email),
    -- 삭제한 회원에게 개인정보가 하나라도 남지 않게 막음 (004 FR-004)
    constraint member_personal_data check (
        num_nonnulls(email, password_hash, name, phone) = case when status = 'DELETED' then 0 else 4 end),
    constraint member_withdrawal check (
        num_nonnulls(withdrawn_at, deletion_scheduled_at) = case when status = 'ACTIVE' then 0 else 2 end),
    constraint member_deleted_at check ((status = 'DELETED') = (deleted_at is not null))
);

-- 회원 로그인 기록 (004 data-model 2장)
create table member_session (
    id                 uuid primary key,
    member_id          bigint      not null references member (id),
    kind               varchar(12) not null check (kind in ('WEB', 'WEB_REMEMBER', 'APP')),
    refresh_token_hash bytea       not null unique,
    session_epoch      integer     not null,
    created_at         timestamptz not null,
    last_used_at       timestamptz not null
);

-- 비밀번호 변경과 탈퇴가 그 회원의 기록을 모두 지움
create index member_session_member_id on member_session (member_id);

-- 이메일 인증 (004 data-model 3장)
create table email_verification (
    email               varchar(254) primary key,
    code_hash           varchar(100),
    code_expires_at     timestamptz not null,
    failure_count       integer     not null,
    verified_token_hash bytea,
    verified_expires_at timestamptz,
    -- 확인하기 전에는 코드만, 확인한 뒤에는 확인 토큰만 있음
    constraint email_verification_stage check (
        (code_hash is null) = (verified_token_hash is not null)
        and (verified_token_hash is null) = (verified_expires_at is null))
);

-- 메일 발송 제한 (004 data-model 5장)
create table mail_send_limit (
    purpose           varchar(20)  not null check (purpose in ('SIGNUP', 'PASSWORD_RESET')),
    email             varchar(254) not null,
    window_started_at timestamptz  not null,
    sent_count        integer      not null,
    last_sent_at      timestamptz,
    primary key (purpose, email)
);

-- 003이 남겨 둔 외래 키 (003 data-model 4장)
alter table terms_consent
    add constraint terms_consent_member_id_fkey foreign key (member_id) references member (id);

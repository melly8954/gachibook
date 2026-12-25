-- 호스트 (005 data-model 2장). 첫 입점 승인 때 만든다
create table host (
    id               bigint generated always as identity primary key,
    member_id        bigint        not null references member (id),
    kind             varchar(10)   not null check (kind in ('INDIVIDUAL', 'BUSINESS')),
    -- 실행 환경과 관계없이 한글을 가나다순으로 정렬
    activity_name    varchar(30) collate "C" not null check (activity_name <> ''),
    intro            varchar(1000) not null check (intro <> ''),
    phone            varchar(11)   not null check (phone ~ '^0[0-9]{8,10}$'),
    business_name    varchar(100) check (business_name <> ''),
    business_number  char(10) check (business_number ~ '^[0-9]{10}$'),
    profile_image_id bigint references stored_image (id),
    status           varchar(10)   not null check (status in ('ACTIVE', 'SUSPENDED', 'RESIGNED')),
    approved_at      timestamptz   not null,
    version          bigint        not null,
    created_at       timestamptz   not null,
    updated_at       timestamptz   not null,
    constraint host_member_id_unique unique (member_id),
    constraint host_business check (
        num_nonnulls(business_name, business_number) = case when kind = 'BUSINESS' then 2 else 0 end)
);

-- 심사 요청 (005 data-model 3장)
create table host_review (
    id                     bigint generated always as identity primary key,
    member_id              bigint      not null references member (id),
    type                   varchar(12) not null check (type in ('ONBOARDING', 'NAME_CHANGE')),
    kind                   varchar(10) check (kind in ('INDIVIDUAL', 'BUSINESS')),
    activity_name          varchar(30) collate "C" not null check (activity_name <> ''),
    intro                  varchar(1000) check (intro <> ''),
    phone                  varchar(11) check (phone ~ '^0[0-9]{8,10}$'),
    business_name          varchar(100) check (business_name <> ''),
    business_number        char(10) check (business_number ~ '^[0-9]{10}$'),
    previous_activity_name varchar(30) collate "C" check (previous_activity_name <> ''),
    status                 varchar(10) not null check (status in ('PENDING', 'APPROVED', 'REJECTED')),
    requested_at           timestamptz not null,
    reject_reason          varchar(500) check (reject_reason <> ''),
    reviewed_by            bigint references operator_account (id),
    reviewed_at            timestamptz,
    version                bigint      not null,
    created_at             timestamptz not null,
    updated_at             timestamptz not null,
    -- 입점 신청은 호스트 정보를 모두 담고, 활동명 변경은 이전 이름과 새 이름만 담음
    constraint host_review_content check (
        case type
            when 'ONBOARDING' then num_nulls(kind, intro, phone) = 0
            else num_nonnulls(kind, intro, phone) = 0 and previous_activity_name is not null
        end),
    constraint host_review_business check (
        num_nonnulls(business_name, business_number) = case when kind = 'BUSINESS' then 2 else 0 end),
    constraint host_review_result check (
        num_nonnulls(reviewed_by, reviewed_at) = case when status = 'PENDING' then 0 else 2 end
        and (reject_reason is not null) = (status = 'REJECTED'))
);

-- 한 회원의 심사 중인 요청은 종류와 관계없이 하나 (005 research R1)
create unique index host_review_pending_unique on host_review (member_id) where status = 'PENDING';
create index host_review_member_id on host_review (member_id);

-- 쓰고 있거나 심사 중인 활동명 (005 data-model 4장, research R3)
create table host_name (
    -- 비교용 값. 소문자로 바꾸면 길어지는 글자가 있어 활동명보다 길게 둠
    name_key  varchar(60) not null,
    member_id bigint      not null references member (id),
    -- 동시에 등록할 때 서버가 이 이름으로 이미 쓰는 활동명인지 판단
    constraint host_name_pkey primary key (name_key)
);

create index host_name_member_id on host_name (member_id);

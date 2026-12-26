-- 프로그램 (006 data-model 1장). 공개할 때 필요한 항목은 서비스가 확인하고, 작성 중에는 비어 있을 수 있다
create table program (
    id                     bigint generated always as identity primary key,
    -- 호스트 정보를 지운 뒤에도 남으므로 host를 가리키지 않음 (005 data-model 7장)
    host_member_id         bigint      not null references member (id),
    title                  varchar(60) not null check (title <> ''),
    intro                  varchar(3000) check (intro <> ''),
    -- 삭제 표시된 프로그램만 쓰는 카테고리는 지울 수 있음 (006 research R10)
    category_id            bigint references category (id) on delete set null,
    road_address           varchar(200) check (road_address <> ''),
    detail_address         varchar(100) check (detail_address <> ''),
    zip_code               char(5) check (zip_code ~ '^[0-9]{5}$'),
    region_code            char(5) check (region_code ~ '^[0-9]{5}$'),
    sido                   varchar(30) check (sido <> ''),
    -- 세종은 시·군·구가 없음
    sigungu                varchar(50) check (sigungu <> ''),
    price                  integer check (price >= 0),
    type                   varchar(10) check (type in ('SINGLE', 'COURSE')),
    level                  varchar(12) check (level in ('INTRO', 'BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    duration_minutes       integer check (duration_minutes between 1 and 1440),
    inclusions             varchar(1000) check (inclusions <> ''),
    materials              varchar(1000) check (materials <> ''),
    confirm_mode           varchar(10) check (confirm_mode in ('AUTO', 'APPROVAL')),
    max_party_size         integer check (max_party_size >= 1),
    booking_close_hours    integer check (booking_close_hours between 0 and 168),
    status                 varchar(10) not null check (status in ('DRAFT', 'PUBLIC', 'PRIVATE')),
    first_published_at     timestamptz,
    operator_hidden_reason varchar(500) check (operator_hidden_reason <> ''),
    deleted_at             timestamptz,
    version                bigint      not null,
    created_at             timestamptz not null,
    updated_at             timestamptz not null,
    constraint program_address check (num_nonnulls(road_address, zip_code, region_code, sido) in (0, 4)),
    constraint program_first_published check ((status = 'DRAFT') = (first_published_at is null)),
    constraint program_public check (
        status <> 'PUBLIC' or num_nonnulls(operator_hidden_reason, deleted_at) = 0)
);

create index program_host_updated_at on program (host_member_id, updated_at);
create index program_category_id on program (category_id);

-- 프로그램 사진 (006 data-model 2장). 0이 대표 사진
create table program_image (
    program_id bigint  not null references program (id) on delete cascade,
    position   integer not null check (position between 0 and 9),
    image_id   bigint  not null references stored_image (id),
    primary key (program_id, position),
    unique (program_id, image_id)
);

create index program_image_image_id on program_image (image_id);

-- 일정 (006 data-model 3장). 예정과 종료는 저장하지 않고 시각으로 정한다
create table program_schedule (
    id             bigint generated always as identity primary key,
    program_id     bigint      not null references program (id),
    capacity       integer     not null check (capacity >= 1),
    -- 목록의 정렬과 예약 마감에 쓰려고 회차에서 옮겨 적은 값
    first_start_at timestamptz not null,
    last_start_at  timestamptz not null,
    cancelled_at   timestamptz,
    cancel_reason  varchar(500) check (cancel_reason <> ''),
    version        bigint      not null,
    created_at     timestamptz not null,
    updated_at     timestamptz not null,
    constraint program_schedule_order check (last_start_at >= first_start_at),
    -- 개인정보를 지울 때 사유만 비우므로 취소했는데 사유가 없는 것은 막지 않음 (006 research R9)
    constraint program_schedule_cancel check (cancelled_at is not null or cancel_reason is null)
);

create index program_schedule_first_start_at on program_schedule (program_id, first_start_at);

-- 회차 (006 data-model 4장)
create table schedule_session (
    schedule_id bigint      not null references program_schedule (id) on delete cascade,
    session_no  integer     not null check (session_no >= 1),
    start_at    timestamptz not null,
    primary key (schedule_id, session_no)
);

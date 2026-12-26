-- 예약 (008 data-model 1장). 지우지 않는다
create table booking (
    id               bigint generated always as identity primary key,
    booking_number   varchar(13) not null constraint booking_number_unique unique,
    member_id        bigint      not null references member (id),
    schedule_id      bigint      not null references program_schedule (id),
    status           varchar(20) not null check (status in ('REQUESTED', 'CONFIRMED', 'REJECTED', 'CANCELLED_BY_GUEST',
                                                            'CANCELLED_BY_HOST', 'COMPLETED', 'NO_SHOW')),
    people           integer     not null check (people >= 1),
    initial_people   integer     not null,
    -- 신청 당시의 값. 뒤에 가격이 바뀌어도 그대로 둔다 (008 FR-013)
    unit_price       integer     not null check (unit_price >= 0),
    estimated_amount bigint      not null,
    requested_at     timestamptz not null,
    reject_due_at    timestamptz,
    last_changed_at  timestamptz not null,
    version          bigint      not null,
    created_at       timestamptz not null,
    updated_at       timestamptz not null,
    constraint booking_people check (people <= initial_people),
    constraint booking_amount check (estimated_amount = unit_price::bigint * people),
    constraint booking_reject_due check (status <> 'REQUESTED' or reject_due_at is not null)
);

-- 같은 손님은 한 일정에 활성 예약 하나 (008 FR-003)
create unique index booking_active_unique on booking (member_id, schedule_id) where status in ('REQUESTED', 'CONFIRMED');
create index booking_active_schedule_id on booking (schedule_id) where status in ('REQUESTED', 'CONFIRMED');
create index booking_schedule_id on booking (schedule_id);
create index booking_member_id on booking (member_id);
create index booking_reject_due_at on booking (reject_due_at) where status = 'REQUESTED';

-- 예약 번호의 뒤 네 자리 (008 research R8)
create sequence booking_number_seq minvalue 1 maxvalue 9999 cycle;

-- 예약 상태 이력 (008 data-model 3장). 개인정보를 지울 때 reason_text를 비우는 것 말고는 고치거나 지우지 않는다
create table booking_history (
    id          bigint generated always as identity primary key,
    booking_id  bigint      not null references booking (id),
    kind        varchar(10) not null check (kind in ('STATUS', 'PEOPLE')),
    actor       varchar(10) not null check (actor in ('GUEST', 'HOST', 'SYSTEM')),
    status      varchar(20) not null check (status in ('REQUESTED', 'CONFIRMED', 'REJECTED', 'CANCELLED_BY_GUEST',
                                                       'CANCELLED_BY_HOST', 'COMPLETED', 'NO_SHOW')),
    people      integer     not null check (people >= 1),
    reason_code varchar(20) check (reason_code in ('SCHEDULE_CHANGE', 'PERSONAL', 'OTHER_PROGRAM', 'OTHER', 'EXPIRED')),
    reason_text varchar(500) check (reason_text <> ''),
    created_at  timestamptz not null
);

create index booking_history_booking_id on booking_history (booking_id);

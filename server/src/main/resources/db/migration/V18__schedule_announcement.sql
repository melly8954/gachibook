-- 호스트가 일정의 손님에게 보낸 안내 (009 FR-007, data-model 6장)
create table schedule_announcement (
    id              bigint generated always as identity primary key,
    schedule_id     bigint      not null references program_schedule (id),
    host_member_id  bigint      not null references member (id),
    -- 예약한 적이 있는 회원의 개인정보를 지우면 비운다
    content         varchar(500) check (content <> ''),
    recipient_count integer     not null check (recipient_count >= 1),
    created_at      timestamptz not null
);

create index schedule_announcement_schedule_id on schedule_announcement (schedule_id, id);
create index schedule_announcement_host_member_id on schedule_announcement (host_member_id);

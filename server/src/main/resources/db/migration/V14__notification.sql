-- 알림함의 알림 (009 data-model 1장)
create table notification (
    id              bigint generated always as identity primary key,
    -- 회원, 예약, 안내는 외래 키로 묶지 않는다. 저장할 때 그 행을 잠가 예약의 잠금 순서와 어긋나기 때문이다 (009 research R1)
    member_id       bigint       not null,
    inbox           varchar(10)  not null check (inbox in ('CUSTOMER', 'HOST')),
    -- 값의 목록은 서버의 NotificationKind에 있다. 다른 spec이 종류를 더한다
    kind            varchar(30)  not null,
    message         varchar(300) not null check (message <> ''),
    detail          varchar(500) check (detail <> ''),
    target_path     varchar(200) not null check (target_path like '/%'),
    booking_id      bigint,
    announcement_id bigint,
    dedupe_key      varchar(60) constraint notification_dedupe_key_unique unique,
    push_status     varchar(10)  not null check (push_status in ('NONE', 'WAITING', 'QUEUED')),
    read_at         timestamptz,
    created_at      timestamptz  not null
);

create index notification_member_inbox on notification (member_id, inbox, id);
create index notification_unread on notification (member_id, inbox) where read_at is null;
create index notification_push_waiting on notification (id) where push_status = 'WAITING';
create index notification_booking_id on notification (booking_id);
create index notification_announcement_id on notification (announcement_id);
create index notification_created_at on notification (created_at);

-- 푸시 설정 (009 data-model 5장). 행이 없으면 둘 다 켜진 것이다
create table notification_setting (
    member_id             bigint  primary key references member (id),
    session_reminder_push boolean not null default true,
    due_soon_push         boolean not null default true
);

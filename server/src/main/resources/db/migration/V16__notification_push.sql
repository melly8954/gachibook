-- 알림 받을 기기 (009 data-model 3장). 로그인이 끝나면 함께 지워진다
create table notification_device (
    id         bigint generated always as identity primary key,
    session_id uuid          not null references member_session (id) on delete cascade,
    channel    varchar(15)   not null check (channel in ('APP', 'CUSTOMER_WEB', 'HOST_WEB')),
    -- 같은 휴대폰이나 브라우저가 두 로그인에 남지 않게 함
    address    varchar(1000) not null unique,
    p256dh     varchar(100),
    auth       varchar(30),
    created_at timestamptz   not null,
    unique (session_id, channel),
    check ((channel = 'APP') = (p256dh is null) and (p256dh is null) = (auth is null))
);

-- 푸시 발송 (009 data-model 4장)
create table push_delivery (
    id              bigint generated always as identity primary key,
    notification_id bigint      not null references notification (id) on delete cascade,
    -- 기기가 먼저 지워질 수 있어 외래 키를 두지 않는다
    device_id       bigint      not null,
    status          varchar(10) not null check (status in ('PENDING', 'SENT', 'FAILED', 'SKIPPED', 'EXPIRED')),
    attempts        integer     not null default 0,
    next_attempt_at timestamptz not null,
    ticket_id       varchar(100),
    receipt_due_at  timestamptz,
    created_at      timestamptz not null,
    unique (notification_id, device_id)
);

create index push_delivery_pending on push_delivery (next_attempt_at) where status = 'PENDING';
create index push_delivery_receipt on push_delivery (receipt_due_at) where receipt_due_at is not null;

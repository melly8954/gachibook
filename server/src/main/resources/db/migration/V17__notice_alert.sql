-- 운영 안내 공지의 알림 (010 data-model 1장, research R9)
alter table notice
    add column notify_due  boolean not null default false,
    add column notified_at timestamptz,
    add constraint notice_notified check (notified_at is null or not notify_due);

-- 이미 게시된 공지의 알림이 한꺼번에 나가지 않게, 아직 게시 시각이 되지 않은 운영 안내만 보낼 것으로 둔다
update notice set notify_due = true
 where operational and status = 'PUBLISHED' and publish_at > now();

create index notice_notify_due on notice (publish_at, id) where notify_due;

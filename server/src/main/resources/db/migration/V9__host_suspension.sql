-- 정지와 해제의 이력 (005 data-model 5장). created_at이 처리 시각
create table host_suspension (
    id          bigint generated always as identity primary key,
    member_id   bigint      not null references member (id),
    action      varchar(10) not null check (action in ('SUSPENDED', 'RELEASED')),
    reason      varchar(500) check (reason <> ''),
    operator_id bigint      not null references operator_account (id),
    created_at  timestamptz not null,
    -- 사유는 정지할 때만 받음 (005 research R7)
    constraint host_suspension_reason check ((reason is not null) = (action = 'SUSPENDED'))
);

create index host_suspension_member_id on host_suspension (member_id);

-- 24시간을 기다리지 않고 지울 사진의 표시 (005 data-model 6장, research R9)
alter table stored_image add column delete_requested_at timestamptz;

-- 사진을 지울 때마다 붙은 프로필이 있는지 확인함
create index host_profile_image_id on host (profile_image_id);

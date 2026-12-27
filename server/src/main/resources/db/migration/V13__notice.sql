-- 공지 (010 FR-003, data-model 1장). 게시 예약은 PUBLISHED이고 publish_at이 지금보다 뒤인 것이다
create table notice (
    id          bigint generated always as identity primary key,
    title       varchar(100) not null check (title <> ''),
    body        text         not null check (body <> '' and char_length(body) <= 50000),
    audience    varchar(10)  not null check (audience in ('ALL', 'HOST')),
    pinned      boolean      not null,
    operational boolean      not null,
    status      varchar(10)  not null check (status in ('DRAFT', 'PUBLISHED', 'HIDDEN')),
    publish_at  timestamptz,
    version     bigint       not null,
    created_at  timestamptz  not null,
    updated_at  timestamptz  not null,
    constraint notice_publish_at check ((status = 'DRAFT') = (publish_at is null))
);

create index notice_published on notice (pinned, publish_at, id) where status = 'PUBLISHED';

-- 공지 본문에 넣은 사진 (010 data-model 2장)
create table notice_image (
    notice_id bigint not null references notice (id) on delete cascade,
    image_id  bigint not null references stored_image (id),
    primary key (notice_id, image_id)
);

create index notice_image_image_id on notice_image (image_id);

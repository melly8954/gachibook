-- 배너 (010 FR-001, data-model 3장). 대상이 지워지면 번호만 비고 종류는 남아, 손님에게 보이지 않는다 (research R2)
create table banner (
    id            bigint generated always as identity primary key,
    image_id      bigint       not null references stored_image (id),
    alt_text      varchar(100) not null check (alt_text <> ''),
    link_type     varchar(10)  not null check (link_type in ('NONE', 'PROGRAM', 'CATEGORY', 'NOTICE')),
    program_id    bigint references program (id) on delete set null,
    category_id   bigint references category (id) on delete set null,
    notice_id     bigint references notice (id) on delete set null,
    starts_at     timestamptz  not null,
    ends_at       timestamptz  not null,
    display_order integer      not null check (display_order between 1 and 9999),
    version       bigint       not null,
    created_at    timestamptz  not null,
    updated_at    timestamptz  not null,
    constraint banner_period check (ends_at > starts_at),
    constraint banner_link check ((program_id is null or link_type = 'PROGRAM')
        and (category_id is null or link_type = 'CATEGORY')
        and (notice_id is null or link_type = 'NOTICE'))
);

create index banner_image_id on banner (image_id);
create index banner_program_id on banner (program_id);
create index banner_category_id on banner (category_id);
create index banner_notice_id on banner (notice_id);

-- 추천 프로그램 (010 FR-002, data-model 4장)
create table recommended_program (
    id            bigint generated always as identity primary key,
    program_id    bigint      not null references program (id) on delete cascade,
    starts_at     timestamptz not null,
    ends_at       timestamptz not null,
    display_order integer     not null check (display_order >= 1),
    version       bigint      not null,
    created_at    timestamptz not null,
    updated_at    timestamptz not null,
    constraint recommended_program_program_unique unique (program_id),
    constraint recommended_program_period check (ends_at > starts_at)
);

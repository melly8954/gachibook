-- 카테고리 (003 FR-001, data-model 1장)
create table category (
    id            bigint generated always as identity primary key,
    name          varchar(20) not null check (name <> ''),
    icon          varchar(30) not null,
    display_order integer     not null,
    hidden        boolean     not null default false,
    version       bigint      not null,
    created_at    timestamptz not null,
    updated_at    timestamptz not null
);

-- 숨긴 카테고리를 포함해 이름이 겹칠 수 없음. 영문 대소문자는 구분하지 않음
create unique index category_name_unique on category (lower(name));

insert into category (name, icon, display_order, version, created_at, updated_at)
values ('공예', 'AMPHORA', 1, 0, now(), now()),
       ('요리', 'CHEF_HAT', 2, 0, now(), now()),
       ('베이킹', 'CROISSANT', 3, 0, now(), now()),
       ('드로잉·미술', 'PALETTE', 4, 0, now(), now());

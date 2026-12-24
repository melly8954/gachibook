-- 가격 구간 (003 FR-003, data-model 5장). 하한 이상 상한 미만이고, 상한이 비면 끝이 없음
create table price_range (
    id            bigint generated always as identity primary key,
    lower_bound   integer     not null check (lower_bound >= 0),
    upper_bound   integer     check (upper_bound > lower_bound),
    display_order integer     not null,
    version       bigint      not null,
    created_at    timestamptz not null,
    updated_at    timestamptz not null,
    constraint price_range_no_overlap exclude using gist (int4range(lower_bound, upper_bound) with &&)
);

-- 무료는 0 이상 1 미만으로 둬 다른 구간과 같은 규칙을 씀 (003 research R3)
insert into price_range (lower_bound, upper_bound, display_order, version, created_at, updated_at)
values (0, 1, 1, 0, now(), now()),
       (1, 30000, 2, 0, now(), now()),
       (30000, 50000, 3, 0, now(), now()),
       (50000, 100000, 4, 0, now(), now()),
       (100000, null, 5, 0, now(), now());

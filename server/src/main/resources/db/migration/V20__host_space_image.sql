-- 손님에게 보이는 호스트의 공간 사진. 3장까지 (005 FR-005, data-model 2장)
create table host_space_image (
    host_id    bigint  not null references host (id) on delete cascade,
    sort_order integer not null check (sort_order between 0 and 2),
    image_id   bigint  not null references stored_image (id),
    primary key (host_id, sort_order),
    unique (host_id, image_id)
);

create index host_space_image_image_id on host_space_image (image_id);

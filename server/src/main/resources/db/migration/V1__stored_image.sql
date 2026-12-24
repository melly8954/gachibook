-- 올린 사진 (001 FR-021, data-model 3장)
create table stored_image (
    id            bigint generated always as identity primary key,
    storage_key   varchar(255) not null unique,
    purpose       varchar(10)  not null check (purpose in ('PROFILE', 'PROGRAM', 'BANNER', 'NOTICE')),
    content_type  varchar(20)  not null check (content_type in ('image/jpeg', 'image/png', 'image/webp')),
    -- 다시 저장한 파일의 크기라 올린 원본의 상한(10MB)을 걸지 않음
    size_bytes    bigint       not null check (size_bytes >= 1),
    width         integer      not null check (width between 1 and 8000),
    height        integer      not null check (height between 1 and 8000),
    uploader_type varchar(10)  not null check (uploader_type in ('MEMBER', 'OPERATOR')),
    uploader_id   bigint       not null,
    created_at    timestamptz  not null
);

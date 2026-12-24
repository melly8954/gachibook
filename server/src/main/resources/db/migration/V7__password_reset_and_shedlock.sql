-- 비밀번호 재설정 링크 (004 data-model 4장). 회원마다 하나라 새로 요청하면 이전 링크를 못 쓴다
create table password_reset (
    member_id  bigint primary key references member (id),
    token_hash bytea       not null unique,
    expires_at timestamptz not null
);

-- 예약 작업이 서버 여러 대에서 한 번만 돌게 하는 잠금. ShedLock 문서의 PostgreSQL 정의 그대로다 (004 data-model 6장)
create table shedlock (
    name       varchar(64)  not null,
    lock_until timestamp    not null,
    locked_at  timestamp    not null,
    locked_by  varchar(255) not null,
    primary key (name)
);

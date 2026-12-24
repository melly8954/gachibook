-- 약관 버전 (003 FR-002, data-model 3장). created_at이 게시 시각이다
create table terms_version (
    id             bigint generated always as identity primary key,
    type           varchar(20) not null check (type in ('TERMS_OF_SERVICE', 'PRIVACY_CONSENT', 'PRIVACY_POLICY')),
    version_no     integer     not null check (version_no >= 1),
    body           text        not null check (body <> '' and char_length(body) <= 50000),
    effective_date date        not null,
    version        bigint      not null,
    created_at     timestamptz not null,
    updated_at     timestamptz not null,
    -- 동시에 등록해도 시행 예정 버전이 둘이 되지 않게 막는 제약이기도 함 (003 research R2)
    constraint terms_version_type_no_unique unique (type, version_no),
    -- 시행일은 게시한 날(KST)로부터 7일 뒤 이후
    constraint terms_version_notice_period
        check (effective_date >= (created_at at time zone 'Asia/Seoul')::date + 7)
);

-- 약관 동의 기록 (003 data-model 4장). member_id의 외래 키는 회원 테이블을 만드는 004가 더함
create table terms_consent (
    id               bigint generated always as identity primary key,
    member_id        bigint      not null,
    terms_version_id bigint      not null references terms_version (id),
    created_at       timestamptz not null,
    unique (member_id, terms_version_id)
);

-- 첫 버전은 초안이다. 확정본은 회원을 받기 7일 전까지 v2로 게시한다 (003 research R3)
insert into terms_version (type, version_no, body, effective_date, version, created_at, updated_at)
values ('TERMS_OF_SERVICE', 1, $terms$> 이 문서는 서비스 준비 중에 쓰는 **초안**입니다. 확정된 약관은 새 버전으로 게시합니다.

# 가치북 이용약관

## 제1조 (목적)

이 약관은 가치북이 제공하는 프로그램 탐색·예약 서비스의 이용 조건과 절차를 정합니다.

## 제2조 (회원가입)

1. 만 14세 이상이면 가입할 수 있습니다.
2. 가입하려면 이메일 인증을 마치고 이 약관과 개인정보 수집·이용에 동의해야 합니다.

## 제3조 (예약)

1. 예약과 취소의 조건은 예약할 때 화면에서 안내합니다.
2. 프로그램의 내용과 진행은 프로그램을 연 호스트가 맡습니다.

## 제4조 (탈퇴)

회원은 진행 중인 예약이 없을 때 탈퇴할 수 있습니다. 탈퇴한 뒤 7일 안에는 철회할 수 있습니다.

## 제5조 (약관의 변경)

약관을 바꿀 때는 시행일 7일 전까지 새 버전을 게시합니다.
$terms$, '2026-12-24', 0, '2026-12-17 00:00+09', '2026-12-17 00:00+09'),
('PRIVACY_CONSENT', 1, $terms$> 이 문서는 서비스 준비 중에 쓰는 **초안**입니다. 확정된 동의문은 새 버전으로 게시합니다.

# 개인정보 수집·이용 동의

| 항목 | 목적 | 보관 기간 |
|---|---|---|
| 이메일, 비밀번호 | 회원 확인과 로그인 | 탈퇴 7일 뒤 삭제 |
| 이름, 연락처 | 예약자 확인과 연락 | 탈퇴 7일 뒤 삭제 |

동의하지 않을 수 있습니다. 다만 모두 서비스에 꼭 필요한 항목이라 동의하지 않으면 가입할 수 없습니다.
$terms$, '2026-12-24', 0, '2026-12-17 00:00+09', '2026-12-17 00:00+09'),
('PRIVACY_POLICY', 1, $terms$> 이 문서는 서비스 준비 중에 쓰는 **초안**입니다. 확정된 처리방침은 새 버전으로 게시합니다.

# 개인정보처리방침

## 1. 수집하는 항목

가입할 때 이메일, 비밀번호, 이름, 연락처를 받습니다.

## 2. 이용 목적

- 회원 확인과 로그인
- 예약자 확인과 연락

## 3. 보관과 삭제

탈퇴하면 7일 동안 보관한 뒤 삭제합니다. 지난 예약 기록은 개인을 알아볼 수 없는 형태로만 남깁니다.

## 4. 문의처

확정된 처리방침에서 안내합니다.
$terms$, '2026-12-24', 0, '2026-12-17 00:00+09', '2026-12-17 00:00+09');

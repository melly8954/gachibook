# Data Model: 운영 기록

결정의 근거는 [research.md](research.md)에 있다. 테이블 네 개를 더하고 기존 테이블은 바꾸지 않는다.
마이그레이션 번호는 만들 때 최신 develop의 다음 번호를 쓴다(2026-12-27 기준 V19).

네 테이블 모두 001의 기록 데이터용 열(`id`, `created_at`)을 쓰고, 외래 키를 두지 않으며, 5장의 규칙으로 고치거나 지울 수 없다.

## 1. 작업 기록 `audit_log` (FR-001)

| 열 | 타입 | 규칙 |
|---|---|---|
| `operator_id` | `bigint` | 처리한 운영자. 필수 |
| `operator_name`, `operator_email` | `varchar(50)`, `varchar(254)` | 처리할 때의 값. 필수 |
| `action` | `varchar(40)` | 작업 종류(아래 표). 필수 |
| `target_type` | `varchar(20)` | `HOST`, `PROGRAM`, `CATEGORY`, `TERMS`, `PRICE_RANGE`, `BANNER`, `RECOMMENDATION`, `NOTICE`, `OPERATOR`, `AUDIT_MONTH`. 필수 |
| `target_id` | `bigint` | 대상의 번호. `HOST`이면 회원 번호. 순서 바꾸기와 `AUDIT_MONTH`는 `null` |
| `target_name` | `varchar(320)` | 기록할 때의 대상 이름. `HOST`이면 반드시 `null`이고 볼 때 읽는다(R5) |
| `member_id` | `bigint` | 사유와 값에 정보가 있을 수 있는 회원. `HOST`는 그 회원, `PROGRAM`은 그 프로그램의 호스트, 나머지는 `null` |
| `reason` | `varchar(500)` | 입력한 사유 또는 점검 메모. 없으면 `null` |
| `changes` | `jsonb` | `[{label, before, after}]`(R6). 회원의 개인정보를 지울 때만 `null`이 된다 |
| `client_address` | `varchar(64)` | 접속 위치(R7). 필수 |

- 인덱스: `(created_at desc, id desc)`, `(operator_id, created_at desc)`, `(member_id)`(비울 때).
- `target_name`에 적는 값: 프로그램·공지는 제목, 카테고리는 이름, 약관은 종류와 버전, 가격 구간은 범위, 배너는 이미지 설명, 추천은 프로그램 제목, 운영자는 이름과 이메일, 점검은 달(`2026년 11월`), 순서 바꾸기는 `전체`.

| `action` | 이름 | 붙는 처리 |
|---|---|---|
| `HOST_APPLICATION_APPROVED`, `HOST_APPLICATION_REJECTED` | 입점 승인, 입점 반려 | 005 FR-002 |
| `HOST_NAME_CHANGE_APPROVED`, `HOST_NAME_CHANGE_REJECTED` | 활동명 변경 승인, 활동명 변경 반려 | 005 FR-006 |
| `HOST_SUSPENDED`, `HOST_RELEASED` | 호스트 활동 정지, 호스트 정지 해제 | 005 FR-003 |
| `PROGRAM_HIDDEN`, `PROGRAM_HIDING_RELEASED` | 프로그램 비공개, 프로그램 비공개 해제 | 011 FR-001 |
| `CATEGORY_CREATED`, `CATEGORY_UPDATED`, `CATEGORY_REORDERED`, `CATEGORY_DELETED` | 카테고리 등록, 수정, 순서 변경, 삭제. 숨김은 수정 | 003 FR-001 |
| `TERMS_CREATED`, `TERMS_UPDATED`, `TERMS_DELETED` | 약관 등록, 수정, 삭제 | 003 FR-002 |
| `PRICE_RANGE_CREATED`, `PRICE_RANGE_UPDATED`, `PRICE_RANGE_REORDERED`, `PRICE_RANGE_DELETED` | 가격 구간 등록, 수정, 순서 변경, 삭제 | 003 FR-003 |
| `BANNER_CREATED`, `BANNER_UPDATED`, `BANNER_DELETED` | 배너 등록, 수정, 삭제 | 010 FR-001 |
| `RECOMMENDATION_CREATED`, `RECOMMENDATION_UPDATED`, `RECOMMENDATION_REORDERED`, `RECOMMENDATION_DELETED` | 추천 등록, 수정, 순서 변경, 삭제 | 010 FR-002 |
| `NOTICE_CREATED`, `NOTICE_UPDATED`, `NOTICE_HIDDEN`, `NOTICE_SHOWN`, `NOTICE_DELETED` | 공지 등록, 수정, 숨김, 다시 보이기, 삭제 | 010 FR-003 |
| `OPERATOR_CREATED`, `OPERATOR_UPDATED`, `OPERATOR_DEACTIVATED`, `OPERATOR_ACTIVATED`, `OPERATOR_PASSWORD_RESET`, `OPERATOR_OTP_RESET` | 운영자 계정 생성, 수정(이름·역할), 비활성화, 재활성화, 비밀번호 초기화, OTP 초기화 | 002 FR-002, FR-005 |
| `AUDIT_CHECKED` | 운영 기록 점검 완료 | FR-011 |

이름과 역할은 한 번의 저장으로 바뀌므로 이름만 바꾼 저장도 `OPERATOR_UPDATED`로 남는다.

## 2. 접근 기록 `access_log` (FR-002, FR-003, FR-012)

| 열 | 타입 | 규칙 |
|---|---|---|
| `kind` | `varchar(15)` | `DETAIL`, `LIST`, `SEARCH`, `EXPORT`, `LOGIN_SUCCESS`, `LOGIN_FAILURE`. 필수 |
| `actor_type` | `varchar(10)` | `OPERATOR`, `HOST`. 필수. 로그인은 늘 `OPERATOR` |
| `operator_id` | `bigint` | 운영자. 로그인 실패는 그 이메일의 계정이 있을 때만 |
| `operator_name`, `operator_email` | `varchar(50)`, `varchar(254)` | 볼 때의 운영자. 호스트와 로그인 실패는 `null` |
| `login_email` | `varchar(254)` | 입력한 이메일. 로그인 성공과 실패에만 |
| `host_member_id` | `bigint` | 본 호스트의 회원 번호. `HOST`에만. 이름은 볼 때 읽는다 |
| `screen` | `varchar(4)` | `A-05`처럼 화면 ID. 로그인은 `null` |
| `subject_member_ids` | `bigint[]` | 본 회원의 번호. 없으면 빈 배열. `DETAIL`과 `LIST`에만 |
| `conditions` | `jsonb` | `[{label, value}]`. 검색한 항목과 가린 검색어, 내려받기의 조건(R8). 없으면 빈 배열 |
| `result_count` | `integer` | 내려받은 건수. `EXPORT`에만 |
| `original` | `boolean` | 원본인지. `EXPORT`에만 |
| `reason` | `varchar(500)` | 원본 내려받기의 사유. 원본이면 필수 |
| `client_address` | `varchar(64)` | 접속 위치. 필수 |

- 종류마다 채우는 열을 CHECK 제약으로 지킨다.
- `LIST`는 H-07에서만 생긴다. 검색한 H-07도 `LIST`이고 `conditions`에 검색어가 있다. 보인 예약자가 없는 검색은 `SEARCH`다.
- 인덱스: `(created_at desc, id desc)`, `(operator_id, created_at desc)`, `(host_member_id, created_at desc)`.

## 3. 파기 기록 `purge_log` (FR-004)

| 열 | 타입 | 규칙 |
|---|---|---|
| `member_id` | `bigint` | 회원 번호. 필수 |
| `items` | `jsonb` | 지운 항목의 이름 배열. 하나 이상 |
| `reason` | `varchar(100)` | `회원 탈퇴` |
| `processed_by` | `varchar(50)` | `시스템` |

| 항목 | 적는 때 | 지우는 곳 |
|---|---|---|
| 이름, 이메일, 연락처, 비밀번호 | 늘 | 004 `Member.erase` |
| 로그인 기록과 알림 기기, 약관 동의 기록 | 지운 것이 있을 때 | 004, 003, 009 |
| 호스트 프로필, 입점·활동명 심사, 활동 정지 이력 | 지운 것이 있을 때 | 005 |
| 프로그램 | 지우거나 예약 기록만 남긴 것이 있을 때 | 006 |
| 예약의 사유 글 | 비운 것이 있을 때 | 008 |
| 알림과 알림 설정 | 지운 것이 있을 때 | 009 |
| 일정 안내 | 보낸 안내를 지웠거나 받은 안내의 글을 비웠을 때 | 009 |
| 작업 기록의 사유와 전후 값 | 비운 것이 있을 때 | 012(6장) |

- 인덱스: `(created_at desc, id desc)`, `(member_id)`.

## 4. 점검 표시 `audit_check` (FR-011)

| 열 | 타입 | 규칙 |
|---|---|---|
| `month` | `date` | 대상 달의 1일. 고유 |
| `operator_id`, `operator_name`, `operator_email` | 1장과 같음 | 표시한 최고 관리자 |
| `memo` | `varchar(500)` | 선택. 앞뒤 공백을 뺀 값이 비었으면 `null` |

## 5. 고치거나 지울 수 없게 하는 규칙 (FR-007, FR-008, R3)

| 테이블 | `UPDATE` | `DELETE` | `TRUNCATE` |
|---|---|---|---|
| `audit_log` | `reason`과 `changes`를 `null`로 바꾸는 것만. `member_id`의 회원이 `DELETED`이고 다른 열은 그대로여야 한다 | `target_type`이 `OPERATOR`이면 `created_at`에서 3년, 나머지는 1년이 지난 행만 | 거절 |
| `access_log`, `purge_log`, `audit_check` | 거절 | 1년이 지난 행만 | 거절 |

- 행 트리거와 문장 트리거(`TRUNCATE`)로 만든다. 어기면 예외를 내 트랜잭션을 되돌린다.
- 기간은 DB의 `now()`와 비교하고, 삭제 작업도 같은 식을 쓴다(R4).
- 테스트는 테이블을 비우지 않고 자기가 만든 운영자와 회원의 번호로 걸러 본다. 점검 테스트만은 달이 전체에서 고유하고 첫 기록의 시각을 보므로,
  테스트 도구가 트리거를 잠시 끄고 네 테이블을 비운다. 운영 코드에는 이런 길을 두지 않는다.

## 6. 회원의 개인정보를 지울 때 (FR-009)

004 `MemberPurgeService.purge`의 트랜잭션 안에서 기존 처리(008 R2, 009 data-model 7장의 순서) 뒤에 잇는다.

1. 회원 행을 지운 상태로 바꾸고 DB에 반영한다(지금과 같음). 트리거가 회원의 상태를 보므로 먼저 해야 한다.
2. `member_id`가 그 회원인 `audit_log`의 `reason`과 `changes`를 비운다.
3. `purge_log`를 남긴다.

## 7. 볼 때 읽는 이름

| 값 | 읽는 곳 | 탈퇴해 지워졌거나 삭제 예정 시각이 지난 회원 |
|---|---|---|
| 작업 기록의 `HOST` 대상 | `member.name`, `host.activity_name` | `null`. 화면은 회원 번호만 보인다 |
| 접근 기록의 본 회원 | `member.name`, 호스트이면 `host.activity_name` | 위와 같음 |
| 접근 기록의 호스트 | `member.name`, `host.activity_name` | 위와 같음 |

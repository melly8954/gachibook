# Data Model: 호스트 입점·프로필

공통 열(`id`, `version`, `created_at`, `updated_at`)은 [001 data-model](../001-common-foundation/data-model.md) 2장을 따른다.
결정의 근거는 [research.md](research.md)에 있다. 마이그레이션 번호는 구현할 때 develop의 다음 번호를 쓴다.
아래 테이블의 `member_id`는 모두 `member`를 가리키는 외래 키다.

## 1. 호스트 정보 열

`host`와 입점 신청(`host_review`)이 함께 가지는 열이다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `kind` | `varchar(10)` | `INDIVIDUAL`(개인), `BUSINESS`(사업자) |
| `activity_name` | `varchar(30) COLLATE "C"` | 1~30자. 중복 규칙은 4장 |
| `intro` | `varchar(1000)` | 1~1,000자 |
| `phone` | `varchar(11)` | 숫자만. `0`으로 시작하는 9~11자리 |
| `business_name` | `varchar(100)` | 상호. 사업자이면 1~100자, 개인이면 비어 있음 |
| `business_number` | `char(10)` | 숫자 10자리. 사업자이면 있고, 개인이면 비어 있음 |

구분과 사업자 정보가 맞는지는 DB 제약(CHECK)으로도 지킨다.

## 2. 호스트 `host`

수정하는 데이터용 상위 엔티티를 쓴다. 첫 승인 때 만든다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `member_id` | `bigint` | 겹칠 수 없다. 회원마다 하나 |
| 1장의 열 | | |
| `profile_image_id` | `bigint` | `stored_image`를 가리킨다. 없어도 된다 |
| `status` | `varchar(10)` | `ACTIVE`, `SUSPENDED`, `RESIGNED` |
| `approved_at` | `timestamptz` | 마지막으로 입점이 승인된 시각. A-06의 승인일 |

```mermaid
stateDiagram-v2
  [*] --> ACTIVE: 입점 승인
  ACTIVE --> SUSPENDED: 정지
  SUSPENDED --> ACTIVE: 해제
  ACTIVE --> RESIGNED: 그만두기
  RESIGNED --> ACTIVE: 다시 입점 승인
```

- `ACTIVE`, `SUSPENDED`인 호스트의 회원만 `HOST` 역할을 가진다.
- 공간 사진은 `host_space_image`에 둔다. `host_id`, `sort_order`(0~2), `image_id`(`stored_image`)를 가지며, 한 호스트 안에서 `sort_order`와 `image_id`가 각각 겹칠 수 없다.
- 손님에게 보이는 활동을 시작한 달은 `created_at`이다. `approved_at`은 다시 입점하면 바뀐다.
- 회원이 탈퇴 유예에 들어가도 `status`는 바꾸지 않는다. 회원이 `ACTIVE`가 아니면 로그인할 수 없다(004).

## 3. 심사 요청 `host_review`

수정하는 데이터용 상위 엔티티를 쓴다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `member_id` | `bigint` | 요청한 회원 |
| `type` | `varchar(12)` | `ONBOARDING`(입점 신청), `NAME_CHANGE`(활동명 변경) |
| 1장의 열 | | `activity_name`은 요청한 활동명이다. `NAME_CHANGE`면 나머지는 비어 있다 |
| `previous_activity_name` | `varchar(30)` | 요청할 때의 활동명. 처음 입점이면 비어 있다. `ONBOARDING`에 값이 있으면 다시 입점이다 |
| `status` | `varchar(10)` | `PENDING`, `APPROVED`, `REJECTED` |
| `requested_at` | `timestamptz` | 요청 시각. 활동명 변경을 다시 요청하면 새로 적는다 |
| `reject_reason` | `varchar(500)` | 반려이면 1~500자, 아니면 비어 있음 |
| `reviewed_by` | `bigint` | 처리한 운영자(`operator_account`). 심사 중이면 비어 있음 |
| `reviewed_at` | `timestamptz` | 처리 시각. 심사 중이면 비어 있음 |

- 상태와 처리 열, 종류와 1장의 열이 맞는지 DB 제약(CHECK)으로 지킨다.
- 부분 유일 인덱스: `status = 'PENDING'`인 행은 `member_id`마다 하나다.
- `APPROVED`와 `REJECTED`는 최종 상태다. 그만두거나 탈퇴하면 `PENDING` 행은 지운다([research.md](research.md) R4, R8).
- 활동명 변경 이력(A-05, A-07)은 승인된 행 가운데 `previous_activity_name`이 있고 `activity_name`과 다른 것이다. 다시 입점하면서 바꾼 이름도 들어간다.

## 4. 활동명 등록 `host_name`

쓰고 있거나 심사 중인 활동명이다. 규칙은 [research.md](research.md) R3에 있다. `version`은 두지 않는다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `name_key` | `varchar(60)` | 기본 키. 비교용 값. 소문자로 바꾸면 길어지는 글자(`İ`)가 있어 활동명보다 길게 둔다 |
| `member_id` | `bigint` | 이 이름을 쓰는 회원. 최대 두 행 |

## 5. 정지 이력 `host_suspension`

기록 데이터용 상위 엔티티를 쓴다. `created_at`이 처리 시각이다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `member_id` | `bigint` | 대상 호스트의 회원 |
| `action` | `varchar(10)` | `SUSPENDED`, `RELEASED` |
| `reason` | `varchar(500)` | 정지면 1~500자, 해제면 비어 있음 |
| `operator_id` | `bigint` | 처리한 운영자(`operator_account`) |

## 6. 올린 사진 `stored_image`에 더하는 열

| 열 | 타입 | 규칙 |
|---|---|---|
| `delete_requested_at` | `timestamptz` | 24시간을 기다리지 않고 지울 사진의 표시([research.md](research.md) R9). 보통은 비어 있다 |

기록 데이터는 고치지 않는다는 001 data-model 2장의 예외다.

## 7. 회원의 개인정보를 지울 때 (FR-008, 004 FR-004)

004 `MemberPurgeService`의 트랜잭션에서 처리한다.

| 데이터 | 처리 |
|---|---|
| `host`, `host_review`, `host_suspension`, `host_name` | 그 회원의 행을 지운다 |
| 그 회원이 올린 `PROFILE` 사진 | `delete_requested_at`을 적는다. 행과 파일은 다음 정리 작업이 지운다 |

다른 spec은 호스트를 `host`가 아니라 회원 번호(`member`)로 가리켜야 한다. `host` 행이 지워지기 때문이다.

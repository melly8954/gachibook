# Data Model: 프로그램·일정

공통 열(`id`, `version`, `created_at`, `updated_at`)은 [001 data-model](../001-common-foundation/data-model.md) 2장을 따른다.
결정의 근거는 [research.md](research.md)에 있다. 마이그레이션 번호는 구현할 때 develop의 다음 번호를 쓴다.

## 1. 프로그램 `program`

수정하는 데이터용 상위 엔티티를 쓴다. "필수"는 공개할 때와 한 번 공개한 뒤 저장할 때 있어야 하는 항목이다(R2). 작성 중에는 제목 말고는 비어 있을 수 있다.

| 열 | 타입 | 필수 | 규칙 |
|---|---|---|---|
| `host_member_id` | `bigint` | | 호스트의 회원(`member`). 늘 있다. `host`를 가리키지 않는다(005 data-model 7장) |
| `title` | `varchar(60)` | 늘 | 앞뒤 공백을 빼고 1~60자 |
| `intro` | `varchar(3000)` | 예 | 1~3,000자 |
| `category_id` | `bigint` | 예 | `category`. `on delete set null`(R10) |
| `road_address` | `varchar(200)` | 예 | 도로명주소 |
| `detail_address` | `varchar(100)` | | 상세 주소. 100자까지 |
| `zip_code` | `char(5)` | | 서버가 주소 검색 결과에서 적는다 |
| `region_code` | `char(5)` | | 시·군·구 코드. 위와 같다 |
| `sido` | `varchar(30)` | | 시·도 이름. 위와 같다 |
| `sigungu` | `varchar(50)` | | 시·군·구 이름. 없는 지역(세종)이면 비어 있다 |
| `price` | `integer` | 예 | 1인당 가격. 0 이상 |
| `type` | `varchar(10)` | 예 | `SINGLE`(단회형), `COURSE`(과정형) |
| `level` | `varchar(12)` | 예 | `INTRO`(입문), `BEGINNER`(초급), `INTERMEDIATE`(중급), `ADVANCED`(고급) |
| `duration_minutes` | `integer` | 예 | 회차당 소요 시간. 1~1,440 |
| `inclusions` | `varchar(1000)` | | 포함 사항 |
| `materials` | `varchar(1000)` | | 준비물 |
| `confirm_mode` | `varchar(10)` | 예 | `AUTO`(자동 확정), `APPROVAL`(호스트 승인) |
| `max_party_size` | `integer` | 예 | 1회 최대 인원. 1 이상, 처음 값 4 |
| `booking_close_hours` | `integer` | 예 | 예약 마감. 0~168, 처음 값 3 |
| `status` | `varchar(10)` | | `DRAFT`, `PUBLIC`, `PRIVATE` |
| `first_published_at` | `timestamptz` | | 처음 공개한 시각. `DRAFT`면 비어 있고 아니면 있다 |
| `operator_hidden_reason` | `varchar(500)` | | 운영자 비공개 사유. 값이 있으면 운영자 비공개다. 이때 `PUBLIC`일 수 없다 |
| `deleted_at` | `timestamptz` | | 삭제 표시한 시각. 이때 `PUBLIC`일 수 없다 |

- 주소의 열(`road_address`, `zip_code`, `region_code`, `sido`)은 함께 있거나 함께 비어 있다.
- 값의 범위, `status`와 `first_published_at`, 운영자 비공개·삭제 표시와 `status`의 관계는 DB 제약(CHECK)으로도 지킨다. 필수 항목은 서비스가 확인한다. 개인정보를 지운 프로그램은 필수 항목이 비기 때문이다.
- 가격, 최대 인원, 정원에는 업무상 상한이 없다. `integer`에 담을 수 없는 값은 읽을 수 없는 본문이라 400 `BAD_REQUEST`가 된다(001 api-common 2장).
- 처음 값(4명, 3시간)은 프로그램을 만들 때 서버가 넣는다. 요청에 값이 있으면 그 값을 쓴다.
- 인덱스: `(host_member_id, updated_at)`, `category_id`.

```mermaid
stateDiagram-v2
  [*] --> DRAFT: 등록, 복제
  DRAFT --> PUBLIC: 공개
  PUBLIC --> PRIVATE: 비공개, 호스트 정지, 운영자 비공개(011)
  PRIVATE --> PUBLIC: 다시 공개
  DRAFT --> [*]: 일정이 없으면 완전 삭제
  PRIVATE --> 삭제됨: 삭제 표시
```

공개는 필수 항목이 모두 있고, 운영자 비공개가 아니고, 호스트가 활동 중일 때만 된다.

## 2. 프로그램 사진 `program_image`

| 열 | 타입 | 규칙 |
|---|---|---|
| `program_id` | `bigint` | `program`. 프로그램 행을 지우면 함께 지운다 |
| `position` | `integer` | 0~9. 0이 대표 사진 |
| `image_id` | `bigint` | `stored_image`. 용도가 `PROGRAM`이고 그 호스트가 올린 것 |

- 기본 키는 `(program_id, position)`이고 `(program_id, image_id)`는 겹칠 수 없다. 사진 정리를 위해 `image_id`에 인덱스를 둔다.
- 저장할 때 전체를 새 순서로 바꾼다. `program`의 `version`도 오른다(R8).
- 공개할 때와 한 번 공개한 뒤 저장할 때는 1장 이상이어야 한다(R2).

## 3. 일정 `program_schedule`

수정하는 데이터용 상위 엔티티를 쓴다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `program_id` | `bigint` | `program` |
| `capacity` | `integer` | 정원. 1 이상. 정한 상한은 없다 |
| `first_start_at` | `timestamptz` | 첫 회차 시작. 회차에서 옮겨 적는다(R4) |
| `last_start_at` | `timestamptz` | 마지막 회차 시작. `first_start_at` 이상 |
| `cancelled_at` | `timestamptz` | 취소한 시각. 취소하지 않았으면 비어 있다 |
| `cancel_reason` | `varchar(500)` | 취소 사유. 취소할 때 1~500자를 받는다. 취소하지 않았으면 비어 있다 |

- 상태는 저장하지 않는다. 정하는 방법은 [research.md](research.md) R5에 있다.
- 개인정보를 지울 때 취소 사유만 비울 수 있으므로(R9), DB 제약은 "취소하지 않았으면 사유가 없다"만 막는다.
- 인덱스: `(program_id, first_start_at)`.

## 4. 회차 `schedule_session`

| 열 | 타입 | 규칙 |
|---|---|---|
| `schedule_id` | `bigint` | `program_schedule`. 일정 행을 지우면 함께 지운다 |
| `session_no` | `integer` | 1부터. 시간 순서 |
| `start_at` | `timestamptz` | 시작 일시. 초 아래는 0이다 |

기본 키는 `(schedule_id, session_no)`다. 회차 수와 겹침은 서비스가 확인한다(R4).
회차가 하나라도 바뀌면 `program_schedule`의 `version`도 오른다(R4).

## 5. 회원의 개인정보를 지울 때 (004 FR-004)

004 `MemberPurgeService`의 트랜잭션에서, 005가 `host`와 `host_name`을 지운 뒤에 처리한다(잠그는 순서는 [research.md](research.md) R11).

| 데이터 | 처리 |
|---|---|
| 그 회원의 `program`과 딸린 일정, 회차, 사진 연결 | 모두 지운다. 예약 기록이 있는 프로그램의 처리는 008이 더한다([research.md](research.md) R9) |
| 그 회원이 올린 `PROGRAM` 사진 | `delete_requested_at`을 적는다. 행과 파일은 다음 정리 작업이 지운다 |

# Data Model: 예약

공통 열(`id`, `version`, `created_at`, `updated_at`)은 [001 data-model](../001-common-foundation/data-model.md) 2장을 따른다.
결정의 근거는 [research.md](research.md)에 있다. 마이그레이션 번호는 구현할 때 develop의 다음 번호를 쓴다.

프로그램(`program`)과 일정(`program_schedule`), 회차(`schedule_session`)는 006이 만든다.

## 1. 예약 `booking`

수정하는 데이터용 상위 엔티티를 쓴다. 지우지 않는다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `booking_number` | `varchar(13)` | 겹칠 수 없다. `B-261225-0042` 모양([research.md](research.md) R8) |
| `member_id` | `bigint` | 예약한 손님. `member`를 가리키는 외래 키 |
| `schedule_id` | `bigint` | 예약한 일정. `program_schedule`을 가리키는 외래 키 |
| `status` | `varchar(20)` | 2장의 값 |
| `people` | `integer` | 지금 인원. 1 이상, `initial_people` 이하 |
| `initial_people` | `integer` | 신청한 인원 |
| `unit_price` | `integer` | 신청 당시 1인당 가격(원). 0 이상 |
| `estimated_amount` | `bigint` | 예상 금액(원). 늘 `unit_price * people` |
| `requested_at` | `timestamptz` | 신청 시각 |
| `reject_due_at` | `timestamptz` | 자동 거절 기한. 호스트 승인 방식으로 신청한 예약에만 있다 |
| `last_changed_at` | `timestamptz` | 상태나 인원이 마지막으로 바뀐 시각. 처음에는 신청 시각. 노쇼이면 노쇼로 바꾼 시각이다 |

- 인원, 금액, `REQUESTED`이면 `reject_due_at`이 있다는 규칙은 DB 제약(CHECK)으로도 지킨다.
- 예약자의 이름과 연락처, 프로그램 제목, 회차 일시, 호스트는 저장하지 않는다([research.md](research.md) R10, R12).

| 인덱스 | 쓰는 곳 |
|---|---|
| 유일, (`member_id`, `schedule_id`), `REQUESTED`·`CONFIRMED`인 행만 | 활성 예약은 하나(FR-003) |
| (`schedule_id`), `REQUESTED`·`CONFIRMED`인 행만 | 자리 차지 인원의 합 |
| (`schedule_id`) | 호스트 목록, 예약을 받은 적이 있는지 |
| (`member_id`) | 내 예약 |
| (`reject_due_at`), `REQUESTED`인 행만 | 자동 거절 작업 |

시퀀스 `booking_number_seq`는 1부터 9999까지 돌아간다(`CYCLE`).

## 2. 상태 (FR-007)

| 값 | 이름 | 활성 |
|---|---|---|
| `REQUESTED` | 신청됨 | 예 |
| `CONFIRMED` | 확정됨 | 예 |
| `REJECTED` | 거절됨 | |
| `CANCELLED_BY_GUEST` | 손님 취소 | |
| `CANCELLED_BY_HOST` | 호스트 취소 | |
| `COMPLETED` | 완료 | |
| `NO_SHOW` | 노쇼 | |

허용하는 전이의 원천은 spec FR-007이다. 아래는 그것을 주체와 함께 그린 것이고, 기한은 [research.md](research.md) R6에 있다.

```mermaid
stateDiagram-v2
  [*] --> REQUESTED: 신청(호스트 승인)
  [*] --> CONFIRMED: 신청(자동 확정)
  REQUESTED --> CONFIRMED: 호스트 확정
  REQUESTED --> REJECTED: 호스트 거절, 자동 거절
  REQUESTED --> CANCELLED_BY_GUEST: 손님 취소
  REQUESTED --> CANCELLED_BY_HOST: 호스트 취소, 일정 취소
  CONFIRMED --> CANCELLED_BY_GUEST: 손님 취소
  CONFIRMED --> CANCELLED_BY_HOST: 호스트 취소, 일정 취소
  CONFIRMED --> COMPLETED: 마지막 회차 시작
  COMPLETED --> NO_SHOW: 호스트 노쇼 표시
  NO_SHOW --> COMPLETED: 호스트 철회
```

- 자리를 차지하는 것은 활성인 두 상태뿐이다. 잔여석은 `정원 − 활성 예약의 people 합`이다.

## 3. 예약 상태 이력 `booking_history`

기록 데이터용 상위 엔티티를 쓴다. `created_at`이 바뀐 시각이다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `booking_id` | `bigint` | `booking`을 가리키는 외래 키. 인덱스를 둔다 |
| `kind` | `varchar(10)` | `STATUS`(상태 변경), `PEOPLE`(인원 변경) |
| `actor` | `varchar(10)` | `GUEST`, `HOST`, `SYSTEM` |
| `status` | `varchar(20)` | 바뀐 뒤의 상태. `PEOPLE`이면 그때의 상태 |
| `people` | `integer` | 바뀐 뒤의 인원 |
| `reason_code` | `varchar(20)` | 손님 취소의 `SCHEDULE_CHANGE`, `PERSONAL`, `OTHER_PROGRAM`, `OTHER`, 자동 거절의 `EXPIRED`. 없으면 비어 있음 |
| `reason_text` | `varchar(500)` | 호스트 거절·취소의 사유(1~500자), 손님 취소 `OTHER`의 짧은 글(1~100자). 없으면 비어 있음 |

- 바꾸기 전 값은 바로 앞 줄에서 읽는다. 같은 예약의 줄은 `id` 순서다. 호스트가 거절·취소한 줄에 글이 없으면 개인정보를 지우며 비운 것이다.
- 고치거나 지우지 않는다. 4장에서 `reason_text`를 비우는 것만 예외다. 그래서 호스트 사유가 필수라는 규칙은 DB 제약이 아니라 서버에서 지킨다.

## 4. 회원의 개인정보를 지울 때 (004 FR-004)

004 `MemberPurgeService`의 트랜잭션에서 처리한다. [research.md](research.md) R2의 순서대로 프로그램과 일정을 먼저, 이력을 나중에 잠그고 고친다.

| 데이터 | 처리 |
|---|---|
| `booking` | 바꾸지 않는다. 회원 번호만 남고 이름과 연락처는 회원 행에서 비워진다 |
| 그 회원이 예약한 건의 `booking_history` | `reason_text`를 모두 비운다 |
| 그 회원이 호스트인 프로그램의 `booking_history` | `reason_text`를 모두 비운다. 손님이 쓴 글도 같다 |
| 그 회원이 호스트이고 예약 기록이 있는 `program` | 006 FR-010과 006 research R9의 "예약 기록이 있음"대로 남기고 비운다. 호스트를 가리키는 `host_member_id`는 남는다. 사진 연결(`program_image`)은 지운다 |

# Data Model: 알림

공통 열(`id`, `version`, `created_at`, `updated_at`)은 [001 data-model](../001-common-foundation/data-model.md) 2장을 따른다.
결정의 근거는 [research.md](research.md)에 있다. 마이그레이션 번호는 구현할 때 develop의 다음 번호를 쓴다.

## 1. 알림 `notification`

`version`은 두지 않는다. 만든 뒤에는 읽은 시각과 푸시 상태만 바뀌고, 개인정보를 지울 때 `detail`을 비운다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `id` | `bigint` | 기본 키 |
| `member_id` | `bigint` | 받는 회원. 외래 키를 두지 않는다(research R1) |
| `inbox` | `varchar(10)` | `CUSTOMER`, `HOST` |
| `kind` | `varchar(30)` | 2장의 값 |
| `message` | `varchar(300)` | 정해진 문장. 이름과 활동명을 넣지 않는다 |
| `detail` | `varchar(500)` | 덧붙이는 글(사유, 안내, 장소, 처리 기한). 없으면 비어 있음 |
| `target_path` | `varchar(200)` | 누르면 여는 경로. `/`로 시작한다 |
| `booking_id` | `bigint` | 예약에 관한 알림일 때. 외래 키를 두지 않는다. 개인정보를 지울 때 쓴다 |
| `announcement_id` | `bigint` | 일정 안내로 만든 알림일 때. 외래 키를 두지 않는다. 개인정보를 지울 때 쓴다 |
| `dedupe_key` | `varchar(60)` | 한 번만 만들 알림의 값. 겹칠 수 없다. 나머지는 비어 있음 |
| `push_status` | `varchar(10)` | `NONE`(끈 알림), `WAITING`, `QUEUED`(발송 행을 만듦) |
| `read_at` | `timestamptz` | 읽은 시각. 읽기 전에는 비어 있음 |
| `created_at` | `timestamptz` | 받은 시각 |

| 인덱스 | 쓰는 곳 |
|---|---|
| (`member_id`, `inbox`, `id`) | 목록 |
| (`member_id`, `inbox`), `read_at`이 빈 행만 | 안 읽은 수 |
| (`id`), `push_status = 'WAITING'`인 행만 | 발송기 |
| (`booking_id`), (`announcement_id`) | 개인정보 삭제 |
| (`created_at`) | 90일 정리 |

## 2. 종류 `kind`

| 값 | 알림함 | 끌 수 있음 | `dedupe_key` |
|---|---|---|---|
| `BOOKING_CONFIRMED`, `BOOKING_REJECTED`, `BOOKING_EXPIRED` | `CUSTOMER` | | |
| `BOOKING_CANCELLED_BY_HOST`, `SCHEDULE_CANCELLED` | `CUSTOMER` | | |
| `SESSION_REMINDER` | `CUSTOMER` | 예 | `SESSION_REMINDER:{예약 ID}:{회차 번호}` |
| `SCHEDULE_ANNOUNCEMENT` | `CUSTOMER` | | |
| `NO_SHOW_MARKED`, `NO_SHOW_WITHDRAWN` | `CUSTOMER` | | |
| `HOST_APPLICATION_APPROVED`, `HOST_APPLICATION_REJECTED` | `CUSTOMER` | | |
| `NOTICE`(010) | `CUSTOMER` | | |
| `BOOKING_REQUESTED`, `BOOKING_AUTO_CONFIRMED` | `HOST` | | |
| `BOOKING_CANCELLED_BY_GUEST`, `BOOKING_PEOPLE_REDUCED` | `HOST` | | |
| `BOOKING_DUE_SOON` | `HOST` | 예 | `BOOKING_DUE_SOON:{예약 ID}` |
| `NAME_CHANGE_APPROVED`, `NAME_CHANGE_REJECTED` | `HOST` | | |
| `HOST_SUSPENDED`, `HOST_RELEASED` | `HOST` | | |
| `PROGRAM_HIDDEN`, `PROGRAM_HIDING_RELEASED` | `HOST` | | |
| `HOST_NOTICE`(010) | `HOST` | | |

- 문구와 연결 대상은 [contracts/messages.md](contracts/messages.md)에 있다.

## 3. 알림 받을 기기 `notification_device`

| 열 | 타입 | 규칙 |
|---|---|---|
| `id` | `bigint` | 기본 키 |
| `session_id` | `uuid` | `member_session`을 가리키는 외래 키. 로그인 기록이 지워지면 함께 지워진다(`on delete cascade`) |
| `channel` | `varchar(15)` | `APP`, `CUSTOMER_WEB`, `HOST_WEB` |
| `address` | `varchar(1000)` | Expo 푸시 토큰 또는 브라우저의 구독 주소. 겹칠 수 없다 |
| `p256dh`, `auth` | `varchar(100)`, `varchar(30)` | 브라우저 구독의 암호화 키. `APP`이면 비어 있음 |
| `created_at` | `timestamptz` | 등록한 시각 |

- (`session_id`, `channel`)은 하나만 있다. 회원은 로그인 기록에서 읽는다.
- `APP`은 두 알림함의 알림을, 나머지는 자기 알림함의 알림만 받는다.

## 4. 푸시 발송 `push_delivery`

| 열 | 타입 | 규칙 |
|---|---|---|
| `id` | `bigint` | 기본 키 |
| `notification_id` | `bigint` | `notification`을 가리키는 외래 키. 함께 지워진다 |
| `device_id` | `bigint` | 보낼 기기. 기기가 먼저 지워질 수 있어 외래 키를 두지 않는다 |
| `status` | `varchar(10)` | 아래 값 |
| `attempts` | `integer` | 보내려 한 횟수 |
| `next_attempt_at` | `timestamptz` | 다음에 집을 수 있는 시각. 보내는 동안에는 2분 뒤 |
| `ticket_id` | `varchar(100)` | Expo의 접수 번호 |
| `receipt_due_at` | `timestamptz` | 영수증을 조회할 시각. 조회를 마치면 비운다 |
| `created_at` | `timestamptz` | 만든 시각 |

(`notification_id`, `device_id`)는 겹칠 수 없다.

```mermaid
stateDiagram-v2
  [*] --> PENDING: 기기마다 하나
  PENDING --> PENDING: 일시 실패, 간격을 두고 다시
  PENDING --> SENT: 외부가 받음
  PENDING --> FAILED: 외부가 거절하거나 다섯 번 다시 보내도 실패
  PENDING --> SKIPPED: 기기가 없거나 로그인이 끝났거나 다른 회원의 기기가 됨
  PENDING --> EXPIRED: 만든 지 1시간이 지남
  SENT --> FAILED: 영수증이 실패
```

## 5. 알림 설정 `notification_setting`

| 열 | 타입 | 규칙 |
|---|---|---|
| `member_id` | `bigint` | 기본 키. `member`를 가리키는 외래 키 |
| `session_reminder_push` | `boolean` | 회차 전날 안내의 푸시 |
| `due_soon_push` | `boolean` | 처리 기한 임박의 푸시 |

- 행이 없으면 둘 다 켜진 것이다. 회원 단위이므로 앱과 브라우저에 함께 적용된다.
- 켜고 끈 값 자체를 보내므로 동시 수정을 확인하지 않는다. 마지막 값이 남는다.

## 6. 일정 안내 `schedule_announcement`

기록 데이터용 상위 엔티티를 쓴다. `created_at`이 보낸 시각이다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `schedule_id` | `bigint` | `program_schedule`을 가리키는 외래 키. 인덱스를 둔다 |
| `host_member_id` | `bigint` | 보낸 호스트. `member`를 가리키는 외래 키 |
| `content` | `varchar(500)` | 앞뒤 공백을 뺀 1~500자. 개인정보를 지우면 비어 있음 |
| `recipient_count` | `integer` | 받은 손님 수. 1 이상 |

## 7. 회원의 개인정보를 지울 때 (004 FR-004)

004 `MemberPurgeService`의 트랜잭션에서 처리한다. 008의 순서 뒤에 `schedule_announcement` → `notification`(번호 순서)을 잇는다.

| 데이터 | 처리 |
|---|---|
| 그 회원의 `notification`, `notification_setting` | 지운다. 발송 행도 함께 지워진다 |
| 그 회원의 `notification_device` | 로그인 기록과 함께 이미 지워졌다 |
| 그 회원이 예약한 건, 그 회원이 호스트인 프로그램의 예약에 관한 다른 회원의 `notification` | `detail`을 비운다 |
| 그 회원이 보낸 `schedule_announcement` | 지운다 |
| 그 회원이 예약한 적이 있는 일정의 `schedule_announcement` | `content`를 비운다 |
| 위 두 안내로 만든 모든 `notification` | `detail`을 비운다 |

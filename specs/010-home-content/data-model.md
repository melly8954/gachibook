# Data Model: 손님 첫 화면·공지

공통 열(`id`, `version`, `created_at`, `updated_at`)은 [001 data-model](../001-common-foundation/data-model.md) 2장을 따른다.
결정의 근거는 [research.md](research.md)에 있다. 마이그레이션 번호는 구현할 때 develop의 다음 번호를 쓴다.
배너가 공지를 가리키므로 `notice`를 먼저 만든다.

## 1. 공지 `notice`

수정하는 데이터용 상위 엔티티를 쓴다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `title` | `varchar(100)` | 비어 있을 수 없다. NFC로 저장 |
| `body` | `text` | 마크다운 원문. 1~50,000자 |
| `audience` | `varchar(10)` | `ALL`(전체), `HOST`(호스트 대상) |
| `pinned` | `boolean` | 상단 고정 |
| `operational` | `boolean` | 운영 안내 |
| `status` | `varchar(10)` | `DRAFT`, `PUBLISHED`, `HIDDEN` |
| `publish_at` | `timestamptz`, 없을 수 있음 | 게시 시각 |

- DB 제약: `DRAFT`이면 `publish_at`이 없고, 나머지는 있다.
- 인덱스: (`pinned`, `publish_at`, `id`), `PUBLISHED`인 행만.

알림 단위에서 더하는 열(R9). 그때 있던 행은 `notify_due`가 `false`이고, 게시 예약 상태인 운영 안내 공지만 `true`로 채운다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `notify_due` | `boolean`, 기본 `false` | 게시 시각이 되면 알림을 보낼지 |
| `notified_at` | `timestamptz`, 없을 수 있음 | 알림 보낸 시각. 있으면 `notify_due`는 `false`다(DB 제약) |

인덱스: (`publish_at`, `id`), `notify_due`인 행만.

### 상태

게시 예약은 `PUBLISHED`이고 `publish_at`이 지금보다 뒤인 것이다(R3).

```mermaid
stateDiagram-v2
  [*] --> DRAFT: 작성 중으로 저장
  [*] --> SCHEDULED: 게시 예약
  [*] --> PUBLISHED: 지금 게시
  DRAFT --> SCHEDULED: 게시 예약
  DRAFT --> PUBLISHED: 지금 게시
  SCHEDULED --> DRAFT: 작성 중으로 되돌림
  SCHEDULED --> PUBLISHED: 게시 시각이 됨, 지금 게시
  PUBLISHED --> HIDDEN: 숨김
  HIDDEN --> PUBLISHED: 다시 보이기
  DRAFT --> [*]: 삭제
  SCHEDULED --> [*]: 삭제
```

## 2. 공지 본문 사진 `notice_image`

| 열 | 타입 | 규칙 |
|---|---|---|
| `notice_id` | `bigint` | `notice`를 가리킨다. 공지를 지우면 함께 지운다 |
| `image_id` | `bigint` | `stored_image`를 가리킨다. 인덱스 |

- 기본 키는 두 열이다. 본문을 저장할 때마다 본문에 있는 번호로 맞춘다. 공지 하나에 10개까지이며 서비스가 확인한다(R6).

## 3. 배너 `banner`

수정하는 데이터용 상위 엔티티를 쓴다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `image_id` | `bigint` | `stored_image`를 가리킨다. 인덱스 |
| `alt_text` | `varchar(100)` | 이미지 설명 문구. 비어 있을 수 없다 |
| `link_type` | `varchar(10)` | `NONE`, `PROGRAM`, `CATEGORY`, `NOTICE` |
| `program_id`, `category_id`, `notice_id` | `bigint`, 없을 수 있음 | 각 테이블을 가리킨다. 대상을 지우면 비운다(`on delete set null`). 각각 인덱스 |
| `starts_at`, `ends_at` | `timestamptz` | 노출 기간. `ends_at`이 뒤 |
| `display_order` | `integer` | 1~9999. 겹칠 수 있다 |

- DB 제약: `link_type`과 맞지 않는 대상 열은 비어 있다. 맞는 열이 비어 있는 것은 대상이 지워진 경우라 막지 않는다(R2). 저장할 때는 서비스가 필수로 확인하되, 대상을 바꾸지 않는 수정은 비어 있어도 받는다.

## 4. 추천 프로그램 `recommended_program`

수정하는 데이터용 상위 엔티티를 쓴다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `program_id` | `bigint` | `program`을 가리킨다. 유일. 프로그램 행을 지우면 함께 지운다 |
| `starts_at`, `ends_at` | `timestamptz` | 노출 기간. `ends_at`이 뒤 |
| `display_order` | `integer` | 1부터. 새 항목은 맨 뒤 |

## 5. 저장하지 않고 계산하는 값

| 값 | 정하는 곳 |
|---|---|
| 배너의 노출 상태 | R1 |
| 추천 줄의 상태 | R7 |
| 공지의 보이는 상태 | R3 |

## 6. 이미 있는 데이터에 미치는 영향

| 데이터 | 바뀌는 것 |
|---|---|
| `stored_image`(001) | `BANNER`, `NOTICE`도 `resized`가 `true`이고 정리 대상이 된다(R5). 열은 그대로다 |
| `program`(006) | 탈퇴한 호스트의 프로그램 행이 지워지면 배너의 대상이 비고 추천 줄이 지워진다 |
| `category`(003) | 지워지면 배너의 대상이 빈다 |

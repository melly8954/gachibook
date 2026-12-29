# 예약 API 계약

응답 래퍼, 상태 코드, 목록, 동시 수정, 일시와 금액 형식은 [001 api-common](../../001-common-foundation/contracts/api-common.md)을 따른다.
아래에는 `data`에 담는 내용만 적는다. 로그인 없이 여는 API는 없다. 상태 값은 [data-model.md](../data-model.md) 2장, 기한은 [research.md](../research.md) R6이 원천이다.

## 1. 손님 (회원)

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/booking-form` | `scheduleId` | 200, 신청 화면 내용. 신청할 수 없으면 4장의 신청 오류 |
| `POST /api/bookings` | `scheduleId`, `people`, `unitPrice` | 201, 예약 상세 |
| `GET /api/bookings` | `tab`(`UPCOMING` 기본, `PAST`, `CLOSED`), `cursor` | 200, 손님 목록 |
| `GET /api/bookings/{id}` | | 200, 예약 상세 |
| `POST /api/bookings/{id}/cancellation` | `reasonCode`, `reasonText`(둘 다 생략 가능) | 200, 예약 상세 |
| `PUT /api/bookings/{id}/people` | `people`, `version` | 200, 예약 상세 |

신청 화면 내용:

```json
{
  "programId": 12, "programTitle": "주말 도자기 원데이 클래스", "coverImageUrl": "…", "hostActivityName": "흙과손",
  "scheduleId": 5, "sessionStartAts": ["2027-01-09T14:00:00+09:00"], "roadAddress": "…", "detailAddress": "…",
  "unitPrice": 45000, "remainingSeats": 3, "maxPartySize": 4, "selectableMaxPeople": 3,
  "confirmMode": "APPROVAL", "guestCancelDueAt": "2027-01-08T14:00:00+09:00", "cancellableAfterConfirm": true
}
```

- `selectableMaxPeople`은 1회 최대 인원과 잔여석 중 작은 값이다.
- `confirmMode`와 주소는 006의 이름을 그대로 쓴다.
- `guestCancelDueAt`은 확정된 뒤 손님이 취소할 수 있는 기한이다. 이미 지났으면 `cancellableAfterConfirm`이 거짓이다.
- 예약자 이름과 연락처는 `GET /api/me`(004)에서 읽는다.

예약 상세:

- `id`, `bookingNumber`, `status`, `people`, `unitPrice`, `estimatedAmount`, `requestedAt`, `version`
- `reason`: 거절됨, 손님 취소, 호스트 취소이고 사유가 있을 때 `{ "code", "text" }`, 아니면 `null`
- `rejectDueAt`: 신청됨일 때만. `guestCancelDueAt`: 신청됨과 확정됨일 때만
- `program`: `id`, `title`, `coverImageUrl`, `deleted`, `materials`(준비물의 현재 값)
- `sessionStartAts`, `roadAddress`, `detailAddress`. 지도는 `roadAddress`로 그린다(007 research R7)
- 호스트가 탈퇴해 개인정보가 지워졌으면 `coverImageUrl`, `materials`, 주소가 `null`이고 `deleted`는 참이다
- `host`: `{ "id", "activityName", "intro", "profileImageUrl", "activeSince", "spaceImageUrls", "phone" }`. `phone`을 뺀 값은 프로그램 상세(007)의 `host`와 같다. `phone`은 확정됨일 때만 있고 아니면 `null`이다. 호스트가 탈퇴해 개인정보가 지워졌으면 `host`가 `null`이다
- `availableActions`: `CANCEL`, `REDUCE_PEOPLE` 가운데 지금 할 수 있는 것. 인원이 1명이면 `REDUCE_PEOPLE`이 없다

목록의 행: `id`, `bookingNumber`, `status`, `programTitle`, `coverImageUrl`, `programDeleted`, `firstSessionStartAt`, `sessionCount`, `people`.

## 2. 호스트 센터 (호스트)

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/host/bookings` | 아래 조건 | 200, 관리 목록 |
| `GET /api/host/bookings/pending-count` | | 200, `count`(신청됨 건수) |
| `GET /api/host/bookings/filter-options` | `programId`(생략 가능) | 200, 조건에서 고를 프로그램과 일정 |
| `GET /api/host/bookings/{id}` | | 200, 호스트 예약 상세 |
| `POST /api/host/bookings/confirmations` | `bookingIds`(1~50개. 겹친 ID는 하나로 본다) | 200, `confirmedCount`, `skippedCount` |
| `POST /api/host/bookings/{id}/confirmation` | | 200, 호스트 예약 상세 |
| `POST /api/host/bookings/{id}/rejection` | `reason` | 200, 호스트 예약 상세 |
| `POST /api/host/bookings/{id}/cancellation` | `reason` | 200, 호스트 예약 상세 |
| `POST /api/host/bookings/{id}/no-show` | | 200, 호스트 예약 상세 |
| `POST /api/host/bookings/{id}/no-show-withdrawal` | | 200, 호스트 예약 상세 |

- 활동 정지 중인 호스트도 모두 쓸 수 있다(005 FR-003).
- 목록 조건: `programId`, `scheduleId`, `status`(여러 번 적을 수 있고 하나라도 맞으면 나온다. 생략하면 전체), `dateBasis`(`FIRST_SESSION`, `REQUESTED`)와 `from`·`to`, `q`(예약 번호, 예약자 이름, 연락처).
  `from`·`to`는 `2026-12-20` 형식의 KST 날짜이고 양 끝을 포함한다. 기간이 있는데 `dateBasis`가 없으면 `VALIDATION_FAILED`다.
- 정렬: `firstSessionStartAt`, `requestedAt`, `rejectDueAt`(`null`은 맨 뒤). 생략하면 `status`가 `REQUESTED` 하나일 때 `firstSessionStartAt,asc`, 그 밖에는 `requestedAt,desc`다. 값이 같으면 `id` 순이다.
- 행: `id`, `bookingNumber`, `programTitle`, `firstSessionStartAt`, `sessionCount`, `guestName`, `guestPhone`, `people`, `status`, `requestedAt`, `rejectDueAt`, `rejectDueSoon`, `confirmable`, `availableActions`(아래 예약 상세와 같다).
  - `rejectDueSoon`은 신청됨이고 자동 거절까지 24시간 이내이면 참이다. 기한이 이미 지났으면 거짓이다.
  - `confirmable`은 지금 확정할 수 있으면 참이다. 신청됨이고 자동 거절 기한 전이어야 한다.
- 고를 프로그램과 일정: `programs`는 `id`, `title`, `deleted`이고 제목 순이다. `schedules`는 `programId`를 보냈을 때만 `id`, `firstSessionStartAt`, `sessionCount`, `cancelled`이고 첫 회차 최신순이다. 예약을 받은 적이 있는 자기 것만 준다. 남의 `programId`면 `schedules`가 비어 있다.
- 호스트 예약 상세: 손님의 예약 상세에서 `host`, `guestCancelDueAt`, `program.materials`, 주소를 빼고 아래를 더한다.
  - `guestName`, `guestPhone`, `initialPeople`, `lastChangedAt`
  - `hostCancelDueAt`(활성), `noShowDueAt`(완료), `noShowWithdrawDueAt`(노쇼). 해당하지 않으면 `null`
  - `availableActions`: `CONFIRM`, `REJECT`, `CANCEL`, `MARK_NO_SHOW`, `WITHDRAW_NO_SHOW` 가운데 지금 할 수 있는 것
- `guestName`과 `guestPhone`은 탈퇴해 개인정보가 지워진 회원이면 `null`이다. 이메일 등 다른 회원 정보는 어느 응답에도 없다(FR-012).

## 3. 입력 규칙

| 값 | 규칙 |
|---|---|
| `people`(신청) | 1 이상 |
| `people`(줄이기) | 1 이상, 지금 인원보다 작음 |
| `reasonCode` | `SCHEDULE_CHANGE`, `PERSONAL`, `OTHER_PROGRAM`, `OTHER` |
| `reasonText` | `reasonCode`가 `OTHER`일 때만. 앞뒤 공백을 빼고 100자까지. 비우면 없는 것으로 본다 |
| `reason` | 앞뒤 공백을 빼고 1~500자 |

어기면 400 `VALIDATION_FAILED`다.

## 4. 오류 코드

| 상태 | `code` | 언제 | `details` |
|---|---|---|---|
| 422 | `BOOKING_OWN_PROGRAM` | 자기 프로그램에 신청 | |
| 422 | `BOOKING_DUPLICATED` | 그 일정에 활성 예약이 이미 있음 | `bookingId` |
| 422 | `BOOKING_UNAVAILABLE` | 지금 신청을 받지 않는 일정 | `reason`: `DEADLINE_PASSED`(예약 마감), `SCHEDULE_CANCELLED`(일정 취소), `PROGRAM_UNAVAILABLE`(비공개, 삭제, 숨긴 카테고리, 활동하지 않는 호스트) |
| 422 | `BOOKING_PRICE_CHANGED` | 화면에서 본 가격과 지금 가격이 다름 | `unitPrice` |
| 422 | `BOOKING_PEOPLE_LIMIT_EXCEEDED` | 1회 최대 인원 초과 | `maxPartySize` |
| 422 | `BOOKING_CAPACITY_EXCEEDED` | 잔여석 부족 | `remainingSeats` |
| 422 | `BOOKING_DEADLINE_PASSED` | 상태는 맞지만 그 처리의 기한이 지남 | `dueAt` |
| 409 | `ALREADY_PROCESSED` | 지금 상태에서 할 수 없는 처리 | `currentStatus` |
| 409 | `CONFLICT_MODIFIED` | 인원을 줄이는 사이 예약이 바뀜 | |
| 404 | `NOT_FOUND` | 없는 예약, 남의 예약, 한 번도 공개하지 않은 프로그램의 일정 | |

- `GET /api/booking-form`은 신청 오류 가운데 가격과 1회 최대 인원을 뺀 것을 같은 코드로 준다. 잔여석이 0이면 `BOOKING_CAPACITY_EXCEEDED`다.
- 008은 004와 005가 정해 둔 `MEMBER_WITHDRAWAL_BLOCKED`의 `ACTIVE_BOOKING`·`HOST_ACTIVE_BOOKING`, `HOST_RESIGN_BLOCKED`의 `HOST_ACTIVE_BOOKING`을 더한다.

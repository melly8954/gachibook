# 알림 API 계약

응답 래퍼, 상태 코드, 목록, 일시 형식은 [001 api-common](../../001-common-foundation/contracts/api-common.md)을 따른다.
아래에는 `data`에 담는 내용만 적는다. 로그인 없이 여는 API는 없다. `/api/host/**`는 `HOST` 역할이 쓰며 활동 정지 중에도 모두 쓸 수 있다.

## 1. 알림함

손님 알림함은 `/api/notifications`, 호스트 알림함은 `/api/host/notifications` 아래에 같은 모양으로 둔다. 서로의 알림은 보이지 않는다.

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/notifications` | `cursor`, `unread`(생략하면 `false`) | 200, 손님 목록. `unread`가 참이면 안 읽은 알림만 주고 `totalElements`도 그 수다 |
| `GET /api/host/notifications` | `page`, `size` | 200, 관리 목록. `sort`는 받지 않는다 |
| `GET …/unread-count` | | 200, `count` |
| `POST …/{id}/read` | | 200, `count`(남은 안 읽은 수). 이미 읽었어도 같다 |
| `POST …/read-all` | `lastId` | 200, `count`. `lastId`까지의 알림을 읽음으로 바꾼다 |
| `GET …/stream` | | 2장의 스트림 |

행: `id`, `kind`, `message`, `detail`, `targetPath`, `read`, `createdAt`. 최신순(`id` 큰 순)이다.

- 받은 지 90일이 지난 알림은 목록, 안 읽은 수, 읽음 표시에서 없는 것으로 다룬다.
- 남의 알림이나 다른 알림함의 알림을 읽음으로 바꾸려 하면 404다.

## 2. 실시간 전달 (FR-006)

공통 래퍼를 쓰지 않는다. `text/event-stream`이고 `Cache-Control: no-cache, no-transform`이다. 연결하기 전의 실패(401, 403)는 래퍼로 답한다.

| 이벤트 | 내용 | 화면 |
|---|---|---|
| `connected` | `count` | 안 읽은 수를 맞춘다 |
| `notification` | 1장의 행과 `count` | 짧은 안내를 보이고 안 읽은 수를 바꾼다. 알림함을 보고 있으면 목록을 새로 읽는다 |
| `closed` | 없음 | 로그인이 끝났다. 다시 로그인한 것이 확인될 때까지 연결하지 않는다 |

- 15초마다 `:`로 시작하는 줄을 보낸다. 화면은 45초 동안 아무것도 받지 못하면 끊고 다시 연결한다.
- `closed` 없이 끊기면 1초부터 두 배씩, 최대 30초 간격으로 다시 연결한다.
- 연결이 401이면 `POST /api/auth/refresh`를 `background: true`로 한 번 부르고 다시 연결한다. 004의 갱신에 더하는 선택 값이고, 이때 서버는 로그인의 마지막 사용 시각을 적지 않는다.

## 3. 받을 기기

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/web-push/public-key` | | 200, `publicKey`. 설정하지 않은 환경이면 `null`이고 화면은 "켜기"를 보이지 않는다 |
| `PUT /api/notification-devices/app` | `token` | 200, `null` |
| `PUT /api/notification-devices/browser` | `endpoint`, `p256dh`, `auth` | 200, `null`. 손님 웹 |
| `PUT /api/host/notification-devices/browser` | 같음 | 200, `null`. 호스트 센터 |

- 지금 요청의 로그인 기록에 등록한다. 같은 요청을 되풀이해도 결과가 같다.
- `app`은 앱 로그인, `browser`는 웹 로그인만 쓸 수 있다. 다르면 400 `VALIDATION_FAILED`다.
- `token`은 `ExponentPushToken[…]` 모양이어야 하고, `endpoint`는 [research.md](../research.md) R8의 주소여야 한다. 아니면 400 `VALIDATION_FAILED`다.
- 지우는 API는 없다. 로그인 기록과 함께 지워진다.

## 4. 알림 설정 (FR-005)

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/me/notification-settings` | | 200, `sessionReminderPush` |
| `PUT /api/me/notification-settings` | `sessionReminderPush` | 200, 같음 |
| `GET /api/host/notification-settings` | | 200, `dueSoonPush` |
| `PUT /api/host/notification-settings` | `dueSoonPush` | 200, 같음 |

## 5. 일정 안내 (FR-007)

경로의 앞부분은 `/api/host/programs/{programId}/schedules/{id}/announcements`다.

| API | 요청 | 성공 |
|---|---|---|
| `GET …` | | 200, `items`(`id`, `content`, `recipientCount`, `sentAt`, 최신순), `recipientCount`(지금 받을 손님 수), `remainingToday`, `sendable` |
| `POST …` | `content` | 201, 위와 같음 |

- `content`는 앞뒤 공백을 빼고 1~500자다. 어기면 400이다.
- 개인정보를 지워 글을 비운 안내는 `content`가 `null`이다. 화면은 "탈퇴한 손님이 있어 내용을 지웠어요"로 보인다.
- `sendable`은 지금 보낼 수 있으면 참이다. 화면은 스스로 판단하지 않는다.
- 남의 일정, 없는 일정은 404다.

다른 spec의 응답에 더하는 것:

| 응답 | 더하는 것 |
|---|---|
| 006 일정(목록의 행도 같다) | `announcementCount`, `announceable`(위 `sendable`에서 하루 횟수를 뺀 것) |
| 008 손님 예약 상세 | `announcements`(`id`, `content`, `sentAt`, 최신순). 글을 비운 안내는 넣지 않는다. 보일 범위는 [research.md](../research.md) R12 |

## 6. 오류 코드

| 상태 | `code` | 언제 | `details` |
|---|---|---|---|
| 422 | `ANNOUNCEMENT_SCHEDULE_CLOSED` | 취소됐거나 마지막 회차가 끝난 일정 | |
| 422 | `ANNOUNCEMENT_LIMIT_EXCEEDED` | 오늘 이미 3번 보냄. 문구에 내일 다시 보낼 수 있다고 적는다 | |
| 422 | `ANNOUNCEMENT_NO_RECIPIENT` | 활성 예약이 없음 | |

여러 조건에 걸리면 404, 위 표의 순서로 먼저 걸린 것을 답한다.

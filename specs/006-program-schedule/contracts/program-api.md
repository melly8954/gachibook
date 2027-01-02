# 프로그램·일정 API 계약

응답 래퍼, 상태 코드, 목록, 동시 수정, 일시 형식은 [001 api-common](../../001-common-foundation/contracts/api-common.md)을 따른다.
아래에는 `data`에 담는 내용만 적는다. 로그인 없이 여는 API는 없다.

- 1~3장은 `HOST` 역할이 쓴다. 남의 것, 없는 것, 삭제 표시된 프로그램은 모두 404 `NOT_FOUND`다. 다른 프로그램의 일정 번호를 넣은 경우도 같다.
- "활동 중"이 붙은 API는 정지 중이면 422 `HOST_SUSPENDED`다([research.md](../research.md) R3).

## 1. 프로그램 (H-03, H-04)

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/host/programs` | `type`, `status`, `priceRangeId`, `confirmMode`, `title`, `page`, `size`, `sort` | 200, 관리 목록 |
| `POST /api/host/programs` (활동 중) | 프로그램 내용 | 201, 프로그램 상세 |
| `GET /api/host/programs/{id}` | | 200, 프로그램 상세 |
| `PUT /api/host/programs/{id}` | 프로그램 내용, `version` | 200, 프로그램 상세 |
| `POST /api/host/programs/{id}/publication` (활동 중) | `version` | 200, 프로그램 상세 |
| `POST /api/host/programs/{id}/unpublication` | | 200, 프로그램 상세 |
| `POST /api/host/programs/{id}/copy` (활동 중) | | 201, 새 프로그램 상세 |
| `DELETE /api/host/programs/{id}?version=` | | 200, `null` |

목록:

- `type`, `status`, `priceRangeId`, `confirmMode`는 여러 번 적을 수 있다. 같은 조건의 값은 하나라도 맞으면, 다른 조건끼리는 모두 맞아야 나온다. `priceRangeId`는 `GET /api/price-ranges`의 `id`다.
- `status`는 `DRAFT`, `PUBLIC`, `PRIVATE`, `OPERATOR_HIDDEN` 중 하나다. `PRIVATE`에는 운영자 비공개가 들어가지 않는다. `title`은 일부만 맞아도 되고 영문 대소문자를 구분하지 않는다.
- `sort`에 허용하는 항목은 `updatedAt`, `title`, `price`, `pendingBookingCount`이고 기본은 `updatedAt,desc`다. 가격이 `null`이면 방향과 관계없이 맨 뒤다. 같으면 `id`의 최신순이다.
- 행: `id`, `title`, `coverImageUrl`, `type`, `status`, `categoryHidden`, `upcomingScheduleCount`, `price`, `confirmMode`, `updatedAt`, `version`.
  `upcomingScheduleCount`는 예약 가능한 일정 수다(R6). 비어 있는 항목은 `null`이다.

프로그램 내용(요청):

```json
{
  "title": "4주 도자기 정규반", "intro": "…", "categoryId": 1,
  "roadAddress": "서울특별시 마포구 와우산로 00", "detailAddress": "2층",
  "imageIds": [31, 32], "price": 180000, "type": "COURSE", "level": "BEGINNER",
  "durationMinutes": 150, "inclusions": "흙, 유약", "materials": "앞치마",
  "confirmMode": "APPROVAL", "maxPartySize": 4, "bookingCloseHours": 3
}
```

- 저장은 전체를 바꾼다. 빠지거나 `null`인 항목은 비운다. 만들 때의 `maxPartySize`와 `bookingCloseHours`만 처음 값(4, 3)을 넣는다.
- 우편번호와 지역은 받지 않는다. 서버가 `roadAddress`로 정한다(R7).

프로그램 상세(응답): 요청의 항목에서 `categoryId`와 `imageIds`를 빼고 아래를 더한다.

```json
{
  "id": 12, "status": "PUBLIC", "guestVisibility": "NO_UPCOMING_SCHEDULE", "operatorHiddenReason": null,
  "category": { "id": 1, "name": "공예", "hidden": false },
  "images": [ { "imageId": 31, "url": "…", "width": 1600, "height": 1200 } ],
  "zipCode": "04000", "sido": "서울특별시", "sigungu": "마포구",
  "hasSchedule": true, "version": 3
}
```

- `guestVisibility`는 `status`가 `PUBLIC`일 때만 `VISIBLE`, `CATEGORY_HIDDEN`, `NO_UPCOMING_SCHEDULE` 중 하나이고 아니면 `null`이다.
  `NO_UPCOMING_SCHEDULE`은 목록·검색·추천에만 나오지 않고 상세는 보이는 상태다(R6).
- `hasSchedule`이 참이면 화면은 유형을 바꾸지 못하게 한다.

## 2. 일정 (H-05, H-06)

경로의 앞부분은 `/api/host/programs/{programId}/schedules`다.

| API | 요청 | 성공 |
|---|---|---|
| `GET …` | `tab`, `page`, `size` | 200, 관리 목록 |
| `POST …` (활동 중) | `sessions`, `capacity` | 201, 일정 |
| `GET …/{id}` | | 200, 일정 |
| `PUT …/{id}` | `sessions`, `capacity`, `version` | 200, 일정 |
| `PUT …/{id}/capacity` | `capacity`, `version` | 200, 일정 |
| `POST …/{id}/cancellation` | `reason`, `version` | 200, 일정 |
| `DELETE …/{id}?version=` | | 200, `null` |

- `tab`은 `UPCOMING`(기본), `PAST`, `CANCELLED`다. 정렬은 탭마다 정해져 있어 `sort`를 받지 않는다(R5). 정렬 값이 같으면 `id` 순이다.
- 요청의 `sessions`는 `[{ "startAt": "2027-01-13T19:00:00+09:00" }]`다. 칸별 오류의 `field`는 `sessions[1].startAt`처럼 적는다. 회차 수가 유형과 맞지 않으면 `sessions`다.
- `PUT`에서 `sessions`가 지금과 같으면 회차 일시의 규칙을 확인하지 않는다.
- 복사하는 API는 따로 두지 않는다. 화면이 `GET …/{id}`로 읽은 값으로 양식을 채워 등록한다.

일정(목록의 행도 같다):

```json
{
  "id": 41, "status": "UPCOMING", "started": false, "bookingClosed": false,
  "sessions": [ { "startAt": "2027-01-13T19:00:00+09:00", "endAt": "2027-01-13T21:30:00+09:00" } ],
  "capacity": 10, "cancelReason": null, "cancelledAt": null, "version": 0
}
```

- `status`는 `UPCOMING`, `ENDED`, `CANCELLED`다. `bookingClosed`는 `UPCOMING`이 아니면 `false`다.
- `started`는 첫 회차 시작 시각이 되었는지다. 취소된 일정도 시각으로만 정한다. 화면은 이 값과 `status`로 수정, 정원 변경, 취소를 보일지 정한다.

## 3. 주소 검색 (H-04)

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/host/addresses` | `query`(2~80자), `page` | 200, 관리 목록 모양. `size`는 10으로 고정이다 |

- 행: `roadAddress`, `jibunAddress`, `zipCode`. 고른 행의 `roadAddress`를 저장 요청에 그대로 넣는다.
- 외부 서비스가 실패하거나 늦으면 503 `TEMPORARY_ERROR`다. 주소를 바꾸는 저장도 같다.

## 4. 관리자 콘솔에 더하는 것

| API | 더하는 것 |
|---|---|
| `GET /api/admin/categories`와 카테고리를 돌려주는 다른 API(003) | 항목마다 `programCount`, `publicProgramCount`(R10) |
| `DELETE /api/admin/categories/{id}`(003) | 쓰는 프로그램이 있으면 422 `CATEGORY_IN_USE` |
| `GET /api/admin/hosts`(005) | 행마다 `publicProgramCount` |
| `GET /api/admin/hosts/{memberId}`(005) | `publicProgramCount`. 정지 확인 창이 쓴다 |
| `GET /api/admin/hosts/{memberId}/programs` | 새 API. `@BackofficeOnly`. `page`, `size`를 받는 관리 목록이고 등록일 최신순이다. 행: `id`, `title`, `status`, `createdAt`. 호스트가 없으면 404다 |

## 5. 오류 코드

| 상태 | `code` | 언제 | `details` |
|---|---|---|---|
| 422 | `HOST_SUSPENDED` | 정지 중에 등록, 복제, 공개, 일정 등록 | |
| 422 | `PROGRAM_OPERATOR_HIDDEN` | 운영자가 비공개한 프로그램의 공개, 복제(복제는 011이 더한다) | `reason`: 비공개 사유 |
| 422 | `PROGRAM_DELETE_BLOCKED` | 삭제할 수 없음 | `reasons`: `PUBLIC`, `DRAFT_HAS_SCHEDULE`. 008이 `ACTIVE_BOOKING`을 더한다 |
| 422 | `SCHEDULE_PROGRAM_INCOMPLETE` | 유형이나 소요 시간이 없는 프로그램에 일정 등록 | |
| 422 | `SCHEDULE_ALREADY_STARTED` | 첫 회차가 시작된 일정의 수정, 정원 변경, 취소 | |
| 422 | `CATEGORY_IN_USE` | 프로그램이 쓰는 카테고리의 삭제 | |
| 422 | `HOST_RESIGN_BLOCKED`(005) | `reasons`에 `PUBLIC_PROGRAM`을 더한다 | `reasons` |
| 422 | `MEMBER_WITHDRAWAL_BLOCKED`([004 member-api](../../004-member-account/contracts/member-api.md) 4장) | 공개 프로그램이 있는 회원의 탈퇴. 코드를 006이 서버에 처음 더한다 | `reasons`: `PUBLIC_PROGRAM` |
| 400 | `VALIDATION_FAILED` | 입력 규칙 위반, 공개할 때 빠진 항목 전부, 일정이 있는데 유형 변경(`type`), 회차가 겹치게 되는 소요 시간(`durationMinutes`), 붙일 수 없는 사진(`imageIds`), 고를 수 없는 카테고리(`categoryId`), 찾을 수 없는 주소(`roadAddress`) | |
| 409 | `ALREADY_PROCESSED` | 이미 공개·비공개한 프로그램, 이미 취소한 일정 | `currentStatus` |
| 409 | `CONFLICT_MODIFIED` | 프로그램이나 일정이 먼저 바뀜 | |

작성 중 프로그램을 비공개로 바꾸려 하면 409 `ALREADY_PROCESSED`(`currentStatus`: `DRAFT`)다. 운영자가 비공개한 프로그램이면 `currentStatus`는 `OPERATOR_HIDDEN`이다.
여러 조건에 걸리면 404, 호스트 상태, 지금 상태, `version`, 입력 내용 순서로 먼저 걸린 것을 답한다. 형식 검사(제목, 길이, 범위)는 이보다 먼저다. 한 번 공개한 프로그램의 필수 항목은 저장된 상태를 읽어야 알 수 있어 입력 내용에 든다.
주소 확인은 입력 내용에 든다. 외부를 부르기 전에 소유, 호스트 상태, `version`을 먼저 확인한다(R7).

## 6. 다른 spec이 붙는 곳

| 서비스 메서드 | 붙는 것 |
|---|---|
| 프로그램 저장 | 활성 예약이 있으면 장소와 소요 시간 변경 거절(008). 장소는 주소를 부르기 전의 확인에도 넣는다 |
| 프로그램 삭제 | `ACTIVE_BOOKING`(008) |
| 일정 저장 | 활성 예약이 있으면 회차 일시 변경 거절, 정원의 하한(008) |
| 정원 변경 | 정원의 하한(008) |
| 일정 취소 | 활성 예약을 "호스트 취소"로(008), 알림(009) |
| 일정 삭제 | 예약 기록이 있으면 거절(008) |
| 프로그램 목록, 일정 목록 | 예약 수(008), 보낸 안내 수(009) |
| 호스트 데이터 삭제 | 예약 기록이 있는 프로그램의 처리(008), 지워지는 프로그램을 가리키는 알림(009)과 배너·추천(010), 파기 기록(012) |
| 손님에게 보이는 조건 | 전체는 손님 목록(007)과 추천(010), 일정 조건을 뺀 부분은 손님 상세(007). 배너(010), A-10의 표시(011) |

변경은 모두 서비스의 공개 메서드에서 하고, 메서드 하나가 트랜잭션 하나다. 주소 확인만 그 트랜잭션을 열기 전에 한다.

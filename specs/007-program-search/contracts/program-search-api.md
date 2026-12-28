# 프로그램 탐색 API 계약

응답 래퍼, 상태 코드, 손님 목록의 모양, 일시 형식은 [001 api-common](../../001-common-foundation/contracts/api-common.md)을 따른다.
아래에는 `data`에 담는 내용만 적는다. 네 API 모두 로그인 없이 쓴다(001 FR-023). `PublicApis`에 한 줄씩 더한다.

| API | 근거 | 성공 |
|---|---|---|
| `GET /api/programs` | FR-001, C-02 | 200, 손님 목록. `items`는 카드 |
| `GET /api/programs/{id}` | FR-001~FR-003, C-03 | 200, 프로그램 상세 |
| `GET /api/program-regions` | FR-001, C-02 | 200, 고를 수 있는 지역 |
| `GET /api/program-hosts` | FR-001, C-02 | 200, 조건으로 걸 수 있는 호스트(4장) |

## 1. 목록의 조건

| 쿼리 | 값 | 여러 개 |
|---|---|---|
| `keyword` | 100자까지 | |
| `categoryId` | 카테고리 번호 | 예 |
| `dateFrom`, `dateTo` | `2027-01-09` 형식의 KST 날짜. 양 끝을 포함한다. 하나만 보내도 된다 | |
| `hostId` | 호스트 번호 | |
| `sido` | 시·도 코드 2자리 | 예 |
| `regionCode` | 시·군·구 코드 5자리 | 예 |
| `type` | `SINGLE`, `COURSE` | 예 |
| `level` | `INTRO`, `BEGINNER`, `INTERMEDIATE`, `ADVANCED` | 예 |
| `priceRangeId` | 가격 구간 번호 | 예 |
| `bookableOnly` | `true`, `false`(기본) | |
| `sort` | `schedule,asc`(기본), `publishedAt,desc`, `price,asc`, `price,desc` | |
| `size` | 한 번에 받을 개수. `10`(기본), `12`. 웹의 C-02가 `12`를 쓴다(001 FR-007) | |
| `cursor` | 앞 응답의 `nextCursor` | |

- 여러 개는 같은 이름을 되풀이한다(`categoryId=1&categoryId=4`). 같은 조건 안에서는 하나라도, 다른 조건끼리는 모두 맞아야 한다.
- `sido`와 `regionCode`는 하나의 지역 조건이라 어느 하나라도 맞으면 된다. 단, 같은 시·도의 `regionCode`가 함께 오면 그 `sido`는 전체로 보지 않고 고른 시·군·구만 찾는다.
  예: `sido=11&regionCode=11440&sido=26`은 서울 마포구와 부산 전체다.
- 없는 `categoryId`, `hostId`, `regionCode`, `priceRangeId`는 오류가 아니라 맞는 프로그램이 없는 값이다.
- `dateFrom`이 `dateTo`보다 뒤면 400 `VALIDATION_FAILED`(`dateTo`)다. 허용하지 않는 `sort`와 `size`, 100자를 넘는 `keyword`도 같다. 날짜나 숫자로 읽을 수 없는 값과 읽을 수 없는 `cursor`는 400 `BAD_REQUEST`다.
- 다음 쪽이 있어도 `items`가 `size`보다 적을 수 있다. 끝은 `nextCursor`로만 판단한다([research.md](../research.md) R2).

## 2. 카드

```json
{
  "id": 12, "title": "주말 도자기 원데이 클래스", "hostActivityName": "흙과손",
  "coverImageUrl": "https://…/images/program/…-800.jpg",
  "category": { "id": 1, "name": "공예", "icon": "AMPHORA" },
  "regionName": "마포구", "level": "INTRO", "durationMinutes": 120, "price": 45000,
  "schedule": { "firstStartAt": "2027-01-09T14:00:00+09:00", "status": "OPEN", "remainingSeats": 3 },
  "otherScheduleCount": 2,
  "badges": ["SEATS_LOW", "DEADLINE_SOON"]
}
```

- `schedule`은 카드에 보일 일정이다. 날짜 조건이 있으면 그 기간의 일정 가운데서 고른다.
- `badges`는 `SEATS_LOW`(정원 마감 임박), `DEADLINE_SOON`(일정 마감 임박), `SOLD_OUT`(정원 마감), `CLOSED`(예약 마감)이다. 앞의 둘은 함께 올 수 있고 뒤의 둘은 하나만 온다.
- `regionName`은 시·군·구이고 없으면 시·도다.
- 010의 추천에는 시작 전 일정이 있는 프로그램만 나오므로 `schedule`은 늘 있다.

## 3. 상세

```json
{
  "id": 12, "title": "4주 도자기 정규반", "intro": "…",
  "images": [ { "url": "https://…-1600.jpg", "width": 1600, "height": 1200 } ],
  "previewImageUrl": "https://…-800.jpg",
  "category": { "id": 1, "name": "공예", "icon": "AMPHORA" },
  "type": "COURSE", "level": "BEGINNER", "durationMinutes": 150, "price": 180000,
  "confirmMode": "APPROVAL", "maxPartySize": 4, "inclusions": "흙, 유약", "materials": null,
  "place": { "roadAddress": "서울특별시 마포구 와우산로 00", "detailAddress": "2층", "regionName": "마포구" },
  "host": {
    "id": 3, "activityName": "흙과손", "intro": "…", "profileImageUrl": null,
    "activeSince": "2026-12", "spaceImageUrls": ["https://…-800.jpg"]
  },
  "schedules": [
    {
      "id": 41, "status": "OPEN", "remainingSeats": 3,
      "sessions": ["2027-01-04T14:00:00+09:00", "2027-01-11T14:00:00+09:00"]
    }
  ]
}
```

- `maxPartySize`는 1회 최대 인원이다(006 FR-008). 화면이 이 값과 `remainingSeats` 중 작은 값까지 인원을 고르게 한다.
- `schedules`는 시작 전 일정 전부이고 첫 회차가 가까운 순이다. 없으면 빈 배열이다. 한 번에 얼마나 보일지는 화면이 정한다.
- `status`는 `OPEN`, `SOLD_OUT`, `CLOSED`다. `OPEN`만 고를 수 있다.
- `images`의 `width`, `height`는 그 주소의 사진 크기다.
- `host.activeSince`는 첫 입점이 승인된 KST 달이다. 그만뒀다 다시 입점해도 바뀌지 않는다. `spaceImageUrls`는 없으면 빈 배열이다.
- 프로그램 수와 다른 프로그램은 `GET /api/programs?hostId=`의 `totalElements`와 `items`에서 이 프로그램을 빼고 쓴다. 상세 응답에 넣지 않는다.
- 호스트의 연락처, 사업자 정보, 회원 번호는 넣지 않는다([research.md](../research.md) R6).

## 4. 지역과 호스트

```json
{ "items": [ { "sido": "11", "name": "서울특별시", "regions": [ { "regionCode": "11440", "name": "마포구" } ] } ] }
```

- 목록에 나올 수 있는 프로그램이 있는 지역만 코드 순으로 준다. 시·군·구가 없는 시·도는 `regions`가 빈 배열이다.

`GET /api/program-hosts`는 목록에 나올 수 있는 프로그램이 있는 호스트만 준다. `keyword`와 `id` 가운데 하나를 보낸다. 둘 다 없거나 둘 다 있으면 400 `VALIDATION_FAILED`다.

```json
{ "items": [ { "id": 3, "activityName": "흙과손" } ] }
```

- `keyword`는 활동명에서 찾는다. 규칙은 목록의 `keyword`와 같고, 가나다순으로 5개까지 준다.
- `id`는 주소의 `hostId`로 화면을 열 때 이름표에 쓸 활동명을 얻는다. 없으면 빈 배열이다.

## 5. 오류 코드와 다른 spec이 붙는 곳

| 상태 | `code` | 언제 | `details` |
|---|---|---|---|
| 404 | `PROGRAM_UNAVAILABLE` | 공개한 적이 있지만 지금은 볼 수 없는 프로그램 | `categoryId`: 볼 수 있는 카테고리 번호 또는 `null` |
| 404 | `NOT_FOUND` | 없거나 공개한 적 없는 프로그램 | |

404에 기능별 코드를 쓰는 이유는 [research.md](../research.md) R5에 있다.

| 서버의 자리 | 붙는 것 |
|---|---|
| 잔여석 계산. 조회식(목록의 신청 가능 조건)과 카드·상세를 만드는 코드 두 곳: `ProgramSearchQuery`와 `RemainingSeats.of` | 활성 예약 인원의 합(008) |
| 프로그램 번호 목록을 받아 카드를 만드는 서비스 메서드: `ProgramCardService.getCards` | 추천(010) |
| 목록 조회: `ProgramSearchService` | 곧 열리는 프로그램(010): `bookableOnly=true`, `schedule,asc`의 앞 5개 |

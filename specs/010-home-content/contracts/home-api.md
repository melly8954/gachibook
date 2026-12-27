# 첫 화면·공지 API 계약

응답 래퍼, 상태 코드, 목록의 모양, 동시 수정, 사진 올리기, 일시 형식은 [001 api-common](../../001-common-foundation/contracts/api-common.md)을 따른다.
아래에는 `data`에 담는 내용만 적는다. 결정의 근거는 [research.md](../research.md)에 있다.

## 1. 손님 (로그인 없이, 001 FR-023)

세 API를 `PublicApis`에 한 줄씩 더한다.

| API | 근거 | 성공 |
|---|---|---|
| `GET /api/home` | FR-004, C-01 | 200, 홈 |
| `GET /api/notices` | FR-003, C-12 | 200, 손님 목록. 쿼리는 `keyword`(100자까지), `cursor`. 정렬은 하나라 받지 않는다 |
| `GET /api/notices/{id}` | FR-003, C-13 | 200, 공지. 볼 수 없으면 404 `NOT_FOUND` |

홈:

```json
{
  "banners": [
    { "id": 3, "imageUrl": "https://…-1600.jpg", "altText": "손으로 만드는 겨울 공예 클래스 모음", "link": { "type": "CATEGORY", "id": 1 } }
  ],
  "recommendedPrograms": [],
  "upcomingPrograms": []
}
```

- `link.type`은 `NONE`, `PROGRAM`, `CATEGORY`, `NOTICE`다. `NONE`이면 `id`는 `null`이다. 갈 곳은 화면이 정한다([screens.md](screens.md) 2장).
- `recommendedPrograms`(6개까지)와 `upcomingPrograms`(5개까지)의 항목은 [007 카드](../../007-program-search/contracts/program-search-api.md) 2장과 같다.
- 카테고리는 `GET /api/categories`(003)를 쓴다.

공지 목록의 항목과 공지:

```json
{ "id": 7, "title": "설 연휴 고객센터 운영 안내", "pinned": true, "publishedAt": "2026-12-18T09:00:00+09:00" }
```

```json
{
  "id": 7, "title": "설 연휴 고객센터 운영 안내", "pinned": true, "publishedAt": "2026-12-18T09:00:00+09:00",
  "body": "…\n\n![연휴 운영 시간표](image:12)",
  "images": [ { "imageId": 12, "url": "https://…-1600.jpg", "width": 1600, "height": 900 } ]
}
```

## 2. 호스트 센터

| API | 근거 | 성공 |
|---|---|---|
| `GET /api/host/notices` | H-10 | 200, 관리 목록. 쿼리는 `keyword`, `page`, `size`. 항목은 1장의 목록 항목에 `audience`(`ALL`, `HOST`)를 더한 것 |
| `GET /api/host/notices/{id}` | H-10 | 200, 1장의 공지에 `audience`를 더한 것. 게시 중이 아니면 404 |

## 3. 관리자 콘솔 (`@CmsOnly`)

### 배너

| API | 근거 | 성공 |
|---|---|---|
| `GET /api/admin/banners` | A-15 | 200, 관리 목록. `sort`는 `displayOrder,asc`만 |
| `GET /api/admin/banners/{id}` | A-16 | 200, 배너 |
| `GET /api/admin/banners/next-order` | A-16 | 200, `{ "displayOrder": 5 }`. 등록 양식의 처음 값 |
| `POST /api/admin/banners` | A-16 | 201, 배너 |
| `PUT /api/admin/banners/{id}` | A-16 | 200, 배너 |
| `DELETE /api/admin/banners/{id}?version=` | A-16 | 200 |

```json
{
  "id": 3,
  "image": { "imageId": 31, "url": "https://…-1600.jpg", "width": 1600, "height": 800 },
  "altText": "손으로 만드는 겨울 공예 클래스 모음",
  "link": { "type": "CATEGORY", "id": 1, "name": "공예", "visible": true },
  "startsAt": "2026-12-10T00:00:00+09:00", "endsAt": "2027-02-01T00:00:00+09:00",
  "displayOrder": 1, "status": "LIVE", "version": 0
}
```

- 목록의 항목도 같은 모양이다. 목록의 `image`는 800px다.
- `status`는 `LIVE`, `UPCOMING`, `ENDED`, `TARGET_HIDDEN`이다. 대상이 지워졌으면 `link.id`와 `link.name`이 `null`이고 `visible`은 `false`다.
- 저장 요청: `imageId`, `altText`, `linkType`, `linkId`, `startsAt`, `endsAt`, `displayOrder`, 수정이면 `version`.
- 연결할 수 없는 대상은 400 `VALIDATION_FAILED`(`linkId`), 붙일 수 없는 사진은 `imageId`, 뒤집힌 기간은 `endsAt`이다.
  대상을 바꾸지 않는 수정(`linkType`과 `linkId`가 저장된 값과 같음)은 대상을 다시 확인하지 않는다. 그사이 삭제 표시됐거나, 공지가 호스트 대상으로 바뀌었거나,
  대상이 지워져 `linkId`가 `null`이어도 받으며 배너는 `TARGET_HIDDEN`으로 남는다.

### 추천 프로그램

| API | 근거 | 성공 |
|---|---|---|
| `GET /api/admin/recommended-programs` | A-17 | 200, `{ "items": [] }`. 전체 |
| `POST /api/admin/recommended-programs` | A-17 | 201, 추가한 항목. 맨 뒤에 붙는다 |
| `PUT /api/admin/recommended-programs/{id}` | A-17 | 200, 전체. 노출 기간만 고친다 |
| `PUT /api/admin/recommended-programs/order` | A-17 | 200, 전체. 요청은 003의 `OrderChange` |
| `DELETE /api/admin/recommended-programs/{id}?version=` | A-17 | 200 |
| `GET /api/admin/program-options?keyword=` | A-16, A-17 | 200, `{ "items": [] }`. 제목이나 활동명에 맞는 프로그램을 최근 공개순으로 20개까지 |

```json
{
  "id": 5, "program": { "id": 12, "title": "주말 도자기 원데이 클래스", "hostActivityName": "흙과손" },
  "startsAt": "2026-12-15T00:00:00+09:00", "endsAt": "2027-01-16T00:00:00+09:00",
  "status": "LIVE", "version": 0
}
```

- `status`의 값과 순서는 [research.md](../research.md) R7에 있다. 한 줄의 변화가 다른 줄의 `OVER_LIMIT`을 바꾸므로 화면은 추가하거나 뺀 뒤 전체를 다시 부른다.
- 저장 요청: `programId`(추가할 때만), `startsAt`, `endsAt`, 수정이면 `version`.
- `hostActivityName`은 `null`일 수 있다. 예약 기록이 있는 프로그램은 호스트의 개인정보를 지운 뒤에도 행이 남기 때문이다(006 R9). 이 줄도 `DELETED`로 목록에 있어야 뺄 수 있고 순서를 바꿀 수 있다.
- `program-options`의 항목은 위 `program`에 `visible`을 더한 것이다. `visible`은 손님이 상세를 볼 수 있는지(R1의 배너 조건)이며 A-16의 안내에 쓴다.
  추천의 조건은 예약 가능한 일정까지 보므로 A-17은 이 값을 쓰지 않고, 추가한 뒤 줄의 `status`를 보인다.

### 공지

| API | 근거 | 성공 |
|---|---|---|
| `GET /api/admin/notices` | A-18, A-16 | 200, 관리 목록. 쿼리는 `audience`, `status`, `operational`, `keyword`. `sort`는 `publishAt`(기본 `desc`) |
| `GET /api/admin/notices/{id}` | A-19 | 200, 공지 |
| `POST /api/admin/notices` | A-19 | 201, 공지 |
| `PUT /api/admin/notices/{id}` | A-19 | 200, 공지 |
| `POST /api/admin/notices/{id}/hide` | A-19 | 200, 공지. 요청은 `version` |
| `POST /api/admin/notices/{id}/show` | A-19 | 200, 공지. 요청은 `version` |
| `DELETE /api/admin/notices/{id}?version=` | A-19 | 200 |
| `GET /api/admin/notices/recipient-count?audience=` | A-19 | 200, `{ "count": 1240 }`. 알림 단위에서 만든다 |

```json
{
  "id": 7, "title": "설 연휴 고객센터 운영 안내", "body": "…", "images": [],
  "audience": "ALL", "pinned": true, "operational": true,
  "status": "SCHEDULED", "publishAt": "2026-12-28T09:00:00+09:00", "notifyDue": true, "notifiedAt": null, "version": 2
}
```

- `status`는 `DRAFT`, `SCHEDULED`, `PUBLISHED`, `HIDDEN`이다. 목록의 항목에는 `body`와 `images`가 없다. 게시 시각이 없는 작성 중 공지는 목록의 맨 앞에, 최근에 만든 순으로 온다.
- `notifyDue`(보낼 알림이 남았는지)와 `notifiedAt`은 알림 단위에서 더한다. 알림을 보내도 `version`은 그대로다(R9).
- 저장 요청: `title`, `body`, `audience`, `pinned`, `operational`, `publish`, 수정이면 `version`.

  | `publish` | 뜻 |
  |---|---|
  | `{ "mode": "DRAFT" }` | 작성 중으로 둔다 |
  | `{ "mode": "NOW" }` | 지금 게시한다 |
  | `{ "mode": "SCHEDULED", "at": "…" }` | 그 시각에 게시한다 |
  | `null` | 게시한 공지와 숨긴 공지를 고칠 때. 상태와 게시 시각은 그대로다 |

- 게시 전 공지에 `publish`가 없으면 400 `VALIDATION_FAILED`(`publish`)다.

## 4. 오류 코드

| 상태 | `code` | 언제 | `details` |
|---|---|---|---|
| 409 | `ALREADY_PROCESSED` | 이미 게시된 공지에 `publish`를 보내거나 삭제함, 게시 중이 아닌 공지를 숨김, 숨김이 아닌 공지를 다시 보임 | `currentStatus`: 위 `status` 값 |
| 422 | `RECOMMENDATION_DUPLICATED` | 이미 추천에 있는 프로그램을 추가함 | |

`version`이 달라도 상태가 맞지 않으면 `ALREADY_PROCESSED`를 먼저 답한다.

## 5. 다른 spec이 붙는 곳

| 자리 | 붙는 것 |
|---|---|
| 배너, 추천, 공지 서비스의 공개 메서드. 변경은 여기에서만 하고 메서드 하나가 트랜잭션 하나다 | 작업 기록(012 FR-001) |
| 게시 시각이 된 운영 안내 공지를 한 건 처리하는 메서드 | 알림함에 넣기(009 FR-001). 010의 알림 단위가 붙인다 |

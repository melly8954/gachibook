# 운영 기록 API 계약

응답 래퍼, 상태 코드, 목록, 일시 형식은 [001 api-common](../../001-common-foundation/contracts/api-common.md)을 따른다. 아래에는 `data`에 담는 내용만 적는다.
모든 API가 `@SuperAdminOnly`다. 다른 운영자는 403, 로그인하지 않았으면 401이다. 고치거나 지우는 API는 없다.

- `from`, `to`는 `2026-12-20` 형식의 KST 날짜이고 양 끝을 포함한다. 생략하면 제한이 없다.
- 정렬은 `createdAt`뿐이고 처음 값은 최신순이다. 같으면 `id`가 큰 것이 먼저다.
- 회원을 나타내는 값은 `memberId`, `name`, `activityName`이다. 탈퇴해 개인정보가 지워졌으면 두 이름이 `null`이고, 호스트가 아니면 `activityName`이 `null`이다.

## 1. 작업 기록

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/admin/audit-logs` | `from`, `to`, `operatorId`, `action`, `target`, `page`, `size`, `sort` | 200, 관리 목록 |
| `GET /api/admin/audit-logs/{id}/changes` | | 200, `changes`: `label`, `before`, `after`(없으면 `null`)의 배열. `erased`: 탈퇴로 비웠는지 |

- 행: `id`, `createdAt`, `operatorId`, `operatorName`, `operatorEmail`, `action`, `targetType`, `targetId`, `targetName`, `member`, `reason`, `erased`, `clientAddress`.
  - 대상이 호스트이면 `targetName`이 `null`이고 `member`가 있다. 나머지는 `member`가 `null`이다.
  - `erased`가 참이면 `reason`이 `null`이다. 비웠다고 화면에 알리는 데 쓴다.
- `action`과 `targetType`의 값은 [data-model.md](../data-model.md) 1장에 있다.
- `target`: 숫자면 회원 번호(대상이거나 `member_id`인 것)와 대상 이름, 글이면 대상 이름, 회원 이름, 활동명의 일부.

## 2. 접근 기록

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/admin/access-logs` | `from`, `to`, `actorType`, `operatorId`, `host`, `screen`, `kind`, `target`, `page`, `size`, `sort` | 200, 관리 목록 |

- 행: `id`, `createdAt`, `kind`, `actorType`, `operatorId`, `operatorName`, `operatorEmail`, `loginEmail`, `host`(회원), `screen`, `subjects`(회원의 배열), `conditions`(`label`, `value`), `resultCount`, `original`, `reason`, `clientAddress`.
- `screen`: `A-05`, `A-06`, `A-07`, `A-08`, `A-09`, `A-12`, `A-13`, `A-26`, `H-07`, `H-08`.
- `kind`: [data-model.md](../data-model.md) 2장. 로그인 성공과 실패는 `kind`로 거른다.
- `host`: 숫자면 회원 번호, 글이면 활동명이나 이름의 일부. 본 사람이 호스트인 기록만 나온다.
- `target`: 숫자면 본 회원의 번호, 글이면 본 회원의 이름이나 활동명의 일부.

## 3. 파기 기록

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/admin/purge-logs` | `from`, `to`, `memberId`, `page`, `size`, `sort` | 200, 관리 목록 |

- 행: `id`, `createdAt`, `memberId`, `items`(이름의 배열), `reason`, `processedBy`.

## 4. 조건에서 고를 값

| API | 성공 |
|---|---|
| `GET /api/admin/audit-logs/filter-options` | 200, `operators`: `id`, `name`, `email`, `active`. 이름순이고 비활성 계정도 있다 |

## 5. 점검

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/admin/audit-checks` | | 200, `months`: `month`(`2026-11`), `checkedAt`, `checkedBy`(이름), `memo`의 배열. 최신 달부터 최대 12개. 점검하지 않았으면 뒤의 셋이 `null` |
| `POST /api/admin/audit-checks` | `month`, `memo`(선택, 500자까지) | 201, `null` |

보이는 달의 범위는 research R12에 있다. 지난 기록이 없으면 `months`가 빈 배열이다.

## 6. 기록이 남는 조회

`target`이나 `host`에 숫자가 아닌 글을 넣은 1장과 2장의 목록 조회는 이름 검색이므로 접근 기록(`SEARCH`, `A-26`)을 남긴다(research R8).
방금 남긴 기록은 그 응답에 나오지 않는다.

## 7. 오류

| 상태 | `code` | 언제 | `details` |
|---|---|---|---|
| 409 | `ALREADY_PROCESSED` | 이미 점검을 표시한 달 | `currentStatus`: `CHECKED` |
| 400 | `VALIDATION_FAILED` | 이번 달 이후이거나 보이지 않는 달(`month`), 500자를 넘는 메모, 허용하지 않는 정렬과 개수 | |
| 404 | `NOT_FOUND` | 없는 기록의 전후 값 | |
| 500, 503 | `TEMPORARY_ERROR` | 기록을 남기지 못한 모든 처리와 조회(FR-006). 새 코드를 두지 않는다 | |

# API 계약: 기준 데이터

응답 래퍼, 상태 코드, 공통 오류, 목록 모양, 동시 수정은 [001 api-common](../../001-common-foundation/contracts/api-common.md)을 따른다.
아래 예시는 `ApiResult`의 `data`에 들어가는 내용만 적는다. `effectiveDate`는 시각이 없는 날짜(`YYYY-MM-DD`, KST)다.

## 1. 손님 API (로그인 없이 허용)

001 FR-023의 "조회" 범위다. `PublicApis`에 아래 세 줄을 더한다.

| 경로 | 근거 | 쓰는 곳 |
|---|---|---|
| `GET /api/categories` | FR-001, SC-001 | C-01(010), C-02(007), 호스트 센터의 프로그램 양식(006) |
| `GET /api/price-ranges` | FR-003, SC-001 | C-02(007) |
| `GET /api/terms/{type}` | FR-002 | C-15, 회원가입 C-08(004) |

### `GET /api/categories`

숨기지 않은 카테고리를 표시 순서대로 돌려준다.

```json
{ "items": [ { "id": 1, "name": "공예", "icon": "AMPHORA" } ] }
```

### `GET /api/price-ranges`

표시 순서대로 돌려준다. `upperBound`가 `null`이면 상한이 없다. 표시 문구는 화면이 만든다([research.md](../research.md) R10).

```json
{ "items": [ { "id": 3, "lowerBound": 30000, "upperBound": 50000 } ] }
```

### `GET /api/terms/{type}`

`type`은 `TERMS_OF_SERVICE`, `PRIVACY_CONSENT`, `PRIVACY_POLICY` 중 하나다. 그 밖의 값은 404 `NOT_FOUND`다. 001의 공통 처리는 경로 값의 타입 불일치를 400으로 답하므로 이 API에서 따로 처리한다. `upcoming`은 없으면 `null`이다.

```json
{
  "type": "TERMS_OF_SERVICE",
  "current": { "id": 11, "versionNo": 2, "effectiveDate": "2026-11-01", "body": "# 제1조 …" },
  "upcoming": { "id": 14, "versionNo": 3, "effectiveDate": "2027-01-15", "body": "# 제1조 …" }
}
```

이전 버전은 돌려주지 않는다(spec "범위 밖").

## 2. 관리자 API

모두 최고 관리자(`SUPER_ADMIN`)와 콘텐츠 담당(`CONTENT`)만 쓴다(002 FR-001). 운영 담당은 403 `FORBIDDEN`이다.

삭제 요청은 화면에서 본 `version`을 쿼리로 함께 보낸다. 다르면 409 `CONFLICT_MODIFIED`다.

### 카테고리 (A-14)

| 메서드와 경로 | 요청 | 응답 |
|---|---|---|
| `GET /api/admin/categories` | | 숨긴 것을 포함한 전체. `{ "items": [Category] }` |
| `POST /api/admin/categories` | `name`, `icon` | 201, `Category`. 맨 뒤에 붙는다 |
| `PUT /api/admin/categories/{id}` | `name`, `icon`, `hidden`, `version` | `Category` |
| `PUT /api/admin/categories/order` | `items`: 새 순서대로 `{ id, version }` 전체 | 바뀐 전체 목록 |
| `DELETE /api/admin/categories/{id}?version=` | | `null` |

```json
{ "id": 1, "name": "공예", "icon": "AMPHORA", "hidden": false, "version": 0 }
```

- 목록에 없는 `icon` 값은 400 `BAD_REQUEST`다. 화면은 정해진 목록에서만 고르게 하므로 칸별 오류를 두지 않는다.
- 쓰는 프로그램 수와 공개 프로그램 수는 006이 이 응답에 더한다.

### 약관 (A-20, A-21, A-22)

| 메서드와 경로 | 요청 | 응답 |
|---|---|---|
| `GET /api/admin/terms` | `type`(필수), `page`, `size`, `sort` | 관리 목록. `items`에는 `body`가 없다 |
| `GET /api/admin/terms/{id}` | | `TermsVersion` |
| `POST /api/admin/terms` | `type`, `body`, `effectiveDate` | 201, `TermsVersion` |
| `PUT /api/admin/terms/{id}` | `body`, `effectiveDate`, `version` | `TermsVersion` |
| `DELETE /api/admin/terms/{id}?version=` | | `null` |

```json
{
  "id": 14, "type": "TERMS_OF_SERVICE", "versionNo": 3, "status": "UPCOMING",
  "effectiveDate": "2027-01-15", "body": "# 제1조 …", "version": 0
}
```

- `status`는 `UPCOMING`, `CURRENT`, `PREVIOUS` 중 하나다.
- `sort`에 허용하는 항목은 `versionNo`뿐이고, 기본은 `versionNo,desc`다.
- 시행일이 오늘(KST) + 7일보다 이르면 400 `VALIDATION_FAILED`이고 `field`는 `effectiveDate`다. 422를 쓰지 않는 이유는 [research.md](../research.md) R2에 있다.

### 가격 구간 (A-25)

| 메서드와 경로 | 요청 | 응답 |
|---|---|---|
| `GET /api/admin/price-ranges` | | `PriceRangeList` |
| `POST /api/admin/price-ranges` | `lowerBound`, `upperBound` | 201, `PriceRangeList` |
| `PUT /api/admin/price-ranges/{id}` | `lowerBound`, `upperBound`, `version` | `PriceRangeList` |
| `PUT /api/admin/price-ranges/order` | `items`: 새 순서대로 `{ id, version }` 전체 | `PriceRangeList` |
| `DELETE /api/admin/price-ranges/{id}?version=` | | `PriceRangeList` |

```json
{
  "items": [ { "id": 3, "lowerBound": 30000, "upperBound": 50000, "version": 0 } ],
  "gaps": [ { "from": 50000, "to": 100000 } ]
}
```

- `gaps`는 어느 구간에도 들지 않는 범위다(`from` 이상 `to` 미만). `to`가 `null`이면 끝이 없다. 빈틈이 없으면 빈 배열이다.
- 바꾼 뒤의 빈틈을 바로 알릴 수 있게 변경 응답도 전체 목록을 돌려준다.
- 상한이 하한보다 크지 않으면 `VALIDATION_FAILED`이고 `field`는 `upperBound`다.

## 3. 기능별 오류 코드 (모두 422)

| `code` | 언제 | `details` | 화면 처리 |
|---|---|---|---|
| `CATEGORY_NAME_DUPLICATED` | 이름이 다른 카테고리(숨긴 것 포함)와 같음 | `null` | 이름 칸 아래에 표시 |
| `PRICE_RANGE_OVERLAPPED` | 다른 구간과 겹침 | `null` | 고치던 행에 표시 |
| `TERMS_UPCOMING_EXISTS` | 그 종류에 시행 예정 버전이 이미 있음 | `{ "upcomingId": 14 }` | 그 버전을 고치도록 A-22 수정 양식으로 안내 |
| `TERMS_ALREADY_EFFECTIVE` | 시행된 버전을 수정하거나 삭제하려 함 | `null` | 안내하고 상세를 다시 불러옴 |
| `TERMS_OUTDATED` | 가입에서 동의한 버전이 현재 버전이 아님 | `null` | 004가 정한다. 새 버전은 `GET /api/terms/{type}`으로 받는다 |

순서 바꾸기에서 보낸 항목이 서버의 전체 목록과 다르거나 `version`이 다르면 409 `CONFLICT_MODIFIED`다.

## 4. 서버 안의 계약: 가입 동의 (004가 씀)

HTTP API가 아니라 `terms` 패키지의 서비스 메서드다.

- 입력: 회원 ID, 이용약관 버전 ID, 개인정보 수집·이용 동의문 버전 ID
- 성공: 동의 기록 두 건을 저장한다.
- 실패: 하나라도 그 종류의 현재 버전이 아니면(없는 ID, 시행 예정·이전 버전, 다른 종류) `TERMS_OUTDATED`를 던지고 아무것도 저장하지 않는다.
- 부르는 쪽의 트랜잭션에 참여한다. 트랜잭션 없이 부르면 실패한다.

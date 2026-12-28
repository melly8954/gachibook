# API 공통 계약

모든 spec의 API가 따르는 공통 규칙이다. 각 API의 요청·응답 본문은 그 API를 만드는 spec의 contracts와 서버가 만드는 OpenAPI 명세가 원천이다.

## 1. 영역과 경로 (FR-003, FR-016)

| 영역 | 경로 | 읽는 로그인 | 허용 | 쓰는 화면 |
|---|---|---|---|---|
| 손님 | `/api/**` (아래 둘 제외) | 회원 | 회원. 로그인 없이 허용하는 것은 spec FR-023의 조회와 가입·로그인 API뿐이며, 그 API를 만드는 spec이 하나씩 명시한다 | 손님 웹, 앱 |
| 호스트 | `/api/host/**` | 회원 | 호스트 회원(활동 중 또는 정지, 그만둔 호스트 제외) | 호스트 센터 |
| 관리자 | `/api/admin/**` | 운영자 | 운영자. 메뉴별 역할은 API마다 정한다(002 FR-001). 로그인 없이 허용하는 것은 운영자 로그인 단계의 API뿐이며 002가 명시한다 | 관리자 콘솔 |

`/api/**` 밖의 경로는 아래만 연다.

| 경로 | 허용 | 조건 |
|---|---|---|
| `GET /files/**` | 로그인 없이 | 로컬 디스크 사진 제공 설정이 켜진 `local`·`test` 프로필의 사진 파일([research.md](../research.md) R8) |
| `/v3/api-docs/**`, Swagger UI | 로그인 없이 | 명세 공개 설정이 켜진 `local`·`test` 프로필에서만([research.md](../research.md) R4) |
| 서버 상태 확인(health) | 로그인 없이 | 상태 값만 내보낸다 |

- 위 규칙에 없는 요청은 모두 거부한다. 로그인하지 않았으면 401, 로그인했으면 403이다.
- 로그인 없이 허용하는 API는 서버의 `common/security/PublicApis.java` 한 파일에 모은다. 각 spec은 근거 번호와 함께 여기에 더한다.
- 영역마다 정해진 로그인만 읽는다. 다른 로그인만 가진 채 들어오면 401이다. 예를 들어 운영자 로그인으로 `/api/host/**`에 들어오면 401이다.
- 403은 같은 로그인 안에서 역할이 모자랄 때다. 예를 들어 호스트가 아닌 회원이 `/api/host/**`에, 콘텐츠 담당이 백오피스 API에 들어오면 403이다.
- 역할과 계정 상태는 요청마다 서버가 DB에서 다시 읽는다([research.md](../research.md) R5).
- 회원과 운영자의 로그인은 섞이지 않는다. 웹은 주체마다 쿠키를 따로 두고, 토큰에는 주체 종류가 담긴다. 다른 주체의 토큰은 받지 않는다([research.md](../research.md) R5).
- 쿠키로 인증되는 요청 가운데 상태를 바꾸는 요청(`POST`, `PUT`, `PATCH`, `DELETE`)은 CSRF 토큰을 헤더로 함께 보내야 한다.
  `Authorization` 헤더로 인증하는 앱 요청은 대상이 아니다. 헤더와 쿠키 이름은 [002 research](../../002-operator-account/research.md) R3에 있으며 회원과 운영자가 함께 쓴다.
  토큰이 없거나 맞지 않으면 403 `CSRF_INVALID`다.
- 웹은 같은 출처의 `/api/**`로, 앱은 서버 주소의 `/api/**`로 부른다([research.md](../research.md) R2).

## 2. 응답 형식과 오류

`/api/**`의 JSON 응답 본문은 공통 래퍼 `ApiResult<T>`로 감싼다([research.md](../research.md) R6). Spring Security가 내는 401·403, 처리하지 못한 예외도 같다.
HTTP 상태 코드는 아래 표대로 그대로 쓰고, `success`는 상태 코드와 늘 맞춘다.

성공:

```json
{
  "success": true,
  "data": { "imageId": 123 },
  "error": null
}
```

실패:

```json
{
  "success": false,
  "data": null,
  "error": {
    "code": "VALIDATION_FAILED",
    "message": "입력한 내용을 확인해 주세요.",
    "fieldErrors": [
      { "field": "schedules[0].startAt", "message": "시작 시각을 입력해 주세요." }
    ],
    "details": null,
    "traceId": "4f2a9c1e7b3d4a60"
  }
}
```

- `data`: 성공한 내용. 내용이 없는 성공(예: 삭제)도 204가 아니라 200과 `data: null`이다.
- `error.code`: 화면이 안내를 고르는 기준이다.
- `error.message`: 사용자에게 그대로 보여 줄 수 있는 한국어 문장이다. 사용자가 입력한 값을 다시 싣지 않는다(012 FR-005).
- `error.fieldErrors`: `VALIDATION_FAILED`에만 있고, 그 밖의 코드에서는 `null`이다.
  `field`는 요청 본문의 경로를 점과 대괄호로 적는다(예: `title`, `schedules[0].startAt`). 화면은 `field`에 맞는 칸 아래에, 맞는 칸이 없으면 양식 위에 보인다(FR-011).
- `error.details`: 코드별 추가 값이다. 없으면 `null`이다. 모양은 그 코드를 만드는 spec의 contracts가 정한다. 001이 정하는 것은 `ALREADY_PROCESSED`의 `currentStatus`뿐이다(4장).
- `error.traceId`: 요청 추적 번호다. 서버 로그에도 같은 값을 남겨 장애 문의 때 그 요청을 찾는다. 화면에 보일지는 정하지 않는다(FR-015 문구는 그대로).
- 클래스 이름은 래퍼 `ApiResult`, 실패 부분 `ApiError`다.
- 아래 3~5장의 예시는 `data`에 들어가는 내용만 적는다.

### 상태 코드

- 만들기는 201, 그 밖의 성공은 200이다.
- 400은 입력 형식·필수값 같은 입력 검사, 422는 업무 규칙 위반이다. 409는 아래 두 코드에만 쓴다. 정원 초과 같은 업무 규칙은 422다.

### 공통 오류 코드

| 상태 | `code` | 언제 | 화면 처리 |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | 입력 검사 실패 | 칸별 오류(FR-011) |
| 400 | `BAD_REQUEST` | 읽을 수 없는 본문, 쿼리 값 타입 불일치, 바르지 않은 multipart | 실패 안내(FR-010) |
| 400 | `IMAGE_INVALID_TYPE` | 사진 형식이 JPG·PNG·WEBP가 아님, 움직이는 WEBP, 내용이 깨진 파일 | 그 파일만 거절, 형식 이유 표시(FR-021) |
| 400 | `IMAGE_TOO_LARGE_DIMENSION` | 사진의 가로나 세로가 8,000픽셀 초과 | 그 파일만 거절, 크기 이유 표시(FR-021) |
| 413 | `IMAGE_TOO_LARGE` | 사진이 10MB 초과 | 그 파일만 거절, 용량 이유 표시(FR-021) |
| 401 | `UNAUTHENTICATED` | 그 영역에 로그인하지 않았거나 로그인 만료 | 그 영역의 로그인 화면으로 보내고 원래 화면으로 복귀(FR-009) |
| 403 | `FORBIDDEN` | 같은 로그인 안에서 역할이 모자람 | E-02 권한 없음(FR-016) |
| 403 | `CSRF_INVALID` | CSRF 토큰이 없거나 맞지 않음 | E-02를 보이지 않는다. 토큰을 다시 받아 한 번 더 보내고, 또 실패하면 E-03 |
| 404 | `NOT_FOUND` | 없거나 자기 것이 아닌 데이터, 없는 API 경로 | E-01 찾을 수 없음(FR-016) |
| 405 | `METHOD_NOT_ALLOWED` | 지원하지 않는 메서드 | 실패 안내(FR-010) |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | 지원하지 않는 요청 형식 | 실패 안내(FR-010) |
| 409 | `CONFLICT_MODIFIED` | 다른 사용자가 먼저 수정함 | 안내와 다시 불러오기, 입력 유지(FR-022) |
| 409 | `ALREADY_PROCESSED` | 다른 사용자가 먼저 처리함 | 안내와 현재 상태 표시(FR-022) |
| 422 | 각 spec이 정함 | 업무 규칙 위반 | `error.message`를 실패 안내로 표시(FR-010) |
| 500, 503 | `TEMPORARY_ERROR` | 서버 오류, 일시 장애 | E-03 일시 오류, 다시 시도(FR-015) |

- 코드 이름은 영어 대문자와 밑줄이다. 공통 코드는 접두어 없이, 기능별 코드는 `<기능>_<사유>`로 쓴다(예: `BOOKING_CAPACITY_EXCEEDED`).
- 코드 정의의 원천은 서버의 오류 코드 enum 하나다. 이 표에는 공통 코드만 두고, 기능별 코드의 설명과 `details` 모양은 그 코드를 만드는 spec의 contracts에 적는다.
- 다른 spec이 업무 규칙 오류를 더할 때는 422에 `code`만 더한다. 다른 상태 코드가 꼭 필요하면 그 spec의 plan에서 이유를 밝힌다(예: 002 research R6의 연속 로그인 실패 제한 429).
  비공개된 프로그램(FR-017)의 응답은 그 API를 만드는 007 plan에서 정한다.
- 남의 데이터는 403이 아니라 404로 응답한다. 그 데이터가 있는지 알 수 없게 하기 위해서다(FR-016).

### 래퍼를 내는 지점

| 지점 | 처리 |
|---|---|
| 컨트롤러 예외 | 공통 예외 처리기(`@RestControllerAdvice`)가 래퍼로 바꾼다 |
| Spring Security 401·403·CSRF 실패 | 인증 진입점과 거부 처리기가 래퍼로 낸다 |
| 필터 단계 예외, `/error` 경로 | 기본 오류 처리기를 대신하는 처리기가 원래 예외 종류를 보고 상태 코드와 `code`를 고른다. 필터 단계에서 터진 업로드 크기 초과도 413 `IMAGE_TOO_LARGE`다 |
| Spring이 내는 4xx | 원래 상태 코드를 지키고 위 표의 공통 코드를 붙인다. 500으로 바꾸지 않는다 |
| Tomcat 연결 단계, 웹 전달 단계(Next.js) | 래퍼로 낼 수 없다. 아래 "래퍼가 아닌 응답"으로 처리한다 |

### 래퍼를 쓰지 않는 응답

- 사진 파일(`/files/**`), 파일 내려받기(011), 실시간 전달(009), OpenAPI 명세·Swagger UI, 서버 상태 확인. 파일 내려받기가 실패할 때는 래퍼로 답한다.
- 화면은 본문이 `ApiResult`가 아니면 상태 코드만으로 판단한다. 401은 로그인 화면, 404는 E-01, 413은 용량 이유, 5xx와 응답 없음은 E-03이다.
  이 판단은 `packages/shared`의 응답 해석 함수 한 곳에서 한다([research.md](../research.md) R4).

## 3. 목록 (FR-007, FR-019)

목록은 따로 래퍼를 두지 않고, 아래 모양을 `ApiResult`의 `data`에 담는다. 서버는 Spring Data의 `Page`를 그대로 내보내지 않고 이 모양으로 바꾼다([research.md](../research.md) R9).

### 관리 목록 (호스트 센터, 관리자 콘솔)

요청 쿼리: `page`(1부터), `size`(10·20·50, 기본 10), `sort`(`<항목>,<asc|desc>`, 예: `createdAt,desc`), 그리고 화면별 검색 조건.

```json
{
  "items": [],
  "page": 1,
  "size": 10,
  "totalElements": 0,
  "totalPages": 0
}
```

- `size`가 10·20·50이 아니거나, `sort`의 항목이 그 API가 허용한 것이 아니면 `VALIDATION_FAILED`로 거절한다.

### 손님 목록

요청 쿼리: `cursor`(처음에는 생략), `sort`(관리 목록과 같은 형식), 그리고 화면별 조건. 한 번에 10개다. 프로그램 목록은 웹이 `size`로 12개를 부른다([007 API](../../007-program-search/contracts/program-search-api.md) 1장).

```json
{
  "items": [],
  "nextCursor": "opaque-string-or-null",
  "totalElements": 0
}
```

- `nextCursor`가 `null`이면 더 없다. 커서 값의 내용은 화면이 해석하지 않는다.
- `totalElements`는 `cursor` 없이 부른 첫 응답에만 값이 있고, 다음 응답에서는 `null`이다. 화면은 첫 응답의 값으로 결과 건수를 보인다(FR-019).

## 4. 동시 수정 (FR-022)

- 사용자가 수정할 수 있는 데이터의 상세 응답에는 `version`(정수)이 있다.
- 수정 요청 본문에는 그 `version`을 함께 보낸다. 서버의 값과 다르면 409 `CONFLICT_MODIFIED`로 거절하고 아무것도 바꾸지 않는다.
- 승인·거절·취소 같은 처리 요청은 지금 상태에서 그 처리가 허용되지 않으면 409 `ALREADY_PROCESSED`로 거절한다.
  `error.details.currentStatus`에 현재 상태 값(문자열)을 담는다.

## 5. 사진 올리기 (FR-021)

| 경로 | 쓰는 사람 | 대상 |
|---|---|---|
| `POST /api/host/images` | 호스트 | 프로필 사진(005), 프로그램 사진(006) |
| `POST /api/admin/images` | 최고 관리자, 콘텐츠 담당(002 FR-001의 CMS 메뉴) | 배너 이미지(010 FR-001), 공지 본문 이미지(010 FR-003) |

- 요청: `multipart/form-data`. 필드는 두 개다.
  - `file`: 사진 한 장
  - `purpose`: 사진의 용도. 호스트는 `PROFILE`(프로필)·`PROGRAM`(프로그램), 운영자는 `BANNER`(배너)·`NOTICE`(공지 본문)만 쓴다.
  - 빠진 칸이 있거나 그 경로에서 쓸 수 없는 용도면 400 `VALIDATION_FAILED`, 모르는 용도 값이면 400 `BAD_REQUEST`다.
- 성공: 201. `data`의 내용:

  ```json
  { "imageId": 123, "url": "http://localhost:8080/files/…", "width": 1600, "height": 800 }
  ```

  - `url`은 절대 주소다. 개발에서는 서버의 `/files/**`, 운영에서는 S3 호환 저장소의 주소다.
    앞부분(기준 주소)은 프로필 설정값이며, Android 실기기로 확인할 때는 PC의 IP로 바꾼다.
  - `width`, `height`는 방향 정보를 반영한 뒤의 픽셀 크기다.
- 실패: 400 `IMAGE_INVALID_TYPE`, 400 `IMAGE_TOO_LARGE_DIMENSION`, 413 `IMAGE_TOO_LARGE`.
  - 형식은 파일 이름이 아니라 내용으로 판단한다.
  - 가로·세로는 사진을 풀기 전에 파일 머리글로 확인한다. 상한은 각 8,000픽셀이다.
  - 10MB를 넘는 요청은 50MB까지는 연결을 끊지 않고 413으로 답한다. 한도 값은 [research.md](../research.md) R8에 있다.
- 저장하는 파일에서는 EXIF 등 메타데이터를 지운다. 저장 형식은 올린 형식 그대로다.
- 여러 장을 고르면 화면이 한 장씩 따로 보낸다. 그래서 실패한 파일만 거절되고 나머지는 올라간다.
- 받은 `imageId`를 붙이는 API와 장수·순서·비율 규칙은 사진을 쓰는 spec(005, 006, 010)이 정한다.

## 6. 일시와 금액

- 일시는 `+09:00`을 붙인 ISO-8601 문자열이다. 예: `2026-12-20T14:00:00+09:00`
- 금액은 원 단위 정수다. 표기(쉼표, "원")는 화면이 한다(FR-006).

# 운영자 API 계약

응답 래퍼, 상태 코드, 목록, 동시 수정, 일시 형식은 [001 api-common](../../001-common-foundation/contracts/api-common.md)을 따른다.
아래에는 `data`에 담는 내용만 적는다. 상태를 바꾸는 요청은 모두 CSRF 헤더(`X-XSRF-TOKEN`)가 있어야 한다.

## 1. 로그인 단계 (A-01, A-03)

로그인을 마치지 않아도 부를 수 있는 API다. 이 표가 001이 002에 맡긴 "운영자 로그인 단계의 API" 전체이며, 서버의 `PublicApis`에 같은 목록을 둔다.
로그인 기록이 필요한 API는 갱신 토큰 쿠키로 로그인 기록을 찾고, 없거나 유효하지 않으면 401 `UNAUTHENTICATED`다.

| API | 필요한 단계 | 요청 | 성공 |
|---|---|---|---|
| `POST /api/admin/auth/login` | 없음 | `email`, `password` | 200, 단계. 두 쿠키를 만든다 |
| `GET /api/admin/auth/session` | 아무 단계 | | 200, 단계 |
| `POST /api/admin/auth/otp` | `OTP_REQUIRED` | `code` | 200, 단계 |
| `POST /api/admin/auth/password` | `PASSWORD_CHANGE_REQUIRED` | `currentPassword`, `newPassword` | 200, 단계 |
| `POST /api/admin/auth/otp-enrollment` | `OTP_ENROLLMENT_REQUIRED` | | 200, `otpauthUri`와 `manualKey`. 부를 때마다 새 값 |
| `POST /api/admin/auth/otp-enrollment/confirm` | `OTP_ENROLLMENT_REQUIRED` | `code` | 200, 단계 |
| `POST /api/admin/auth/refresh` | 아무 단계 | | 200, 단계. 접근 토큰 쿠키를 새로 만든다 |
| `POST /api/admin/auth/logout` | 없음 | | 200, `null`. 로그인 기록과 쿠키를 지운다. 로그인하지 않았어도 성공이다 |

단계 응답:

```json
{ "stage": "PASSWORD_CHANGE_REQUIRED" }
```

- `stage`는 `OTP_REQUIRED`, `PASSWORD_CHANGE_REQUIRED`, `OTP_ENROLLMENT_REQUIRED`, `ACTIVE` 중 하나다. 뜻과 순서는 [research.md](../research.md) R2에 있다.
- 필요한 단계가 아닐 때 부르면 409 `ALREADY_PROCESSED`이고, `details.currentStatus`는 지금 단계다. 화면은 공통 "이미 처리됨" 안내를 보이지 않고 그 단계로 옮긴다.

## 2. 내 계정 (A-03)

| API | 허용 | 요청 | 성공 |
|---|---|---|---|
| `GET /api/admin/me` | 모든 운영자 | | 200, 내 계정 |
| `PUT /api/admin/me/password` | 모든 운영자 | `currentPassword`, `newPassword` | 200, `null`. 그 운영자의 다른 로그인은 끝난다 |

```json
{
  "id": 3,
  "name": "김겸직",
  "email": "both@gachibook.example",
  "roles": ["OPERATIONS", "CONTENT"],
  "otpEnrolled": true,
  "menuGroups": ["BACKOFFICE", "CMS"]
}
```

- 관리자 콘솔은 `menuGroups`로 메뉴를 보인다. 메뉴를 숨기는 것은 편의용이며 권한은 API마다 서버가 확인한다(FR-003).

## 3. 운영자 계정 관리 (A-23, A-24)

모두 최고 관리자만 부를 수 있다. 다른 역할은 403 `FORBIDDEN`이다.

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/admin/operators` | 관리 목록 쿼리와 `role`, `active`, `keyword` | 200, 목록 |
| `POST /api/admin/operators` | `name`, `email`, `roles` | 201, `id`와 임시 비밀번호 |
| `GET /api/admin/operators/{id}` | | 200, 상세 |
| `PUT /api/admin/operators/{id}` | `name`, `roles`, `version` | 200, 상세 |
| `POST /api/admin/operators/{id}/password-reset` | | 200, 임시 비밀번호 |
| `POST /api/admin/operators/{id}/otp-reset` | | 200, 상세 |
| `POST /api/admin/operators/{id}/deactivate` | | 200, 상세 |
| `POST /api/admin/operators/{id}/activate` | | 200, 상세 |

- 목록 쿼리: `role`은 역할 값 하나이며 그 역할이 포함된 계정을 찾는다. `keyword`는 이름이나 이메일에 들어 있는 글자다. `sort`는 `name,asc`만 받으며(기본값), 이름이 같으면 `id` 순이다.
- 목록 항목: `id`, `name`, `email`, `roles`, `active`, `otpEnrolled`, `lastLoginAt`(없으면 `null`), `createdAt`
- 상세: 목록 항목에 `version`, `passwordChangeRequired`, `tempPasswordExpiresAt`(없으면 `null`), `self`(보고 있는 본인인지)를 더한 것
- `roles`: `["SUPER_ADMIN"]`이거나, `OPERATIONS`와 `CONTENT` 중 하나 이상이다. 그 밖의 조합은 400 `VALIDATION_FAILED`(`field: "roles"`)다.
- 이미 비활성인 계정의 비활성화, 이미 활성인 계정의 재활성화, OTP를 등록하지 않은 계정의 OTP 초기화는 409 `ALREADY_PROCESSED`다.
  `currentStatus`는 차례로 `INACTIVE`, `ACTIVE`, `OTP_NOT_ENROLLED`다.
- 비활성 계정의 비밀번호와 OTP 등록도 초기화할 수 있다. 계정은 비활성으로 남고, 임시 비밀번호의 기한은 초기화한 때부터 센다.

임시 비밀번호 응답(이 응답에서만 볼 수 있다):

```json
{ "id": 7, "tempPassword": "(16자)", "tempPasswordExpiresAt": "2026-12-25T14:00:00+09:00" }
```

## 4. 오류 코드

| 상태 | `code` | 언제 | `details` |
|---|---|---|---|
| 422 | `LOGIN_FAILED` | 이메일이나 비밀번호가 틀림. 어느 쪽인지 밝히지 않는다 | |
| 429 | `LOGIN_BLOCKED` | 연속 실패로 막힘. 비밀번호와 OTP 단계, 현재 비밀번호 확인 모두 | `retryAfterSeconds` |
| 422 | `OPERATOR_INACTIVE` | 이메일과 비밀번호는 맞지만 비활성 계정 | |
| 422 | `OPERATOR_TEMP_PASSWORD_EXPIRED` | 임시 비밀번호는 맞지만 기한이 지남. 최고 관리자에게 다시 초기화를 요청하라고 안내한다 | |
| 422 | `OPERATOR_OTP_INVALID` | OTP 코드가 틀렸거나 이미 쓴 코드 | |
| 422 | `OPERATOR_SELF_CHANGE_DENIED` | 자기 자신의 비활성화, 역할 변경, 비밀번호·OTP 초기화 | |
| 400 | `VALIDATION_FAILED` | 겹치는 이메일(`email`), 틀린 현재 비밀번호(`currentPassword`), 규칙에 맞지 않거나 지금과 같은 새 비밀번호(`newPassword`) | |

- 로그인 실패에 401을 쓰지 않는다. 401은 "로그인 화면으로 보내기"로 처리되기 때문이다(001 api-common 2장).
- 비활성과 기한 만료는 비밀번호가 맞을 때만 알리며 실패 횟수에 더하지 않는다. 횟수를 지우지도 않는다.
- 지금과 같은 새 비밀번호를 거절하는 것은 비밀번호를 바꿔야 하는 계정(1장의 `password`)에만 적용한다.
- `LOGIN_FAILED`와 `LOGIN_BLOCKED`는 회원 로그인(004)도 쓴다. 문구의 말투는 [research.md](../research.md) R11을 따른다.

## 5. 운영 기록(012)이 붙는 곳

002에서는 기록을 남기지 않고 붙일 곳만 정한다. 012를 만들 때 붙이며, 그 전에는 운영에 배포하지 않는다(012 Assumptions).
기록은 아래 처리와 같은 트랜잭션에 더하고, 기록하지 못하면 처리도 되돌린다(012 FR-006). 그래서 각 처리는 서비스 메서드 하나로 끝나게 만든다.
로그인 실패만은 예외다. 기록하지 못해도 연속 실패 횟수는 되돌리지 않는다.

| 기록 | 붙는 곳 |
|---|---|
| 로그인 성공(012 FR-003) | 단계가 `ACTIVE`가 되는 처리 |
| 로그인 실패(012 FR-003) | 로그인과 OTP 코드 확인을 거절하는 처리 전체: 틀린 값, 막힘, 비활성, 임시 비밀번호 기한 만료 |
| 계정 생성, 역할 변경, 비활성화, 재활성화, 비밀번호 초기화, OTP 초기화(012 FR-001) | 3장의 각 처리 |

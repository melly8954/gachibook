# 회원 API 계약

응답 래퍼, 상태 코드, 동시 수정, 일시 형식은 [001 api-common](../../001-common-foundation/contracts/api-common.md)을 따른다.
아래에는 `data`에 담는 내용만 적는다.

## 1. 채널

| | 웹 | 앱 |
|---|---|---|
| 헤더 | `X-XSRF-TOKEN`(상태를 바꾸는 요청) | `X-Client-Type: APP` |
| 로그인한 뒤 | 쿠키 두 개를 만든다 | 본문의 `tokens`를 저장하고 `Authorization: Bearer`로 보낸다 |

로그인 응답(가입, 로그인, 탈퇴 철회, 갱신이 같다):

```json
{ "tokens": { "accessToken": "…", "refreshToken": "…" } }
```

웹이면 `tokens`는 `null`이다. 토큰을 웹 본문에 싣지 않는다.

## 2. 가입과 로그인 (로그인 없이 허용)

001 FR-023의 "계정 시작"이다. 이 표가 `PublicApis`에 더하는 목록 전체다.

| API | 요청 | 성공 |
|---|---|---|
| `POST /api/auth/email-codes` | `email` | 200, `expiresInSeconds`, `resendAfterSeconds`. 가입 여부와 관계없이 같다 |
| `POST /api/auth/email-codes/verify` | `email`, `code` | 200, `verificationToken`, `expiresInSeconds` |
| `POST /api/auth/signup` | 아래 | 201, 로그인 응답 |
| `POST /api/auth/login` | `email`, `password`, `remember` | 200, 로그인 응답 |
| `POST /api/auth/withdrawal-cancellation` | `email`, `password`, `remember` | 200, 로그인 응답. 탈퇴를 철회하고 로그인한다 |
| `POST /api/auth/refresh` | 앱만 `refreshToken`. 선택 `background` | 200, 로그인 응답. 유효하지 않으면 401 `UNAUTHENTICATED` |
| `POST /api/auth/logout` | 앱만 `refreshToken` | 200, `null`. 로그인하지 않았어도 성공이다 |
| `POST /api/auth/password-resets` | `email` | 200, `resendAfterSeconds`. 가입 여부와 관계없이 같다 |
| `POST /api/auth/password-resets/verify` | `token` | 200, `null`. 토큰을 쓰지 않는다 |
| `POST /api/auth/password-resets/confirm` | `token`, `newPassword` | 200, `null`. 모든 기기가 로그아웃된다 |

- 앱의 `remember`는 무시한다. 앱은 늘 유지한다.
- 갱신의 `background`가 `true`면 새 토큰을 주되 로그인을 연장하지 않는다. 실시간 연결을 이어 갈 때만 쓴다(009 research R9).
- 철회 API는 탈퇴 유예가 아닌 계정이면 로그인과 똑같이 처리한다. 다른 기기에서 먼저 철회한 경우다.

가입 요청:

```json
{
  "email": "gachi@example.com", "verificationToken": "…",
  "password": "…", "name": "김가치", "phone": "010-1234-5678",
  "ageConfirmed": true, "termsOfServiceId": 11, "privacyConsentId": 12
}
```

- 비밀번호 확인 칸은 화면에서만 비교한다.
- `ageConfirmed`가 `true`가 아니거나 약관 ID가 없으면 400 `VALIDATION_FAILED`다. 약관 ID는 `GET /api/terms/{type}`(003)의 현재 버전 `id`다.

## 3. 내 정보 (회원)

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/me` | | 200, 내 정보 |
| `PUT /api/me` | `name`, `phone`, `version` | 200, 내 정보 |
| `PUT /api/me/password` | `currentPassword`, `newPassword` | 200, 내 정보. 다른 기기는 로그아웃된다. 비밀번호를 바꾸면 `version`이 오르므로 새 값을 돌려준다 |
| `GET /api/me/withdrawal` | | 200, `deletionScheduledAt`. 지금 탈퇴하면 정해질 삭제 예정 시각 |
| `POST /api/me/withdrawal` | | 200, `deletionScheduledAt`. 모든 기기가 로그아웃되고 웹은 쿠키를 지운다 |

```json
{ "id": 31, "email": "gachi@example.com", "name": "김가치", "phone": "01012345678", "version": 0 }
```

- 이메일은 바꿀 수 없다. `PUT /api/me`에 넣어도 무시한다.

## 4. 오류 코드

| 상태 | `code` | 언제 | `details` |
|---|---|---|---|
| 422 | `LOGIN_FAILED` (002) | 이메일이나 비밀번호가 틀림. 어느 쪽인지 밝히지 않는다 | |
| 429 | `LOGIN_BLOCKED` (002) | 연속 실패로 막힘. 현재 비밀번호 확인도 같다 | `retryAfterSeconds` |
| 422 | `MEMBER_WITHDRAWAL_PENDING` | 이메일과 비밀번호는 맞지만 탈퇴 유예 중 | `deletionScheduledAt` |
| 429 | `MAIL_SEND_LIMITED` | 메일을 너무 자주 요청함 | `retryAfterSeconds` |
| 422 | `SIGNUP_CODE_INVALID` | 코드가 틀렸거나, 시간이 지났거나, 5번 틀림 | |
| 422 | `SIGNUP_EMAIL_TAKEN` | 코드는 맞지만 이미 가입한 이메일 | |
| 422 | `SIGNUP_WITHDRAWAL_PENDING` | 코드는 맞지만 탈퇴 유예 중인 이메일 | |
| 422 | `SIGNUP_VERIFICATION_EXPIRED` | 확인 토큰이 없거나 30분이 지남 | |
| 422 | `TERMS_OUTDATED` (003) | 동의한 약관이 현재 버전이 아님 | |
| 422 | `PASSWORD_RESET_LINK_INVALID` | 링크가 만료되었거나 이미 쓰임 | |
| 400 | `VALIDATION_FAILED` | 틀린 현재 비밀번호(`currentPassword`), 규칙에 맞지 않는 비밀번호(`password`, `newPassword`), 이름, 연락처 등 | |

006이나 008이 탈퇴 거절 조건을 더할 때 쓸 코드(그때 서버에 더한다):

| 상태 | `code` | 언제 | `details` |
|---|---|---|---|
| 422 | `MEMBER_WITHDRAWAL_BLOCKED` | 활성 예약, 공개 프로그램, 활성 예약을 받은 일정이 있음 | `reasons`: `ACTIVE_BOOKING`, `PUBLIC_PROGRAM`, `HOST_ACTIVE_BOOKING` 중 해당하는 것 모두 |

## 5. 다른 spec이 붙는 곳

| 서비스 메서드 | 붙는 것 |
|---|---|
| 탈퇴 | 거절 조건(006, 008) |
| 개인정보 삭제(회원 한 명. 예약 작업에서는 트랜잭션 하나, 가입에서는 가입의 트랜잭션에 참여) | 각 spec의 데이터 삭제(005, 006, 008, 009), 파기 기록(012 FR-004). 기록하지 못하면 삭제도 되돌리고 다음 번에 다시 한다 |
| 회원의 역할 읽기 | `HOST` 역할(005) |

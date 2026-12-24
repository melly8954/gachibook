# Data Model: 회원 계정

공통 열(`id`, `version`, `created_at`, `updated_at`)은 [001 data-model](../001-common-foundation/data-model.md) 2장을 따른다.
결정의 근거는 [research.md](research.md)에 있다. 마이그레이션 번호는 구현할 때 develop의 다음 번호를 쓴다.
이메일은 어느 테이블이든 앞뒤 공백을 빼고 소문자로 바꿔 저장한다.

## 1. 회원 `member`

수정하는 데이터용 상위 엔티티를 쓴다. 바뀐 열만 저장한다(`@DynamicUpdate`).

| 열 | 타입 | 규칙 |
|---|---|---|
| `email` | `varchar(254)` | 겹칠 수 없다(유일 제약). 만든 뒤 바꿀 수 없다. 삭제하면 비운다 |
| `password_hash` | `varchar(100)` | 삭제하면 비운다 |
| `name` | `varchar(50) COLLATE "C"` | 1~50자. 삭제하면 비운다 |
| `phone` | `varchar(11)` | 숫자만. 겹쳐도 된다. 삭제하면 비운다 |
| `status` | `varchar(12)` | `ACTIVE`, `WITHDRAWING`, `DELETED` |
| `withdrawn_at` | `timestamptz` | 탈퇴한 시각. 철회하면 비운다 |
| `deletion_scheduled_at` | `timestamptz` | `withdrawn_at`부터 7일 뒤. 철회하면 비운다 |
| `deleted_at` | `timestamptz` | 개인정보를 지운 시각 |
| `session_epoch` | `integer` | 로그인 세대 번호. 0부터 시작한다 |

`created_at`이 가입 시각이다. DB 제약(CHECK)은 상태마다 다음을 지킨다.

| 상태 | 개인정보 열 네 개 | `withdrawn_at`, `deletion_scheduled_at` | `deleted_at` |
|---|---|---|---|
| `ACTIVE` | 모두 있음 | 비어 있음 | 비어 있음 |
| `WITHDRAWING` | 모두 있음 | 있음 | 비어 있음 |
| `DELETED` | 모두 비어 있음 | 있음 | 있음 |

```mermaid
stateDiagram-v2
  [*] --> ACTIVE: 가입
  ACTIVE --> WITHDRAWING: 탈퇴
  WITHDRAWING --> ACTIVE: 7일 안에 철회
  WITHDRAWING --> DELETED: 삭제 예정 시각이 지남
```

- 화면과 다른 spec이 말하는 "활성", "탈퇴 유예"가 `ACTIVE`, `WITHDRAWING`이다. `DELETED`는 회원 목록에 보이지 않는다(011 FR-003).
- `ACTIVE`인 회원만 `CUSTOMER` 역할을 가진다. 나머지는 로그인하지 않은 것으로 본다.

## 2. 로그인 기록 `member_session`

`version`은 두지 않는다. 기본 키는 토큰에 담기므로 짐작할 수 없는 값을 쓴다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `id` | `uuid` | 기본 키 |
| `member_id` | `bigint` | 회원 |
| `kind` | `varchar(12)` | `WEB`, `WEB_REMEMBER`, `APP` |
| `refresh_token_hash` | `bytea` | 갱신 토큰의 SHA-256 값. 겹치지 않는다 |
| `session_epoch` | `integer` | 비밀번호를 확인할 때의 회원 세대 번호 |
| `created_at` | `timestamptz` | 로그인한 시각 |
| `last_used_at` | `timestamptz` | 마지막 사용 시각. 1시간이 지났을 때만 새로 적는다 |

유효한 로그인은 회원이 `ACTIVE`이고, `session_epoch`가 회원과 같고, `kind`별 기한([research.md](research.md) R1)이 지나지 않은 것이다.

## 3. 이메일 인증 `email_verification`

이메일마다 한 행이다. 기본 키는 `email`이다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `email` | `varchar(254)` | 기본 키 |
| `code_hash` | `varchar(100)` | 코드의 bcrypt 값. 확인하면 비운다 |
| `code_expires_at` | `timestamptz` | 보낸 때부터 10분 |
| `failure_count` | `integer` | 이 코드로 틀린 횟수. 5가 되면 못 쓴다 |
| `verified_token_hash` | `bytea` | 확인 토큰의 SHA-256 값. 확인하기 전에는 비어 있다 |
| `verified_expires_at` | `timestamptz` | 확인한 때부터 30분 |

코드를 확인할 때와 가입할 때 행을 잠근다. 틀렸다고 응답해도 횟수는 저장한다. 가입을 마치면 행을 지운다.

## 4. 비밀번호 재설정 `password_reset`

| 열 | 타입 | 규칙 |
|---|---|---|
| `member_id` | `bigint` | 기본 키. 회원마다 하나 |
| `token_hash` | `bytea` | 링크 토큰의 SHA-256 값. 겹치지 않는다 |
| `expires_at` | `timestamptz` | 보낸 때부터 30분 |

쓰면 행을 지운다.

## 5. 메일 발송 제한 `mail_send_limit`

| 열 | 타입 | 규칙 |
|---|---|---|
| `purpose` | `varchar(20)` | `SIGNUP`, `PASSWORD_RESET` |
| `email` | `varchar(254)` | 입력한 이메일. 없는 계정일 수도 있다 |
| `window_started_at` | `timestamptz` | 1시간을 세기 시작한 시각 |
| `sent_count` | `integer` | 그 1시간 동안 보낸 횟수. 최대 5 |
| `last_sent_at` | `timestamptz` | 마지막으로 보낸 시각. 60초 안에는 다시 보내지 않는다. 보낸 적이 없으면 비어 있다 |

기본 키는 `(purpose, email)`이고, 확인할 때 행을 잠근다.

## 6. 그 밖의 테이블

- `shedlock`: ShedLock 문서의 PostgreSQL 정의를 그대로 쓴다. 시각은 DB 시계로 판단하며(`usingDbTime()`), 이 방식이 시간대 없는 UTC를 적으므로 `timestamptz`로 바꾸지 않는다.
- `terms_consent.member_id`: `member`를 가리키는 외래 키를 더한다(003 data-model 4장).
- `login_failure`: 002가 만든 테이블에 `MEMBER`로 적는다.

## 7. 삭제 예정 시각이 지나면 지우는 것 (FR-004, SC-001)

| 데이터 | 처리 |
|---|---|
| `member`의 이메일, 비밀번호, 이름, 연락처 | 비운다. `DELETED`와 `deleted_at`을 적는다 |
| `member_session`, `password_reset`, `terms_consent` | 그 회원의 행을 지운다 |
| `login_failure`(`MEMBER`) | 그 이메일의 행을 지운다 |
| `email_verification`, `mail_send_limit` | 지우지 않는다. 길어도 1시간 남짓이면 기한 정리로 사라진다([research.md](research.md) R9) |
| 다른 spec의 데이터 | 각 spec이 더한다([research.md](research.md) R9) |

# Data Model: 운영자 계정·권한

공통 열(`id`, `version`, `created_at`, `updated_at`)은 [001 data-model](../001-common-foundation/data-model.md) 2장을 따른다.
결정의 근거는 [research.md](research.md)에 있다.

## 1. 운영자 계정 `operator_account`

수정하는 데이터용 상위 엔티티를 쓴다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `name` | `varchar(50) COLLATE "C"` | 필수. 이 정렬 방식은 한글을 가나다순으로 놓고, 실행 환경에 따라 달라지지 않는다 |
| `email` | `varchar(254)` | 필수. 앞뒤 공백을 빼고 소문자로 바꿔 저장한다. 비활성 계정을 포함해 겹칠 수 없다(유일 제약). 만든 뒤 바꿀 수 없다 |
| `password_hash` | `varchar(100)` | 필수 |
| `password_change_required` | `boolean` | 계정을 만들거나 비밀번호를 초기화하면 참, 본인이 바꾸면 거짓 |
| `temp_password_expires_at` | `timestamptz` | 임시 비밀번호의 기한(만든 때부터 24시간). 본인이 바꾸면 비운다 |
| `role_super_admin` | `boolean` | 최고 관리자 |
| `role_operations` | `boolean` | 운영 담당 |
| `role_content` | `boolean` | 콘텐츠 담당 |
| `active` | `boolean` | 활성 여부 |
| `otp_secret` | `bytea` | 암호화한 OTP 비밀 값. 비어 있으면 등록하지 않은 것이다 |
| `otp_last_used_step` | `bigint` | 마지막으로 쓴 OTP 시간 칸. 등록하지 않았으면 비어 있다 |
| `session_epoch` | `integer` | 로그인 세대 번호. 0부터 시작한다 |
| `last_login_at` | `timestamptz` | 마지막으로 로그인을 마친 시각. 없으면 비어 있다 |

DB 제약:

- 역할: 최고 관리자이면 나머지 둘은 거짓이고, 최고 관리자가 아니면 나머지 가운데 하나 이상이 참이다(FR-001).
- 비밀번호를 바꿔야 하면 임시 비밀번호 기한이 있고, 그렇지 않으면 비어 있다.

로그인하면서 바뀌는 값(`otp_last_used_step`, `last_login_at`)은 `version`을 올리지 않고 따로 갱신한다.
그 운영자가 로그인했다는 이유로 최고 관리자의 저장이 "다른 사용자가 먼저 수정함"으로 거절되지 않게 하기 위해서다.
엔티티는 바뀐 열만 저장하게 한다(`@DynamicUpdate`). 모든 열을 저장하면 그 사이의 로그인이 적은 값을 옛 값으로 덮어, 이미 쓴 OTP 코드가 다시 통할 수 있다.

### 작업마다 바뀌는 값

| 작업 | 하는 사람 | 바뀌는 값 | 로그인 끝냄 |
|---|---|---|---|
| 만들기 | 최고 관리자 | 전체. 임시 비밀번호 | - |
| 이름 수정 | 최고 관리자 | `name` | 아니요 |
| 역할 변경 | 최고 관리자(자기 자신 제외) | 역할 열 | 아니요. 다음 요청부터 새 역할 |
| 비밀번호 초기화 | 최고 관리자(자기 자신 제외) | 비밀번호, 변경 필요, 기한, `session_epoch` +1 | 예 |
| OTP 등록 초기화 | 최고 관리자(자기 자신 제외) | OTP 열 비움, `session_epoch` +1 | 예 |
| 비활성화 | 최고 관리자(자기 자신 제외) | `active` 거짓, `session_epoch` +1 | 예 |
| 재활성화 | 최고 관리자 | `active` 참 | - |
| 비밀번호 변경 | 본인 | 비밀번호, 변경 필요 해제, 기한 비움, `session_epoch` +1 | 지금 로그인 말고 모두 |
| OTP 등록 | 본인 | OTP 열 | 아니요 |

- 계정은 지우지 않는다. 비활성화만 한다(FR-002).
- 비활성화와 역할 변경 뒤에도 활성 최고 관리자가 한 명 이상 있어야 한다. 동시 처리는 [research.md](research.md) R5를 따른다.

## 2. 로그인 기록 `operator_session`

비밀번호가 맞을 때마다 하나씩 생긴다. 사용자가 고치는 데이터가 아니므로 `version`은 두지 않는다.
기본 키는 토큰에 담겨 밖으로 나가므로 001의 `bigint` 대신 짐작할 수 없는 값을 쓴다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `id` | `uuid` | 기본 키. 접근 토큰에 담는다 |
| `operator_id` | `bigint` | 운영자 계정 |
| `refresh_token_hash` | `bytea` | 갱신 토큰의 SHA-256 값. 겹치지 않는다 |
| `session_epoch` | `integer` | 비밀번호를 확인할 때의 계정 세대 번호 |
| `otp_verified` | `boolean` | 이 로그인에서 OTP 코드를 확인했거나 등록을 마쳤는지 |
| `pending_otp_secret` | `bytea` | 등록 중인 OTP 비밀 값(암호화). 등록을 마치면 비운다 |
| `created_at` | `timestamptz` | 만든 시각 |
| `last_used_at` | `timestamptz` | 마지막 사용 시각 |
| `expires_at` | `timestamptz` | 만든 때부터 12시간 |

유효한 로그인의 조건(모두 만족):

- 계정이 활성이고 `session_epoch`가 계정과 같다.
- `expires_at` 전이고, `last_used_at`부터 30분이 지나지 않았다.
- 단계가 `OTP_REQUIRED`이면 만든 때부터 5분이 지나지 않았다.

단계는 저장하지 않고 [research.md](research.md) R2의 표로 계산한다. 로그아웃하면 그 행을 지운다.

## 3. 로그인 실패 기록 `login_failure`

회원 로그인(004)도 함께 쓴다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `principal_type` | `varchar(10)` | `MEMBER` 또는 `OPERATOR` |
| `email` | `varchar(254)` | 입력한 이메일(공백 제거, 소문자). 없는 계정의 이메일일 수도 있다 |
| `failure_count` | `integer` | 연속 실패 횟수 |
| `last_failed_at` | `timestamptz` | 마지막 실패 시각 |
| `blocked_until` | `timestamptz` | 막는 기한. 막지 않았으면 비어 있다 |

- 이메일마다 한 행만 두고 그 행을 잠그므로 기본 키는 001의 `id`가 아니라 `principal_type`과 `email`이다. 규칙은 [research.md](research.md) R6을 따른다.
- 이 표는 시도를 막는 데만 쓴다. 로그인 성공·실패의 기록은 012가 따로 남긴다.

## 4. 역할과 메뉴 묶음

| 역할 | `BACKOFFICE` | `CMS` | `SYSTEM` |
|---|---|---|---|
| 최고 관리자 | 예 | 예 | 예 |
| 운영 담당 | 예 | | |
| 콘텐츠 담당 | | 예 | |
| 운영 담당 + 콘텐츠 담당 | 예 | 예 | |

대시보드와 내 계정은 모든 운영자가 쓴다. 묶음에 속하는 메뉴는 spec FR-001이 원천이다.

# Quickstart: 운영자 계정·권한

002를 만든 뒤 실행하고 검증하는 안내다. 준비물과 실행 명령은 [001 quickstart](../001-common-foundation/quickstart.md) 1~3장과 같다.
계약은 [contracts/](contracts/), 데이터는 [data-model.md](data-model.md)를 본다.

## 1. 환경 변수

저장소 루트 `.env`에 아래를 더한다. `.env.example`에는 이름만 둔다.

| 이름 | 값 | 없으면 |
|---|---|---|
| `JWT_SECRET` | 임의 값 32바이트(Base64) | 서버가 뜨지 않는다 |
| `OTP_ENCRYPTION_KEY` | 임의 값 32바이트(Base64). 바꾸면 이미 등록한 OTP를 쓸 수 없다 | 서버가 뜨지 않는다 |
| `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_NAME`, `BOOTSTRAP_ADMIN_PASSWORD` | 최초 최고 관리자. 비밀번호는 규칙에 맞는 임시 값 | 계정을 만들지 않는다 |

임의 값은 다음 명령으로 만든다. 두 키에 서로 다른 값을 쓴다.

```powershell
$b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

## 2. 처음 로그인

1. 환경 변수를 넣고 서버와 웹을 띄운다.
2. `http://localhost:3000/admin/login`에서 최초 계정으로 로그인한다.
3. 비밀번호를 바꾸고, 휴대폰의 인증 앱으로 QR 코드를 읽어 첫 코드를 넣는다.
4. 관리자 콘솔이 열리면 `.env`에서 `BOOTSTRAP_ADMIN_*` 값을 지운다.

## 3. 자동 테스트

서버 테스트는 시계를 바꿔 가며 기한을 확인한다. 실제 시간을 기다리지 않는다.

| 확인할 것 | 근거 | 방법 | 기대 결과 |
|---|---|---|---|
| 역할별 허용과 거절 | FR-001, SC-001, 시나리오 1·6 | 세 역할과 겸직 계정으로 네 가지 표시가 달린 시험 API와 운영자 계정 API 부르기 | [data-model.md](data-model.md) 4장의 표대로 200 또는 403 `FORBIDDEN` |
| 역할 표시가 빠지지 않는다 | FR-001, FR-003, SC-001 | 로그인 단계 API를 뺀 `/api/admin/**`의 모든 API에서 표시 찾기 | 네 표시 가운데 하나가 있다 |
| 역할 조합 | FR-001 | 빈 역할, 최고 관리자와 다른 역할, 회원 역할로 만들기. DB에 직접 넣기 | 400 `VALIDATION_FAILED`(`roles`). DB 제약도 거절 |
| OTP 없이는 못 들어온다 | FR-005, SC-002 | 비밀번호만 맞힌 로그인의 쿠키로 `/api/admin/me`와 운영자 계정 API 부르기. 각 단계에서 반복 | 모두 401 `UNAUTHENTICATED` |
| 단계 순서 | FR-004, FR-005, 시나리오 3 | 새 계정, 비밀번호만 초기화, OTP만 초기화, 둘 다 초기화한 계정으로 로그인 | [research.md](research.md) R2의 순서. 앞 단계를 건너뛰면 409 `ALREADY_PROCESSED` |
| TOTP 표준 | FR-005 | RFC 6238 부록의 SHA-1 시험 값, 앞뒤 한 칸, 두 칸 밖, 같은 코드 두 번 | 한 칸까지 성공. 두 칸 밖과 다시 쓴 코드는 422 `OPERATOR_OTP_INVALID` |
| 연속 실패 | FR-005, 시나리오 2 | 비밀번호 실패 3번, 비밀번호 성공, OTP 실패 2번. 이어서 맞는 값 넣기. 10분 뒤 다시 | 5번째 뒤로 429 `LOGIN_BLOCKED`. 10분 뒤 성공 |
| 동시에 여러 번 시도 | FR-005 | 틀린 코드 20개를 동시에 보내기 | 코드를 확인한 것은 5번뿐이고 나머지는 429 |
| 이메일이 있는지 드러나지 않는다 | A-01 | 없는 이메일과 있는 이메일로 실패하기 | 상태, 코드, 문구가 같고 막히는 횟수도 같다 |
| 임시 비밀번호 기한 | FR-002, SC-002 | 24시간 직전과 직후에 로그인 | 직전은 성공, 직후는 422 `OPERATOR_TEMP_PASSWORD_EXPIRED` |
| 즉시 로그아웃 | FR-006, SC-003, 시나리오 4 | 로그인한 운영자를 비활성화, 비밀번호 초기화, OTP 초기화한 뒤 같은 쿠키로 요청과 갱신 | 모두 401. 다시 활성화해도 옛 쿠키는 401 |
| 역할 변경 | FR-006 | 겸직 계정에서 콘텐츠 담당을 뺀 뒤 같은 쿠키로 CMS 시험 API 부르기 | 403. 백오피스는 그대로 200 |
| 최고 관리자 보호 | FR-002, FR-005, 시나리오 5 | 자기 자신의 비활성화, 역할 변경, 비밀번호·OTP 초기화 | 422 `OPERATOR_SELF_CHANGE_DENIED` |
| 서로 동시에 비활성화 | FR-002 | 최고 관리자 두 명이 동시에 상대를 비활성화 | 한쪽만 성공하고 활성 최고 관리자가 한 명 남는다 |
| 이메일 규칙 | FR-002 | 비활성 계정과 같은 이메일, 대소문자만 다른 이메일로 만들기. 수정 요청에 이메일 넣기 | 400 `VALIDATION_FAILED`(`email`). 수정해도 이메일은 그대로 |
| 자동 로그아웃 | FR-004 | 토큰을 갱신하면서 28분 뒤 요청, 다시 28분 뒤 요청, 31분 뒤 요청. 12시간 뒤 요청 | 앞의 둘은 성공, 31분과 12시간은 401. 갱신해도 401. 갱신만 되풀이한 것은 사용으로 치지 않는다 |
| 비밀번호 변경 | FR-004 | 두 곳에서 로그인하고 한쪽에서 바꾸기 | 바꾼 쪽은 유지, 다른 쪽은 401 |
| 동시 수정 | 001 FR-022 | 같은 `version`으로 두 번 수정. 그 사이 대상 운영자가 로그인 | 두 번째 수정은 409 `CONFLICT_MODIFIED`. 로그인만 한 경우는 저장된다 |
| 저장과 로그인이 겹칠 때 | FR-005 | 최고 관리자가 계정을 읽은 뒤 그 운영자가 OTP로 로그인하고, 이어서 이름 저장 | 쓴 OTP 코드는 계속 거절되고 마지막 로그인 시각이 남는다 |
| CSRF | tech-stack 4.2 | CSRF 헤더 없이 로그인 단계 API와 계정 API 부르기 | 403 `CSRF_INVALID` |
| 비밀 값이 남지 않는다 | 012 FR-005 | 계정 만들기, 초기화, 로그인을 한 뒤 서버 로그 살피기 | 비밀번호, 임시 비밀번호, OTP 비밀 값, 토큰이 없다 |
| 최초 계정 | Assumptions | 빈 DB, 계정이 있는 DB, 기한이 지난 최초 계정, 이메일이 다른 최초 계정으로 서버 띄우기 | 빈 DB에만 만든다. 기한이 지났고 비밀번호를 바꾸지 않은 유일한 계정은 기한을 새로 적는다. 비밀번호를 바꾼 계정과 이메일이 다른 계정은 그대로다 |

웹 Playwright는 핵심 흐름만 확인한다.

- 최고 관리자가 겸직 계정을 만들고, 그 계정이 처음 로그인해 비밀번호 변경과 OTP 등록을 마치면 백오피스와 CMS 묶음만 허용되고 운영자 계정 화면은 E-02다.
- 로그인이 만료된 뒤 원래 화면으로 돌아온다.

## 4. 손으로 확인할 것

- 실제 인증 앱(Google Authenticator, Microsoft Authenticator)으로 QR 코드와 직접 입력할 키가 모두 등록된다.
- A-01, A-03, A-23, A-24를 문서, 시안과 비교한다([docs/ui/README.md](../../docs/ui/README.md)).

## 5. 유일한 최고 관리자가 OTP 앱을 잃어버렸을 때

서비스 운영 측이 본인을 확인한 뒤 DB에서 등록을 지운다. 다음 로그인 때 새로 등록하게 된다.

```sql
UPDATE operator_account
   SET otp_secret = NULL, otp_last_used_step = NULL,
       session_epoch = session_epoch + 1, version = version + 1, updated_at = now()
 WHERE email = '<이메일>' AND role_super_admin;
```

바뀐 행이 1개인지 확인한다.

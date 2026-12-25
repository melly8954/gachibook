---

description: "004 회원 계정 구현 작업 목록"
---

# Tasks: 회원 계정

**Input**: `specs/004-member-account/`의 설계 문서

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: constitution IV에 따라 가입 조건, 로그아웃 범위, 탈퇴 상태 전이, 개인정보 삭제, 연속 실패, CSRF는 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다.
화면 테스트는 quickstart 3장의 핵심 흐름만 둔다.

**Organization**: spec의 사용자 시나리오는 US1(회원의 계정 관리) 하나다. 범위가 커서 네 단위로 나누고, 단위마다 구현 브랜치와 PR 하나를 둔다([docs/git-convention.md](../../docs/git-convention.md) 브랜치 규칙).
단위와 순서는 아래 "Dependencies"에 있다.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 다른 파일을 다루고 끝나지 않은 작업에 기대지 않아 함께 진행할 수 있다
- **[US1]**: spec의 User Story 1
- 서버 Java 패키지는 `server/src/main/java/com/gachibook/`(아래에서 `{main}`), 서버 테스트는 `server/src/test/java/com/gachibook/`(아래에서 `{test}`)로 줄여 쓴다.
- 마이그레이션 파일의 `V<다음>`은 구현할 때 develop의 다음 번호다.

---

## Phase 1: Setup

**Purpose**: 메일 설정과 환경 변수를 더한다.

**구현 브랜치**: `feat/004-server-login` (Phase 1~3을 함께. 002 단위 A와 003 단위 B가 develop에 병합된 뒤 시작한다)

- [X] T001 메일 설정을 더한다: `server/src/main/resources/application-local.yml`에 `gachibook.mail.type: log`, `application-dev.yml`과 `application-prod.yml`에 `resend`. 공통 `application.yml`에는 `gachibook.mail.type`의 기본값을 두지 않는다. `RESEND_API_KEY`, `MAIL_FROM`, `WEB_BASE_URL`(`local`만 기본값 `http://localhost:3000`)을 환경 변수로 받고 `.env.example`에 이름과 설명을 더한다. `server/src/test/resources/application-test.yml`에는 시험용 웹 주소만 둔다(quickstart 1장, research R6)

---

## Phase 2: Foundational (모든 단위가 기대는 부품)

**Purpose**: 메일, 회원 테이블, 테스트 기반을 만들고 001~003의 테스트가 계속 돌게 한다.

### 메일

- [X] T002 [P] 메일 테스트 `{test}common/mail/ResendMailSenderTest.java`를 먼저 쓴다: 가짜 HTTP 서버로 `POST /emails`의 주소, 인증 헤더, 본문을 확인한다. 4xx·5xx와 응답 10초 초과는 실패다. 실패 로그에 받는 사람과 본문이 없다. `gachibook.mail.type`이 없으면 `MailSender` 빈이 없어 서버가 뜨지 않는다. 테스트는 가짜(T004)가 그 빈을 대신한다(quickstart 2장 "Resend")
- [X] T003 `{main}common/mail/`에 `MailSender.java`, `LogMailSender.java`, `ResendMailSender.java`, `MailProperties.java`를 만든다. Resend는 Spring `RestClient`로 부르고 연결 3초, 응답 10초에 끊는다. `resend`일 때 키나 보내는 주소가 비어 있으면 서버가 뜨지 않게 한다(T002, research R6)
- [X] T004 가짜 메일 `{test}support/FakeMailSender.java`를 만들어 `{test}support/IntegrationTestBase.java`에 넣는다. 보낸 메일을 모으고, 실패를 흉내 내고, 뒤에서 보내는 메일이 도착할 때까지 기다릴 수 있다. 001~003의 서버 테스트가 그대로 통과한다(plan "이미 있는 코드와 맞추기")

### 데이터와 테스트 기반

- [X] T005 마이그레이션 `server/src/main/resources/db/migration/V<다음>__member.sql`: data-model 1~3장과 5장의 `member`, `member_session`, `email_verification`, `mail_send_limit`을 만들고 `terms_consent.member_id`에 외래 키를 더한다. 열은 문서 그대로다: `email` `varchar(254)` "겹칠 수 없다(유일 제약)", `password_hash` `varchar(100)`, `name` `varchar(50) COLLATE "C"`, `phone` `varchar(11)`, `status` `varchar(12)`(`ACTIVE`, `WITHDRAWING`, `DELETED`), `session_epoch` `integer`, `kind` `varchar(12)`(`WEB`, `WEB_REMEMBER`, `APP`), `refresh_token_hash` "겹치지 않는다", `purpose` `varchar(20)`(`SIGNUP`, `PASSWORD_RESET`). 상태마다 비어 있어야 하는 열의 표를 CHECK로 옮긴다
- [X] T006 회원 엔티티와 저장소 `{main}member/account/Member.java`(`MutableEntity` 상속, `@DynamicUpdate`), `MemberStatus.java`, `MemberRepository.java`(이메일로 찾기, 잠그고 찾기). 이메일은 앞뒤 공백을 빼고 소문자로 바꾸는 002의 `{main}common/login/LoginEmail.java` 하나를 거친다(T005, data-model 1장)
- [X] T007 [P] 이름과 연락처 테스트 `{test}member/account/PhoneNumberTest.java`를 먼저 쓰고 `{main}member/account/PhoneNumber.java`, `MemberName.java`를 만든다: 하이픈과 공백을 뺀다. `010`은 뒤 8자리만, `011`·`016`~`019`는 뒤 7~8자리를 받는다. 이름은 앞뒤 공백을 빼고 1~50자다(research R10)
- [X] T008 004의 테스트 기반 `{test}support/MemberApiTestBase.java`를 만든다. 실제 로그인 구현과 실제 `PublicApis`, 바꿀 수 있는 시계(`MutableClock`), 가짜 메일을 쓰고, 웹(쿠키와 CSRF 헤더)과 앱(`X-Client-Type: APP`, `Authorization`)으로 요청을 이어 보내는 도우미를 둔다. 회원을 바로 만드는 도우미도 둔다. 쿠키를 이어 보내는 도우미는 `{test}support/CookieBrowser.java`로 빼서 002의 `OperatorApiTestBase`와 함께 쓴다. 실제 HTTP로 요청해 롤백할 수 없으므로 테스트마다 회원 관련 테이블과 가짜 메일을 비운다(T004, T006)
- [X] T009 003의 동의 테스트 `{test}terms/TermsConsentServiceTest.java`가 회원을 먼저 만들게 고친다. 외래 키가 생겨 회원 없이는 저장할 수 없다(T006)

**Checkpoint**: T002, T007와 001~003의 서버 테스트가 모두 통과하고 서버가 `local`로 뜬다.

---

## Phase 3: User Story 1 · 단위 A — 서버 가입과 로그인 (Priority: P2) 🎯 MVP

**Goal**: 회원이 이메일을 인증해 가입하고, 웹과 앱에서 로그인·갱신·로그아웃한다(FR-001).

**Independent Test**: 코드 받기 → 확인 → 가입 → `GET /api/me`가 웹과 앱에서 모두 200이다. quickstart 2장의 가입, 가입 조건, 인증 없이 가입, 코드 제한, 약관이 바뀜, 동시에 가입, 채널, 로그인 유지, 발송 제한과 실패 행과 CSRF 행의 단위 A API가 통과한다.

**구현 브랜치**: `feat/004-server-login`

### Tests for 단위 A (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T010 [P] [US1] 가입 테스트 `{test}member/signup/SignupApiTest.java`: 웹과 앱으로 가입하면 201이고 바로 `GET /api/me`가 200이며 동의 두 건이 남는다. `ageConfirmed` 거짓, 약관 ID 없음, 비밀번호 규칙 위반, 잘못된 연락처, 51자 이름은 400 `VALIDATION_FAILED`(`field` 확인), 다른 회원과 같은 연락처는 성공. 확인 토큰이 없거나 다른 이메일의 것이거나 30분이 지나면 422 `SIGNUP_VERIFICATION_EXPIRED`. 이전 약관 ID면 422 `TERMS_OUTDATED`이고 회원이 없으며, 같은 확인 토큰에 새 ID로 다시 하면 성공(FR-001, 003 수용 시나리오 4)
- [X] T011 [P] [US1] 인증 코드 테스트 `{test}member/signup/EmailCodeApiTest.java`: 5번 틀린 뒤 맞는 코드, 10분 뒤, 새로 받은 뒤 옛 코드는 422 `SIGNUP_CODE_INVALID`. 틀린 코드 20개를 동시에 보내도 확인은 5번. 이미 가입한 이메일은 코드 요청의 상태·본문이 없는 이메일과 같고, 코드가 맞은 뒤에만 422 `SIGNUP_EMAIL_TAKEN`(research R4)
- [X] T012 [P] [US1] 발송 제한 테스트 `{test}member/signup/MailSendLimitTest.java`: 60초 안에 다시, 1시간에 6번째는 429 `MAIL_SEND_LIMITED`와 `retryAfterSeconds`. 용도가 다르면 따로 센다. 동시에 두 번 요청하면 한 통만 간다. 메일이 실패하면 503 `TEMPORARY_ERROR`이고 바로 다시 받을 수 있다(research R6)
- [X] T013 [P] [US1] 동시 가입 테스트 `{test}member/signup/SignupConcurrencyTest.java`: 같은 확인 토큰으로 동시에 두 번 보내면 하나만 성공하고 다른 하나는 422 `SIGNUP_VERIFICATION_EXPIRED`다. 이메일 유일 제약에 걸리면 500이 아니라 422 `SIGNUP_EMAIL_TAKEN`이다
- [X] T014 [P] [US1] 채널과 쿠키 테스트 `{test}member/auth/LoginChannelTest.java`: 웹은 쿠키만 받고 본문의 `tokens`는 `null`, 앱은 본문만 받고 쿠키가 없다. 두 쿠키의 이름, 경로, HttpOnly, SameSite, Secure, 유효 시간이 research R1과 같다. `Authorization` 헤더가 있으면 쿠키를 보지 않는다. 웹의 `remember`에 따라 쿠키의 만료 시각이 다르고, 앱의 `remember`는 무시한다(research R1, R2)
- [X] T015 [P] [US1] CSRF 테스트 `{test}member/auth/MemberCsrfTest.java`: `/api/auth/**`의 모든 상태 변경 요청을 CSRF 헤더 없이 보내면 로그인하지 않았어도 403 `CSRF_INVALID`. API 목록은 `PublicApis`에서 읽어, 뒤에 더하는 API도 걸리게 한다. `X-Client-Type: APP`에 회원 쿠키만 붙인 갱신은 401이다(tech-stack 4.2, research R2)
- [X] T016 [P] [US1] 로그인 유지 테스트 `{test}member/auth/MemberSessionLifetimeTest.java`: `WEB`은 25시간 뒤 401, `WEB_REMEMBER`는 13일마다 쓰면 유지되고 15일 쉬면 401, `APP`은 1년 뒤에도 갱신된다. 접근 토큰은 10분 뒤 401이고 갱신하면 다시 된다. `WEB_REMEMBER`를 갱신하면 쿠키도 다시 14일이다. 로그아웃하면 그 기기만 끝나고, 같은 브라우저에서 다시 로그인하면 이전 기록이 지워진다(C-07, research R1)
- [X] T017 [P] [US1] 로그인 실패 테스트 `{test}member/auth/MemberLoginFailureTest.java`: 없는 이메일과 틀린 비밀번호의 상태·코드·본문이 같다. 5번 틀리면 맞는 비밀번호도 429 `LOGIN_BLOCKED`와 `retryAfterSeconds`, 10분 뒤에는 된다. 막혀 있어도 이미 로그인한 기기는 된다. 같은 이메일의 운영자 횟수와 섞이지 않는다(C-07, research R7)

### Implementation for 단위 A

- [X] T018 [US1] `{main}common/response/ErrorCode.java`에 `MAIL_SEND_LIMITED`(429), `SIGNUP_CODE_INVALID`, `SIGNUP_EMAIL_TAKEN`, `SIGNUP_VERIFICATION_EXPIRED`(모두 422)를 손님 말투(해요체, ui-design 9장)로 더한다. 002의 규칙대로 관리자용 문구 칸도 채운다(contracts/member-api.md 4장)
- [X] T019 [US1] 로그인 기록 `{main}member/auth/MemberSession.java`, `MemberSessionRepository.java`, `SessionKind.java`, `MemberSessionService.java`: 만들기, 유효 조건(data-model 2장), 갱신 토큰 확인, 로그아웃. `last_used_at`은 "1시간이 지났을 때만 새로 적는다". 갱신 토큰은 임의 값 256비트이고 SHA-256 값만 저장한다(research R1)
- [X] T020 [US1] `{main}member/auth/MemberPrincipalResolver.java`(`Authorization` 헤더가 있으면 그것만, 없으면 `gb_member_access` 쿠키. 로그인 기록 ID를 요청 속성에 남김)와 `{main}member/account/MemberAccountStatusReader.java`(`ACTIVE`만 `CUSTOMER`)를 만든다(T019, 001 research R5)
- [X] T021 [US1] 001 테스트를 실제 빈에 맞춘다: `{test}support/ApiTestBase.java`가 회원용 `PrincipalResolver`와 `AccountStatusReader`를 `@TestBean`으로 바꿔 끼우고, `TestAuthentication.java`와 `FakeAccountStatusReader.java`에서 회원용 빈 등록을 뺀다. 001~003의 서버 테스트를 모두 다시 돌린다(T020, plan "이미 있는 코드와 맞추기")
- [X] T022 [US1] 채널별 응답 `{main}member/auth/LoginResponses.java`: `X-Client-Type: APP`이면 본문, 없으면 쿠키로 토큰을 준다. 쿠키를 만들고 지우는 일을 여기에 모은다(T014, research R1, R2)
- [X] T023 [US1] `{main}member/auth/MemberLoginService.java`: 연속 실패 확인 → 비밀번호 확인 → 로그인 기록 만들기. 없는 이메일도 비밀번호 계산을 한 번 한다. 기록에는 비밀번호를 확인할 때 읽은 `session_epoch`를 적는다. 성공하면 실패 기록을 지운다. 잠그는 순서는 `login_failure` → `member`다(research R3, R7, R9)
- [X] T024 [US1] `{main}member/signup/MailSendLimiter.java`: `(purpose, email)` 행을 잠그고 "60초 안에는 다시 보내지 않는다", 1시간에 "최대 5"를 지킨다. 발송이 실패하면 횟수와 마지막 시각을 보내기 전으로 되돌린다. 단위 B의 재설정도 함께 쓴다(T012, research R6)
- [X] T025 [US1] `{main}member/signup/EmailVerificationService.java`와 엔티티·저장소, 메일 문구 `{main}member/signup/SignupMail.java`: 코드 만들기(`SecureRandom` 6자리, bcrypt, 10분), 메일은 트랜잭션 밖에서 보내기, 확인(5번, 틀려도 횟수 저장), 확인 토큰(256비트, SHA-256, 30분). 이미 있는 회원은 코드가 맞은 뒤에만 알린다(T011, research R4)
- [X] T026 [US1] `{main}member/signup/SignupService.java`: 트랜잭션 하나로 인증 행 잠금과 확인 → 회원 저장 → 003의 `TermsConsentService` → 로그인 기록 → 인증 행 지우기. 이메일 유일 제약 위반은 `ConstraintViolations`로 찾아 `SIGNUP_EMAIL_TAKEN`으로 바꾼다. 비밀번호는 002의 `PasswordPolicy`로 확인한다(T010, T013, research R4)
- [X] T027 [US1] `{main}member/auth/MemberAuthController.java`와 `{main}member/signup/SignupController.java`에 contracts/member-api.md 2장의 `email-codes`, `email-codes/verify`, `signup`, `login`, `refresh`, `logout` 6개를 만든다. 요청 본문이 로그에 남지 않게 한다(012 FR-005)
- [X] T028 [US1] `{main}member/account/MyInfoController.java`에 `GET /api/me`를 만든다. 응답은 contracts/member-api.md 3장의 다섯 칸이다
- [X] T029 [US1] `{main}common/security/PublicApis.java`에 위 6개를 근거 주석(001 FR-023)과 함께 하나씩 올리고, `SecurityConfig.java`의 CSRF 검사에 `/api/auth/**`의 상태 변경 요청을 더한다. `X-Client-Type: APP`이 있으면 검사에서 뺀다(T015, research R2)
- [X] T030 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만든다

**Checkpoint**: T010~T017과 기존 서버 테스트가 모두 통과한다. 005, 008, 009가 실제 회원 로그인 위에서 진행할 수 있다.

---

## Phase 4: User Story 1 · 단위 B — 서버 계정 관리 (Priority: P2)

**Goal**: 회원이 비밀번호를 재설정하고, 정보를 고치고, 탈퇴하고 철회한다. 7일이 지나면 개인정보가 지워진다(FR-002~FR-004, SC-001, SC-002).

**Independent Test**: 두 기기로 로그인하고 재설정하면 모두 401이다. 탈퇴한 뒤 로그인하면 철회를 묻고, 7일 뒤 작업을 돌리면 이름·이메일·연락처가 어느 테이블에도 없다. quickstart 2장의 나머지 행이 통과한다.

**구현 브랜치**: `feat/004-server-account`

### Tests for 단위 B (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T031 [P] [US1] 재설정 테스트 `{test}member/passwordreset/PasswordResetApiTest.java`: 두 기기로 로그인하고 재설정하면 접근과 갱신이 모두 401. 같은 링크 다시, 30분 뒤, 새로 요청한 뒤 옛 링크는 422 `PASSWORD_RESET_LINK_INVALID`. 확인 API를 여러 번 불러도 쓸 수 있다. 규칙에 어긋난 새 비밀번호는 400이고 링크는 남는다. 연속 실패로 막힌 회원은 재설정하면 바로 로그인된다. 메일의 링크는 `<WEB_BASE_URL>/password-reset/confirm#token=…`이다같은 링크로 동시에 두 번 제출하면 하나만 성공한다(FR-002, SC-002, 수용 시나리오 1, research R9)
- [X] T032 [P] [US1] 가입 여부 숨김 테스트 `{test}member/auth/AccountExistenceTest.java`: 있는 이메일, 없는 이메일, 탈퇴 유예 중인 이메일로 코드 요청, 재설정 요청, 로그인 실패를 보내면 상태, 코드, 본문이 같다. 재설정 요청은 메일 발송이 멈춰 있거나 실패해도 바로 같은 응답을 준다. 없는 이메일도 발송 제한에 똑같이 걸린다(C-07, C-09, research R5, R6)
- [X] T033 [P] [US1] 내 정보 테스트 `{test}member/account/MyInfoApiTest.java`: 이름·연락처 수정, 같은 `version`으로 다시 보내면 409 `CONFLICT_MODIFIED`, 이메일을 넣어도 그대로, 비밀번호를 바꾼 응답의 `version`으로 이름을 고치면 성공. 형식이 틀리면 400. 웹에서 CSRF 헤더가 없으면 403 `CSRF_INVALID`(FR-003, 001 FR-022)
- [X] T034 [P] [US1] 비밀번호 변경 테스트 `{test}member/account/PasswordChangeTest.java`: 웹과 앱으로 로그인하고 웹에서 바꾸면 웹은 유지, 앱은 접근과 갱신 모두 401. 틀린 현재 비밀번호는 400(`field`는 `currentPassword`)이고, 로그인 3번과 합쳐 5번이면 429 `LOGIN_BLOCKED`. 옛 비밀번호 로그인과 변경을 겹쳐도 옛 비밀번호로 만든 로그인은 쓸 수 없다. 웹에서 CSRF 헤더가 없으면 403 `CSRF_INVALID`(FR-003, SC-002, 수용 시나리오 3)
- [X] T035 [P] [US1] 탈퇴와 철회 테스트 `{test}member/withdrawal/WithdrawalApiTest.java`: 탈퇴하면 모든 기기가 401이고 웹 쿠키가 지워진다. 비밀번호가 맞으면 422 `MEMBER_WITHDRAWAL_PENDING`과 `deletionScheduledAt`(탈퇴 시각 + 7일), 틀리면 `LOGIN_FAILED`. 유예 응답은 실패 횟수를 바꾸지 않는다. 철회하면 로그인되고 이름과 연락처가 그대로다. 유예가 아닌 계정의 철회는 로그인과 같다. 유예 중 재설정해도 상태는 그대로다. 유예 중인 이메일로 코드를 확인하면 422 `SIGNUP_WITHDRAWAL_PENDING`. 로그인과 철회 API로 틀린 것을 합쳐 5번이면 429 `LOGIN_BLOCKED`이고, 막힌 동안에는 맞는 비밀번호로도 철회되지 않는다. 웹에서 CSRF 헤더 없이 탈퇴를 보내면 403 `CSRF_INVALID`(FR-001, FR-002, FR-004, research R7, 수용 시나리오 5~7)
- [X] T036 [P] [US1] 삭제 테스트 `{test}member/withdrawal/MemberPurgeJobTest.java`: 7일 직전에는 그대로, 직후에는 이름·이메일·연락처가 모든 테이블의 글자 열에서 0건이고 회원 번호는 남는다. 테이블과 열은 DB 목록에서 읽어 다른 spec의 테이블도 걸리게 한다. 두 명 중 한 명이 실패해도 다른 한 명은 지워지고, 실패한 회원은 다음 번에 지워진다. 기한이 지난 인증 코드, 재설정 토큰, 발송 제한, 로그인 기록, 24시간이 지난 연속 실패 기록도 지워진다(FR-004, SC-001, research R9)
- [X] T037 [P] [US1] 삭제 전후의 틈 테스트 `{test}member/withdrawal/PurgeGapTest.java`: 7일이 지났고 작업이 돌기 전이면 로그인과 철회는 `LOGIN_FAILED`, 재설정 메일은 가지 않고 받은 링크는 `PASSWORD_RESET_LINK_INVALID`, 가입은 새 회원 번호로 성공한다. 그 이메일로 코드를 받거나 확인한 뒤 작업이 돌아도 가입은 성공한다(research R8, R9)
- [X] T038 [P] [US1] 겹침 테스트 `{test}member/withdrawal/PurgeConcurrencyTest.java`: 삭제, 재설정, 비밀번호 변경, 가입을 각각 같은 이메일의 로그인·철회와 동시에, 재설정을 삭제와 동시에 돌려도 교착 없이 끝난다. 철회와 삭제가 겹치면 되살아났거나 지워졌거나 하나이고, 반만 지워진 회원은 없다. 순서는 003의 `ConcurrentRequests`로 고정한다(research R9)
- [X] T039 [P] [US1] 비밀 값 테스트 `{test}member/MemberSecretsTest.java`: 가입부터 재설정, 변경, 탈퇴, 철회, 삭제까지 돌린 서버 로그에 비밀번호, 코드, 토큰, 이메일이 없다. 메일 실패와 삭제 실패의 로그도 본다(012 FR-005)

### Implementation for 단위 B

- [X] T040 [US1] 마이그레이션 `server/src/main/resources/db/migration/V<다음>__password_reset_and_shedlock.sql`: `password_reset`(기본 키 `member_id`, `token_hash` "겹치지 않는다", `expires_at`)과 `shedlock`(ShedLock 문서의 PostgreSQL 정의 그대로, data-model 4·6장)
- [X] T041 [US1] `{main}common/response/ErrorCode.java`에 `MEMBER_WITHDRAWAL_PENDING`, `SIGNUP_WITHDRAWAL_PENDING`, `PASSWORD_RESET_LINK_INVALID`(모두 422, 해요체)를 더한다. `MEMBER_WITHDRAWAL_BLOCKED`는 006이나 008이 더하므로 만들지 않는다
- [X] T042 [US1] `{main}member/passwordreset/PasswordResetService.java`와 엔티티·저장소, 메일 문구 `PasswordResetMail.java`: 요청은 발송 제한만 확인하고 바로 응답하며, 회원 찾기·토큰 만들기·발송은 뒤에서 처리한다. 뒤에서 도는 일의 수에는 한도를 두고, 넘친 요청은 응답은 같게 둔 채 버린 사실만 이메일 없이 로그에 남긴다. 새 비밀번호를 정하면 토큰을 지우고 `session_epoch`를 올리고 로그인 기록과 연속 실패 기록을 지운다. 토큰은 잠그지 않고 읽은 뒤 `login_failure` → `member`를 잠그고 토큰을 다시 확인한다(T031, T032, research R3, R5, R9)
- [X] T043 [US1] `{main}member/account/MyInfoService.java`와 `MyInfoController.java`에 `PUT /api/me`, `PUT /api/me/password`를 만든다. 비밀번호를 바꾸면 지금 로그인 기록만 새 `session_epoch`로 맞추고 나머지는 지운다. 틀린 현재 비밀번호는 연속 실패로 센다. 잠그는 순서는 `login_failure` → `member`다(T033, T034, research R3, R7)
- [X] T044 [US1] `{main}member/withdrawal/WithdrawalService.java`와 `WithdrawalController.java`: 삭제 예정 시각 조회, 탈퇴, 철회. 탈퇴는 회원 행을 잠그고 메서드 하나로 끝내 006과 008이 거절 조건을 더할 수 있게 한다. 조건을 위한 인터페이스는 만들지 않는다. 철회는 로그인과 같은 연속 실패 제한을 거치고 같은 순서(`login_failure` → `member`)로 잠근다(T035, research R7, R8, R9)
- [X] T045 [US1] `{main}member/auth/MemberLoginService.java`와 `{main}member/signup/EmailVerificationService.java`에 탈퇴 유예를 더한다: 로그인은 비밀번호가 맞을 때만 `MEMBER_WITHDRAWAL_PENDING`, 코드 확인은 코드가 맞을 때만 `SIGNUP_WITHDRAWAL_PENDING`. 삭제 예정 시각이 지난 회원은 없는 계정으로 다룬다(T041, research R8)
- [X] T046 [US1] `{main}member/withdrawal/MemberPurgeService.java`: 회원 한 명을 지우는 메서드 하나에 data-model 7장의 처리를 모은다. `login_failure`를 먼저 지우고 회원 행을 잠근 뒤 상태와 시각을 다시 확인한다. `email_verification`과 `mail_send_limit`은 건드리지 않는다. 코드 확인과 `{main}member/signup/SignupService.java`가 같은 트랜잭션에서 부르고, 비운 이메일을 먼저 반영(flush)한 뒤 새 회원을 저장한다(T037, T038, research R8, R9)
- [X] T047 [US1] `server/build.gradle`에 `shedlock-spring`과 `shedlock-provider-jdbc-template` 7.x를 더하고 `{main}common/scheduling/SchedulingConfig.java`(`usingDbTime()`, 테스트에서는 끔)와 `{main}member/withdrawal/MemberPurgeJob.java`를 만든다. 10분마다 회원마다 다른 트랜잭션으로 지우고, 실패는 회원 번호만 로그에 남긴다. 기한이 지난 기록도 지우며 다른 요청이 잠근 행은 건너뛴다(T036, research R9)
- [X] T048 [US1] 재설정 API 3개를 `{main}member/passwordreset/PasswordResetController.java`에, 철회 API를 `{main}member/auth/MemberAuthController.java`에 만들고 4개를 `{main}common/security/PublicApis.java`에 더한다. 공개 API가 contracts/member-api.md 2장의 10개와 같은지 확인한다
- [X] T049 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만든다

**Checkpoint**: T031~T039과 기존 서버 테스트가 모두 통과한다. 서버만으로 수용 시나리오 1, 3, 5, 6, 7을 확인할 수 있다. 2와 4는 008이 확인한다(quickstart 4장).

---

## Phase 5: User Story 1 · 단위 C — 손님 웹 화면 (Priority: P2)

**Goal**: 웹에서 C-07~C-11로 가입, 로그인, 재설정, 정보 수정, 탈퇴를 한다(FR-001~FR-004).

**Independent Test**: Playwright로 가입하고 원래 화면으로 돌아오기, 재설정하고 로그인하기, 탈퇴하고 철회하기가 실제 서버에서 통과한다.

**구현 브랜치**: `feat/004-web`

### Tests for 단위 C ⚠️

- [X] T050 [P] [US1] 로그인 상태 테스트 `web/src/lib/member/session.test.ts`: 401이면 갱신을 한 번 하고 원래 요청을 다시 보낸다. 요청 여러 개가 겹쳐도 갱신은 한 번이다. 갱신도 401이면 로그인하지 않은 것이고, 네트워크 오류는 로그아웃으로 보지 않는다. `/api/auth/**`의 401은 갱신하지 않는다(contracts/screens.md 3장)
- [X] T051 [P] [US1] 가입 화면 테스트 `web/src/app/(customer)/signup/SignupForm.test.tsx`: `TERMS_OUTDATED`면 두 동의만 풀리고 다른 입력은 남으며 새 약관 ID로 다시 보낸다. `SIGNUP_VERIFICATION_EXPIRED`면 이메일 인증만 다시 받는다. 이메일을 고치면 인증이 풀린다. 거절된 뒤에도 이탈 경고는 남는다(001 FR-012, 003 수용 시나리오 4)
- [X] T052 [P] [US1] 연락처 표시 테스트 `packages/shared/src/format/phone.test.ts`를 먼저 쓰고 `packages/shared/src/format/phone.ts`를 만들어 `packages/shared/src/index.ts`에 내보낸다: `01012345678`은 `010-1234-5678`, `0111234567`은 `011-123-4567`(research R10)
- [X] T053 [US1] Playwright `web/e2e/member-account.spec.ts`: 로그인이 필요한 화면 → C-07 → C-08 가입 → 원래 화면, 재설정 요청 → 링크 → 새 비밀번호 → 로그인, 탈퇴 → 로그인 → 철회. 002 T046의 실제 서버 환경을 쓴다. 메일의 코드와 링크를 읽을 수 있게 `web/playwright.config.ts`가 띄우는 서버의 로그를 파일로 남긴다. 그 서버는 `gachibook.mail.type=log`와 `WEB_BASE_URL=http://localhost:3100`(e2e 웹의 포트)으로 띄운다. 테스트마다 다른 이메일을 쓴다(quickstart 3장)

### Implementation for 단위 C

- [X] T054 [US1] 로그인 상태 `web/src/lib/member/session.ts`를 만들고 `web/src/lib/api/client.ts`에 회원 토큰 갱신을 잇는다. 002 T049의 운영자 갱신과 "한 번만 갱신" 부분을 함께 쓴다. 로그인 전에도 여는 화면은 `GET /api/me`의 401을 "로그인 전"으로 읽어 `web/src/lib/api/ApiProvider.tsx`의 로그인 화면 이동을 타지 않게 한다. 로그아웃, 탈퇴, 다른 계정으로 로그인하면 불러 둔 데이터를 비운다(T050)
- [X] T055 [US1] `web/src/components/form/AppForm.tsx`에 이탈 경고를 끄는 설정을 더한다. 지금은 모든 양식이 경고하지만 004에서는 C-08과 C-11만 경고한다. 화면이 오류 코드를 직접 처리하고도 저장 전 상태로 남는 방법도 더한다. 지금은 `onSubmit`이 정상으로 끝나면 저장된 것으로 보아 경고가 꺼진다(contracts/screens.md 2·6장)
- [X] T056 [US1] C-07 `web/src/app/(customer)/login/page.tsx`: 이메일, 비밀번호, "로그인 유지", 재설정과 가입으로 가는 수단(`next` 유지). `LOGIN_BLOCKED`는 남은 시간, `MEMBER_WITHDRAWAL_PENDING`은 삭제 예정 시각과 철회를 묻는 창. 이미 로그인했으면 `next`나 첫 화면으로 보낸다. 화면 참고: ui-design 5·6·8·9장, 시안 C-07·CW-07(차이는 contracts/screens.md 4장)
- [X] T057 [US1] C-08 `web/src/app/(customer)/signup/page.tsx`, `SignupForm.tsx`, `EmailVerification.tsx`: 코드 6자리를 다 넣으면 바로 확인하고, 다시 받을 수 있을 때까지 남은 시간을 보인다. 동의문 전문(C-15)과 개인정보처리방침은 새 탭으로 열어 입력을 지킨다. 처리하는 동안 버튼을 막는다. 이미 로그인했으면 C-07처럼 보낸다. 응답별 처리는 contracts/screens.md 2장이다. 화면 참고: ui-design 5·6·8·9장, 시안 C-08·CW-08(T051, T055)
- [X] T058 [P] [US1] C-09 `web/src/app/(customer)/password-reset/page.tsx`: 가입 여부와 관계없이 같은 안내를 보인다. `MAIL_SEND_LIMITED`면 남은 시간을 보인다. 휴대폰 폭에서는 주 버튼을 화면 아래에 고정한다. 화면 참고: ui-design 6·8장, 시안 C-09·CW-09(T055)
- [X] T059 [P] [US1] C-10 `web/src/app/(customer)/password-reset/confirm/page.tsx`: 토큰은 주소의 `#` 뒤에서 브라우저가 읽어 확인 API로 보낸다. 쓸 수 없거나 토큰이 없으면 양식 대신 안내와 C-09로 가는 수단. 성공하면 C-07로 보내고 알린다. 토큰을 저장소나 데이터 캐시에 두지 않는다. 화면 참고: ui-design 6·8장, 시안 C-10·CW-10(T055)
- [X] T060 [US1] C-11 `web/src/app/(customer)/me/page.tsx`, `ProfileForm.tsx`, `PasswordForm.tsx`: 로그인 전에는 로그인 안내, 화면 모드, 약관만 보인다. 로그인하면 이메일(바꿀 수 없음), 이름, 연락처를 보이고, 줄을 누르면 같은 화면 안에서 양식이 하나만 펼쳐지며 저장 버튼은 양식 안에 둔다. 고치던 양식을 접거나 다른 양식을 열 때도 이탈 경고를 보인다. 비밀번호 변경의 `LOGIN_BLOCKED`는 남은 시간을 보인다. 동시 수정 안내, 화면 모드, 약관, 로그아웃을 둔다. 다른 spec의 자리는 비워 두지 않고 만들지 않는다(contracts/screens.md 5장). `web/src/components/layout/customerTabs.ts`의 004 TODO를 지운다. 화면 참고: ui-design 5·6·8장, 시안 C-11·C-11g·CW-11·CW-11g(T054, T055, T052)
- [X] T061 [US1] C-11의 탈퇴 `web/src/app/(customer)/me/WithdrawDialog.tsx`: 확인 창에 서버가 준 삭제 예정 시각과 철회 방법을 보인다. 화면이 7일을 더하지 않는다. 끝나면 로그인 전 모습으로 바꾸고 삭제 예정 시각과 철회 방법을 알린다. 화면 참고: ui-design 8장 확인 창(T060, 001 FR-010)

**Checkpoint**: T050~T053가 통과한다. C-07~C-11을 라이트·다크, 휴대폰 폭과 넓은 화면으로 문서, 시안과 비교했다([docs/ui/README.md](../../docs/ui/README.md)).

---

## Phase 6: User Story 1 · 단위 D — 앱 화면 (Priority: P2)

**Goal**: 앱에서 C-07~C-11을 쓰고, 로그아웃할 때까지 로그인을 유지한다(FR-001~FR-004, C-07).

**Independent Test**: Android 실기기에서 가입, 로그인, 재설정, 정보 수정, 탈퇴와 철회를 하고, 앱을 껐다 켜도 로그인되어 있다.

**구현 브랜치**: `feat/004-app` (Phase 6과 7을 함께)

- [X] T062 [US1] 시험(research R5): Android 실기기의 Expo Go에서 `exp://<PC IP>:8081/--/password-reset/confirm#token=…`을 열어 Expo Router가 `#` 뒤 값을 읽는지 확인한다. 꺼져 있던 앱과 켜져 있던 앱에서 모두 본다. 읽지 못하면 앱 링크만 쿼리로 받는다. Expo Go에는 `gachibook://`이 등록되지 않으므로 그 주소는 개발 빌드가 생길 때(009) 확인한다. 결과를 `specs/004-member-account/research.md` R5에 적고 임시 코드는 지운다

### Tests for 단위 D ⚠️

- [X] T063 [P] [US1] 로그인 상태 테스트 `mobile/src/lib/member/session.test.ts`: 앱을 다시 켜면 저장한 토큰으로 로그인되어 있다. 401이면 갱신은 한 번만 하고 원래 요청을 다시 보낸다. 갱신이 401일 때만 토큰을 지우고, 네트워크가 끊기면 지우지 않는다. 로그아웃, 탈퇴, 다른 계정으로 로그인하면 이전 토큰과 불러 둔 데이터를 비운다(contracts/screens.md 3장)

### Implementation for 단위 D

- [X] T064 [US1] `expo install expo-secure-store`로 `mobile/package.json`에 더하고, `mobile/src/lib/member/tokenStore.ts`와 `session.ts`를 만들어 001의 `mobile/src/lib/api/client.ts`에 잇는다. 모든 요청에 `X-Client-Type: APP`을 붙인다. 토큰은 secure-store에만 둔다. 서버에 닿지 않아도 로그아웃하면 기기의 토큰은 지운다(T063, research R1, R2)
- [X] T065 [US1] C-07 `mobile/src/app/login.tsx`: 웹과 같되 "로그인 유지" 선택이 없다. 로그인한 뒤 원래 화면으로 돌아간다(001 T094). 화면 참고: ui-design 2·6·8·9장, 시안 C-07(T064)
- [X] T066 [US1] C-08 `mobile/src/app/signup.tsx`와 `mobile/src/components/member/EmailVerification.tsx`: 응답별 처리는 웹과 같다. 약관 전문(C-15)을 보고 돌아와도 입력이 남는다. 이미 로그인했으면 C-07처럼 보낸다. 화면 참고: ui-design 2·6·8·9장, 시안 C-08(T064)
- [X] T067 [P] [US1] C-09, C-10 `mobile/src/app/password-reset/index.tsx`, `mobile/src/app/password-reset/confirm.tsx`: 토큰은 T062에서 정한 방법으로 읽는다. 응답별 처리는 웹과 같다(contracts/screens.md 2장). 화면 참고: ui-design 2·6·8장, 시안 C-09·C-10(T062, T064)
- [X] T068 [US1] C-11 `mobile/src/app/(tabs)/me.tsx`와 `mobile/src/components/member/`의 이름·연락처 양식, 비밀번호 양식, 탈퇴 확인 창: 내용과 동작은 웹과 같다. 화면 모드는 001의 앱 선택 부품을 쓴다. 화면 참고: ui-design 2·6·8장, 시안 C-11·C-11g(T064)

**Checkpoint**: T063이 통과하고, Android 실기기에서 C-07~C-11을 라이트·다크로 문서, 시안과 비교했다. iOS는 001이 정한 범위를 따른다.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: 전체를 quickstart로 확인하고 문서를 맞춘다.

- [X] T069 [quickstart.md](quickstart.md) 1장대로 빈 개발 DB에서 웹과 앱으로 가입부터 탈퇴 철회까지 해 보고, 다른 점이 있으면 quickstart를 고친다
- [X] T070 [quickstart.md](quickstart.md) 2·3장의 모든 행이 테스트나 실기기 확인에 있는지 대조하고, 빠진 것이 있으면 더한다. 4장의 행은 그 spec으로 넘긴다고 PR에 적는다
- [X] T071 Resend 키가 있으면 `resend` 설정으로 인증 코드와 재설정 메일을 한 번씩 받아 본다. 키와 도메인은 사용자가 준비하며, 없으면 배포할 때 확인한다고 PR에 적는다([research.md](research.md) R6)

---

## Dependencies & Execution Order

### 단위별 PR

| 단위 | 브랜치 | 포함 | 시작 조건 |
|---|---|---|---|
| A 서버 가입과 로그인 | `feat/004-server-login` | Phase 1~3 (T001~T030) | 002 단위 A, 003 단위 B 병합 |
| B 서버 계정 관리 | `feat/004-server-account` | Phase 4 (T031~T049) | 단위 A 병합 |
| C 손님 웹 화면 | `feat/004-web` | Phase 5 (T050~T061) | 단위 B, 002 단위 C, 003 단위 C 병합 |
| D 앱 화면 | `feat/004-app` | Phase 6~7 (T062~T071) | 단위 C, 001 단위 E 병합 |

- 단위 나누기는 2026-12-25에 사용자가 확인했다.
- 단위는 A → B → C → D 순서로 진행한다. 구현 브랜치는 이 문서가 develop에 병합된 뒤 만든다.
- 단위 C가 002 단위 C를 기다리는 것은 실제 서버로 도는 e2e 환경(002 T046)과 토큰 갱신(002 T049)을 함께 쓰기 때문이다.
- 005, 006, 008, 009는 단위 A나 B의 코드에 자기 조건과 삭제를 더한다([research.md](research.md) "다른 plan에 넘기는 것").

### Within Each Unit

- 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다. 작업 브랜치에서는 실패 상태의 `test` 커밋을 허용한다(git 규칙).
- Phase 2: T002 → T003 → T004, T005 → T006 → T009. T008는 T004과 T006 뒤다.
- 단위 A: T018 → T019 → T020 → T021 → T022 → T023 → T024 → T025 → T026 → T027 → T028 → T029 → T030.
- 단위 B: T040 → T041 → T042 → T043 → T044 → T045 → T046 → T047 → T048 → T049.
- 단위 C: T054과 T055을 먼저 하고 화면을 만든다. T053는 화면이 모두 있어야 통과한다.
- 단위 D: T062와 T064을 먼저 한다.

### Parallel Opportunities

- Phase 2: T002와 T007는 함께 진행한다.
- 단위 A의 테스트 T010~T017, 단위 B의 테스트 T031~T039은 각각 함께 쓴다.
- 단위 C: T055 뒤에 T058와 T059을 함께 진행한다.

---

## Parallel Example: 단위 A

```text
Task: "가입 테스트 {test}member/signup/SignupApiTest.java"
Task: "인증 코드 테스트 {test}member/signup/EmailCodeApiTest.java"
Task: "채널과 쿠키 테스트 {test}member/auth/LoginChannelTest.java"
Task: "로그인 유지 테스트 {test}member/auth/MemberSessionLifetimeTest.java"
```

---

## Implementation Strategy

### MVP First (단위 A)

1. Phase 1과 2로 메일, 회원 테이블, 테스트 기반을 만든다.
2. 단위 A로 회원이 가입하고 로그인할 수 있게 한다. 회원이 필요한 다른 spec의 서버 작업이 여기에 기댄다.
3. **STOP and VALIDATE**: T010~T017 통과를 확인한다.

### Incremental Delivery

단위마다 Checkpoint를 확인하고 PR을 하나씩 develop에 병합한다. 단위 A만으로는 화면이 없고, 가입한 회원이 탈퇴할 수 없으므로 운영에는 단위 D까지 끝난 뒤 배포한다. 012의 파기 기록이 붙기 전에도 배포하지 않는다. 그 전에 지운 회원의 기록이 남지 않기 때문이다(012 FR-004).

---

## Notes

- 업무 규칙을 구현한 곳에는 `// 004 FR-0xx: …` 근거 주석을 남긴다(CLAUDE.md 주석 규칙).
- 비밀번호, 코드, 토큰, 이메일은 로그에 남기지 않는다. `log` 메일만 예외이며 운영에서는 쓰지 않는다.
- 구현하다 plan의 결정이 바뀌면 research와 plan을 먼저 고치고 사용자에게 보고한다.

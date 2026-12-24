---

description: "002 운영자 계정·권한 구현 작업 목록"
---

# Tasks: 운영자 계정·권한

**Input**: `specs/002-operator-account/`의 설계 문서

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: constitution IV에 따라 권한, 로그인 단계, 기한, 연속 실패 제한, 즉시 로그아웃, 최고 관리자 보호는 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다.
화면 테스트는 처음 로그인과 로그인 복귀만 둔다(quickstart 3장).

**Organization**: spec의 사용자 시나리오는 US1(운영자 계정과 역할별 메뉴) 하나다. 범위가 커서 세 단위로 나누고, 단위마다 구현 브랜치와 PR 하나를 둔다([docs/git-convention.md](../../docs/git-convention.md) 브랜치 규칙).
단위와 순서는 아래 "Dependencies"에 있다.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 다른 파일을 다루고 끝나지 않은 작업에 기대지 않아 함께 진행할 수 있다
- **[US1]**: spec의 User Story 1
- 서버 Java 패키지는 `server/src/main/java/com/gachibook/`(아래에서 `{main}`), 서버 테스트는 `server/src/test/java/com/gachibook/`(아래에서 `{test}`)로 줄여 쓴다.

---

## Phase 1: Setup

**Purpose**: 라이브러리와 비밀값 설정을 더한다.

**구현 브랜치**: `feat/002-server-login` (Phase 1~3을 함께. 001 단위 B와 C가 develop에 병합된 뒤 시작한다)

- [x] T001 `server/build.gradle`에 `spring-security-oauth2-jose`, `commons-codec`(둘 다 버전은 Spring Boot가 관리), `com.eatthepath:java-otp:1.0.0`을 더한다
- [x] T002 `JWT_SECRET`, `OTP_ENCRYPTION_KEY`(각각 Base64로 적은 32바이트), `BOOTSTRAP_ADMIN_EMAIL`·`_NAME`·`_PASSWORD`를 `server/src/main/resources/application.yml`에서 환경 변수로 받고, `.env.example`에 이름과 설명을 더한다. 앞의 둘은 비워 둘 수 없다고 적는다(파일 첫 줄의 "비워 두면 개발용 기본값" 안내의 예외). 쿠키 Secure 설정은 기본으로 켜고 `application-local.yml`과 테스트에서만 끈다. CSRF 이름 주석을 확정된 내용으로 고친다(research R3, R7, R9)
- [x] T003 `server/src/test/resources/application-test.yml`에 시험용 `JWT_SECRET`, `OTP_ENCRYPTION_KEY`를 둔다. 비밀 정보 검사(gitleaks)에 걸리지 않는지 확인한다

---

## Phase 2: Foundational (모든 단위가 기대는 데이터와 공통 부품)

**Purpose**: 테이블, 역할 표시, 004와 함께 쓰는 로그인 부품을 만들고 001 테스트가 계속 돌게 한다.

### 테스트 기반

- [x] T004 002의 테스트 기반 `{test}support/OperatorApiTestBase.java`를 만든다. 실제 로그인 구현과 실제 `PublicApis`를 쓰고, 바꿀 수 있는 시계와 쿠키·CSRF 헤더를 이어 보내는 HTTP 도우미를 둔다. 네 역할 표시가 하나씩 달린 시험 API `{test}support/OperatorProbeController.java`(`@TestComponent`)도 만든다. `ProbeController`는 불러오지 않는다

### 데이터

- [x] T005 Flyway 변경 파일 `server/src/main/resources/db/migration/V<다음 번호>__operator_account.sql`에 `operator_account`, `operator_session`, `login_failure`를 만든다. 열과 제약은 data-model 1~3장 그대로다: `name varchar(50) COLLATE "C"`, `email varchar(254)` 유일, 역할 조합 CHECK, `password_change_required`와 `temp_password_expires_at`의 짝 CHECK, `refresh_token_hash` 유일, `login_failure`의 기본 키 `(principal_type, email)`
- [x] T006 [P] 역할 조합 테스트 `{test}operator/account/OperatorAccountRolesTest.java`를 먼저 쓴다: 빈 역할, 최고 관리자와 다른 역할, 회원 역할은 엔티티가 거절하고, 같은 조합을 SQL로 직접 넣으면 DB 제약이 거절한다. 운영 담당과 콘텐츠 담당을 함께 가진 계정은 저장된다(FR-001)
- [x] T007 엔티티 `{main}operator/account/OperatorAccount.java`(`MutableEntity` 상속, `@DynamicUpdate`)와 `OperatorAccountRepository.java`를 만든다. 역할 열 세 개를 역할 목록으로 주고받고, 허용하지 않는 조합은 거절한다. 이메일은 공백을 빼고 소문자로 저장한다. `otp_last_used_step`과 `last_login_at`은 `version`을 올리지 않는 갱신 쿼리로 바꾼다(T006, data-model 1장)
- [x] T008 [P] 엔티티 `{main}operator/auth/OperatorSession.java`(기본 키 `uuid`)와 `OperatorSessionRepository.java`를 만든다(data-model 2장)

### 004와 함께 쓰는 로그인 부품

- [x] T009 [P] 비밀번호 규칙 테스트 `{test}common/login/PasswordPolicyTest.java`를 먼저 쓴다: 7자, 영문·숫자·특수문자 중 하나가 빠진 값, UTF-8 72바이트 초과는 거절, 8자와 72바이트는 허용. 만든 임시 비밀번호 1,000개가 16자이고 규칙에 맞으며 `0 O 1 l I`가 없다(research R8)
- [x] T010 `{main}common/login/PasswordPolicy.java`와 `TemporaryPasswordGenerator.java`(`SecureRandom`), bcrypt `PasswordEncoder` 빈을 만든다. 규칙은 문구가 아니라 어긴 종류를 돌려준다(T009, research R11)
- [x] T011 [P] 연속 실패 테스트 `{test}common/login/LoginFailureLimiterTest.java`를 먼저 쓴다: 5번째 실패부터 막힘, 10분 뒤 풀리고 0부터, 막는 동안의 시도는 시간을 늘리지 않음, 24시간 뒤 0부터, 주체 종류가 다르면 따로 셈, 틀린 값 20개를 동시에 보내도 확인은 5번(research R6)
- [x] T012 `{main}common/login/LoginFailureLimiter.java`를 만든다. 행이 없으면 만들고 잠근 채 확인하며, 실패로 응답해도 횟수가 저장된다. 24시간이 지난 행은 다른 트랜잭션에서 잠긴 행을 건너뛰고 지운다(T011, research R6, R10)
- [x] T013 [P] 접근 토큰 테스트 `{test}common/login/AccessTokensTest.java`를 먼저 쓰고 `{main}common/login/AccessTokens.java`를 만든다. 만료는 주입한 시계로 여유 시간 없이 판단한다: HS256, 10분, 주체 종류·ID·로그인 기록 ID만 담음. 만료, 위조, 다른 키, 다른 주체 종류는 빈 값(research R3)
- [x] T014 [P] `{main}common/response/ErrorCode.java`에 `LOGIN_FAILED`(422), `LOGIN_BLOCKED`(429), `OPERATOR_INACTIVE`, `OPERATOR_TEMP_PASSWORD_EXPIRED`, `OPERATOR_OTP_INVALID`, `OPERATOR_SELF_CHANGE_DENIED`(422)를 더한다. 모든 코드에 관리자용 문구(합니다체)를 두고, `/api/admin/**` 요청의 오류 응답은 그 문구를 쓴다. 기존 코드도 포함한다. 기본 문구를 직접 넘기는 `{main}common/persistence/AlreadyProcessedException.java`도 관리자용 문구가 나가게 한다. 테스트 `{test}common/response/AdminErrorMessageTest.java`를 먼저 쓴다(contracts/operator-api.md 4장, research R11)
- [x] T015 [P] 역할 표시 `AnyOperator.java`, `BackofficeOnly.java`, `CmsOnly.java`, `SuperAdminOnly.java`를 `{main}common/security/`에 만들고, `SecurityConfig.java`의 `hasRole('OPERATIONS')` 안내를 이 표시 안내로 고친다. `POST /api/admin/images`에 `@CmsOnly`를 달고, 001의 사진 권한 테스트 `{test}image/ImageUploadAccessTest.java`와 `ImagePurposeTest.java`가 운영 담당을 쓰고 있으면 콘텐츠 담당으로 고친다(research R1)
- [x] T016 `{test}support/OperatorApiTestBase.java`에 계정 만들기 도우미(역할, 임시 비밀번호, OTP 등록 여부)와 처음 로그인을 끝까지 마치는 도우미를 더한다. OTP는 등록 API가 준 키로 코드를 계산한다

**Checkpoint**: 001의 서버 테스트와 T006, T009~T014의 테스트가 통과하고 서버가 `local`로 뜬다.

---

## Phase 3: User Story 1 · 단위 A — 서버 로그인 (Priority: P3) 🎯 MVP

**Goal**: 운영자가 비밀번호와 OTP로 로그인하고, 단계를 모두 마쳐야만 관리자 API를 쓴다(FR-003~FR-006, SC-002, SC-003).

**Independent Test**: 최초 최고 관리자로 비밀번호 변경과 OTP 등록을 마치고 `GET /api/admin/me`가 200이 된다. quickstart 3장의 로그인·기한·연속 실패·CSRF·최초 계정 행이 통과한다.

**구현 브랜치**: `feat/002-server-login`

### Tests for 단위 A (먼저 쓰고 실패를 확인한다) ⚠️

- [x] T017 [P] [US1] 단계 테스트 `{test}operator/auth/LoginStageTest.java`: 새 계정, 비밀번호만 초기화, OTP만 초기화, 둘 다 초기화한 계정이 research R2의 순서로 간다. 단계마다 `/api/admin/me`는 401, 순서를 건너뛰면 409 `ALREADY_PROCESSED`와 지금 단계, `OTP_REQUIRED`는 5분 뒤 401. 비밀번호 단계만 지난 로그인으로는 연속 실패 횟수가 지워지지 않고 `ACTIVE`가 되면 지워짐. 임시 비밀번호를 그대로 새 비밀번호로 쓰면 거절(FR-004, FR-005, SC-002)
- [x] T018 [P] [US1] 로그인 실패 테스트 `{test}operator/auth/LoginFailureTest.java`: 없는 이메일과 틀린 비밀번호의 응답이 같음, 비밀번호 실패 3번 → 비밀번호 성공 → OTP 실패 2번이면 429와 `retryAfterSeconds`, 비활성과 기한 만료는 비밀번호가 맞을 때만 알림, 24시간 직전과 직후, A-03에서 현재 비밀번호를 틀린 것도 실패로 셈(FR-002, FR-005, 수용 시나리오 2)
- [x] T019 [P] [US1] TOTP 테스트 `{test}operator/auth/TotpServiceTest.java`: RFC 6238 부록의 SHA-1 시험 값(6자리로 줄여 비교), 앞뒤 한 칸 허용, 두 칸 밖 거절, 같은 코드 두 번 거절, 저장된 비밀 값은 암호문이고 같은 값도 매번 다르게 암호화됨(research R7)
- [x] T020 [P] [US1] 로그인 유지 시간 테스트 `{test}operator/auth/SessionLifetimeTest.java`: 토큰을 갱신하면서 28분 뒤 요청을 되풀이하면 유지, 31분 뒤 401, 12시간 뒤 401, 갱신만 되풀이한 것은 사용으로 치지 않음, 로그아웃 뒤 401(FR-004)
- [x] T021 [P] [US1] 즉시 적용 테스트 `{test}operator/auth/SessionRevocationTest.java`: 계정의 활성 여부, 역할, `session_epoch`를 바꾼 뒤 같은 쿠키로 요청과 갱신. 두 곳에서 로그인하고 한쪽에서 비밀번호를 바꾸면 다른 쪽만 401(FR-004, FR-006, SC-003)
- [x] T022 [P] [US1] 권한 테스트 `{test}operator/OperatorAccessTest.java`: 세 역할과 겸직 계정으로 `OperatorProbeController`를 불러 data-model 4장의 표와 비교하고, `/api/admin/me`의 `menuGroups`도 비교한다. 겸직에서 콘텐츠 담당을 빼면 다음 요청부터 CMS만 403(FR-001, FR-003, SC-001, 수용 시나리오 1·6)
- [x] T023 [P] [US1] 역할 표시 누락 테스트 `{test}common/security/AdminApiRoleTest.java`: 로그인 단계 API를 뺀 `/api/admin/**`의 모든 API에 네 표시 중 하나가 있다. `OperatorApiTestBase`에 등록된 API 목록에서 찾으므로 다른 spec의 API도 걸린다(SC-001)
- [x] T024 [P] [US1] CSRF와 쿠키 테스트 `{test}operator/auth/OperatorCsrfTest.java`: CSRF 헤더 없이 로그인, 갱신, 비밀번호 변경을 보내면 403 `CSRF_INVALID`. 이 403 응답이 준 쿠키로 다시 보내면 통과한다. 두 쿠키의 이름, 경로, HttpOnly, SameSite, 만료 시각 없음과 Secure 설정을 확인한다(tech-stack 4.2, research R3)
- [x] T025 [P] [US1] 최초 계정 테스트 `{test}operator/bootstrap/BootstrapAdminTest.java`: 빈 DB에만 만듦, 기한이 지났고 비밀번호를 바꾸지 않은 유일한 계정은 다시 적음, `session_epoch`가 오름, 비밀번호를 바꾼 계정과 이메일이 다른 계정은 그대로, 규칙에 맞지 않는 값이면 서버가 뜨지 않고 값을 보이지 않음(research R9)

### Implementation for 단위 A

- [x] T026 [P] [US1] `{main}operator/auth/TotpService.java`와 `OtpSecretCipher.java`를 만든다: 비밀 값 160비트, SHA-1·6자리·30초, 앞뒤 한 칸, 마지막으로 쓴 칸보다 뒤만 허용(동시에 두 번 써도 한 번만), `otpauth://` 주소와 직접 입력할 키. 암호화는 `AesBytesEncryptor`에 GCM과 매번 새로 만드는 초기화 값을 지정한다(T019)
- [x] T027 [US1] `{main}operator/auth/OperatorSessionService.java`를 만든다: 로그인 기록 만들기, 단계 계산(research R2), 유효 조건(data-model 2장), 사용 시각은 1분이 지났을 때만 갱신, 갱신 토큰 확인, 로그아웃, 최대 시간이 지난 기록 정리(research R3, R10)
- [x] T028 [US1] `{main}operator/auth/OperatorPrincipalResolver.java`(단계가 `ACTIVE`일 때만 주체, `/api/admin/auth/**`는 사용으로 치지 않음, 로그인 기록 ID를 요청 속성에 남김)와 `{main}operator/account/OperatorAccountStatusReader.java`(활성 여부와 역할)를 만든다(research R4)
- [x] T029 [US1] 001 테스트를 실제 빈에 맞춘다: `{test}support/ApiTestBase.java`가 운영자용 `PrincipalResolver`와 `AccountStatusReader`를 `@TestBean`으로 바꿔 끼우고, `TestAuthentication.java`와 `FakeAccountStatusReader.java`에서 운영자용 빈 등록을 뺀다. 빈 이름은 T028의 실제 이름으로 적고 필드는 인터페이스 타입으로 선언한다. 001의 서버 테스트를 모두 다시 돌린다(plan "이미 있는 코드와 맞추기")
- [x] T030 [US1] `{main}operator/auth/OperatorLoginService.java`를 만든다: 비밀번호 확인, OTP 확인, 비밀번호 변경, OTP 등록 시작과 확인. 없는 이메일도 비밀번호 계산을 한 번 한다. 실패 횟수는 `ACTIVE`가 될 때만 지운다. `ACTIVE`가 되면 `last_login_at`을 남긴다. 012가 기록을 붙일 수 있게 각 처리를 메서드 하나로 끝낸다(research R2, R6, contracts/operator-api.md 5장)
- [x] T031 [US1] `{main}operator/auth/OperatorAuthController.java`에 contracts/operator-api.md 1장의 API 8개를 만든다. 쿠키 이름·경로·속성은 research R3을 따른다. 요청 본문이 로그에 남지 않게 한다(012 FR-005)
- [x] T032 [US1] `{main}common/security/PublicApis.java`에 위 8개를 근거 주석과 함께 하나씩 올리고, `SecurityConfig.java`의 CSRF 검사 대상에 `/api/admin/auth/**`의 상태 변경 요청을 더한다(T024)
- [x] T033 [US1] `{main}operator/account/MyAccountController.java`와 서비스에 `GET /api/admin/me`(`menuGroups` 포함)와 `PUT /api/admin/me/password`를 만든다. 현재 비밀번호를 틀리면 연속 실패로 세고, 바꾸면 지금 로그인만 남긴다(FR-004, contracts/operator-api.md 2장)
- [x] T034 [US1] `{main}operator/bootstrap/BootstrapAdminRunner.java`를 만든다(T025, research R9)
- [x] T035 [US1] `pnpm gen:api`로 `packages/api-types`를 다시 만든다. 성공 응답의 필드가 필수로 나오는지 확인한다

**Checkpoint**: T017~T025와 기존 서버 테스트가 모두 통과한다. 최초 계정으로 로그인을 끝까지 마칠 수 있다.

---

## Phase 4: User Story 1 · 단위 B — 서버 계정 관리 (Priority: P3)

**Goal**: 최고 관리자가 운영자 계정을 만들고, 역할을 바꾸고, 초기화하고, 비활성화한다(FR-001, FR-002, FR-005, FR-006).

**Independent Test**: 최고 관리자로 겸직 계정을 만들고, 그 계정으로 처음 로그인한 뒤 비활성화하면 다음 요청이 401이다. quickstart 3장의 계정 행이 통과한다.

**구현 브랜치**: `feat/002-server-accounts`

### Tests for 단위 B (먼저 쓰고 실패를 확인한다) ⚠️

- [x] T036 [P] [US1] 계정 만들기·수정 테스트 `{test}operator/account/OperatorAccountApiTest.java`: 역할 조합(빈 값, 최고 관리자와 다른 역할, 회원 역할은 400), 이름 50자 초과, 비활성 계정이나 대소문자만 다른 이메일과 겹침, 수정해도 이메일 그대로, 같은 `version`으로 두 번 저장하면 409 `CONFLICT_MODIFIED`, 최고 관리자가 아니면 403, CSRF 헤더가 없으면 403 `CSRF_INVALID`(FR-001, FR-002, 001 FR-022)
- [x] T037 [P] [US1] 초기화·비활성화 테스트 `{test}operator/account/OperatorAccountActionTest.java`: 비활성화, 비밀번호 초기화, OTP 초기화 뒤 옛 쿠키의 요청과 갱신은 401, 재활성화해도 401, 두 번 처리하면 409와 `currentStatus`(FR-002, FR-005, FR-006, 수용 시나리오 3·4)
- [x] T038 [P] [US1] 최고 관리자 보호 테스트 `{test}operator/account/SuperAdminProtectionTest.java`: 자기 자신의 비활성화, 역할 변경, 비밀번호·OTP 초기화는 422 `OPERATOR_SELF_CHANGE_DENIED`. 두 명이 동시에 서로를 비활성화하면 한쪽만 성공하고 한 명이 남는다(FR-002, FR-005, 수용 시나리오 5)
- [x] T039 [P] [US1] 목록 테스트 `{test}operator/account/OperatorAccountListTest.java`: 이름 가나다순, 같은 이름은 `id` 순, 겸직 계정은 두 역할 조건에 모두 나옴, 활성 여부·이름·이메일 조건, `name,asc` 말고 다른 정렬은 400, 이메일을 가리지 않음(A-23)
- [x] T040 [P] [US1] 겹침과 비밀 값 테스트 `{test}operator/account/OperatorSecretsTest.java`: 최고 관리자가 계정을 읽은 뒤 그 운영자가 로그인해도 저장되고, 쓴 OTP 코드는 계속 거절되며 마지막 로그인 시각이 남는다. 계정 만들기부터 로그인까지의 서버 로그에 비밀번호, 임시 비밀번호, OTP 비밀 값, 토큰이 없다(data-model 1장, 012 FR-005)

### Implementation for 단위 B

- [x] T041 [US1] `{main}operator/account/OperatorAccountService.java`를 만든다: 만들기, 수정, 비밀번호 초기화, OTP 초기화, 비활성화, 재활성화. 바뀌는 값은 data-model 1장 "작업마다 바뀌는 값"의 표를 따른다. 역할 변경과 비활성화는 활성 최고 관리자 행을 ID 순서로 잠근 뒤 요청자를 다시 확인한다(research R5)
- [x] T042 [US1] 목록 조회를 `{main}operator/account/OperatorAccountQuery.java`에 QueryDSL로 만든다: `role`, `active`, `keyword`와 001의 `PageQuery`·`PageResponse`(contracts/operator-api.md 3장)
- [x] T043 [US1] `{main}operator/account/OperatorAccountController.java`에 contracts/operator-api.md 3장의 API 8개를 `@SuperAdminOnly`로 만든다. 임시 비밀번호는 만들기와 초기화 응답에만 싣는다
- [x] T044 [US1] `pnpm gen:api`로 `packages/api-types`를 다시 만든다

**Checkpoint**: T036~T040과 T023이 통과한다. 서버만으로 spec의 수용 시나리오 6개를 확인할 수 있다.

---

## Phase 5: User Story 1 · 단위 C — 관리자 콘솔 화면 (Priority: P3)

**Goal**: A-01, A-03, A-23, A-24와 역할별 메뉴를 만든다(FR-001~FR-006).

**Independent Test**: 웹에서 최고 관리자가 겸직 계정을 만들고, 그 계정이 처음 로그인을 마치면 운영자 계정 메뉴가 없고 주소로 열면 E-02가 보인다.

**구현 브랜치**: `feat/002-web-console` (Phase 5와 6을 함께. 001 단위 D와 002 단위 A·B가 develop에 병합된 뒤 시작한다)

### Tests for 단위 C ⚠️

- [x] T045 [P] [US1] 웹 단위 테스트 `web/src/lib/admin/session.test.ts`: 단계마다 가는 화면과 `next` 유지, 겹친 401에도 갱신은 한 번, 갱신이 401이면 로그인 화면, 입력 알림은 5분에 한 번이고 알린 뒤 입력이 더 있었으면 5분째에 한 번 더, 30분 뒤 서버가 아직 유효하다고 하면 로그인 화면으로 보내지 않음(contracts/admin-screens.md 2장, research R3)
- [x] T046 [US1] 실제 서버로 도는 e2e 환경을 `web/playwright.config.ts`와 `.github/workflows/ci.yml`의 `e2e` job에 더한다: 서버 실행, 빈 DB, 시험용 `JWT_SECRET`·`OTP_ENCRYPTION_KEY`·최초 계정. 응답을 흉내 내는 001의 e2e도 그대로 돌아야 한다. 실제 DB를 띄우는 방법은 Docker 없이 도는 것으로 고른다(constitution "개발 환경 제약")
- [x] T047 [US1] Playwright `web/e2e/operator-first-login.spec.ts`: 최고 관리자가 겸직 계정을 만들고, 그 계정이 비밀번호 변경과 OTP 등록을 마친 뒤 `/admin/operators`를 열면 E-02. 로그인이 만료된 뒤 다시 로그인하면 원래 화면으로 돌아온다(수용 시나리오 1·6, 001 FR-009). 만료는 로그인 쿠키를 지워 만들고, OTP 코드는 테스트가 계산한다

### Implementation for 단위 C

- [x] T048 [US1] `web/package.json`에 `qrcode.react`를 더한다
- [x] T049 [US1] 로그인 상태 `web/src/lib/admin/session.ts`를 만들고 001의 `web/src/lib/api/client.ts`에 운영자 토큰 갱신을 잇는다: 단계별 이동, 갱신 한 번 뒤 다시 보내기, 입력 알림, 30분 뒤 확인. 로그인 단계 API의 409는 공통 "이미 처리됨" 안내 대신 단계 이동으로 처리한다(T045)
- [x] T050 [US1] 메뉴와 상단 바 `web/src/components/admin/AdminMenu.tsx`, `AdminTopbar.tsx`를 만들어 `web/src/app/admin/(console)/layout.tsx`에 둔다. 001이 `web/src/app/admin/`에 둔 메뉴 뼈대, 첫 화면, E-01 화면을 `(console)/` 아래로 옮기고, `/admin`을 여는 001의 e2e를 로그인 확인에 맞춘다. 서버의 `menuGroups`에 있는 묶음만 보이고 항목이 없는 묶음은 숨긴다. 002는 "운영자 계정"만 더한다. API가 403이면 내 계정을 다시 읽는다. 화면 참고: ui-design 6장, 시안 A-02(FR-003)
- [x] T051 [US1] A-01 `web/src/app/admin/login/page.tsx`: 이메일·비밀번호, OTP 코드 입력, OTP 등록(QR 코드, 직접 입력할 키, 첫 코드). 로그인 유지 선택은 없다. 막히면 남은 시간을 보인다. 화면 참고: ui-design 8·9장, 시안 A-01(OTP 등록 단계의 배치는 spec A-01)
- [x] T052 [US1] A-03 `web/src/app/admin/(console)/account/page.tsx`: 이름·이메일·역할(가진 역할 모두)·OTP 등록 여부, 비밀번호 변경. 비밀번호를 바꿔야 하는 단계에서는 메뉴 없이 비밀번호 변경과 로그아웃만 보인다. 화면 참고: ui-design 6·8장, 시안 A-03
- [x] T053 [P] [US1] A-23 `web/src/app/admin/(console)/operators/page.tsx`: 이름·이메일, 역할, 활성 여부 조건과 spec의 표시 항목. 001의 관리 목록 부품을 쓴다. 화면 참고: ui-design 8장, 시안 A-23
- [x] T054 [P] [US1] 임시 비밀번호 창 `web/src/components/admin/TempPasswordDialog.tsx`: 값, 사용 기한, 복사, 다시 볼 수 없다는 안내. 값을 주소, 브라우저 저장소, 서버 데이터 캐시에 두지 않는다. 화면 참고: ui-design 8장 확인 창(contracts/admin-screens.md 4장)
- [x] T055 [US1] A-24 `web/src/app/admin/(console)/operators/new/page.tsx`와 `web/src/app/admin/(console)/operators/[id]/page.tsx`: 역할 체크박스(최고 관리자를 고르면 나머지는 고를 수 없음), 이메일은 등록 때만, 초기화와 비활성화는 확인 창(001 FR-010), 본인 계정이면 해당 동작을 쓸 수 없음, 409면 다시 불러오기. 화면 참고: ui-design 8장, 시안 A-24

**Checkpoint**: T045와 T047이 통과한다. 화면을 문서, 시안과 비교했다([docs/ui/README.md](../../docs/ui/README.md)).

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: 전체를 quickstart로 확인하고 문서를 맞춘다.

- [x] T056 [quickstart.md](quickstart.md) 1·2장대로 빈 개발 DB에서 처음 로그인까지 해 보고, 다른 점이 있으면 quickstart를 고친다
- [ ] T057 휴대폰의 Google Authenticator와 Microsoft Authenticator로 QR 코드와 직접 입력할 키를 모두 등록해 본다([quickstart.md](quickstart.md) 4장. 사용자가 확인한다)
- [x] T058 [quickstart.md](quickstart.md) 5장의 OTP 복구 SQL을 개발 DB에서 실행해, 옛 로그인이 끝나고 다시 등록하게 되는지 확인한다
- [x] T059 [quickstart.md](quickstart.md) 3장의 모든 행이 테스트에 있는지 대조하고, 빠진 것이 있으면 더한다

---

## Dependencies & Execution Order

### 단위별 PR

| 단위 | 브랜치 | 포함 | 시작 조건 |
|---|---|---|---|
| A 서버 로그인 | `feat/002-server-login` | Phase 1~3 (T001~T035) | 001 단위 B, C 병합 |
| B 서버 계정 관리 | `feat/002-server-accounts` | Phase 4 (T036~T044) | 단위 A 병합 |
| C 관리자 콘솔 화면 | `feat/002-web-console` | Phase 5~6 (T045~T059) | 001 단위 D, 단위 A와 B 병합 |

- 단위 나누기는 2026-12-24에 사용자가 확인했다.
- 단위는 A → B → C 순서로 진행한다. 구현 브랜치는 이 문서가 develop에 병합된 뒤 만든다.
- 012가 끝나기 전에는 관리 기능을 운영에 배포하지 않는다(012 Assumptions).

### Within Each Unit

- 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다. 작업 브랜치에서는 실패 상태의 `test` 커밋을 허용한다(git 규칙).
- Phase 2: T006, T007, T008, T011은 T005 뒤에 한다. T007은 T006 뒤, T010은 T009 뒤, T012는 T011 뒤, T016은 T007과 T010 뒤다.
- 단위 A의 구현은 T026 → T027 → T028 → T029 → T030 → T031 → T032 순서다. T033과 T034는 T030 뒤에 한다.

### Parallel Opportunities

- Phase 2: T009·T011·T013·T014·T015는 함께 진행한다.
- 단위 A의 테스트 T017~T025, 단위 B의 테스트 T036~T040은 각각 함께 쓴다.
- 단위 C: T050부터는 화면 묶음 구조가 필요하므로 T049 → T050 → 나머지 화면 순서로 한다. T050 뒤에 T053과 T054을 함께 진행한다.

---

## Parallel Example: 단위 B

```text
Task: "계정 만들기·수정 테스트 {test}operator/account/OperatorAccountApiTest.java"
Task: "초기화·비활성화 테스트 {test}operator/account/OperatorAccountActionTest.java"
Task: "최고 관리자 보호 테스트 {test}operator/account/SuperAdminProtectionTest.java"
Task: "목록 테스트 {test}operator/account/OperatorAccountListTest.java"
```

---

## Implementation Strategy

### MVP First (단위 A)

1. Phase 1과 2로 데이터와 공통 부품을 만든다.
2. 단위 A로 최초 최고 관리자가 로그인할 수 있게 한다. 다른 spec의 관리자 API가 기대는 부분이 여기서 생긴다.
3. **STOP and VALIDATE**: T017~T025 통과를 확인한다.

### Incremental Delivery

단위마다 Checkpoint를 확인하고 PR을 하나씩 develop에 병합한다. 단위 A가 병합되면 003, 005, 010, 011의 관리자 API도 역할 표시를 쓸 수 있다.

---

## Notes

- 업무 규칙을 구현한 곳에는 `// 002 FR-0xx: …` 근거 주석을 남긴다(CLAUDE.md 주석 규칙).
- 시험용 API는 테스트 코드에만 둔다.
- 구현하다 plan의 결정이 바뀌면 research와 plan을 먼저 고치고 사용자에게 보고한다.

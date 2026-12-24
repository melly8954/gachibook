---

description: "001 공통 기반 구현 작업 목록"
---

# Tasks: 공통 기반

**Input**: `specs/001-common-foundation/`의 설계 문서

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: constitution IV에 따라 권한 검사(FR-002, SC-001), 동시 수정(FR-022, SC-003), 사진 조건(FR-021)은 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다.
화면 테스트는 quickstart 4장의 핵심 흐름(오류 화면, 로그인 복귀, 화면 모드, 이탈 경고, 동시 수정 안내)만 둔다.

**Organization**: spec의 사용자 시나리오는 US1(모든 화면의 공통 동작) 하나다. 범위가 커서 US1을 다섯 단위(Phase 3~7)로 나누고, 단위마다 구현 브랜치와 PR 하나를 둔다([docs/git-convention.md](../../docs/git-convention.md) 브랜치 규칙).
단위 사이의 순서는 아래 "Dependencies"에 있다.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 다른 파일을 다루고 끝나지 않은 작업에 기대지 않아 함께 진행할 수 있다
- **[US1]**: spec의 User Story 1
- 경로는 [plan.md](plan.md) "Project Structure"를 따른다. 서버 Java 패키지는 `server/src/main/java/com/gachibook/`(아래에서 `{main}`), 서버 테스트는 `server/src/test/java/com/gachibook/`(아래에서 `{test}`)로 줄여 쓴다.

---

## Phase 1: Setup (뼈대와 먼저 시험할 것)

**Purpose**: 저장소에 서버·웹·앱·공통 패키지의 뼈대를 세우고, 문서로 확인하지 못한 조합(research R15)을 먼저 시험한다.

**구현 브랜치**: `feat/001-scaffold` (Phase 1과 Phase 2를 함께)

- [X] T001 저장소 루트에 `pnpm-workspace.yaml`(web, mobile, packages/*)과 루트 `package.json`(스크립트 `gen:api`, `test` 자리)을 만든다. Node 26, pnpm 최신 기준
- [X] T002 [P] `server/`에 Spring Boot 4.2 Gradle(Groovy DSL) 프로젝트를 만든다: `server/build.gradle`, `server/settings.gradle`, `{main}GachibookApplication.java`. 의존성은 001에 필요한 것만 넣는다: Web, Security, Data JPA, Validation, Actuator, Flyway, PostgreSQL 드라이버, QueryDSL(OpenFeign), springdoc-openapi(tech-stack 3·4장). ShedLock 등은 쓰는 spec에서 넣는다
- [X] T003 [P] `web/`에 Next.js 16(App Router, TypeScript) 앱을 만들고 Tailwind CSS, TanStack Query, React Hook Form, Zod, Vitest, Testing Library, Playwright를 넣는다: `web/package.json`, `web/next.config.ts`
- [X] T004 [P] `mobile/`에 Expo SDK 58(Expo Router, TypeScript) 앱을 만들고 NativeWind, TanStack Query, React Hook Form, Zod, Jest, React Native Testing Library를 넣는다: `mobile/package.json`, `mobile/app.config.ts`
- [X] T005 [P] `packages/api-types`, `packages/shared`, `packages/design-tokens`의 TypeScript 패키지 틀(`package.json`, `tsconfig.json`, `src/index.ts`)을 만든다
- [X] T006 [P] 저장소 루트에 개발용 PostgreSQL 18 컨테이너 `compose.yaml`(서비스 이름 `postgres`)과 값이 빈 `.env.example`(DB 비밀번호, 사진 기준 주소 등 키만)을 만든다. `.env`는 커밋하지 않는다(git 규칙)
- [X] T007 시험(research R15): zonky 내장 PostgreSQL 18이 Windows에서 Spring Boot 테스트로 뜨는지 `{test}spike/EmbeddedPostgresSpikeTest.java`로 확인하고, 결과를 research R15 아래에 한 줄로 기록한다
- [X] T008 시험(research R15): pnpm 워크스페이스에서 Expo가 `packages/shared`를 불러와 Android 실기기에서 뜨는지 확인한다. 필요하면 루트 `.npmrc`의 `node-linker`를 정하고 결과를 research R15에 기록한다
- [X] T009 시험(research R15): Next.js에서 `/`, `/host`, `/admin` 영역마다 없는 주소에 영역 레이아웃 안의 E-01을 보이는 구성을 `web/src/app/` 아래에서 확인한다. 영역마다 루트 레이아웃을 따로 둘지 정하고 plan.md 구조와 research R15에 기록한다
- [X] T010 시험(research R8·R15): 이미지 처리 라이브러리 후보로 JPG·PNG·WEBP 읽기·쓰기, 방향 반영, EXIF 제거가 Windows에서 되는지 `{test}spike/ImageLibrarySpikeTest.java`로 확인한다. 고른 라이브러리와 Linux 동작 근거를 research R8에 적고 `docs/tech-stack.md` 8장 "사진 올리기와 저장" 행에 올린다
- [X] T011 시험(research R4·R15): springdoc이 제네릭 `ApiResult<T>` 반환형을 응답별 스키마로 펼치는지, openapi-typescript가 만든 타입에서 `data`·`error`를 쓸 수 있는지 시험용 컨트롤러로 확인하고 research R15에 기록한다
- [X] T012 시험(research R8·R15): Next.js rewrites로 `/api/**`를 Spring에 넘길 때 11MB multipart 본문이 잘리지 않는지, middleware(proxy)를 둔 상태에서도 확인한다. 필요한 Next.js 설정을 `web/next.config.ts`에 두고 research R15에 기록한다
- [X] T102 루트 `package.json`에 훅을 켜는 `prepare`를 넣고, 웹·앱·공통 패키지에 ESLint를 넣는다: `eslint.config.mjs`, `web/eslint.config.mjs`, `mobile/eslint.config.js`(tech-stack 6장)
- [X] T103 PR에서 코드를 검사하는 `.github/workflows/ci.yml`을 만든다. job은 `server`(테스트, 빌드), `web`(lint, 타입 검사, 테스트, 빌드, 공통 패키지 포함), `mobile`(lint, 타입 검사, 테스트, 앱 묶음 생성), `api-types`(`pnpm gen:api` 결과와 커밋된 파일 비교), `e2e`(develop → main PR과 수동 실행)다. develop PR에서는 바뀐 폴더와 관련된 job만 돌린다. 테스트를 일부러 깨뜨리면 해당 job이 실패하는지 확인한다

---

## Phase 2: Foundational (모든 단위가 기대는 공통 부품)

**Purpose**: 서버 설정·응답 래퍼·공통 엔티티, 웹·앱이 함께 쓰는 응답 해석과 표기 함수를 만든다.

**⚠️ CRITICAL**: 이 단계가 끝나야 Phase 3~7을 시작할 수 있다.

### 서버 설정과 테스트 기반

- [X] T013 서버 프로필 파일을 만든다(research R16): `server/src/main/resources/application.yml`(시간대 `Asia/Seoul`, Flyway, multipart 파일 10MB·요청 11MB, Tomcat 초과 본문 버리는 한도 50MB, 기본 프로필 없음), `application-local.yml`(Docker DB 접속 기본값, 로컬 디스크 저장, 사진 기준 주소 기본값 `http://localhost:8080`, 명세 공개·로컬 사진 제공 켬), `application-dev.yml`(틀만), `application-prod.yml`(접속 정보는 환경 변수). `application.yml`의 명세 공개(`springdoc.api-docs.enabled`)와 로컬 사진 제공 설정 기본값은 둘 다 끔이다
- [X] T014 `server/build.gradle`에 `bootRun`이 `local` 프로필로 뜨고 저장소 루트 `.env`를 읽어 환경 변수로 넘기게 설정한다(research R16)
- [X] T015 테스트 전용 설정 `server/src/test/resources/application-test.yml`(zonky 내장 PostgreSQL, 외부 연동은 가짜 구현체)에 명세 공개·로컬 사진 제공 켬을 두고, `test` 프로필을 켜는 공통 테스트 기반 클래스 `{test}support/IntegrationTestBase.java`를 만든다. 모든 서버 통합 테스트는 이 클래스를 거친다(research R16)
- [X] T016 [P] KST 시계를 `{main}common/time/ClockConfig.java`에 두고(`Asia/Seoul` 고정 `Clock` 빈), API 일시를 `+09:00`을 붙인 ISO-8601로 직렬화하는 Jackson 설정을 둔다(api-common 6장, research R10)

### 응답 래퍼와 오류

- [X] T017 `{main}common/response/ApiResult.java`와 `ApiError.java`를 만든다. `ApiResult<T>`는 `success`, `data`, `error`이고 `ApiError`는 `code`, `message`, `fieldErrors`(`VALIDATION_FAILED`에만 있고 그 밖에는 `null`), `details`("코드별 추가 값. 없으면 `null`"), `traceId`다. `fieldErrors`의 `field`는 "요청 본문의 경로를 점과 대괄호로" 적는다(api-common 2장)
- [X] T018 오류 코드 enum `{main}common/response/ErrorCode.java`에 공통 코드와 상태를 둔다: `VALIDATION_FAILED`·`BAD_REQUEST`·`IMAGE_INVALID_TYPE`·`IMAGE_TOO_LARGE_DIMENSION` 400, `IMAGE_TOO_LARGE` 413, `UNAUTHENTICATED` 401, `FORBIDDEN`·`CSRF_INVALID` 403, `NOT_FOUND` 404, `METHOD_NOT_ALLOWED` 405, `UNSUPPORTED_MEDIA_TYPE` 415, `CONFLICT_MODIFIED`·`ALREADY_PROCESSED` 409, `TEMPORARY_ERROR` 500(일시 장애는 503). 이 enum이 코드 정의의 원천임을 주석으로 남긴다(research R6)
- [X] T019 요청마다 `traceId`를 만들어 로그 MDC에 넣는 필터를 `{main}common/response/TraceIdFilter.java`에 둔다. 실패 응답의 `error.traceId`와 서버 로그의 값이 같아야 한다
- [X] T020 [P] 업무 예외의 공통 형을 `{main}common/response/BusinessException.java`에 둔다(`ErrorCode`, `message`, 선택 `details`). 다른 spec이 422 코드를 더할 때 이 형을 쓴다
- [X] T021 공통 예외 처리기 `{main}common/response/GlobalExceptionHandler.java`(`@RestControllerAdvice`)를 만든다. 입력 검사 실패는 400 `VALIDATION_FAILED`와 `fieldErrors`, Spring이 내는 4xx(읽을 수 없는 본문·타입 불일치·잘못된 multipart 400 `BAD_REQUEST`, 없는 경로 404 `NOT_FOUND`, 405, 415)는 원래 상태를 지키고, 처리하지 못한 예외는 500 `TEMPORARY_ERROR`로 낸다. 오류 응답에 사용자가 입력한 값을 다시 싣지 않는다(012 FR-005)
- [X] T022 기본 오류 처리기를 대신하는 `{main}common/response/ApiErrorController.java`를 만든다. 필터 단계 예외와 `/error`를 원래 예외 종류로 상태와 `code`를 골라 `ApiResult`로 낸다. 필터 단계의 업로드 크기 초과는 413 `IMAGE_TOO_LARGE`다(api-common 2장 "래퍼를 내는 지점")
- [X] T023 springdoc 설정 `{main}common/response/OpenApiConfig.java`에서 실패 응답 스키마(`ApiResult` 실패 모양)를 전역으로 등록하고, 명세·Swagger UI는 설정값(`springdoc.api-docs.enabled`)으로 켜고 끈다. `local`·`test`만 켠다(research R4)

### 공통 엔티티와 목록

- [X] T024 [P] 공통 상위 엔티티를 `{main}common/persistence/`에 만든다. `MutableEntity`: `id` `bigint`(identity), `version` `bigint` "JPA `@Version`. 0부터 시작해 저장할 때마다 1씩 오른다(FR-022)", `created_at` `timestamptz` "만든 시각. 고치지 않는다", `updated_at` `timestamptz` "마지막으로 바꾼 시각". `RecordEntity`: `id`, `created_at`(data-model 2장)
- [X] T025 [P] 공통 목록 객체를 `{main}common/paging/`에 만든다. `PageResponse<T>`(`items`, `page` 1부터, `size`, `totalElements`, `totalPages`)와 `CursorResponse<T>`(`items`, `nextCursor`, `totalElements` "첫 응답에만 값이 있고 다음 응답에서는 `null`"). Spring Data `Page`를 받아 1부터 세는 페이지로 바꾸는 일은 이곳 한 곳에서만 한다(research R9)
- [X] T026 [P] 목록 요청 값 테스트 `{test}common/paging/PageQueryTest.java`를 먼저 쓴다: `size=15`, 허용하지 않은 `sort` 항목, `sort` 형식 오류는 400 `VALIDATION_FAILED`, `size` 생략은 10이다(api-common 3장)
- [X] T027 [P] 관리 목록 요청 값 `{main}common/paging/PageQuery.java`를 만든다. `size`는 10·20·50(기본 10)만, `sort`는 `<항목>,<asc|desc>` 형식이고 API가 허용한 항목만 받으며, 어기면 400 `VALIDATION_FAILED`다(api-common 3장)

### 웹·앱 공통 패키지

- [X] T028 [P] `packages/design-tokens/src/index.ts`에 [docs/ui/ui-design.md](../../docs/ui/ui-design.md) 2~4장의 색(라이트·다크), 글꼴, 모서리, 간격 값을 TypeScript 상수로 둔다. Tailwind·NativeWind 설정 파일이 아니라 값만 둔다(research R4)
- [X] T029 [P] `web/tailwind.config.ts`와 `mobile/tailwind.config.js`가 각자 `@gachibook/design-tokens`를 읽게 설정한다
- [X] T030 `pnpm gen:api`를 만든다: 서버 테스트 `{test}support/OpenApiExportTest.java`가 내장 PostgreSQL로 서버를 띄워 명세를 `packages/api-types/openapi.json`에 저장하고, openapi-typescript가 `packages/api-types/src/schema.ts`를 만든다(research R4). Docker DB 없이 돌아야 한다
- [X] T031 응답 해석 함수 `packages/shared/src/api/parseResponse.ts`를 만든다. 성공이면 `data`를 돌려주고, 실패면 `code`·`message`·`fieldErrors`·`details`·`traceId`를 담은 `ApiClientError`를 던진다. 본문이 `ApiResult`가 아니면 상태 코드만으로 판단한다(api-common 2장 "래퍼를 쓰지 않는 응답")
- [X] T032 오류 종류 판단 `packages/shared/src/api/errorKind.ts`를 만든다: 401→로그인 이동, 403 `FORBIDDEN`→E-02, 403 `CSRF_INVALID`→다시 보내기, 404→E-01, 409 두 코드→동시 수정·이미 처리됨 안내, 413→용량 이유, 5xx·응답 없음→E-03(web-routes 3장)
- [X] T033 [P] `packages/shared/src/api/parseResponse.test.ts`에 T031·T032의 단위 테스트를 쓴다: 본문 없는 413·502, HTML 본문 404, `CSRF_INVALID`, `ALREADY_PROCESSED`의 `details.currentStatus`(quickstart 4장 "래퍼가 아닌 응답과 CSRF 실패")
- [X] T034 [P] 표기 함수 테스트 `packages/shared/src/format/format.test.ts`: 기기 시간대를 KST가 아닌 값으로 두고도 올해 일시는 "12월 20일 (일) 오후 2:00", 다른 해는 연도가 붙고, 관리 형식은 "2026-12-20 14:00", 금액은 "45,000원"(FR-005, FR-006)
- [X] T035 [P] 표기 함수 `packages/shared/src/format/dateTime.ts`(손님·관리 형식, `Asia/Seoul` 고정, "올해" 판단도 KST), `money.ts`(쉼표와 "원")와 상태 이름표 자리 `packages/shared/src/status/labels.ts`를 만든다(FR-005, FR-006, FR-014, research R10)

**Checkpoint**: 서버가 `local`로 뜨고 `ApiResult`로 답한다. `gradlew test`가 Docker 없이 돈다. `pnpm gen:api`로 타입이 만들어진다.

---

## Phase 3: User Story 1 · 단위 A — 서버 권한 (Priority: P1) 🎯 MVP

**Goal**: 모든 요청을 기본 거부하고, 영역별 로그인 주체와 요청마다 DB에서 읽은 역할·계정 상태로 허용한다(FR-001, FR-002, FR-003, FR-016, FR-023, SC-001).

**Independent Test**: 테스트 전용 인증으로 회원·운영자·호스트를 흉내 내어 quickstart 4장의 권한 행(규칙에 없는 API, 다른 영역 로그인, 방문자 허용, 역할 부족, 역할 변경, CSRF, 로그인 없이 여는 경로, 남의 데이터)이 모두 통과한다.

**구현 브랜치**: `feat/001-server-security`

### Tests for 단위 A (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T036 [P] [US1] 테스트 전용 인증 수단과 가짜 계정 상태를 `{test}support/TestAuthentication.java`, `{test}support/FakeAccountStatusReader.java`에 만든다. 주체 종류(회원·운영자), ID, 역할 목록, 호스트 상태를 테스트마다 정할 수 있다. 테스트 코드에만 두고 서버 프로필에는 두지 않는다(research R5)
- [X] T037 [P] [US1] 기본 거부와 영역 규칙 테스트 `{test}common/security/AreaAccessTest.java`: 규칙에 없는 요청은 로그인 없이 401 `UNAUTHENTICATED`, 로그인하면 403 `FORBIDDEN`. 회원으로 `/api/admin/**`, 운영자로 `/api/host/**`는 401. 같은 ID(5번)의 회원 토큰과 운영자 토큰을 바꿔 보내도 401. 모두 `ApiResult` 실패 형식(quickstart 4장)
- [X] T038 [P] [US1] 역할 테스트 `{test}common/security/RoleAccessTest.java`: 호스트가 아닌 회원과 그만둔 호스트로 `/api/host/**`는 403, 정지된 호스트는 허용. 콘텐츠 담당으로 백오피스 메뉴 시험 API는 403(수용 시나리오 3). 같은 인증으로 요청 → 가짜 계정 상태에서 역할·호스트 상태 변경 → 다시 요청하면 바뀐 역할로 판단(002 FR-006, 005)
- [X] T039 [P] [US1] 방문자와 공개 경로 테스트 `{test}common/security/PublicAccessTest.java`: 로그인 없이 허용 목록에 없는 손님 API는 401(FR-023). `test` 프로필에서 `GET /files/…`, 상태 확인, `/v3/api-docs`가 로그인 없이 열리고, 명세 공개 설정을 끈 테스트 설정(`@TestPropertySource`)에서는 `/v3/api-docs`가 막힌다. `local` 프로필은 켜지 않는다(Docker DB)
- [X] T040 [P] [US1] CSRF 테스트 `{test}common/security/CsrfTest.java`: 쿠키로 인증한 `POST`를 CSRF 토큰 없이 보내면 403 `CSRF_INVALID`(`FORBIDDEN`이 아님). `Authorization` 헤더로 인증한 요청은 CSRF 검사를 받지 않는다
- [X] T041 [P] [US1] 소유 확인 테스트 `{test}common/security/OwnershipTest.java`: 다른 회원 소유의 시험 데이터를 조회하면 404 `NOT_FOUND`(FR-016, 수용 시나리오 2)
- [X] T042 [P] [US1] 오류 처리 테스트 `{test}common/response/ErrorResponseTest.java`: 시험 API의 예외는 500 `TEMPORARY_ERROR`이고 401·403으로 바뀌지 않으며 `error.traceId`가 로그와 같다. 지원하지 않는 메서드·형식, 읽을 수 없는 JSON, 없는 API 경로는 405·415·400 `BAD_REQUEST`·404이고 500이 아니다

### Implementation for 단위 A

- [X] T043 [P] [US1] 역할 enum `{main}common/security/Role.java`(`CUSTOMER`, `HOST`, `SUPER_ADMIN`, `OPERATIONS`, `CONTENT`)과 주체 종류 enum `PrincipalType.java`(`MEMBER`, `OPERATOR`)를 만든다(data-model 1장)
- [X] T044 [P] [US1] 로그인 주체 `{main}common/security/AuthenticatedPrincipal.java`(주체 종류, ID, 역할 목록)를 만든다. 역할은 목록으로 다룬다(research R5)
- [X] T045 [P] [US1] 역할·계정 상태를 읽는 인터페이스 `{main}common/security/AccountStatusReader.java`를 만든다. 주체 종류와 ID로 현재 역할 목록과 계정 유효 여부를 돌려준다. 구현은 002(운영자)·004(회원)·005(호스트 상태)가 만든다는 것을 문서 주석으로 남긴다(research R5)
- [X] T046 [US1] 토큰 해석 지점 `{main}common/security/PrincipalResolver.java`를 인터페이스로 두고, 영역마다 받는 주체 종류가 다르게 한다. 회원 영역은 `MEMBER`, 관리자 영역은 `OPERATOR`만 받고, 다른 주체 종류의 토큰은 "로그인하지 않음"으로 본다. 실제 토큰 형식은 002·004가 구현한다(research R5)
- [X] T047 [US1] 요청마다 `AccountStatusReader`로 역할과 계정 상태를 다시 읽어 로그인 주체를 만드는 필터 `{main}common/security/AccountStatusFilter.java`를 만든다. 계정이 유효하지 않으면 401이다(tech-stack 4.2 "계정 확인")
- [X] T048 [US1] 보안 설정 `{main}common/security/SecurityConfig.java`: 영역 규칙(`/api/admin/**` 운영자, `/api/host/**` `HOST`, 그 밖의 `/api/**` 회원), 상태 확인 공개, `GET /files/**`는 로컬 사진 제공 설정이 켜졌을 때만, `/v3/api-docs/**`·Swagger UI는 명세 공개 설정이 켜졌을 때만 공개, ERROR dispatch·`/error` 허용, 그 밖은 `denyAll()`. 로그인 없이 허용할 손님·운영자 API는 각 spec이 `PublicApis.java` 한 파일에 더한다(api-common 1장)
- [X] T049 [US1] 인증 진입점 `{main}common/security/ApiAuthenticationEntryPoint.java`(401 `UNAUTHENTICATED`)와 거부 처리기 `ApiAccessDeniedHandler.java`(403 `FORBIDDEN`, CSRF 실패는 403 `CSRF_INVALID`)를 `ApiResult`로 낸다
- [X] T050 [US1] 쿠키 기반 CSRF 토큰을 `SecurityConfig`에 설정하고, `Authorization` 헤더로 인증한 요청은 제외한다(research R5). 헤더·쿠키 이름은 002·004가 정하므로 설정값으로 둔다
- [X] T051 [US1] 전달 헤더(`X-Forwarded-For`)를 전달 서버에서 온 요청일 때만 믿도록 `application.yml`의 forward-headers 설정을 둔다(research R2)
- [X] T052 [US1] 소유 확인 공통 도구 `{main}common/security/Ownership.java`를 만든다. 자기 것이 아니면 403이 아니라 404 `NOT_FOUND` 예외를 던진다(FR-016)
- [X] T053 [US1] 시험용 컨트롤러를 `{test}support/ProbeController.java`에 둔다(영역별 경로, 예외 발생, 소유 데이터 조회). 테스트 코드에만 둔다
- [X] T054 [US1] 서버 상태 확인 경로를 Spring Boot Actuator `health`로 열고 상태 값만 내보낸다. 다른 Actuator 경로는 열지 않는다(tech-stack 4.4, api-common 1장)

**Checkpoint**: T037~T042가 모두 통과한다. SC-001의 서버 쪽 판단이 끝났다.

---

## Phase 4: User Story 1 · 단위 B — 동시 수정과 목록 (Priority: P1)

**Goal**: 먼저 바뀐 데이터를 덮어쓰지 않고(FR-022, SC-003), 관리·손님 목록 응답 형식을 맞춘다(FR-007, FR-019).

**Independent Test**: quickstart 4장의 "먼저 바뀐 데이터는 덮어쓰지 않는다", "이미 처리된 건은 다시 처리하지 않는다", "손님 목록 결과 건수", "내용 없는 성공과 목록 형식" 행이 통과한다.

**구현 브랜치**: `feat/001-concurrency-paging` (단위 A 뒤. 시험 API가 권한 규칙 위에 있다)

### Tests for 단위 B ⚠️

- [X] T055 [P] [US1] 동시 수정 테스트 `{test}common/persistence/OptimisticLockTest.java`: 시험용 수정 데이터를 같은 `version`으로 두 번 수정하면 두 번째는 409 `CONFLICT_MODIFIED`이고 첫 번째 변경이 남는다. 저장 순간 겹친 JPA 잠금 예외도 같은 응답이다(SC-003, 수용 시나리오 7)
- [X] T056 [P] [US1] 이미 처리됨 테스트 `{test}common/persistence/AlreadyProcessedTest.java`: 같은 처리 요청을 두 번 보내면 두 번째는 409 `ALREADY_PROCESSED`이고 `error.details.currentStatus`에 현재 상태 문자열이 있다(FR-022)
- [X] T057 [P] [US1] 목록 형식 테스트 `{test}common/paging/PagingResponseTest.java`: 관리 목록은 `page=1` 요청에 `items`·`page`(1부터)·`totalPages`이고 `content`·`pageable`이 없다. 손님 목록은 첫 응답에만 `totalElements` 값이 있고 다음 응답은 `null`. 시험용 삭제 API는 200과 `data: null`

### Implementation for 단위 B

- [X] T058 [US1] 요청 `version` 비교 도구 `{main}common/persistence/VersionCheck.java`를 만든다. 요청의 `version`과 DB 값을 먼저 비교해 다르면 409 `CONFLICT_MODIFIED`를 던진다. `@Version`만으로는 "처음 본 버전"을 알 수 없기 때문이라는 이유를 주석으로 남긴다(research R7)
- [X] T059 [US1] `GlobalExceptionHandler`가 쓰는 `ApiErrorResponses`에 JPA 낙관적 잠금 예외를 409 `CONFLICT_MODIFIED`로 바꾸는 처리를 더한다
- [X] T060 [US1] 이미 처리됨 예외 `{main}common/persistence/AlreadyProcessedException.java`를 만든다. 409 `ALREADY_PROCESSED`로 내고 `details.currentStatus`에 현재 상태를 담는다(api-common 4장)
- [X] T061 [US1] 시험용 수정·처리·목록·삭제 엔티티와 컨트롤러를 테스트 코드 `{test}support/probe/`에 두고, 테스트 전용 Flyway 위치(`server/src/test/resources/db/testmigration/`)에 그 테이블을 만든다. 운영 마이그레이션에는 넣지 않는다

**Checkpoint**: T055~T057가 통과한다. SC-003의 서버 쪽 판단이 끝났다.

---

## Phase 5: User Story 1 · 단위 C — 사진 올리기 (Priority: P1)

**Goal**: 호스트와 운영자가 사진을 한 장씩 올리고, 조건을 어긴 파일만 이유와 함께 거절한다(FR-021).

**Independent Test**: quickstart 4장의 "사진 조건", "사진 메타데이터 제거", "손님은 사진을 올릴 수 없다", "업로드 크기 초과" 두 행이 통과한다.

**구현 브랜치**: `feat/001-image-upload` (단위 A 뒤. 올리기 경로가 호스트·관리자 영역이다)

### Tests for 단위 C ⚠️

- [X] T062 [P] [US1] 사진 조건 테스트 `{test}image/ImageUploadValidationTest.java`: GIF와 확장자만 바꾼 파일은 400 `IMAGE_INVALID_TYPE`, 10MB를 넘는 JPG는 413 `IMAGE_TOO_LARGE`(연결 끊김 없음), 가로 8,001픽셀 PNG는 400 `IMAGE_TOO_LARGE_DIMENSION`, 정확히 10MB인 JPG와 정상 PNG·WEBP는 201과 가로·세로이고 저장 형식이 올린 형식과 같다
- [X] T063 [P] [US1] 메타데이터 테스트 `{test}image/ImageMetadataTest.java`: GPS와 방향 정보가 있는 JPG를 올리면 저장된 파일에 EXIF가 없고, 방향을 반영한 가로·세로가 응답된다
- [X] T064 [P] [US1] 사진 권한 테스트 `{test}image/ImageUploadAccessTest.java`: 호스트가 아닌 회원으로 `POST /api/host/images`는 403 `FORBIDDEN`, 운영자는 `POST /api/admin/images`만 쓴다. CSRF 헤더를 넣은 쿠키 인증 요청으로 10MB 넘는 사진을 보내면 413 `IMAGE_TOO_LARGE`다. CSRF 헤더 없이 보내면 필터 순서에 따라 403 `CSRF_INVALID` 또는 413이 나올 수 있으므로, 어느 쪽이든 `ApiResult` 실패 형식이고 500이 아닌 것만 확인한다

### Implementation for 단위 C

- [X] T065 [P] [US1] 파일 저장 인터페이스 `{main}common/storage/FileStorage.java`(저장, 표시 주소 만들기)와 로컬 디스크 구현 `LocalFileStorage.java`를 만든다. 표시 주소의 기준 주소는 프로필 설정값이다(research R8). S3 호환 구현은 운영 배포를 정할 때 만든다는 TODO를 `TODO: S3 호환 저장소 구현 (tech-stack 7장)` 형식으로 남긴다
- [X] T066 [P] [US1] 로컬 사진 제공 설정이 켜졌을 때(`local`·`test`) 로컬 디스크 사진을 `GET /files/**`로 내보내는 설정을 `{main}common/storage/LocalFileServingConfig.java`에 둔다. 래퍼를 쓰지 않는다
- [X] T067 [P] [US1] `stored_image` 테이블의 Flyway 마이그레이션 `server/src/main/resources/db/migration/V1__stored_image.sql`을 만든다. 열: `id` `bigint` 기본 키, `storage_key` `varchar(255)` "겹치지 않는다", `purpose` `varchar(10)` "`PROFILE`, `PROGRAM`, `BANNER`, `NOTICE` 중 하나", `content_type` `varchar(20)` "`image/jpeg`, `image/png`, `image/webp` 중 하나", `size_bytes` `bigint` "1 이상. 저장한 파일의 크기라 원본 상한(10MB)은 걸지 않는다", `width`·`height` `integer` "1 이상 8,000 이하", `uploader_type` `varchar(10)` "`MEMBER`(호스트) 또는 `OPERATOR`", `uploader_id` `bigint`, `created_at` `timestamptz`(data-model 3장)
- [X] T068 [P] [US1] 엔티티 `{main}image/StoredImage.java`(`RecordEntity` 상속)와 저장소 `StoredImageRepository.java`를 만든다
- [X] T069 [US1] 사진 검사 `{main}image/ImageValidator.java`: 매직 바이트로 JPG·PNG·WEBP 확인, 10MB 이하 확인, 사진을 풀기 전에 머리글만 읽어 가로·세로 각 8,000픽셀 이하 확인. 상한의 근거(서버 메모리 보호, 001 FR-021)를 주석으로 남긴다
- [X] T070 [US1] 사진 처리 `{main}image/ImageProcessor.java`: 방향 정보를 픽셀에 반영하고 EXIF 등 메타데이터를 지운 뒤 원본 형식 그대로 다시 저장하고, 반영 후 가로·세로를 돌려준다. T010에서 고른 라이브러리를 쓴다(research R8)
- [X] T071 [US1] 사진 올리기 서비스 `{main}image/ImageUploadService.java`와 컨트롤러 `{main}image/HostImageController.java`(`POST /api/host/images`), `AdminImageController.java`(`POST /api/admin/images`)를 만든다. 요청은 `multipart/form-data`의 `file`과 용도 `purpose`, 성공은 201과 `data`의 `imageId`·`url`(절대 주소)·`width`·`height`(api-common 5장)
- [X] T072 [US1] `GlobalExceptionHandler`와 `ApiErrorController`가 함께 쓰는 `ApiErrorResponses`에서 multipart 크기 초과를 413 `IMAGE_TOO_LARGE`로 바꾼다(컨트롤러 단계와 필터 단계 모두)

**Checkpoint**: T062~T064이 통과한다.

---

## Phase 6: User Story 1 · 단위 D — 웹 공통 화면 (Priority: P1)

**Goal**: 손님 웹·호스트 센터·관리자 콘솔의 영역 뼈대, 오류 화면, 로그인 복귀, 화면 모드, 공통 화면 부품을 만든다(FR-003~FR-020, E-01~E-03).

**Independent Test**: quickstart 4장의 웹 행(오류 화면, 다른 영역 로그인, 화면 모드, 이탈 경고, `next` 검사, 동시 수정 안내, 여러 장 중 실패한 것만 거절, 10MB에 가까운 사진)이 통과한다. 일시·금액 표기는 Phase 2의 T034로 확인한다.

**구현 브랜치**: `feat/001-web-common` (Phase 2 뒤. 사진 행은 단위 C, 권한 연동 행은 단위 A가 develop에 있어야 끝까지 확인된다)

### Tests for 단위 D ⚠️

- [X] T073 [P] [US1] `next` 검사 테스트 `web/src/lib/auth/nextPath.test.ts`: 외부 주소와 다른 영역 경로를 `next`로 넘기면 영역 첫 화면으로 간다(FR-009, web-routes 4장)
- [X] T074 [P] [US1] Playwright 오류 화면 테스트 `web/e2e/error-screens.spec.ts`: 영역마다 없는 주소, 403·500 응답을 흉내 낸 화면에서 E-01·E-02·E-03이 영역 레이아웃 안에 보이고 가는 수단이 있다(FR-015)
- [X] T075 [P] [US1] Playwright 영역·화면 모드 테스트 `web/e2e/area-and-theme.spec.ts`: 회원 로그인 상태로 `/admin`을 열면 관리자 콘솔 로그인 화면, 다크 모드 쿠키로 로그인 없이 손님 웹을 열면 처음부터 다크, `/admin`은 라이트(FR-003, FR-020, 수용 시나리오 5)
- [X] T076 [P] [US1] Playwright 양식 테스트 `web/e2e/form-behavior.spec.ts`: 입력한 양식에서 다른 화면으로 가면 경고와 머무르기·나가기, 409 `CONFLICT_MODIFIED`를 흉내 내면 안내와 입력 유지·다시 불러오기(FR-012, FR-022, 수용 시나리오 6·7)

### Implementation for 단위 D

- [X] T077 [P] [US1] 웹 API 호출 `web/src/lib/api/client.ts`를 만든다. 같은 출처 `/api/**`를 부르고 `packages/shared`의 `parseResponse`를 거치며, 상태를 바꾸는 요청에 CSRF 헤더를 넣고 `CSRF_INVALID`면 토큰을 다시 받아 한 번 더 보낸다. TanStack Query 기본값(화면이 열릴 때마다 서버에서 다시 받기, 창으로 돌아올 때 다시 불러오기 끔)을 `web/src/lib/api/queryClient.ts`에 둔다(SC-002, research R13)
- [X] T078 [P] [US1] `web/next.config.ts`에 개발용 `/api/**` rewrites(서버 `localhost:8080`)와 T012에서 정한 본문 한도를 둔다(research R2)
- [X] T079 [US1] 영역 레이아웃을 만든다: `web/src/app/(customer)/layout.tsx`(휴대폰 기준, 화면 모드), `web/src/app/host/layout.tsx`, `web/src/app/admin/layout.tsx`(데스크톱 전용, 라이트 고정). 뼈대 모양은 ui-design 6장을 따르고, T009에서 정한 레이아웃 구조를 쓴다. 관리자 콘솔 링크는 손님 웹과 호스트 센터 어디에도 두지 않는다(FR-003, FR-004). 화면 참고: ui-design 5·6장, 시안 C-01·CW-01(손님), H-02(호스트 센터), A-02(관리자 콘솔)
- [X] T080 [US1] 오류 화면 부품 `web/src/components/error/NotFound.tsx`(E-01), `Forbidden.tsx`(E-02), `TemporaryError.tsx`(E-03, 다시 시도)과 영역별 `not-found.tsx`·`error.tsx`를 만든다. API 오류는 `errorKind`로 고른다(web-routes 3장). 화면 참고: ui-design 8·9장, 시안 E-01·E-02·E-02a·E-03
- [X] T081 [US1] 로그인 복귀 `web/src/lib/auth/nextPath.ts`(같은 사이트·같은 영역만 허용)와 401이면 영역 로그인 입구(`/login`, `/host/login`, `/admin/login`)로 `next`를 담아 보내는 처리를 만든다. 로그인 입구 화면의 내용은 002·004·005가 만든다(web-routes 1·4장)
- [X] T082 [US1] 화면 모드: 손님 웹은 쿠키에 라이트·다크·시스템을 저장하고 서버 렌더링 때 읽으며, 시스템 모드는 `<head>` 인라인 스크립트로 `prefers-color-scheme`를 읽는다. 선택 부품 `web/src/components/theme/ThemePicker.tsx`(FR-020, research R11). 화면 참고: 시안 C-11·CW-11의 화면 모드, 다크 모습은 C-01d·CW-01d
- [X] T083 [P] [US1] 확인 창 `web/src/components/feedback/ConfirmDialog.tsx`와 짧은 안내 `Toast.tsx`(성공은 짧게, 실패는 닫을 때까지, ui-design 7장)를 만든다(FR-010). 화면 참고: ui-design 7·8장, 시안 C-06c·CW-06c(확인 창), CW-05(짧은 안내)
- [X] T084 [P] [US1] 양식 부품 `web/src/components/form/`: 칸을 벗어날 때와 제출할 때 오류 표시, 첫 오류 칸으로 이동, 서버 `fieldErrors`를 칸 또는 양식 위에 표시, 입력 유지(FR-011). 이탈 경고 `web/src/lib/form/useLeaveGuard.ts`(`beforeunload`와 라우터 이동 가로채기, FR-012). 화면 참고: ui-design 8장 입력 칸, 시안 C-07·C-10(오류 표시)
- [X] T085 [P] [US1] 동시 수정 안내와 다시 불러오기 `web/src/components/feedback/ConflictNotice.tsx`, 이미 처리됨 안내(현재 상태 표시)를 만든다(FR-022)
- [X] T086 [P] [US1] 목록 부품 `web/src/components/list/`: 빈 목록·불러오는 중·실패와 다시 시도(FR-013), 이어 불러오는 손님 목록(FR-007, FR-018), 페이지 번호 관리 목록과 주소 쿼리 연동(FR-007, FR-008, FR-018), 적용 중인 조건·정렬·결과 건수와 개별·전체 해제(FR-019), 스크롤 복원(FR-008). 화면 참고: ui-design 8장, 시안 C-05e·CW-05e(빈 목록), C-02·CW-02(손님 목록), H-07·A-04(관리 목록)
- [X] T087 [P] [US1] 대체 이미지와 상태 이름표 `web/src/components/display/`를 만든다(FR-014). 화면 참고: ui-design 2·8장, 시안 C-01·C-05(손님), H-07(호스트 센터)
- [X] T088 [US1] 사진 고르기·올리기 부품 `web/src/components/image/ImagePicker.tsx`: 여러 장을 골라도 한 장씩 보내고, 실패한 파일만 형식·용량·크기 이유와 함께 거절한다. 올리기 전에 같은 조건을 미리 확인한다(FR-021, api-common 5장). 호스트 센터·관리자 콘솔에서만 쓴다. 화면 참고: 시안 H-04의 사진 칸

**Checkpoint**: T073~T076가 통과한다. 표기 함수 테스트는 Phase 2에 있다. 웹의 공통 동작을 다른 spec 화면이 가져다 쓸 수 있다.
실제 화면을 문서, 시안과 비교했다([docs/ui/README.md](../../docs/ui/README.md)).

---

## Phase 7: User Story 1 · 단위 E — 앱 공통 화면 (Priority: P1)

**Goal**: 손님 앱의 뼈대(하단 탭 4개), 오류 화면, 로그인 복귀, 화면 모드, 공통 부품을 웹과 같은 내용으로 만든다(FR-003, FR-015, FR-020).

**Independent Test**: Android 실기기에서 quickstart 4장의 "앱 오류 화면"(비행기 모드에서 일시 오류와 다시 시도)을 확인하고, 화면 모드와 로그인 복귀가 웹과 같게 동작한다.

**구현 브랜치**: `feat/001-mobile-common` (Phase 2 뒤)

### Tests for 단위 E ⚠️

- [X] T089 [P] [US1] 앱 오류 화면 테스트 `mobile/src/components/error/ErrorScreens.test.tsx`: 404·403·500·네트워크 끊김에서 E-01·E-02·E-03이 보이고 E-03에 다시 시도가 있다(FR-015)

### Implementation for 단위 E

- [X] T090 [P] [US1] 앱 API 호출 `mobile/src/lib/api/client.ts`: 서버 주소(`EXPO_PUBLIC_API_URL`)의 `/api/**`를 `Authorization` 헤더로 부르고 `parseResponse`를 거친다. TanStack Query 기본값(화면이 열릴 때마다 다시 받기, 창 복귀 시 다시 불러오기 끔)은 웹과 같다(SC-002, research R13). 토큰 보관(expo-secure-store)은 004가 만든다(research R16, tech-stack 4.2)
- [X] T091 [P] [US1] `mobile/app.config.ts`에 앱 링크 방식 `gachibook://`, `EXPO_PUBLIC_API_URL`, 웹 기본 주소 설정을 둔다(research R14)
- [X] T092 [US1] 하단 탭 4개(홈, 검색, 내 예약, 내 정보)의 뼈대를 `mobile/src/app/(tabs)/_layout.tsx`에 만든다. 화면 경로는 같은 손님 화면의 웹 경로와 같게 둔다(ui-design 6장, research R14). 화면 참고: ui-design 5·6장, 시안 C-01
- [X] T093 [US1] 앱 오류 화면 `mobile/src/components/error/`(E-01, E-02, E-03)과 네트워크 끊김을 E-03으로 보이는 처리를 만든다(FR-015). 화면 참고: ui-design 8·9장, 시안 E-01·E-02·E-03
- [X] T094 [US1] 앱 로그인 복귀: 로그인이 필요하면 로그인 화면에 원래 화면 경로를 넘기는 처리를 `mobile/src/lib/auth/nextPath.ts`에 만든다(web-routes 4장)
- [X] T095 [P] [US1] 앱 화면 모드: AsyncStorage에 라이트·다크·시스템을 저장하고 NativeWind 모드로 적용한다. 선택 부품 `mobile/src/components/theme/ThemePicker.tsx`(FR-020, research R11). 화면 참고: 시안 C-11의 화면 모드, 다크 모습은 C-01d
- [X] T096 [P] [US1] 앱 공통 부품 `mobile/src/components/`: 확인 창·짧은 안내(FR-010), 양식 오류 표시와 이탈 경고(`beforeRemove`, FR-011, FR-012), 동시 수정 안내(FR-022), 빈 목록·불러오는 중·실패(FR-013), 이어 불러오는 목록과 적용 중인 조건 표시(FR-007, FR-018, FR-019), 대체 이미지·상태 이름표(FR-014). 화면 참고: ui-design 7·8장, 시안 C-06c(확인 창), C-07·C-10(오류 표시), C-05e(빈 목록), C-02(손님 목록)

**Checkpoint**: Android 실기기에서 단위 E의 Independent Test가 확인된다. 실제 화면을 문서, 시안과 비교했다.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: 전체를 quickstart로 확인하고 문서를 맞춘다.

- [X] T097 [P] 사진 기준 주소를 PC IP로 바꿔 Android 실기기에서 `/files/**` 사진이 보이는지 확인하고, 방법을 [quickstart.md](quickstart.md) 2장에 맞춘다(research R8)
- [X] T098 [P] 웹 9.9MB JPG를 웹 주소(`localhost:3000/api/...`)로 올려 201을 확인한다(quickstart 4장 "10MB에 가까운 사진이 웹 전달 단계를 통과한다")
- [X] T099 실제로 만든 명령·스크립트 이름이 [quickstart.md](quickstart.md)와 다르면 quickstart를 고친다
- [X] T100 Playwright를 Chromium과 WebKit으로 돌리고, 손님 웹을 삼성 인터넷과 iOS Safari 실기기에서 한 번 열어 본다(research R1). 삼성 인터넷은 확인했다. iOS Safari는 아이폰이 없어 실기기로 확인하지 못했고, WebKit 테스트로 대신한다
- [X] T101 [quickstart.md](quickstart.md) 4장의 모든 행을 실행해 결과를 확인한다. 다른 spec이 있어야 하는 행(실제 로그인, 허용 목록의 실제 API)은 그 spec으로 넘긴다고 PR에 적는다

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: 바로 시작한다. T007~T012의 시험 결과가 Phase 2 이후의 선택(레이아웃 구조, 이미지 라이브러리, Next.js 본문 한도)을 정한다.
- **Foundational (Phase 2)**: Phase 1 뒤. 모든 단위를 막는다.
- **단위 A 서버 권한 (Phase 3)**: Phase 2 뒤.
- **단위 B 동시 수정과 목록 (Phase 4)**: 단위 A 뒤(시험 API가 권한 규칙 위에 있다).
- **단위 C 사진 올리기 (Phase 5)**: 단위 A 뒤. 단위 B와는 서로 기대지 않는다.
- **단위 D 웹 공통 화면 (Phase 6)**: Phase 2 뒤에 시작할 수 있다. 사진 부품(T088)과 끝까지 확인하는 행은 단위 A·C가 develop에 있어야 한다.
- **단위 E 앱 공통 화면 (Phase 7)**: Phase 2 뒤. 단위 D와 함께 진행할 수 있다.
- **Polish (Phase 8)**: 모든 단위 뒤.

### 단위별 PR

| 단위 | 브랜치 | 포함 |
|---|---|---|
| 뼈대 | `feat/001-scaffold` | Phase 1, 2 |
| A | `feat/001-server-security` | Phase 3 |
| B | `feat/001-concurrency-paging` | Phase 4 |
| C | `feat/001-image-upload` | Phase 5 |
| D | `feat/001-web-common` | Phase 6 |
| E | `feat/001-mobile-common` | Phase 7 |
| 마무리 | `feat/001-polish` | Phase 8 |

### Within Each Unit

- 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다(constitution IV). 작업 브랜치에서는 실패 상태의 `test` 커밋을 허용한다(git 규칙).
- 서버는 enum·인터페이스 → 필터·설정 → 컨트롤러 순서다.
- 단위가 끝나면 Checkpoint를 확인하고 PR을 연다.

### Parallel Opportunities

- Phase 1: T002~T006은 서로 다른 폴더라 함께 진행한다. T007~T012 시험도 서로 기대지 않는다.
- Phase 2: T016, T020, T024~T029, T033~T035는 함께 진행한다.
- 단위 A: 테스트 T037~T042, 구현 T043~T045는 각각 함께 진행한다.
- 단위 A가 끝나면 단위 B와 C를 함께 진행할 수 있다. 단위 D와 E는 Phase 2 뒤부터 서버 단위와 함께 진행할 수 있다.

---

## Parallel Example: 단위 A

```text
# 테스트를 함께 쓴다
Task: "기본 거부와 영역 규칙 테스트 {test}common/security/AreaAccessTest.java"
Task: "역할 테스트 {test}common/security/RoleAccessTest.java"
Task: "CSRF 테스트 {test}common/security/CsrfTest.java"

# 서로 기대지 않는 구현을 함께 한다
Task: "Role, PrincipalType enum {main}common/security/Role.java"
Task: "AuthenticatedPrincipal {main}common/security/AuthenticatedPrincipal.java"
Task: "AccountStatusReader {main}common/security/AccountStatusReader.java"
```

---

## Implementation Strategy

### MVP First (뼈대 + 단위 A)

1. Phase 1 뼈대와 시험을 마친다. 시험 결과로 막히는 것이 있으면 plan을 고친 뒤 진행한다.
2. Phase 2 공통 부품을 마친다.
3. 단위 A(서버 권한)를 마친다. 다른 모든 spec이 기대는 권한 틀이 여기서 생긴다.
4. **STOP and VALIDATE**: T037~T042 통과를 확인한다.

### Incremental Delivery

1. 뼈대 → 단위 A → (단위 B, 단위 C) → 단위 D → 단위 E 순서로 PR을 하나씩 develop에 병합한다.
2. 단위마다 Checkpoint로 확인한다. 단위 D·E는 서버 단위와 겹쳐 진행할 수 있다.
3. 001이 끝나면 002·004(로그인)가 `AccountStatusReader`, `PrincipalResolver`, 로그인 입구 화면을 구현한다.

---

## Notes

- [P] = 다른 파일, 끝나지 않은 작업에 기대지 않음
- 시험용 API·엔티티(`ProbeController`, `{test}support/probe/`)는 테스트 코드에만 둔다. 001은 다른 spec의 기능을 만들지 않는다(constitution III).
- FR-017(볼 수 없는 프로그램 안내)은 그 응답과 화면을 만드는 007 plan에서 다룬다(api-common 2장). 001은 E-01~E-03과 공통 부품만 만든다.
- 업무 규칙을 구현한 곳에는 `// 001 FR-0xx: …` 근거 주석을 남긴다(CLAUDE.md 주석 규칙).
- "화면 참고"의 시안은 참고 자료이고 기준은 문서다. 시안의 번호는 화면 ID이며, `CW-`는 손님 웹 넓은 화면이다. 보는 방법과
  비교 절차는 [docs/ui/README.md](../../docs/ui/README.md)를 따른다.
- 시험(T007~T012) 결과로 plan의 결정이 바뀌면 research와 plan을 먼저 고치고 사용자에게 보고한다.

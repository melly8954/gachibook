---

description: "012 운영 기록 구현 작업 목록"
---

# Tasks: 운영 기록

**Input**: `specs/012-audit-log/`의 설계 문서

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: constitution IV에 따라 권한, 기록 실패, 수정·삭제 거절, 가리기, 비우기, 점검은 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다.
화면 테스트는 quickstart 2장의 것만 둔다. 서버 테스트의 자세한 입력과 기대 결과는 quickstart 1장의 같은 이름 행을 따른다.

**Organization**: 서버는 사용자 시나리오마다 단위 하나(작업 기록, 접근 기록, 파기 기록)이고, 세 탭이 한 화면이라 웹은 마지막 단위로 모은다.
단위마다 구현 브랜치와 PR 하나를 둔다([docs/git-convention.md](../../docs/git-convention.md) 브랜치 규칙). 단위와 순서는 아래 "Dependencies"에 있다.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 다른 파일을 다루고 끝나지 않은 작업에 기대지 않아 함께 진행할 수 있다
- **[US1]** 운영자 작업의 기록과 조회, **[US2]** 개인정보 조회의 기록, **[US3]** 개인정보 파기의 기록
- 서버 Java 패키지는 `server/src/main/java/com/gachibook/`(아래에서 `{main}`), 서버 테스트는 `server/src/test/java/com/gachibook/`(아래에서 `{test}`), 관리자 콘솔 화면은 `web/src/app/admin/(console)/`(아래에서 `{console}`)로 줄여 쓴다.
- API의 조건과 항목은 [contracts/audit-api.md](contracts/audit-api.md)(아래에서 "계약 N장"), 기록이 붙는 곳은 [contracts/integration.md](contracts/integration.md)(아래에서 "integration N장")가 원천이다.
- 환경 변수는 없다.

---

## Phase 1: Setup

**Purpose**: 테이블과 고치지 못하게 하는 규칙을 만든다.

**구현 브랜치**: `feat/spec-012-action-log` (Phase 1~3을 함께)

- [X] T001 보호 규칙 테스트 `{test}audit/AuditProtectionTest.java`를 먼저 쓴다: quickstart "고치기와 지우기" 행. 네 테이블의 `UPDATE`, `DELETE`, `TRUNCATE`를 JDBC로 실행한다. 허용되는 두 가지(기간이 지난 행의 삭제, `DELETED` 회원의 `reason`과 `changes` 비우기)도 본다. 오래된 행은 `created_at`을 직접 넣어 만든다(FR-007, SC-002)
- [X] T002 마이그레이션 `server/src/main/resources/db/migration/V19__audit_log.sql`(번호는 만들 때 최신 develop의 다음 번호): `audit_log`, `access_log`, `purge_log`, `audit_check`를 data-model 1~4장의 열, 길이, 필수, 인덱스 그대로 만든다. `target_name varchar(320)`, `reason varchar(500)`, `memo varchar(500)`, `client_address varchar(64)`이고 `audit_check.month`는 고유하다. `HOST`이면 `target_name`은 `null`이다. `access_log`는 종류마다 채우는 열을 CHECK로 지킨다. 외래 키는 두지 않는다. 트리거는 data-model 5장의 표대로 만들고 기간은 DB의 `now()`로 계산한다(T001, research R3)

---

## Phase 2: Foundational (세 기록이 함께 쓰는 부품)

**Purpose**: 선례가 없는 열의 사용을 먼저 확인하고, 접속 위치와 테스트 도구를 둔다.

- [X] T003 열 확인 테스트 `{test}audit/AuditColumnTest.java`와 엔티티 `{main}audit/action/AuditLog.java`, `{main}audit/access/AccessLog.java`, `{main}audit/purge/PurgeLog.java`, `{main}audit/check/AuditCheck.java`: `jsonb`와 `bigint[]`의 저장과 읽기, 회원 번호로 찾기, 회원 이름으로 찾기(배열에 든 회원을 찾는 하위 조회)를 QueryDSL로 확인한다. 배열이 안 되면 멈추고 research R13의 대안(`access_log_subject`)으로 문서와 T002를 먼저 고친다(T002)
- [X] T004 [P] 접속 위치 테스트 `{test}audit/ClientAddressTest.java`를 먼저 쓰고 `{main}audit/ClientAddress.java`를 만든다: 지금 요청의 `getRemoteAddr()`을 준다. 믿는 주소에서 온 `X-Forwarded-For`만 반영된다. 요청 밖에서 부르면 예외다(quickstart "접속 위치", research R7)
- [X] T005 [P] 테스트 도구 `{test}support/AuditLogs.java`: 운영자나 회원 번호로 거른 기록 읽기, 저장이 실패하는 제약을 걸고 풀기, 트리거를 잠시 끄고 네 테이블 비우기(점검 테스트용)를 둔다. 운영 코드에는 비우는 길을 두지 않는다(data-model 5장)

**Checkpoint**: T001, T003, T004와 기존 서버 테스트가 통과한다.

---

## Phase 3: User Story 1 — 서버 작업 기록과 점검 (Priority: P1) 🎯 MVP

**Goal**: 운영자의 관리 작업이 바꾸기 전후 값과 함께 남고, 최고 관리자가 찾아보고 달마다 점검을 표시한다(FR-001, FR-005~FR-007, FR-010, FR-011).

**Independent Test**: 운영 담당이 호스트를 정지하고 콘텐츠 담당이 배너를 고치면, 최고 관리자가 부른 작업 기록 API에 두 작업이 운영자, 시각, 전후 값과 함께 있다.

**구현 브랜치**: `feat/spec-012-action-log`

### Tests for US1 (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T006 [P] [US1] 심사, 정지, 비공개의 기록 테스트 `{test}audit/action/HostActionLogTest.java`: quickstart "작업 기록의 값"과 "거절된 변경" 행. 첫 입점 승인과 다시 입점하는 승인, 활동명 변경의 전후 값, 정지로 함께 비공개된 프로그램의 제목, 신청 내용이 기록에 없는 것을 본다(FR-001, research R5, R6)
- [X] T007 [P] [US1] 기준 데이터의 기록 테스트 `{test}audit/action/CatalogActionLogTest.java`: 카테고리, 약관, 가격 구간의 작업 종류마다 같은 두 행을 본다. 숨김은 수정으로, 순서 바꾸기는 기록 하나로 남는다. 바뀐 항목이 없는 저장은 `changes`가 빈 배열이다(FR-001)
- [X] T008 [P] [US1] 손님 화면 내용의 기록 테스트 `{test}audit/action/ContentActionLogTest.java`: 배너, 추천, 공지의 작업 종류마다 같은 두 행을 본다. 본문이 바뀌면 전후 전체가 남는다(FR-001, 시나리오 2)
- [X] T009 [P] [US1] 운영자 계정의 기록 테스트 `{test}audit/action/OperatorActionLogTest.java`: 같은 두 행과 quickstart "긴 값", "운영자의 이름", "비밀 값"의 계정 부분. 비밀번호와 OTP는 "바뀜"만 남는다(FR-005, FR-009, 시나리오 3)
- [X] T010 [P] [US1] 작업 기록 실패 테스트 `{test}audit/action/ActionLogFailureTest.java`: quickstart "기록 실패"의 변경 부분. T005의 제약을 걸고 서비스마다 하나씩 부르면 500 `TEMPORARY_ERROR`이고 변경이 되돌아간다(FR-006)
- [X] T011 [P] [US1] 작업 기록 조회 테스트 `{test}audit/admin/AuditLogApiTest.java`: 계약 1장과 4장, quickstart "목록"의 작업 기록 부분. 전후 값은 목록에 없고 따로 읽는다. 없는 기록은 404다(FR-010)
- [X] T012 [P] [US1] 점검 테스트 `{test}audit/check/AuditCheckApiTest.java`: quickstart "점검" 행. 테이블을 비우고 시작한다. 기록이 없으면 `months`가 빈 배열이다. 메모는 선택이고 500자까지이며 공백뿐이면 `null`이다(FR-011, 시나리오 7, research R12)
- [X] T013 [P] [US1] 권한 테스트 `{test}audit/admin/AuditAccessTest.java`: quickstart "역할" 행을 Phase 3의 API에 확인한다. Phase 4와 5가 자기 API를 더한다(SC-002)

### Implementation for US1

- [X] T014 [US1] 작업 기록의 저장 `{main}audit/action/`의 `AuditAction.java`(data-model 1장의 38개와 대상 종류), `AuditChange.java`(`label`, `before`, `after`), `AuditChanges.java`(바뀐 항목만 모으기, 등록과 삭제, "바뀜"), `ActionRecorder.java`(`MANDATORY`. 처리할 때의 운영자 이름과 이메일, 접속 위치를 넣는다)(T003, T004, research R2, R6)
- [X] T015 [US1] `{main}host/review/HostReviewService.java`, `{main}host/suspension/HostSuspensionService.java`, `{main}program/ProgramHiding.java`에 기록을 붙인다. `{main}program/ProgramHostEvents.java`의 `unpublishAll`은 비공개한 프로그램의 제목을 돌려준다. `approve`는 첫 입점으로 중간에 끝나는 길에서도 남긴다. `PROGRAM`의 `member_id`는 그 프로그램의 호스트다(T006, T014, integration 1장)
- [X] T016 [P] [US1] `{main}category/CategoryService.java`, `{main}pricerange/PriceRangeService.java`, `{main}terms/TermsService.java`와 각 컨트롤러: 운영자를 인자로 받아 기록을 붙인다. 약관의 `create`는 안에서 연 트랜잭션에서 남긴다(T007, T014, integration 1장)
- [X] T017 [P] [US1] `{main}home/banner/BannerService.java`, `{main}home/recommend/RecommendationService.java`, `{main}notice/NoticeService.java`와 각 컨트롤러: 운영자를 인자로 받아 기록을 붙인다(T008, T014, integration 1장)
- [X] T018 [P] [US1] `{main}operator/account/OperatorAccountService.java`와 `OperatorAccountController.java`: `create`에 요청한 운영자를 더하고 여섯 처리에 기록을 붙인다. 해시와 비밀 값은 기록 메서드에 넘기지 않는다(T009, T014, FR-005)
- [X] T019 [US1] 작업 기록 조회 `{main}audit/admin/`의 `AuditLogQuery.java`(QueryDSL), `AuditLogItem.java`, `AuditLogController.java`, `AuditFilterOptions.java`: 계약 1장과 4장. 모두 `@SuperAdminOnly`다. 회원 이름과 활동명은 `{main}host/profile/HostConditions.java`의 `memberExists`일 때만 읽는다(T011, T013, T014, research R13)
- [X] T020 [US1] 점검 `{main}audit/check/AuditCheckService.java`, `AuditCheckController.java`: 계약 5장. 보이는 달은 지난달부터 12달까지이고 작업, 접근, 파기 기록 가운데 가장 오래된 것보다 앞선 달은 뺀다. 고유 제약에 걸리면 `ALREADY_PROCESSED`다. 같은 트랜잭션에서 `AUDIT_CHECKED`를 남긴다(T012, T013, T014, research R12)

**Checkpoint**: T006~T013이 통과한다.

---

## Phase 4: User Story 2 — 서버 접근 기록 (Priority: P1)

**Goal**: 원본 개인정보의 조회, 개인정보 검색, 내려받기, 로그인, 호스트의 예약자 조회가 남는다(FR-002, FR-003, FR-005, FR-006, FR-012).

**Independent Test**: 운영 담당이 회원 상세와 예약 상세를 열면, 최고 관리자가 부른 접근 기록 API에 두 조회가 운영자, 시각, 대상 회원, 화면과 함께 있다.

**구현 브랜치**: `feat/spec-012-access-log`

### Tests for US2 (먼저 쓰고 실패를 확인한다) ⚠️

- [ ] T021 [P] [US2] 검색어 가리기 테스트 `{test}common/privacy/KeywordMaskTest.java`: quickstart "검색어 가리기" 행. 규칙은 research R8의 표다(FR-002)
- [ ] T022 [P] [US2] 관리자 조회의 기록 테스트 `{test}audit/access/AdminAccessLogTest.java`: quickstart "상세와 검색"과 "내려받기" 행을 integration 2장의 관리자 API마다 확인한다. 열기 비밀번호는 어디에도 없다. 탈퇴한 예약자의 A-13도 남는다(FR-002, 시나리오 1~3)
- [ ] T023 [P] [US2] 호스트 조회의 기록 테스트 `{test}audit/access/HostAccessLogTest.java`: quickstart "호스트의 조회" 행. 상세를 돌려주는 처리 5개를 모두 본다. 여러 건 확정은 남지 않는다(FR-012, 시나리오 5)
- [ ] T024 [P] [US2] 로그인 기록 테스트 `{test}audit/access/LoginLogTest.java`: quickstart "로그인"과 "로그인 실패 기록의 실패" 행. 임시 비밀번호 단계에서 현재 비밀번호를 틀린 것은 남지 않는다(FR-003, 시나리오 4, research R10)
- [ ] T025 [P] [US2] 접근 기록 실패 테스트 `{test}audit/access/AccessLogFailureTest.java`: quickstart "기록 실패"의 상세, 검색, 내려받기, H-07, H-08, 로그인 부분. 응답에 개인정보와 파일이 없다(FR-006)
- [ ] T026 [P] [US2] 접근 기록 조회 테스트 `{test}audit/admin/AccessLogApiTest.java`와 `AuditAccessTest.java`의 권한: 계약 2장과 6장, quickstart "목록"의 접근 기록 부분, "탈퇴 유예" 행. 이름으로 찾은 조회는 `A-26`으로 남고 그 응답에는 나오지 않는다(FR-009, FR-010, 시나리오 6)

### Implementation for US2

- [ ] T027 [US2] `{main}common/privacy/KeywordMask.java`: 이메일은 `EmailMask`, 10자리 이상 연락처는 `PhoneMask`의 규칙을 쓴다(T021)
- [ ] T028 [US2] 접근 기록의 저장 `{main}audit/access/`의 `AccessKind.java`, `AuditScreen.java`(계약 2장의 화면), `AccessCondition.java`(항목과 가린 값), `AccessRecorder.java`(`MANDATORY`. 상세, 목록, 검색, 내려받기, 로그인마다 메서드 하나)(T027, research R2, R8)
- [ ] T029 [US2] 회원과 예약의 관리자 조회 `{main}member/admin/AdminMemberService.java`, `{main}booking/admin/AdminBookingService.java`, `{main}member/admin/MemberExportService.java`, `{main}booking/admin/BookingExportService.java`에 기록을 붙인다. 목록과 상세는 읽기 전용을 푼다. A-13은 응답의 예약자가 아니라 예약의 회원 번호로 남긴다(T022, T028, integration 2장)
- [ ] T030 [P] [US2] 심사와 호스트의 관리자 조회: `{main}host/review/HostReviewViewService.java`와 `{main}host/suspension/HostAdminViewService.java`를 만들어 조회와 기록을 한 트랜잭션으로 묶고, `AdminHostReviewController.java`와 `AdminHostController.java`가 운영자를 넘겨 부르게 한다(T022, T028, integration 2장)
- [ ] T031 [P] [US2] 호스트의 예약 조회: `{main}booking/host/HostBookingViewService.java`를 만들고 `HostBookingController.java`의 목록, 상세, 처리 5개가 이것으로 읽게 한다. 응답에 이름이나 연락처가 있는 예약자를 한 번씩 적고 회원의 상태로 거르지 않는다(T023, T028, research R9)
- [ ] T032 [P] [US2] 로그인: `{main}operator/auth/OperatorLoginService.java`의 `finishStep`에 성공 기록을 붙이고, `OperatorLoginAttempts.java`를 만들어 거절을 별도 트랜잭션으로 남긴 뒤 다시 던진다. OTP 단계의 이메일은 확인을 부르기 전에 읽는다. `OperatorAuthController.java`가 이것을 부르고, `OperatorLoginService`의 클래스 주석을 고친다(T024, T028, integration 3장)
- [ ] T033 [US2] 접근 기록 조회 `{main}audit/admin/`의 `AccessLogQuery.java`, `AccessLogItem.java`, `AccessLogController.java`: 계약 2장. 이름으로 찾은 작업 기록과 접근 기록의 조회를 남기도록 `AuditLogController.java`도 고친다(T025, T026, T028, 계약 6장)

**Checkpoint**: T021~T026이 통과한다.

---

## Phase 5: User Story 3 — 서버 파기 기록과 보관 (Priority: P2)

**Goal**: 개인정보를 지운 사실이 남고, 탈퇴한 회원의 글이 비워지며, 기간이 지난 기록이 지워진다(FR-004, FR-008, FR-009). 빠진 기록을 테스트로 찾는다(SC-001).

**Independent Test**: 탈퇴한 회원의 유예가 지나 정보가 지워지면 파기 기록에 하나가 있고, 네 테이블 어디에도 그 회원의 이름, 이메일, 연락처가 없다.

**구현 브랜치**: `feat/spec-012-purge-log`

### Tests for US3 (먼저 쓰고 실패를 확인한다) ⚠️

- [ ] T034 [P] [US3] 파기 테스트 `{test}audit/purge/PurgeLogTest.java`: quickstart "파기"와 "탈퇴한 회원" 행, "기록 실패"의 개인정보 삭제 부분. 프로그램 비공개 기록의 사유도 비워진다. SC-003의 예외 네 가지는 검사에서 뺀다(FR-004, FR-009, US2 시나리오 7)
- [ ] T035 [P] [US3] 교착 테스트 `{test}audit/AuditConcurrencyTest.java`: quickstart "교착" 행(008 research R2)
- [ ] T036 [P] [US3] 자동 삭제 테스트 `{test}audit/job/AuditCleanupJobTest.java`: quickstart "자동 삭제" 행(FR-008)
- [ ] T037 [P] [US3] 파기 기록 조회 테스트 `{test}audit/admin/PurgeLogApiTest.java`와 `AuditAccessTest.java`의 권한: 계약 3장, quickstart "목록"의 파기 기록 부분(FR-010)
- [ ] T038 [P] [US3] 누락 방지 테스트 `{test}audit/AuditCoverageTest.java`: quickstart "빠진 기록" 행. `/api/admin/**`와 `/api/host/bookings/**`의 API 전부를 "작업 기록", "접근 기록", "남기지 않음(이유)"으로 적은 표와 비교한다. 이유는 integration 1장과 2장에 있다(SC-001, research R14)

### Implementation for US3

- [ ] T039 [US3] 정리 부품이 실제로 지운 항목을 돌려주게 한다: `{main}host/profile/HostMemberCleanup.java`, `{main}program/ProgramHostEvents.java`, `{main}booking/core/BookingMemberCleanup.java`, `{main}notification/core/NotificationMemberCleanup.java`. 항목은 `{main}audit/purge/PurgedItem.java`에 data-model 3장의 표대로 둔다(T034)
- [ ] T040 [US3] `{main}audit/purge/`의 `AuditEraser.java`(그 회원의 `reason`과 `changes` 비우기), `PurgeRecorder.java`를 만들고 `{main}member/withdrawal/MemberPurgeService.java`의 `members.flush()` 뒤에 비우기, 파기 기록 순서로 붙인다(T034, T035, T039, data-model 6장)
- [ ] T041 [P] [US3] `{main}audit/job/AuditCleanupJob.java`: 매일 04:50 KST, ShedLock, 1,000건씩. 기준 시각은 DB의 `now()`다. 주기는 `server/src/main/resources/application.yml`의 `gachibook.audit.cleanup-cron`에 둔다. `{main}notification/job/NotificationCleanupJob.java`의 방식을 따른다(T036, research R4)
- [ ] T042 [P] [US3] 파기 기록 조회 `{main}audit/admin/PurgeLogQuery.java`, `PurgeLogItem.java`, `PurgeLogController.java`: 계약 3장(T037)
- [ ] T043 [US3] T038이 찾은 빠진 기록을 채운다. 기록할지 문서에 없는 API가 나오면 integration을 먼저 고치고 사용자에게 보고한다(T033, T038, T042)

**Checkpoint**: T034~T038이 통과한다. 서버의 규칙이 모두 갖춰졌다.

---

## Phase 6: 웹 화면

**Goal**: 최고 관리자가 A-26에서 세 기록을 찾아보고 달마다 점검을 표시한다(FR-010, FR-011).

**Independent Test**: 운영 담당이 호스트를 정지하고 회원 상세를 연 뒤, 최고 관리자가 A-26에서 두 기록을 찾고 지난달의 점검을 표시한다.

**구현 브랜치**: `feat/spec-012-web`

### Tests for 웹 (먼저 쓰고 실패를 확인한다) ⚠️

- [ ] T044 [P] [US1] `web/src/components/list/DataTable.test.tsx`에 행 펼치기 테스트를 더한다: 키보드로 펼치기, `aria-expanded`, 여러 행을 함께 펼치기, 펼칠 것이 없는 행에는 버튼 없음, 쓰지 않는 표는 그대로(ui-design 8장 "표")
- [ ] T045 [P] [US1] A-26 화면 테스트 `{console}audit-logs/page.test.tsx`: 처음 여는 7일과 조건 초기화, 탭을 바꿀 때의 조건, 지워진 값과 이름 없는 회원의 표시, 여러 회원의 펼침, 점검의 `ALREADY_PROCESSED`(contracts/screens.md 2장)
- [ ] T046 [P] [US1] 이름 테스트 `{test}audit/AuditLabelTest.java`: 서버의 작업 종류, 화면, 접근 종류가 `packages/shared/src/status/labels.ts`의 이름과 모두 짝이 맞는다. `{test}common/export/StatusNameTest.java`의 방식을 따른다
- [ ] T047 [P] [US1] `web/src/components/admin/AdminMenu.test.tsx`에 운영 기록이 최고 관리자에게만 운영자 계정 다음에 보이는 것을 더한다(FR-010)
- [ ] T048 [P] [US2] 창 복귀 테스트 `{console}members/[memberId]/MemberDetail.test.tsx`: 창으로 돌아와도 상세를 다시 부르지 않고, 기록 안내가 보인다(research R8)
- [ ] T049 [P] [US1] 핵심 흐름 `web/e2e/admin-audit-log.spec.ts`: quickstart 2장의 첫 두 행. 점검할 지난달의 기록은 `server/src/e2e/java/com/gachibook/e2e/E2eServer.java`가 애플리케이션을 시작한 뒤 `purge_log`에 하나 넣는다. 운영 코드에는 넣는 길을 두지 않는다

### Implementation for 웹

- [ ] T050 [P] [US1] `packages/shared/src/status/labels.ts`에 작업 종류, 화면, 접근 종류의 이름을 더한다(T046, data-model 1장, contracts/screens.md 4장)
- [ ] T051 [P] [US1] `web/src/components/list/DataTable.tsx`에 행 펼치기를 더한다. 화면 참고: ui-design 8장 "표"(T044)
- [ ] T052 [US1] `web/src/components/admin/AdminMenu.tsx`에 운영 기록을 더하고 A-26 `{console}audit-logs/page.tsx`와 작업 기록 탭 `ActionLogTab.tsx`를 만든다. 전후 값은 펼칠 때 읽는다. 화면 참고: 시안 A-26, contracts/screens.md 2·3장(T045, T047, T050, T051)
- [ ] T053 [US2] 접근 기록 탭 `{console}audit-logs/AccessLogTab.tsx`: 조건과 표시는 spec A-26. 화면 참고: contracts/screens.md 2장(T052)
- [ ] T054 [US3] 파기 기록 탭 `{console}audit-logs/PurgeLogTab.tsx`(T052)
- [ ] T055 [US1] 점검 `{console}audit-logs/AuditChecks.tsx`: 점검 안 한 달의 안내와 표시 창, 달별 상태. 메모 칸에 개인정보를 적지 말라고 안내한다. 화면 참고: 시안 A-26의 위쪽 안내(T052, FR-009)
- [ ] T056 [P] [US2] 기록 안내: 원본이 보이는 `{console}host-reviews/[id]/page.tsx`, `{console}hosts/[memberId]/page.tsx`, `{console}members/[memberId]/MemberDetail.tsx`, `{console}bookings/[id]/AdminBookingDetail.tsx`와, 검색과 내려받기가 기록되는 `{console}members/page.tsx`, `{console}bookings/page.tsx`에 더한다. `web/src/components/feedback/ReasonDialog.tsx`가 안내 글을 받게 하고 `web/src/components/admin/ExportButtons.tsx`의 사유 칸에 쓴다(T048, integration 5장)
- [ ] T057 [quickstart.md](quickstart.md) 1·2장의 모든 행이 테스트나 직접 확인에 있는지 대조하고 빠진 것을 더한다. SC-004는 사람이 한 번 재어 결과를 PR에 적는다. 3장은 배포 전 확인으로 남긴다고 PR에 적는다
- [ ] T058 다른 spec이 012로 넘긴 확인을 대조한다: `specs/003-reference-data/quickstart.md`, `004-member-account`, `005-host-onboarding`, `008-booking`, `009-notification`, `010-home-content`, `011-operations`의 quickstart에서 끝 칸이 012인 8행. 행마다 확인한 테스트를 PR에 적고 빠진 것은 더한다. 011 SC-002도 여기서 확인한다

**Checkpoint**: 012의 작업이 모두 끝났다. 화면은 문서, 시안과 비교했고 다른 점은 contracts/screens.md 3장에 있는 것뿐이다.

---

## Dependencies & Execution Order

### 단위별 PR

| 단위 | 브랜치 | 포함 | 시작 조건 |
|---|---|---|---|
| A 서버 작업 기록 | `feat/spec-012-action-log` | Phase 1~3 (T001~T020) | 이 문서가 develop에 병합됨 |
| B 서버 접근 기록 | `feat/spec-012-access-log` | Phase 4 (T021~T033) | 단위 A 병합 |
| C 서버 파기 기록과 보관 | `feat/spec-012-purge-log` | Phase 5 (T034~T043) | 단위 B 병합 |
| D 웹 | `feat/spec-012-web` | Phase 6 (T044~T058) | 단위 C 병합 |

- 단위 나누기는 2026-12-28에 사용자가 확인했다.
- 단위는 A → B → C → D 순서로 진행한다. B와 C는 A의 테이블과 부품을 쓰고, C의 누락 방지 테스트는 A와 B의 기록이 모두 있어야 통과한다.
- 단위 C 전에는 탈퇴한 회원의 사유와 전후 값이 비워지지 않는다. 012가 끝나기 전에는 운영에 배포하지 않으므로(spec Assumptions) 문제가 되지 않는다.
- 단위 A와 B는 앞선 spec의 서비스를 두루 고친다. 같은 때 진행하는 다른 브랜치가 있으면 나중에 병합하는 쪽이 맞춘다.

### Within Each Unit

- 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다. 작업 브랜치에서는 실패 상태의 `test` 커밋을 허용한다(git 규칙).
- 단위 A: T001 → T002 → T003~T005 → T006~T013 → T014 → T015~T018 → T019 → T020.
- 단위 B: T021~T026 → T027 → T028 → T029~T032 → T033.
- 단위 C: T034~T038 → T039 → T040 → T041, T042 → T043.
- 단위 D: T044~T049 → T050, T051 → T052 → T053, T054, T055, T056 → T057, T058. T049는 화면이 모두 있어야 통과한다.

### Parallel Opportunities

- 단위 A: T006~T013을 함께 쓴다. T015~T018은 고치는 서비스가 겹치지 않는다.
- 단위 B: T021~T026을 함께 쓴다. T029~T032는 파일이 겹치지 않는다.
- 단위 C: T034~T038을 함께 쓰고, T041과 T042는 다른 작업과 함께 진행한다.
- 단위 D: T044~T048을 함께 쓰고, T056은 다른 작업과 함께 진행한다.

---

## Parallel Example: 단위 A

```text
Task: "심사, 정지, 비공개의 기록 테스트 {test}audit/action/HostActionLogTest.java"
Task: "기준 데이터의 기록 테스트 {test}audit/action/CatalogActionLogTest.java"
Task: "손님 화면 내용의 기록 테스트 {test}audit/action/ContentActionLogTest.java"
Task: "운영자 계정의 기록 테스트 {test}audit/action/OperatorActionLogTest.java"
```

---

## Implementation Strategy

### MVP First (단위 A)

1. Phase 1로 테이블과 보호 규칙을 만들고, Phase 2에서 선례가 없는 열을 확인한다.
2. Phase 3으로 작업 기록과 점검을 만든다.
3. **STOP and VALIDATE**: T001, T003, T010 통과를 확인한다. 보호 규칙, 배열 열, 되돌림이 012의 가장 큰 위험이다.

### Incremental Delivery

단위마다 Checkpoint를 확인하고 PR을 하나씩 develop에 병합한다. 단위 A~C로 서버의 규칙이 모두 갖춰지고, D로 최고 관리자가 화면에서 쓴다.

---

## Notes

- 업무 규칙을 구현한 곳에는 `// 012 FR-0xx: …` 근거 주석을 남긴다(CLAUDE.md 주석 규칙).
- 서비스 메서드에 운영자가 더해져 컴파일이 깨지는 기존 테스트만 고친다. 기대 결과는 바꾸지 않는다.
- 구현하다 plan의 결정이 바뀌면 research와 plan을 먼저 고치고 사용자에게 보고한다.

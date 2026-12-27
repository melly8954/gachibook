---

description: "011 운영 관리 구현 작업 목록"
---

# Tasks: 운영 관리

**Input**: `specs/011-operations/`의 설계 문서

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: constitution IV에 따라 권한, 비공개와 해제, 동시 처리, 가리기, 내려받기는 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다.
화면 테스트는 quickstart 2장의 것만 둔다. 서버 테스트의 자세한 입력과 기대 결과는 quickstart 1장의 같은 이름 행을 따른다.

**Organization**: spec의 사용자 시나리오는 US1(전체 현황 관리) 하나다. 서버 조회와 비공개, 서버 내려받기, 웹, 알림으로 네 단위를 나누고,
단위마다 구현 브랜치와 PR 하나를 둔다([docs/git-convention.md](../../docs/git-convention.md) 브랜치 규칙). 단위와 순서는 아래 "Dependencies"에 있다.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 다른 파일을 다루고 끝나지 않은 작업에 기대지 않아 함께 진행할 수 있다
- **[US1]**: spec의 User Story 1
- 서버 Java 패키지는 `server/src/main/java/com/gachibook/`(아래에서 `{main}`), 서버 테스트는 `server/src/test/java/com/gachibook/`(아래에서 `{test}`), 관리자 콘솔 화면은 `web/src/app/admin/(console)/`(아래에서 `{console}`)로 줄여 쓴다.
- API의 조건, 행, 상세의 항목은 [contracts/operations-api.md](contracts/operations-api.md)가 원천이다(아래에서 "계약 N장").
- 마이그레이션과 환경 변수는 없다.

---

## Phase 1: Setup

**Purpose**: 오류 코드와 상태 이름을 더한다.

**구현 브랜치**: `feat/spec-011-server-operations` (Phase 1~3을 함께)

- [X] T001 [P] `{main}common/response/ErrorCode.java`에 `EXPORT_LIMIT_EXCEEDED`(422)를 관리자용 합니다체 문구로 더한다. 조건을 좁히라고 안내한다. 복제 거절은 006의 `PROGRAM_OPERATOR_HIDDEN`을 그대로 쓴다(계약 6장)
- [X] T002 [P] `packages/shared/src/status/labels.ts`의 `STATUS_LABELS`에 회원 상태(활성, 탈퇴 유예)와 이력의 주체(손님, 호스트, 시스템)를 더한다(contracts/screens.md 4장)

---

## Phase 2: Foundational (조회와 내려받기가 함께 쓰는 부품)

**Purpose**: 이메일 가리기와 탈퇴한 회원의 조건을 한 곳에 둔다.

- [X] T003 [P] 이메일 가리기 테스트 `{test}common/privacy/EmailMaskTest.java`를 먼저 쓰고 `{main}common/privacy/EmailMask.java`를 만든다. `@` 앞의 처음 2글자와 `***`, 도메인이다(`ho***@example.com`). 앞이 2글자 이하이면 첫 글자만 남긴다(`h***@example.com`). 1·2·3글자를 모두 본다(FR-004, research R6)
- [X] T004 [P] `{main}member/account/Member.java`에 탈퇴 신청 시각을 읽는 메서드를 더한다(A-09)

**Checkpoint**: T003과 기존 서버 테스트가 통과한다.

---

## Phase 3: User Story 1 — 서버 조회와 비공개 (Priority: P3) 🎯 MVP

**Goal**: 운영자가 회원, 프로그램, 예약을 찾아보고 프로그램을 비공개하거나 해제한다(FR-001, FR-003, FR-004).

**Independent Test**: 운영 담당이 여러 호스트의 프로그램과 예약을 조회하고, 프로그램 하나를 비공개하면 손님 목록에서 사라지고 신청이 거절된다.

**구현 브랜치**: `feat/spec-011-server-operations`

### Tests for US1 (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T005 [P] [US1] 권한 테스트 `{test}admin/OperationsAccessTest.java`: quickstart 1장의 "역할" 행을 Phase 3의 API 전부에 확인한다. 내려받기 API는 T022가 더한다(002 FR-001)
- [X] T006 [P] [US1] 비공개 테스트 `{test}program/ProgramHidingApiTest.java`: quickstart "비공개", "비공개할 수 없는 때", "해제", "이미 들어온 예약" 행. 사유는 "앞뒤 공백을 뺀 1~500자"다. 성공 응답은 `null`이다(FR-001, data-model 1장)
- [X] T007 [P] [US1] 동시 처리 테스트 `{test}program/ProgramHidingRaceTest.java`: quickstart "비공개와 엇갈림" 행. 비공개와 신청, 공개, 정지를 각각 동시에 부른다(008 research R2)
- [X] T008 [P] [US1] 복제 테스트: `{test}program/ProgramDeleteCopyTest.java`의 복제 성공 테스트에서 운영자 비공개를 빼고, 비공개 중에는 `PROGRAM_OPERATOR_HIDDEN`과 사유, 복제용 문구(계약 6장), 해제 뒤에는 201인 테스트를 더한다(006 FR-011, research R3)
- [X] T009 [P] [US1] 회원 조회 테스트 `{test}member/admin/AdminMemberApiTest.java`: quickstart "회원 목록", "회원 상세", "탈퇴한 회원"의 회원 부분, "가리기"의 회원 목록 부분(FR-003, FR-004, SC-001)
- [X] T010 [P] [US1] 프로그램 조회 테스트 `{test}program/admin/AdminProgramApiTest.java`: quickstart "프로그램 목록", "프로그램 상세", "탈퇴한 회원"의 프로그램 부분. 일정 탭 셋과 숨긴 카테고리가 든 `filter-options`도 본다(FR-001, A-10, A-11)
- [X] T011 [P] [US1] 예약 조회 테스트 `{test}booking/admin/AdminBookingApiTest.java`: quickstart "예약 목록과 상세", "탈퇴한 회원"의 예약 부분, "가리기"의 예약 목록 부분. 기간이 있는데 `dateBasis`가 없으면 400이다. 회원의 예약 이력도 본다(FR-001, FR-004, SC-001)

### Implementation for US1

- [X] T012 [US1] 비공개와 해제 `{main}program/ProgramHiding.java`와 `Program.java`의 전이 메서드: 프로그램 행만 배타 잠금하고 data-model 1장의 표대로 바꾼다. 할 수 없으면 `AlreadyProcessedException`이고 삭제된 것은 `DELETED`다. `ProgramDisplayStatus`에 `DELETED`를 더하면 상태 조건으로 보낼 수 있게 되므로 따로 둔다. 메서드 하나가 트랜잭션 하나이고 처리하는 운영자를 인자로 받는다(T006, T007, research R1, contracts/integration.md 3장)
- [X] T013 [US1] `{main}program/ProgramCopy.java`: 원본을 잠근 뒤 운영자 비공개면 `PROGRAM_OPERATOR_HIDDEN`과 사유로 거절한다. 006의 문구는 "공개할 수 없어요"이므로 계약 6장의 복제용 문구를 넘긴다(T008)
- [X] T014 [US1] `{main}booking/host/HostBookingService.java`의 확정을 `lockHosted`로 바꾸고 `{main}booking/core/BookingLock.java`의 `lockHostedWithProgram`을 지운다. 기존 `{test}booking/host/HostBookingActionTest.java`와 `{test}booking/link/BookingRaceTest.java`가 그대로 통과해야 한다(research R2)
- [X] T015 [US1] 회원 조회 `{main}member/admin/AdminMemberQuery.java`(QueryDSL), `AdminMemberItem.java`, `AdminMemberDetail.java`: 계약 1장. 탈퇴한 회원은 `{main}host/profile/HostConditions.java`의 `memberExists`로 빼고, 입점 상태는 005의 계산을 쓴다. 이름순은 가나다순이다(T003, T004, T009, research R4, R5)
- [X] T016 [US1] 프로그램 조회 `{main}program/admin/AdminProgramQuery.java`(QueryDSL), `AdminProgramItem.java`, `AdminProgramDetail.java`와 `{main}program/schedule/ScheduleQuery.java`의 운영자용 일정 조회: 계약 2장. `guestVisibility`는 `{main}program/GuestVisibility.java`의 조건을 한 조회에 담아 행마다 따로 조회하지 않는다(T010, research R4, R10)
- [X] T017 [US1] 예약 조회 `{main}booking/admin/AdminBookingQuery.java`(QueryDSL), `AdminBookingItem.java`, `AdminBookingDetail.java`: 계약 3장과 1장의 회원 예약 이력. 호스트 센터의 조회식과 함께 쓰지 않는다. 연락처는 `{main}common/privacy/PhoneMask.java`로 가린다(T011, research R4, R5)
- [X] T018 [US1] 조회 서비스와 컨트롤러 `{main}member/admin/AdminMemberController.java`, `{main}program/admin/AdminProgramController.java`, `{main}booking/admin/AdminBookingController.java`와 각 `Admin…Service.java`: 내려받기를 뺀 API 11개에 `@BackofficeOnly`를 단다. 목록과 상세의 서비스 메서드는 보는 운영자를 인자로 받는다. `{test}common/security/AdminApiRoleTest.java`가 통과한다(T005, T012, T015, T016, T017, contracts/integration.md 3장)

**Checkpoint**: T005~T011이 통과한다.

---

## Phase 4: User Story 1 — 서버 내려받기

**Goal**: 회원과 예약 목록을 가린 엑셀로, 최고 관리자는 암호를 건 원본으로도 내려받는다(FR-005).

**Independent Test**: 조건을 걸어 내려받은 파일이 목록과 같고, 원본은 응답 헤더의 비밀번호로만 열린다.

**구현 브랜치**: `feat/spec-011-server-export`

### Tests for 내려받기 (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T019 [P] [US1] 엑셀 테스트 `{test}common/export/ExcelFileTest.java`: 인원만 숫자이고 나머지는 글이다. 연락처의 앞자리 0과 `=1+1`이 글로 남는다. 암호를 건 파일은 맞는 비밀번호로만 열리고, 만든 뒤 임시 파일이 남지 않는다. 연락처의 하이픈은 `{test}common/export/PhoneFormatTest.java`에서 `packages/shared/src/format/phone.test.ts`와 같은 예로 본다(research R7)
- [X] T020 [P] [US1] 내려받기 테스트 `{test}admin/ExportApiTest.java`: quickstart "가린 파일", "원본 파일", "상한" 행을 회원과 예약에 모두 확인한다. 사유는 1~500자이고, 헤더, 열, 칸에 적는 값은 계약 4장과 같다. 탈퇴한 회원의 예약도 넣는다. 0건이면 머리 행만 있는 파일이다(FR-005)
- [X] T021 [P] [US1] 상태 이름 테스트 `{test}common/export/StatusNameTest.java`: 서버의 이름과 `packages/shared/src/status/labels.ts`가 같다(T002, research R7)
- [X] T022 [US1] `{test}admin/OperationsAccessTest.java`에 내려받기 API 4개를 더한다. 원본 2개는 운영 담당도 403이다(T005, 시나리오 7)

### Implementation for 내려받기

- [X] T023 [US1] `server/build.gradle`에 `org.apache.poi:poi-ooxml:6.0.1`을 더하고 기존 의존성의 버전이 바뀌지 않는지 확인한다(research R7)
- [X] T024 [US1] `{main}common/export/`의 `ExcelFile.java`(표 만들기, agile AES-256·SHA-512 암호화), `ExportResponse.java`(계약 4장의 헤더), `ExportLimit.java`(설정값, 기본 10,000), `PhoneFormat.java`(원본 연락처에 하이픈 넣기. `packages/shared/src/format/phone.ts`와 같은 규칙)를 만든다. 메모리에서 모두 만들고 `SXSSF`는 쓰지 않는다. 상한은 `server/src/main/resources/application.yml`에 둔다(T019, T023, research R7)
- [X] T025 [US1] 회원 내려받기 `{main}member/admin/MemberExportService.java`와 예약 내려받기 `{main}booking/admin/BookingExportService.java`: 목록과 같은 조건 코드로 상한보다 한 건 더 읽고, 넘으면 `EXPORT_LIMIT_EXCEEDED`와 `limit`이다. 칸에 적는 값은 계약 4장을 따른다. 조회와 파일 만들기를 트랜잭션 하나에서 하고 커밋한 뒤 응답한다. 운영자, 조건, 건수, 원본 여부, 사유가 그 메서드에 모두 있어야 한다. 원본의 비밀번호는 `{main}common/login/TemporaryPasswordGenerator.java`로 매번 만들고 저장하거나 로그에 남기지 않는다(T001, T015, T017, T020, T021, T024, research R8, R9)
- [X] T026 [US1] `{main}member/admin/AdminMemberController.java`와 `{main}booking/admin/AdminBookingController.java`에 `POST …/exports`(`@BackofficeOnly`)와 `POST …/original-exports`(`@SuperAdminOnly`, 본문 `reason`)를 더한다(T022, T025, 계약 1·3·4장)
- [X] T027 [US1] 로그 테스트 `{test}admin/OperationsLogTest.java`: 검색, 상세, 내려받기를 한 뒤 서버 로그에 이름, 이메일, 연락처, 열기 비밀번호가 없다(T026, quickstart "로그")

**Checkpoint**: T019~T022, T027이 통과한다.

---

## Phase 5: User Story 1 — 웹 화면

**Goal**: 운영자가 A-02, A-08~A-13에서 조회, 비공개, 내려받기를 한다(FR-001~FR-005).

**Independent Test**: 운영 담당이 A-10에서 찾은 프로그램을 A-11에서 비공개하면 손님 목록에서 사라지고, 최고 관리자가 A-08에서 원본을 내려받으면 비밀번호가 한 번 보인다.

**구현 브랜치**: `feat/spec-011-web`

### Tests for 웹 (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T028 [P] [US1] `web/src/lib/api/client.test.ts`에 `apiDownload` 테스트를 더한다: 만료된 토큰의 갱신, CSRF 재시도, 실패 래퍼를 다른 API와 같은 오류로 던지기, 한글 파일 이름과 비밀번호 헤더 읽기(research R11)
- [X] T029 [P] [US1] 내려받기 버튼 테스트 `web/src/components/admin/ExportButtons.test.tsx`: 0건과 만드는 중에 두 버튼이 막힘, 상한 안내, 적용하지 않은 조건은 빠짐, 원본은 최고 관리자에게만 보임, 비밀번호 창을 닫으면 다시 볼 수 없음(contracts/screens.md 2장)
- [X] T030 [P] [US1] 메뉴와 대시보드 테스트 `web/src/components/admin/AdminMenu.test.tsx`: 백오피스에 입점 신청, 호스트, 회원, 프로그램, 예약 순서로 보이고 콘텐츠 담당에게는 없다. 대시보드는 세 역할 모두에게 자리만 보인다(FR-002, 시나리오 4, 002 FR-003)
- [X] T031 [P] [US1] `web/src/app/host/(center)/programs/page.test.tsx`에 운영자 비공개인 행에는 복제가 없는 것을 더한다(006 FR-011)
- [X] T032 [P] [US1] 비공개 흐름 `web/e2e/admin-operations.spec.ts`: quickstart 2장의 첫 행. A-10에서 찾아 비공개하고, H-04의 사유와 H-08의 확정을 보고, 해제한 뒤 호스트가 다시 공개한다. 준비는 `web/e2e/programs.ts`와 `hosts.ts`의 도우미를 쓴다
- [X] T033 [P] [US1] 원본 내려받기 흐름 `web/e2e/admin-export.spec.ts`: quickstart 2장의 둘째 행

### Implementation for 웹

- [X] T034 [US1] `web/src/lib/api/client.ts`에 `apiDownload`를 더한다. 토큰 갱신과 CSRF 재시도는 `apiFetch`와 같은 코드를 쓴다(T028)
- [X] T035 [US1] `web/src/components/admin/ExportButtons.tsx`와 비밀번호를 한 번 보이는 창: 사유는 `web/src/components/feedback/ReasonDialog.tsx`로 받고, 창은 `web/src/components/admin/TempPasswordDialog.tsx`의 방식을 따른다. 비밀번호는 상태로만 들고 주소나 브라우저 저장소에 두지 않는다. 화면 참고: ui-design 8장(T029, T034, research R8)
- [X] T036 [US1] `web/src/components/admin/AdminMenu.tsx`에 회원, 프로그램, 예약을 더하고 A-02 `{console}page.tsx`의 대시보드 자리를 만든다. 지표는 두지 않는다. 화면 참고: 시안 A-02(T030)
- [X] T037 [US1] A-08 `{console}members/page.tsx`: 조건, 표시, 정렬은 spec A-08. 목록은 `web/src/components/list/PagedList.tsx`를 쓰고 `{console}hosts/page.tsx`의 구성을 따른다. 화면 참고: 시안 A-08, ui-design 2·8장(T002, T035, T036)
- [X] T038 [US1] A-09 `{console}members/[memberId]/page.tsx`: 기본 정보, 상태, 입점 상태와 A-07 링크, 예약 이력(누르면 A-13), 약관 동의 기록. 없는 회원은 404 화면이다. 화면 참고: 시안 A-09(T037)
- [X] T039 [US1] A-10 `{console}programs/page.tsx`: 탭 둘, 조건, 손님에게 보이는지, 삭제됨 탭의 삭제 시각. 처음 열면 조건이 없다. 화면 참고: 시안 A-10, contracts/screens.md 3장(T036)
- [X] T040 [US1] A-11 `{console}programs/[id]/page.tsx`: 프로그램 정보와 일정 탭(읽기 전용), 사유, 비공개와 해제. 버튼은 `availableActions`를 따르고 확인 창과 결과 안내는 contracts/screens.md 2장과 같다. 화면 참고: 시안 A-11(T039)
- [X] T041 [US1] A-12 `{console}bookings/page.tsx`: 조건, 표시, 정렬은 spec A-12. 예약 번호, 이름, 연락처 칸을 나누고 처음 열면 신청 최신순이다. 화면 참고: 시안 A-12(T035, T036)
- [X] T042 [US1] A-13 `{console}bookings/[id]/page.tsx`: 예약 정보 전체와 상태 이력. 처리 동작은 없다. 탈퇴한 회원은 링크 없이 "탈퇴한 회원"으로 보인다. 화면 참고: 시안 A-13(T041)
- [X] T043 [P] [US1] A-07 `{console}hosts/[memberId]/page.tsx`에 A-09로 가는 링크를, 프로그램 목록에 A-11로 가는 링크를 더한다(005 research "넘기는 것", 006 research R13)
- [X] T044 [P] [US1] H-03 `web/src/app/host/(center)/programs/page.tsx`: 운영자 비공개인 행의 복제를 보이지 않는다(T031)

**Checkpoint**: T028~T033이 통과한다. 화면마다 문서, 시안과 비교했고 다른 점은 contracts/screens.md 3장에 있는 것뿐이다.

---

## Phase 6: User Story 1 — 알림과 마무리

**Goal**: 비공개와 해제를 호스트에게 알린다(FR-001, 009 FR-001). 전체를 quickstart로 확인한다.

**Independent Test**: 프로그램을 비공개하면 호스트 알림함에 사유가 담긴 알림이 하나 생기고, 누르면 H-04가 열린다.

**구현 브랜치**: `feat/spec-011-notification`

- [ ] T045 [US1] `specs/009-notification/contracts/messages.md` 2장과 `specs/009-notification/data-model.md` 2장에 `PROGRAM_HIDDEN`, `PROGRAM_HIDING_RELEASED`를 더한다. 이름, 문장, 경로는 `specs/011-operations/contracts/integration.md` 2장과 같다. 구현된 009의 이름이 다르면 011의 문서를 먼저 고친다
- [ ] T046 [US1] 알림 테스트 `{test}program/ProgramHidingNotificationTest.java`를 먼저 쓴다: 비공개는 사유와 함께, 해제는 안내와 함께 호스트 알림함에 하나씩 생긴다. 처리가 거절되거나 되돌려지면 생기지 않는다. 비공개와 정지를 동시에 해도 교착이 없다(T045, quickstart 3장)
- [ ] T047 [US1] `{main}program/ProgramHiding.java`의 비공개와 해제에 같은 트랜잭션의 알림 저장(`{main}notification/core/NotificationRecorder.java`)을 붙이고 `{main}notification/core/NotificationKind.java`에 `PROGRAM_HIDDEN`, `PROGRAM_HIDING_RELEASED`를 더한다. 두 종류 모두 끌 수 없다(T046)
- [ ] T048 [quickstart.md](quickstart.md) 1·2장의 모든 행이 테스트나 직접 확인에 있는지 대조하고 빠진 것을 더한다. 3장의 012 행은 012로 넘긴다고 PR에 적는다
- [ ] T049 [quickstart.md](quickstart.md) 2장대로 가린 파일과 원본을 Chrome과 Edge에서 내려받아 실제 엑셀로 연다. 비밀번호 입력, 연락처의 0, 한글 파일 이름을 보고 결과를 `specs/011-operations/research.md` R7에 적는다
- [ ] T050 [US1] 배너와 추천 테스트 `{test}program/ProgramHidingHomeTest.java`: 비공개하면 `GET /api/home`의 배너와 추천에서 빠지고, 해제만으로는 돌아오지 않으며, 호스트가 다시 공개하면 돌아온다(quickstart 3장)

**Checkpoint**: 011의 작업이 모두 끝났다. 012가 끝나기 전에는 운영에 배포하지 않는다.

---

## Dependencies & Execution Order

### 단위별 PR

| 단위 | 브랜치 | 포함 | 시작 조건 |
|---|---|---|---|
| A 서버 조회와 비공개 | `feat/spec-011-server-operations` | Phase 1~3 (T001~T018) | 이 문서가 develop에 병합됨 |
| B 서버 내려받기 | `feat/spec-011-server-export` | Phase 4 (T019~T027) | 단위 A 병합 |
| C 웹 | `feat/spec-011-web` | Phase 5 (T028~T044) | 단위 B 병합 |
| D 알림과 마무리 | `feat/spec-011-notification` | Phase 6 (T045~T050) | 단위 C, 009 단위 A, 010 단위 C 병합 |

- 단위 나누기는 2026-12-27에 사용자가 확인했다.
- 단위는 A → B → C → D 순서로 진행한다. 구현 브랜치는 이 문서가 develop에 병합된 뒤 만든다.
- 단위 D 전에는 비공개해도 호스트에게 알림이 가지 않는다. 사유는 H-04에 보인다. 011은 단위 D까지 끝나야 끝난 것으로 본다.
- 접근 기록과 작업 기록은 012가 붙인다. SC-002는 012에서 확인한다.
- 010의 단위 B와 D도 `web/src/components/admin/AdminMenu.tsx`를 고친다. 나중에 병합하는 쪽이 맞춘다. 009의 단위 A와 011의 단위 A는 모두 `HostBookingService.java`를 고친다.

### Within Each Unit

- 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다. 작업 브랜치에서는 실패 상태의 `test` 커밋을 허용한다(git 규칙).
- 단위 A: T001~T004 → T005~T011 → T012 → T013, T014 → T015, T016, T017 → T018.
- 단위 B: T019~T022 → T023 → T024 → T025 → T026 → T027.
- 단위 C: T028~T031 → T034 → T035 → T036 → T037 → T038 → T039 → T040 → T041 → T042. T032와 T033은 화면이 모두 있어야 통과한다.
- 단위 D: T045 → T046 → T047 → T050 → T048 → T049.

### Parallel Opportunities

- 단위 A: T001~T004를 함께, T005~T011을 함께 쓴다. T015, T016, T017은 파일이 겹치지 않아 순서를 바꿔도 된다.
- 단위 B: T019~T021을 함께 쓴다.
- 단위 C: T028~T033을 함께 쓰고, T043과 T044는 다른 작업과 함께 진행한다.

---

## Parallel Example: 단위 A

```text
Task: "비공개 테스트 {test}program/ProgramHidingApiTest.java"
Task: "회원 조회 테스트 {test}member/admin/AdminMemberApiTest.java"
Task: "프로그램 조회 테스트 {test}program/admin/AdminProgramApiTest.java"
Task: "예약 조회 테스트 {test}booking/admin/AdminBookingApiTest.java"
```

---

## Implementation Strategy

### MVP First (단위 A)

1. Phase 1과 2로 오류 코드, 상태 이름, 이메일 가리기를 만든다.
2. Phase 3으로 조회와 비공개를 만든다.
3. **STOP and VALIDATE**: T005~T011 통과를 확인한다. 권한과 가리기가 011의 가장 큰 위험이므로 여기서 먼저 확인한다.

### Incremental Delivery

단위마다 Checkpoint를 확인하고 PR을 하나씩 develop에 병합한다. 단위 A와 B로 서버의 규칙이 모두 갖춰지고, C로 운영자가 화면에서 쓰며, D로 호스트에게 알린다.

---

## Notes

- 업무 규칙을 구현한 곳에는 `// 011 FR-0xx: …` 근거 주석을 남긴다(CLAUDE.md 주석 규칙).
- 012가 붙을 곳은 서비스 메서드로만 남기고 인터페이스를 미리 만들지 않는다(contracts/integration.md 3장).
- 구현하다 plan의 결정이 바뀌면 research와 plan을 먼저 고치고 사용자에게 보고한다.

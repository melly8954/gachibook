---

description: "008 예약 구현 작업 목록"
---

# Tasks: 예약

**Input**: `specs/008-booking/`의 설계 문서

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: constitution IV에 따라 정원, 상태 전이, 기한, 권한, 겹침, 개인정보 삭제는 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다.
화면 테스트는 quickstart 2장의 것만 둔다. 서버 테스트의 자세한 입력과 기대 결과는 quickstart 1장의 같은 이름 행을 따른다.

**Organization**: spec의 사용자 시나리오는 US1(신청), US2(호스트 처리), US3(취소와 완료)이다. 서버, 다른 spec과의 연결, 웹, 호스트 센터, 앱으로 다섯 단위를 나누고,
단위마다 구현 브랜치와 PR 하나를 둔다([docs/git-convention.md](../../docs/git-convention.md) 브랜치 규칙). 단위와 순서는 아래 "Dependencies"에 있다.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 다른 파일을 다루고 끝나지 않은 작업에 기대지 않아 함께 진행할 수 있다
- **[US1]~[US3]**: spec의 User Story
- 서버 Java 패키지는 `server/src/main/java/com/gachibook/`(아래에서 `{main}`), 서버 테스트는 `server/src/test/java/com/gachibook/`(아래에서 `{test}`)로 줄여 쓴다.
- 마이그레이션 파일의 `V<다음>`은 구현할 때 develop의 다음 번호다.
- 005~007이 만드는 파일의 이름은 [005 tasks](../005-host-onboarding/tasks.md), [006 tasks](../006-program-schedule/tasks.md), [007 tasks](../007-program-search/tasks.md)를 따랐다. 구현된 이름이 다르면 그 코드를 따른다.

---

## Phase 1: Setup

**Purpose**: 오류 코드를 더한다. 새 의존성과 환경 변수는 없다.

**구현 브랜치**: `feat/spec-008-server-booking` (Phase 1~5를 함께)

- [X] T001 `{main}common/response/ErrorCode.java`에 contracts/booking-api.md 4장의 `BOOKING_*` 코드 일곱 개(모두 422)를 손님·호스트용 해요체 문구로 더한다. 관리자용 문구 칸도 채운다. `SCHEDULE_HAS_BOOKING`은 단위 B가 더한다

---

## Phase 2: Foundational (모든 단위가 기대는 부품)

**Purpose**: 예약 테이블, 상태 전이, 기한, 자리 계산, 테스트 기반을 만든다.

- [X] T002 마이그레이션 `server/src/main/resources/db/migration/V<다음>__booking.sql`: data-model 1·3장의 `booking`, `booking_history`, 시퀀스 `booking_number_seq`("1부터 9999까지 돌아간다", `CYCLE`)를 만든다. 열은 문서 그대로다: `booking_number` `varchar(13)` "겹칠 수 없다", `status` `varchar(20)`, `people` "1 이상, `initial_people` 이하", `unit_price` `integer` "0 이상", `estimated_amount` `bigint` "늘 `unit_price * people`", `kind`·`actor` `varchar(10)`, `reason_code` `varchar(20)`, `reason_text` `varchar(500)`. 인원, 금액(`bigint`로 바꿔 곱한다), "`REQUESTED`이면 `reject_due_at`이 있다"를 CHECK로 막고, 활성 예약의 부분 유일 인덱스를 포함해 1장의 인덱스를 둔다. PostgreSQL은 외래 키로 가리키는 테이블을 함께 비우지 않으면 `truncate`를 거절하므로, 같은 커밋에서 `member`나 `program_schedule`을 비우는 테스트의 `truncate` 목록(`{test}support/MemberApiTestBase.java`, `{test}category/CategoryTestBase.java` 등) 모두에 `booking`, `booking_history`를 더한다. `delete`로 비우는 `{test}terms/TermsConsentServiceTest.java`와 `{test}image/ImageUploadValidationTest.java`도 남은 예약 때문에 실패하지 않게 예약 테이블을 먼저 비운다
- [X] T003 [P] 기한 테스트 `{test}booking/core/BookingDeadlinesTest.java`를 먼저 쓰고 `{main}booking/core/BookingDeadlines.java`를 만든다. research R6 표의 일곱 줄을 계산하고, 기한 직전은 되고 기한 정각부터는 지난 것으로 본다. 48시간이 먼저인 것과 첫 회차가 먼저인 것을 모두 본다
- [X] T004 [P] 전이 테스트 `{test}booking/core/BookingTransitionTest.java`를 먼저 쓴다: 일곱 상태마다 모든 처리를 시도해 data-model 2장의 전이만 되고, 나머지는 `ALREADY_PROCESSED`와 현재 상태이며 아무것도 바뀌지 않는다. 상태는 맞지만 기한이 지나면 `BOOKING_DEADLINE_PASSED`와 기한이다(FR-007, SC-003)
- [X] T005 엔티티와 저장소 `{main}booking/core/Booking.java`, `BookingStatus.java`, `BookingHistory.java`, `BookingActor.java`, `BookingReason.java`, `BookingRepository.java`, `BookingHistoryRepository.java`. `Booking`은 `MutableEntity`, `BookingHistory`는 `RecordEntity`를 상속한다. 상태는 `Booking`의 메서드로만 바뀐다(T002, T003, T004, research R5)
- [X] T006 `{main}booking/core/BookingSeats.java`(일정의 활성 예약 인원 합과 잔여석. 일정 여러 개를 한 번에 읽는 조회 포함)와 `BookingLock.java`(research R2의 순서로 잠그기. 먼저 ID만 읽고, 잠근 뒤 엔티티와 시각을 읽는다)를 만든다(T005)
- [X] T007 `{main}booking/core/BookingNumberGenerator.java`와 `{test}booking/core/BookingNumberTest.java`: `B-261225-0042` 모양, 날짜는 신청한 날의 KST. 자정 앞뒤와 시퀀스 9999 다음의 0001을 확인한다(T002, FR-011, research R8)
- [X] T008 테스트 기반 `{test}support/BookingApiTestBase.java`: 006의 `ProgramApiTestBase` 위에 자동 확정·호스트 승인, 단회형·과정형 일정과 상태별 예약을 만드는 도우미를 둔다. 예약 테이블은 T002에서 고친 기반이 비우므로 따로 비우지 않는다(T002, T005)

**Checkpoint**: T003, T004, T007과 기존 서버 테스트가 모두 통과하고 서버가 `local`로 뜬다.

---

## Phase 3: User Story 1 — 서버 예약 신청 (Priority: P1) 🎯 MVP

**Goal**: 손님이 일정에 인원을 정해 신청하고 내 예약에서 본다(FR-001~FR-004, FR-011, FR-013).

**Independent Test**: 준비된 공개 프로그램에 손님이 신청하면 자동 확정은 `CONFIRMED`, 승인 방식은 `REQUESTED`이고 `GET /api/bookings`에 나온다.

**구현 브랜치**: `feat/spec-008-server-booking`

### Tests for US1 (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T009 [P] [US1] 신청 테스트 `{test}booking/guest/BookingRequestApiTest.java`: quickstart 1장의 "신청", "인원", "활성 예약은 하나", "신청할 수 없는 일정", "가격 기록"(인원 줄이기 제외) 행. research R3의 순서대로 처음 걸린 이유를 답하고, `GET /api/booking-form`도 같은 코드로 답한다
- [X] T010 [P] [US1] 정원 동시 신청 테스트 `{test}booking/guest/BookingCapacityConcurrencyTest.java`: 정원 10인 일정에 손님 30명이 1~3명씩 동시에 신청해도 활성 인원의 합이 10 이하. 잔여석 1에 두 명이면 하나만 성공. 같은 손님의 동시 두 번은 하나만 생기고 다른 하나는 `BOOKING_DUPLICATED`와 먼저 생긴 예약의 ID(FR-002, FR-003, SC-002)
- [X] T011 [P] [US1] 손님 조회 테스트 `{test}booking/guest/MyBookingApiTest.java`: 탭마다 15건, 같은 첫 회차 시각, 이어 부르는 사이의 새 예약(quickstart "손님 목록"). 상세의 항목이 contracts/booking-api.md 1장과 같고, `host`는 확정됨일 때만 있다. 남의 예약은 404. 삭제 표시된 프로그램은 `deleted`가 참(FR-011, 005 FR-005, 006 FR-010)
- [X] T012 [P] [US1] 권한 테스트 `{test}booking/BookingAccessTest.java`: 손님 API 전부에 로그인하지 않은 요청과 운영자는 401. 뒤의 Phase는 API를 만들기 전에 이 테스트의 목록에 먼저 더한다. T019와 T024가 그 일을 한다(시나리오 1-4, 001 SC-001)

### Implementation for US1

- [X] T013 [US1] 신청 조건 `{main}booking/guest/BookingEligibility.java`: research R3의 1~6번을 순서대로 확인하는 코드를 하나만 둔다. 손님에게 보이는지는 006의 `{main}program/GuestVisibility.java`에서 일정 조건을 뺀 부분을 쓴다(T006, T009)
- [X] T014 [US1] 신청 `{main}booking/guest/BookingRequestService.java`: R2의 순서로 잠그고, 조건을 확인하고, 예약과 이력 한 줄을 저장한다. 확정 방식에 따라 `CONFIRMED`나 `REQUESTED`와 자동 거절 기한을 적는다. 유일 제약 위반(`ConstraintViolations`)도 `BOOKING_DUPLICATED`로 답한다(T007, T010, T013, FR-004, FR-013)
- [X] T015 [US1] 손님 조회 `{main}booking/guest/MyBookingQuery.java`(QueryDSL, 탭별 커서는 research R12)와 `MyBookingDetail.java`. 사유는 마지막 상태 이력에서 읽고 `availableActions`를 계산한다. 비워진 사진, 주소, 준비물은 `null`이다(T011)
- [X] T016 [US1] `{main}booking/guest/BookingController.java`에 `GET /api/booking-form`, `POST /api/bookings`, `GET /api/bookings`, `GET /api/bookings/{id}`를 만든다(T012, T014, T015)

**Checkpoint**: T009~T012가 통과한다.

---

## Phase 4: User Story 2 — 서버 호스트의 예약 처리 (Priority: P1)

**Goal**: 호스트가 자기 프로그램의 예약을 찾아 확정, 거절, 취소하고 노쇼를 표시한다(FR-004, FR-010, FR-012, FR-014).

**Independent Test**: 호스트가 신청을 확정하면 손님 상세가 `CONFIRMED`이고, 다른 호스트에게는 404다.

**구현 브랜치**: `feat/spec-008-server-booking`

### Tests for US2 (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T017 [P] [US2] 처리 테스트 `{test}booking/host/HostBookingActionTest.java`: quickstart 1장의 "확정과 거절", "호스트 취소", "노쇼" 행. 사유는 "앞뒤 공백을 빼고 1~500자". 정지된 호스트도 모두 할 수 있다(FR-004, FR-010, FR-014, 005 FR-003)
- [X] T018 [P] [US2] 여러 건 확정 테스트 `{test}booking/host/BookingBulkConfirmTest.java`: quickstart "여러 건 확정" 행. 한 건이 실패해도 나머지는 확정된다(FR-004, research R11)
- [X] T019 [P] [US2] 호스트 조회 테스트 `{test}booking/host/HostBookingListTest.java`: quickstart "호스트 목록", "예약자 정보", "소유 범위"(손님이 남의 예약을 처리하는 것은 T024) 행. 기간이 있는데 `dateBasis`가 없으면 400. 처리 대기 건수, `rejectDueSoon`과 `confirmable`, `filter-options`(삭제한 프로그램 포함, 남의 `programId`면 빈 `schedules`)를 확인한다. 같은 예약의 번호가 손님과 호스트 응답에서 같다. `{test}booking/BookingAccessTest.java`에 호스트 API 전부를 더한다. 로그인하지 않으면 401, 호스트가 아닌 회원은 403이다(FR-011, FR-012)

### Implementation for US2

- [X] T020 [US2] 처리 `{main}booking/host/HostBookingService.java`: 확정, 거절, 취소, 노쇼 표시와 철회. 예약 한 건을 바꾸는 공개 메서드 하나가 트랜잭션 하나이고 이력을 함께 남긴다. 확정은 프로그램을 공유 잠금한다(T006, T017, research R2, R5)
- [X] T021 [US2] 여러 건 확정 `{main}booking/host/BookingBulkConfirmService.java`: 겹친 ID를 빼고 ID 순서로 T020의 확정을 한 건씩 부른다. 1~50개만 받고 확정한 수와 건너뛴 수를 준다(T018, T020)
- [X] T022 [US2] 호스트 조회 `{main}booking/host/HostBookingQuery.java`(QueryDSL)와 `HostBookingDetail.java`: 목록, 처리 대기 건수, 고를 프로그램과 일정, 상세. 검색어와 기본 정렬은 research R11을 따른다(T019)
- [X] T023 [US2] `{main}booking/host/HostBookingController.java`에 contracts/booking-api.md 2장의 API 10개를 만든다(T019, T021, T022)

**Checkpoint**: T017~T019가 통과한다.

---

## Phase 5: User Story 3 — 서버 취소, 인원 줄이기, 자동 처리 (Priority: P2)

**Goal**: 손님이 기한 안에 취소하거나 인원을 줄이고, 시간이 된 예약이 저절로 거절되거나 완료된다(FR-005, FR-006, FR-008, FR-009, FR-015).

**Independent Test**: 취소하면 잔여석이 늘고, 시계를 기한으로 옮겨 작업을 부르면 신청됨은 거절되고 확정됨은 완료된다.

**구현 브랜치**: `feat/spec-008-server-booking`

### Tests for US3 (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T024 [P] [US3] 손님 취소와 인원 줄이기 테스트 `{test}booking/guest/BookingChangeApiTest.java`: quickstart 1장의 "손님 취소", "동시에 취소", "인원 줄이기", "이력" 행과 "가격 기록"의 인원 줄이기. 기타 글은 "앞뒤 공백을 빼고 100자까지"이고 `OTHER`가 아닌데 글이 있으면 400. 남의 예약의 취소와 인원 줄이기는 404이고 아무것도 바뀌지 않는다. `{test}booking/BookingAccessTest.java`에 두 API를 더한다(FR-006, FR-015, SC-004)
- [X] T025 [P] [US3] 작업 테스트 `{test}booking/job/BookingScheduleJobTest.java`: quickstart 1장의 "자동 거절", "완료", "작업의 실패와 겹침" 행. 작업은 직접 부른다(FR-005, FR-008, research R7)
- [X] T026 [P] [US3] 신청과 취소가 겹치는 테스트 `{test}booking/guest/BookingCancelConcurrencyTest.java`: 정원이 찬 일정에서 취소와 신청이 동시에 와도 정원을 넘지 않고 교착이 없다(FR-009, research R1)

### Implementation for US3

- [X] T027 [US3] `{main}booking/guest/BookingChangeService.java`에 취소와 인원 줄이기를 만들고 `BookingController.java`에 API 2개를 더한다. 인원 줄이기는 상태, 기한, `version`, 인원 순서로 확인하고 저장된 가격으로 금액을 다시 계산한다(T024, T026, research R5)
- [X] T028 [US3] `{main}booking/job/BookingAutoTransition.java`(한 건을 잠그고 다시 확인해 바꾸는 메서드. 잠긴 행은 건너뛴다)와 `BookingScheduleJob.java`: 10분마다 ShedLock으로 한 번만 돈다. 주기는 `server/src/main/resources/application.yml`의 설정값이다. 실패하면 예약 ID만 로그에 남긴다(T025, research R7)
- [X] T029 [US3] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만든다. 새 API가 contracts/booking-api.md의 16개와 같은지 확인한다

**Checkpoint**: T024~T026과 기존 서버 테스트가 모두 통과한다. 화면 없이 신청부터 완료까지 API로 된다.

---

## Phase 6: 단위 B — 서버를 다른 spec과 잇기 (US1~US3)

**Goal**: 예약이 있을 때의 프로그램·일정 제약, 잔여석, 탈퇴와 개인정보 삭제가 맞게 동작한다([contracts/integration.md](contracts/integration.md) 2장).

**Independent Test**: 예약이 있는 일정을 취소하면 활성 예약이 모두 호스트 취소가 되고, C-02·C-03 API의 잔여석이 예약에 따라 바뀐다.

**구현 브랜치**: `feat/spec-008-server-links`

### Tests for 단위 B (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T030 [P] [US2] 프로그램·일정 제약 테스트 `{test}booking/link/ProgramBookingRuleTest.java`: quickstart 1장의 "프로그램·일정의 제약"과 "이미 받은 예약은 그대로" 행. 거절 응답은 integration.md 2장의 표와 같다(006 FR-001, FR-006, FR-007, FR-010)
- [X] T031 [P] [US1] 겹침 테스트 `{test}booking/link/BookingRaceTest.java`: 신청과 정원 줄이기, 일정 취소, 비공개, 손님·호스트의 탈퇴, 그만두기, 정지를 각각 동시에 한다. 어느 순서로 끝나도 quickstart "정원과 다른 처리가 겹침"의 결과이고 교착(500)이 없다(research R2)
- [X] T032 [P] [US1] 잔여석 테스트 `{test}booking/link/RemainingSeatsTest.java`: quickstart "잔여석 표시" 행. 007의 `{test}program/search/BookableConsistencyTest.java`에 예약이 있는 자료를 더한다(007 FR-001)
- [X] T033 [P] [US3] 탈퇴와 그만두기 테스트 `{test}booking/link/BookingWithdrawalTest.java`: quickstart "탈퇴와 그만두기" 행. 손님은 `ACTIVE_BOOKING`, 호스트는 `HOST_ACTIVE_BOOKING`이다(004 FR-004, 005 FR-008)
- [X] T034 [P] [US3] 개인정보 삭제 테스트 `{test}booking/link/BookingPurgeTest.java`: quickstart "개인정보 삭제" 행. 004의 `{test}member/withdrawal/MemberPurgeJobTest.java`의 "모든 테이블" 확인에도 이름을 넣은 사유 글이 있는 예약을 더한다(004 SC-001, research R10)

### Implementation for 단위 B

- [X] T035 [US2] 일정 취소에 예약을 잇는다: `{main}booking/core/ScheduleCancellation.java`가 그 일정의 활성 예약을 ID 순서로 잠가 호스트 취소로 바꾸고 이력에 같은 사유를 적는다. 자동 거절 기한이 지난 신청됨도 바꾼다. 006의 `{main}program/schedule/ScheduleService.java`의 일정 취소가 같은 트랜잭션에서 부른다(T030, research R6)
- [X] T036 [US2] 006의 `{main}program/schedule/ScheduleService.java`에 정원의 하한, 활성 예약이 있을 때 회차 일시 변경 거절, 예약을 받은 일정의 삭제 거절을 더하고, `{main}common/response/ErrorCode.java`에 `SCHEDULE_HAS_BOOKING`(422)을 더한다. 일정 응답(`ScheduleQuery.java`, `ScheduleDetail.java`)에 `hasActiveBooking`, `deletable`, 자리 차지 인원, 잔여석, 처리 대기 수를 더한다(T030, T006)
- [X] T037 [US2] 006의 `{main}program/ProgramService.java`에 활성 예약이 있을 때 장소(주소 검색을 부르기 전의 확인에도)와 소요 시간 변경 거절을, `ProgramDeletion.java`에 삭제 거절(`ACTIVE_BOOKING`)을 더한다. 상세 응답(`ProgramDetail.java`)에 `hasActiveBooking`, 목록 응답(`ProgramSummary.java`)에 처리 대기 신청 수를 더한다(T030, T036)
- [X] T038 [US1] 007의 `{main}program/search/ProgramSearchQuery.java`(목록의 조회식)와 `RemainingSeats.java`(카드·상세) 두 곳에 활성 예약 인원의 합을 더한다. 프로그램마다 따로 조회하지 않는다. 010이 먼저 만들어졌으면 "곧 열리는 프로그램"도 확인한다(T032)
- [X] T039 [US3] 탈퇴 `{main}member/withdrawal/WithdrawalService.java`와 그만두기 `{main}host/resignation/ResignBlockReason.java`·`HostResignationService.java`에 활성 예약 이유를 더한다. 회원 행을 잠근 뒤 확인한다(T031, T033)
- [X] T040 [US3] 개인정보 삭제 `{main}booking/core/BookingMemberCleanup.java`: 회원, 프로그램과 일정, 이력 순서로 잠그고 data-model 4장대로 사유 글을 비운다. 006의 `{main}program/ProgramHostEvents.java`의 호스트 데이터 삭제에는 예약 기록이 있는 프로그램의 처리(006 research R9의 둘째 줄, 사진 연결 삭제 포함)를 더한다. 모두 `{main}member/withdrawal/MemberPurgeService.java`의 트랜잭션에서 한다(T034)
- [X] T041 [US2] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만든다

**Checkpoint**: T030~T034와 기존 서버 테스트가 모두 통과한다. quickstart 1장의 모든 행이 통과한다.

---

## Phase 7: 단위 C — 손님 웹 화면 (US1, US3)

**Goal**: 손님이 웹에서 C-03 → C-04로 신청하고 C-05, C-06에서 확인, 취소, 인원 줄이기를 한다.

**Independent Test**: 자동 확정 프로그램에 신청해 C-06에서 확정됨을 보고, 인원을 줄인 뒤 취소한다.

**구현 브랜치**: `feat/spec-008-web-guest`

### Tests for 단위 C ⚠️

- [X] T042 [P] [US1] 예상 금액 테스트 `packages/shared/src/booking/estimatedAmount.test.ts`를 먼저 쓰고 `estimatedAmount.ts`를 만들어 `packages/shared/src/index.ts`에서 내보낸다. 0원도 확인한다(FR-013, research R4)
- [X] T043 [P] [US1] C-04 테스트 `web/src/app/(customer)/programs/[programId]/book/BookingForm.test.tsx`: 인원과 예상 금액, `people`이 없거나 클 때의 시작값, `BOOKING_CAPACITY_EXCEEDED`와 `BOOKING_PRICE_CHANGED` 뒤의 모습, 처리 중 버튼 막힘, 이탈 경고와 "머무르기" 뒤 인원 유지, 신청한 뒤에는 경고 없음(spec C-04, contracts/screens.md 2·4장)
- [X] T044 [P] [US3] C-06 테스트 `web/src/app/(customer)/bookings/[id]/BookingDetail.test.tsx`: 일곱 상태의 동작과 기한, 취소 기한이 지난 확정됨의 연락 안내, 자동 거절 기한이 지난 신청됨, 삭제됨, 비워진 주소와 준비물(spec C-06)

### Implementation for 단위 C

- [X] T045 [US1] 예약 상태 일곱 이름과 프로그램의 "삭제됨"을 `packages/shared/src/status/labels.ts`에 더하고, 색은 `web/src/components/display/bookingStatusTone.ts`에 둔다. 화면 참고: ui-design 2장(001 FR-014)
- [X] T046 [P] [US1] 인원 고르기 부품 `web/src/components/form/PeopleStepper.tsx`. C-04와 인원 줄이기가 함께 쓴다. 화면 참고: ui-design 8장 "수 고르기"
- [X] T047 [US1] C-04 `web/src/app/(customer)/programs/[programId]/book/page.tsx`, `BookingForm.tsx`, `BookingResult.tsx`: 표시 항목은 spec C-04, 응답별 처리는 contracts/screens.md 2장. 인원은 화면 상태가 기준이고 주소가 따라간다. 취소 규정과 현장 결제 안내는 007의 `packages/shared/src/copy/bookingPolicy.ts`, 회차 표기는 `packages/shared/src/program/sessions.ts`, 가격은 006의 `packages/shared/src/format/price.ts`를 쓴다. 브라우저 알림 권유는 009가 더한다. 화면 참고: ui-design 5·6·8·9장, 시안 C-04·C-04r·CW-04·CW-04r(T042, T043, T045, T046, research R13)
- [X] T048 [US1] 007의 C-03 `web/src/app/(customer)/programs/[programId]/page.tsx`에 "예약하기" 버튼을 더한다. 고른 일정은 `web/src/components/program/ScheduleList.tsx`가 알려 준다. 일정을 고르기 전에는 누를 수 없고, 고른 일정으로 C-04를 연다. 화면 참고: ui-design 6·8장, 시안 C-03·CW-03(T047, 007 research R13)
- [X] T049 [US1] C-05 `web/src/app/(customer)/bookings/page.tsx`: 탭 3개를 주소에 담고 `CursorList`로 잇는다. 001이 `web/src/components/layout/customerTabs.ts`에 임시로 둔 경로를 확정한다. 화면 참고: ui-design 6·8장, 시안 C-05·C-05e·CW-05·CW-05e(T045)
- [X] T050 [US3] C-06 `web/src/app/(customer)/bookings/[id]/page.tsx`, `BookingDetail.tsx`, `CancelDialog.tsx`, `ReducePeopleDialog.tsx`: 지도는 007의 `web/src/components/program/PlaceMap.tsx`에 `roadAddress`를 넘긴다. 취소 창에서 사유를 고르며 비워도 된다. 기타 글을 적던 창을 닫을 때는 이탈 경고를 띄운다(contracts/screens.md 4장). 인원 줄이기는 바뀔 금액과 다시 늘릴 수 없음을 알리고, `CONFLICT_MODIFIED`면 다시 읽는다. 화면 참고: ui-design 6·8·9장, 시안 C-06·C-06c·CW-06·CW-06c(T044, T046)
- [X] T051 [P] [US3] 웹 C-18의 탈퇴 창 `web/src/app/(customer)/me/edit/WithdrawDialog.tsx`에 활성 예약(손님, 호스트) 때문에 탈퇴할 수 없다는 이유와 내 예약·호스트 센터로 가는 수단을 더한다(004 FR-004)

**Checkpoint**: T042~T044가 통과한다. C-04~C-06을 라이트·다크, 휴대폰 폭과 넓은 화면으로 문서, 시안과 비교했다([docs/ui/README.md](../../docs/ui/README.md)).

---

## Phase 8: 단위 D — 호스트 센터 화면 (US2)

**Goal**: 호스트가 H-07과 H-08에서 예약을 찾아 처리하고, H-03~H-06에서 예약에 따른 제약과 수를 본다.

**Independent Test**: 처리 대기 두 건을 골라 확정하고, 다른 한 건을 사유를 적어 거절한다.

**구현 브랜치**: `feat/spec-008-web-host`

### Tests for 단위 D ⚠️

- [X] T052 [P] [US2] H-07 테스트 `web/src/app/host/(center)/bookings/page.test.tsx`: 처음 열 때 대기가 있으면 신청됨 조건, 없으면 전체. 상태를 해제하면 `status=ALL`. `confirmable`이 거짓이면 고르기 칸이 없고, 페이지나 조건을 바꾸면 고른 것이 풀리며, 결과의 두 수를 알린다(spec H-07, contracts/screens.md 2장)
- [X] T053 [P] [US2] H-08 테스트 `web/src/app/host/(center)/bookings/[id]/HostBookingDetail.test.tsx`: 상태마다의 버튼과 기한, 줄어든 인원의 처음 인원, 탈퇴한 회원, 자동 거절 기한이 지난 신청됨(spec H-08)
- [X] T054 [US1] Playwright `web/e2e/booking.spec.ts`: quickstart 2장의 첫 두 줄(신청 → 확정 → 호스트 연락처, 인원 줄이기 → 취소 → 사유 확인). 002 단위 C의 실제 서버 환경을 쓰고 테스트마다 다른 손님과 프로그램을 쓴다

### Implementation for 단위 D

- [X] T055 [US2] `web/src/components/list/DataTable.tsx`에 여러 건 고르기를 더한다. 행마다 고를 수 있는지를 받는다. 고르기를 쓰지 않는 기존 표는 그대로다. 화면 참고: ui-design 8장 "여러 건을 골라 처리하는 표"
- [X] T056 [US2] 메뉴의 "예약"과 처리 대기 건수를 호스트 센터 메뉴(`web/src/app/host/(center)/layout.tsx`)와 `web/src/components/host/PendingBookingCount.tsx`에 더한다. 005의 메뉴 옆 숫자를 쓰고, 화면을 옮길 때와 처리한 뒤 다시 읽는다. 화면 참고: ui-design 6장, 시안 H-07(009 FR-003)
- [X] T057 [US2] H-07 `web/src/app/host/(center)/bookings/page.tsx`: 조건, 검색, 표시 항목은 spec H-07. 프로그램과 일정은 `filter-options`로 고른다. 화면 참고: ui-design 8장 표, 시안 H-07(차이는 contracts/screens.md 3장)(T052, T055, T056)
- [X] T058 [US2] H-08 `web/src/app/host/(center)/bookings/[id]/page.tsx`, `HostBookingDetail.tsx`: 확정, 노쇼 표시와 철회는 확인 창 없이, 거절과 취소는 005의 `ReasonDialog`로 한다. 사유를 적던 창을 닫을 때는 이탈 경고를 띄운다(contracts/screens.md 4장). 처리한 뒤 상세와 대기 건수를 다시 읽는다. 화면 참고: ui-design 8·9장, 시안 H-08·H-08m(T053, T056)
- [X] T059 [US2] 006의 화면 `web/src/app/host/(center)/programs/page.tsx`, `programs/[id]/schedules/page.tsx`와 `web/src/components/program/ProgramForm.tsx`, `ScheduleForm.tsx`를 고친다: H-03의 처리 대기 신청 수, H-04의 장소와 소요 시간 잠금, H-05의 자리 차지·잔여·처리 대기 수, `deletable`일 때만 삭제, 일정을 누르면 그 일정으로 거른 H-07, H-06의 회차 일시 잠금. 일정 취소 창은 함께 취소될 예약이 있음을 알린다. 화면 참고: 시안 H-03~H-06(contracts/integration.md 2장)(T057)
- [X] T060 [P] [US2] H-09의 `web/src/app/host/(center)/profile/ResignSection.tsx`에 활성 예약 때문에 그만둘 수 없다는 이유를 더한다(005 FR-008)

**Checkpoint**: T052~T054가 통과한다. H-07과 H-08을 라이트로 문서, 시안과 비교했다.

---

## Phase 9: 단위 E — 앱 화면 (US1, US3)

**Goal**: 손님이 앱에서도 신청, 확인, 취소, 인원 줄이기를 한다(시나리오 1-7).

**Independent Test**: 웹에서 신청한 예약이 앱에 같은 상태로 보이고, 앱에서 취소하면 웹에도 취소로 보인다.

**구현 브랜치**: `feat/spec-008-app` (Phase 9와 10을 함께)

### Tests for 단위 E ⚠️

- [X] T061 [P] [US1] 앱 C-04 테스트 `mobile/src/components/booking/BookingForm.test.tsx`: 인원과 예상 금액, 자리가 모자랄 때와 가격이 바뀌었을 때, 처리 중 버튼 막힘, 이탈 경고(spec C-04)

### Implementation for 단위 E

- [X] T062 [P] [US1] 인원 고르기 `mobile/src/components/form/PeopleStepper.tsx`와 상태 색 `mobile/src/components/display/bookingStatusTone.ts`. 화면 참고: ui-design 2·8장
- [X] T063 [US1] C-04 `mobile/src/app/programs/[programId]/book.tsx`, `mobile/src/components/booking/BookingForm.tsx`, `BookingResult.tsx`: 내용과 응답별 처리는 웹과 같고 하단 탭을 숨긴다. 007의 `mobile/src/app/programs/[programId].tsx`와 이 화면이 모두 열리는지 확인한다. 화면 참고: ui-design 6·8·9장, 시안 C-04·C-04r(T061, T062)
- [X] T064 [US1] 앱의 C-03 `mobile/src/app/programs/[programId].tsx`에 "예약하기" 버튼을 더한다. 동작은 T048과 같다. 화면 참고: ui-design 6·8장, 시안 C-03(T063)
- [X] T065 [US1] C-05 `mobile/src/app/(tabs)/bookings.tsx`: 탭 3개, `CursorList`, 다시 보일 때 새로 읽기(`useRefetchOnFocus`). 화면 참고: ui-design 6·8장, 시안 C-05·C-05e(T062)
- [X] T066 [US3] C-06 `mobile/src/app/bookings/[id].tsx`, `mobile/src/components/booking/BookingDetail.tsx`와 취소·인원 줄이기 창: 취소 창을 닫을 때의 이탈 경고까지 웹과 같고 지도는 007의 `mobile/src/components/program/PlaceMap.tsx`를 쓴다. 화면 참고: ui-design 6·8·9장, 시안 C-06·C-06c(T062, T065)
- [X] T067 [P] [US3] 앱 C-18의 탈퇴 확인 창(`mobile/src/components/member/`)에 활성 예약 이유를 더한다. 내용은 T051과 같다

**Checkpoint**: T061이 통과한다. Android 실기기에서 C-04~C-06을 라이트·다크로 문서, 시안과 비교했다.

---

## Phase 10: Polish & Cross-Cutting Concerns

**Purpose**: 전체를 quickstart로 확인하고 문서를 맞춘다.

- [ ] T068 [quickstart.md](quickstart.md) 1·2장의 모든 행이 테스트나 직접 확인에 있는지 대조하고, 빠진 것이 있으면 더한다. 웹과 앱의 같은 예약은 Android 실기기로 본다. 3장의 행은 그 spec으로 넘긴다고 PR에 적는다
- [ ] T069 [quickstart.md](quickstart.md) 2장대로 프로그램 찾기부터 신청까지를 웹과 앱에서 한 번씩 재고 3분 이내인지 PR에 적는다(SC-001)
- [ ] T070 `local` 서버로 신청부터 완료·노쇼까지 해 보며 서버 로그에 예약자의 이름, 연락처, 사유 글이 없는지 확인하고, 다른 점이 있으면 `specs/008-booking/quickstart.md`를 고친다(plan Constraints)

---

## Dependencies & Execution Order

### 단위별 PR

| 단위 | 브랜치 | 포함 | 시작 조건 |
|---|---|---|---|
| A 서버 예약 | `feat/spec-008-server-booking` | Phase 1~5 (T001~T029) | 006 단위 B, 005 단위 B 병합 |
| B 서버 연결 | `feat/spec-008-server-links` | Phase 6 (T030~T041) | 단위 A, 006 단위 C, 007 단위 B 병합 |
| C 손님 웹 | `feat/spec-008-web-guest` | Phase 7 (T042~T051) | 단위 B, 006 단위 E, 007 단위 D 병합 |
| D 호스트 센터 | `feat/spec-008-web-host` | Phase 8 (T052~T060) | 단위 C 병합 |
| E 앱과 마무리 | `feat/spec-008-app` | Phase 9~10 (T061~T070) | 단위 D, 004 단위 D, 007 단위 E 병합 |

- 단위 나누기는 2026-12-25에 사용자가 확인했다.
- 단위는 A → B → C → D → E 순서로 진행한다. 구현 브랜치는 이 문서가 develop에 병합된 뒤 만든다.
- 004 단위 B와 002 단위 C는 병합됐다. 호스트 센터 화면(005 단위 D, 006 단위 D)과 웹 C-11(004 단위 C)은 007 단위 D의 앞선 조건이라 따로 적지 않았다.
- 006 단위 E는 008의 T051, T060, T067과 같은 탈퇴·그만두기 창을 고치므로 단위 C보다 먼저 병합한다.
- 단위 A는 006 단위 B까지 끝나면 007을 기다리지 않고 시작할 수 있다.
- 단위 B가 병합되기 전에는 예약이 있어도 탈퇴, 장소 변경, 일정 취소가 예약을 보지 않는다. 008은 다섯 단위가 끝나기 전에 운영에 배포하지 않는다.

### Within Each Unit

- 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다. 작업 브랜치에서는 실패 상태의 `test` 커밋을 허용한다(git 규칙).
- Phase 2: T002 → T005 → T006, T008. T003과 T004의 테스트는 T005보다 먼저 쓴다. T007은 T002 뒤다.
- 단위 A: T013 → T014 → T015 → T016 → T020 → T021 → T022 → T023 → T027 → T028 → T029.
- 단위 B: T035 → T036 → T037 → T038 → T039 → T040 → T041.
- 단위 C: T042, T045, T046 → T047 → T048 → T049 → T050.
- 단위 D: T055, T056 → T057 → T058 → T059. T054는 화면이 모두 있어야 통과한다.
- 단위 E: T062 → T063 → T064 → T065 → T066.

### Parallel Opportunities

- 단위 A의 테스트는 Phase마다 T009~T012, T017~T019, T024~T026을 각각 함께 쓴다. T003과 T004도 함께 쓴다.
- 단위 B의 테스트 T030~T034는 함께 쓴다.
- 단위 C: T042~T044를 함께, T046과 T051은 다른 작업과 함께 진행한다.
- 단위 D: T052와 T053을 함께 쓰고, T060은 다른 작업과 함께 진행한다.
- 단위 E: T061과 T062를 함께, T067은 다른 작업과 함께 진행한다.

---

## Parallel Example: 단위 A (US1)

```text
Task: "신청 테스트 {test}booking/guest/BookingRequestApiTest.java"
Task: "정원 동시 신청 테스트 {test}booking/guest/BookingCapacityConcurrencyTest.java"
Task: "손님 조회 테스트 {test}booking/guest/MyBookingApiTest.java"
Task: "권한 테스트 {test}booking/BookingAccessTest.java"
```

---

## Implementation Strategy

### MVP First (단위 A의 US1)

1. Phase 1과 2로 테이블, 전이, 기한, 자리 계산을 만든다.
2. Phase 3으로 손님이 신청하고 조회하게 한다.
3. **STOP and VALIDATE**: T009~T012 통과를 확인한다. 정원을 넘지 않는 것이 008의 가장 큰 위험이므로 여기서 먼저 확인한다.

### Incremental Delivery

단위마다 Checkpoint를 확인하고 PR을 하나씩 develop에 병합한다. 단위 A와 B로 서버의 규칙이 모두 갖춰지고, C와 D로 웹에서 손님과 호스트의 흐름이 이어지며, E로 앱이 같아진다.

---

## Notes

- 업무 규칙을 구현한 곳에는 `// 008 FR-0xx: …` 근거 주석을 남긴다(CLAUDE.md 주석 규칙).
- 009, 011, 012가 붙을 곳은 서비스 메서드로만 남기고 인터페이스를 미리 만들지 않는다(contracts/integration.md 3장).
- 구현하다 plan의 결정이 바뀌면 research와 plan을 먼저 고치고 사용자에게 보고한다.

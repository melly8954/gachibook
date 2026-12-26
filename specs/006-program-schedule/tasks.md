---

description: "006 프로그램·일정 구현 작업 목록"
---

# Tasks: 프로그램·일정

**Input**: `specs/006-program-schedule/`의 설계 문서

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: constitution IV에 따라 상태 전이, 회차 규칙, 동시 처리, 권한, 삭제는 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다.
화면 테스트는 quickstart 3장의 핵심 흐름만 둔다.

**Organization**: spec의 사용자 시나리오는 US1(호스트의 프로그램 등록) 하나다. 범위가 커서 다섯 단위로 나누고, 단위마다 구현 브랜치와 PR 하나를 둔다([docs/git-convention.md](../../docs/git-convention.md) 브랜치 규칙).
단위와 순서는 아래 "Dependencies"에 있다.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 다른 파일을 다루고 끝나지 않은 작업에 기대지 않아 함께 진행할 수 있다
- **[US1]**: spec의 User Story 1
- 서버 Java 패키지는 `server/src/main/java/com/gachibook/`(아래에서 `{main}`), 서버 테스트는 `server/src/test/java/com/gachibook/`(아래에서 `{test}`)로 줄여 쓴다.
- 마이그레이션 파일의 `V<다음>`은 구현할 때 develop의 다음 번호다.
- 005가 만드는 파일의 이름은 [005 tasks](../005-host-onboarding/tasks.md)를 따랐다. 구현된 이름이 다르면 그 코드를 따른다.

---

## Phase 1: Setup

**Purpose**: 주소 검색 업체를 쓸 수 있는지 먼저 확인하고 설정과 오류 코드를 더한다. 새 의존성은 없다.

**구현 브랜치**: `feat/006-server-program` (Phase 1~3을 함께. 005 단위 A가 develop에 병합된 뒤 시작한다)

- [X] T001 시험(research R7): 사용자가 받은 행정안전부 승인키로 실제 API를 불러 요청 주소, 응답 항목 이름(우편번호, 행정구역코드, 시도명, 시군구명), 승인키의 유효 기간, 호출 한도를 확인한다. 고른 도로명주소 전체로 다시 검색해 같은 결과가 첫 페이지에 나오는지를 건물 번호의 앞부분만 같은 주소(1과 10), 괄호 속 참고 항목, 지하, 특수문자, 세종, 시·군·구가 두 단계인 주소로 본다. 결과를 `specs/006-program-schedule/research.md` R7에 적는다. 조건이 맞지 않으면 T006을 멈추고 사용자와 업체를 다시 정한다. 승인키는 문서와 커밋에 남기지 않는다
- [X] T002 설정을 더한다: `server/src/main/resources/application-local.yml`에 `gachibook.address.type: sample`(단위 E에서 `juso`로 바꿈, research R7), `application-dev.yml`과 `application-prod.yml`에 `juso`. 공통 `application.yml`에는 기본값을 두지 않는다. 테스트 설정은 `sample`이다. `JUSO_API_KEY`를 환경 변수로 받고 `.env.example`에는 이름만 적는다(quickstart 1장)
- [X] T003 `{main}common/response/ErrorCode.java`에 `HOST_SUSPENDED`, `PROGRAM_OPERATOR_HIDDEN`, `PROGRAM_DELETE_BLOCKED`, `CATEGORY_IN_USE`(모두 422)를 더한다. 호스트용은 해요체, 관리자용 문구 칸도 채운다. 일정 코드는 단위 B, `MEMBER_WITHDRAWAL_BLOCKED`는 단위 C가 더한다(contracts/program-api.md 5장)

---

## Phase 2: Foundational (모든 단위가 기대는 부품)

**Purpose**: 테이블 네 개, 엔티티, 주소 검색, 손님에게 보이는 조건, 테스트 기반을 만든다.

- [X] T004 마이그레이션 `server/src/main/resources/db/migration/V<다음>__program.sql`: data-model 1~4장의 `program`, `program_image`, `program_schedule`, `schedule_session`을 만든다. 열, 타입, 인덱스는 문서 그대로다. `category_id`는 `on delete set null`, `host_member_id`는 `member`의 외래 키(`host`를 가리키지 않는다), `program_image`와 `schedule_session`은 부모 행을 지우면 함께 지운다. CHECK: 가격 "0 이상", 소요 시간 "1~1,440", 최대 인원과 정원 "1 이상", 예약 마감 "0~168", 상태·유형·난이도·확정 방식의 값, `first_published_at`은 "`DRAFT`면 비어 있고 아니면 있다", 운영자 비공개 사유나 삭제 시각이 있으면 `PUBLIC`일 수 없음, 주소 네 열은 "함께 있거나 함께 비어 있다", `last_start_at`은 "`first_start_at` 이상", "취소하지 않았으면 사유가 없다". 필수 항목은 DB로 막지 않는다. 외래 키로 가리켜지는 테이블은 혼자 `truncate`할 수 없으므로, 같은 커밋에서 `{test}support/MemberApiTestBase.java`와 `{test}category/CategoryTestBase.java`의 `truncate` 목록에 새 테이블 네 개를 더하고 기존 테스트가 통과하는지 확인한다
- [X] T005 주소 검색 `{main}common/address/AddressSearch.java`(검색과 도로명주소 하나로 다시 찾기), `AddressResult.java`(도로명주소, 지번주소, 우편번호, 시·군·구 코드 5자리, 시·도, 시·군·구), `SampleAddressSearch.java`, `AddressProperties.java`. 설정이 없으면 빈이 없어 서버가 뜨지 않는다. `sample`에는 "성남시 분당구" 주소와 시·군·구가 없는 세종 주소를 넣는다. 테스트는 `{test}common/address/SampleAddressSearchTest.java`에 둔다(T002, research R7)
- [X] T006 [P] `juso` 구현의 테스트 `{test}common/address/JusoAddressSearchTest.java`를 먼저 쓰고 `{main}common/address/JusoAddressSearch.java`를 만든다. 가짜 HTTP 서버로 정상, 결과 없음, 오류 응답, 3초 초과를 확인한다. `RestClient`로 부르고 연결과 응답을 합쳐 3초에 끊으며 실패는 503 `TEMPORARY_ERROR`다. 키가 비어 있으면 서버가 뜨지 않는다. 로그에 요청 주소와 승인키가 없다(T001, T005)
- [X] T007 엔티티와 저장소 `{main}program/Program.java`, `ProgramStatus.java`, `ProgramType.java`, `ProgramLevel.java`, `ConfirmMode.java`, `ProgramImage.java`, `ProgramRepository.java`(잠그고 찾기), `{main}program/schedule/ProgramSchedule.java`, `ScheduleSession.java`, `ProgramScheduleRepository.java`. `Program`과 `ProgramSchedule`은 `MutableEntity`를 상속한다. 사진이나 회차만 바꿔도 `version`과 수정 시각이 오르게 하고, 첫·마지막 회차 시각은 회차를 저장하는 메서드 한 곳에서만 적는다(T004, research R4, R8)
- [X] T008 테스트 기반 `{test}support/ProgramApiTestBase.java`: 005의 `HostApiTestBase` 위에 공개할 수 있는 프로그램, 일정, `PROGRAM` 사진을 만드는 도우미를 둔다. 프로그램 관련 테이블은 T004에서 고친 `MemberApiTestBase`가 비우므로 따로 비우지 않는다. 남은 행 때문에 `{test}image/ImageUploadValidationTest.java`의 `delete from stored_image`와 `{test}terms/TermsConsentServiceTest.java`의 `delete from member`가 실패하지 않게 두 곳도 프로그램 테이블을 먼저 비운다. 주소 검색을 대신하는 `{test}support/FakeAddressSearch.java`도 만든다. 결과는 `sample`과 같고, 실패를 흉내 내고 부른 횟수를 센다(T004, T005, T007)
- [X] T009 손님에게 보이는 조건의 테스트 `{test}program/GuestVisibilityTest.java`를 먼저 쓰고 `{main}program/GuestVisibility.java`(QueryDSL 조건)를 만든다. "일정 조건을 뺀 부분"과 "전체"를 나눠 부를 수 있어야 한다. 상태, 삭제, 운영자 비공개, 숨긴 카테고리, 일정 없음·취소·시작함·마감만 지남을 하나씩 확인한다. 전체는 모두 갖춘 것과 마감만 지난 것만, 뺀 부분은 일정 조건만 어긴 것도 맞는다(T008, FR-005, research R6)

**Checkpoint**: T005, T006, T009와 기존 서버 테스트가 모두 통과하고 서버가 `local`로 뜬다.

---

## Phase 3: User Story 1 · 단위 A — 서버 프로그램 (Priority: P1) 🎯 MVP

**Goal**: 활동 중인 호스트가 프로그램을 만들어 공개하고, 비공개로 바꾸고, 복제하고, 삭제한다(FR-001~FR-003, FR-005, FR-008~FR-011).

**Independent Test**: 제목만으로 등록 → 공개가 400으로 빠진 항목을 모두 알림 → 채워서 공개 → 비공개 → 복제 → 삭제가 API로 이어진다.

**구현 브랜치**: `feat/006-server-program`

### Tests for 단위 A (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T010 [P] [US1] 저장과 공개 테스트 `{test}program/ProgramApiTest.java`: 제목만으로 등록하면 201이고 최대 인원 4, 마감 3. 공개하면 400에 빠진 항목이 모두 있고, 사진만 빼도 400. 포함 사항·준비물·상세 주소만 비우면 공개된다. 공개·비공개 상태에서 소개를 비우거나 사진 0장으로 저장하면 400. 비공개와 재공개에도 처음 공개한 시각은 그대로다. 공개한 뒤에도 확정 방식을 바꿔 저장할 수 있다. 이미 공개·비공개한 것과 작성 중을 비공개로 바꾸기는 409 `ALREADY_PROCESSED`와 `currentStatus`. 운영자 비공개는 DB에 사유를 넣어 확인하고 공개는 422 `PROGRAM_OPERATOR_HIDDEN`과 `reason`(FR-003, FR-005, research R1, R2)
- [X] T011 [P] [US1] 입력 범위 테스트 `{test}program/ProgramInputTest.java`: 제목 0·60·61자, 소개 3,000·3,001자, 상세 주소 100·101자, 포함 사항과 준비물 1,000·1,001자, 가격 -1·0, 최대 인원 0·1, 마감 -1·0·168·169, 소요 시간 0·1·1,440·1,441, 사진 10·11장, 같은 사진 두 번. 범위 밖은 400 `VALIDATION_FAILED`와 그 `field`, 2,147,483,648은 400 `BAD_REQUEST`(FR-001, FR-008, FR-009, FR-012, data-model 1장)
- [X] T012 [P] [US1] 주소 테스트 `{test}program/ProgramAddressTest.java`: 지역과 우편번호는 서버 값이고 요청에 넣은 지역은 무시한다. 세종은 시·군·구가 비어 있다. 없는 주소는 400(`roadAddress`). 검색이 실패하면 주소를 바꾼 저장은 503이고 아무것도 바뀌지 않으며, 그대로인 저장은 성공한다. 없는 주소로 정지 중에 등록하면 `HOST_SUSPENDED`, 옛 `version`이면 `CONFLICT_MODIFIED`이고 둘 다 주소 검색을 부르지 않는다. 실패와 부른 횟수는 `FakeAddressSearch`로 확인한다. 검색 API는 2~80자와 페이지를 확인한다(T008, research R7)
- [X] T013 [P] [US1] 권한과 소유 테스트 `{test}program/ProgramAccessTest.java`: 단위 A의 호스트 API 전부에 로그인 안 함은 401, 회원과 그만둔 호스트는 403, 운영자는 401. 번호가 있는 API는 다른 호스트에게 404. 목록에는 자기 것만 있다. 단위 B가 일정 API를 더한다(시나리오 5, 001 FR-016, 001 SC-001)
- [X] T014 [P] [US1] 활동 중 확인 테스트 `{test}program/ProgramHostStatusTest.java`: 호스트 상태를 직접 정지로 저장하면 등록·복제·공개는 422 `HOST_SUSPENDED`, 수정·비공개·삭제는 성공. 등록이 회원 행의 잠금을 기다리는 사이 탈퇴 유예가 되면 401 `UNAUTHENTICATED`, 그만두면 403 `FORBIDDEN`이고 프로그램은 생기지 않는다(005 FR-003, research R3)
- [X] T015 [P] [US1] 삭제와 복제 테스트 `{test}program/ProgramDeleteCopyTest.java`: 작성 중(일정 없음)은 행이 사라지고, 작성 중(일정 있음)은 `PROGRAM_DELETE_BLOCKED`(`DRAFT_HAS_SCHEDULE`), 공개는 `PUBLIC`, 비공개는 삭제 표시. 삭제 표시 뒤에는 모든 호스트 API가 404. 옛 `version`은 409. 복제본은 같은 내용의 작성 중이고 일정, 운영자 비공개 사유, 처음 공개한 시각이 없다. 원본의 사진을 빼도 복제본에 남고, 숨긴 카테고리도 가져온다. 복제가 원본의 잠금을 기다리는 사이 원본의 카테고리가 바뀌면 409 `CONFLICT_MODIFIED`다(FR-010, FR-011, 시나리오 6·7)
- [X] T016 [P] [US1] 카테고리 테스트 `{test}category/CategoryInUseTest.java`: 숨긴 카테고리로 바꾸면 400(`categoryId`), 그대로 둔 저장과 공개는 성공. 쓰는 카테고리 삭제는 422 `CATEGORY_IN_USE`, 삭제 표시된 프로그램만 쓰면 성공하고 그 프로그램의 카테고리가 비워진다. A-14의 `programCount`와 `publicProgramCount`가 맞다. 지우기와 저장, 지우기와 복제를 동시에 해도 삭제되지 않은 프로그램의 카테고리가 비워지지 않는다. 순서는 `ConcurrentRequests`로 고정한다(003 FR-001, research R10)
- [X] T017 [P] [US1] 사진 붙이기 테스트 `{test}program/ProgramImageTest.java`: 남의 사진과 `PROFILE` 사진은 400(`imageIds`). 순서만 바꿔도 `version`이 오르고 옛 `version`은 409 `CONFLICT_MODIFIED`. 첫 번째가 대표 사진이다(FR-001, research R8)
- [X] T018 [P] [US1] 목록 테스트 `{test}program/ProgramListTest.java`: 상태(`OPERATOR_HIDDEN`은 그 조건에만 나온다)와 제목(일부, 대소문자 무시)으로 거르고 수정일 최신순. `categoryHidden`과 `upcomingScheduleCount`가 맞고 빈 항목은 `null`이다. 행마다 따로 조회하지 않는지 질의 수로 확인한다(spec H-03, contracts/program-api.md 1장)

### Implementation for 단위 A

- [X] T019 [US1] 활동 중 확인과 잠금 `{main}program/ProgramLock.java`: 회원 행 공유 잠금 → 회원과 `host`가 `ACTIVE`인지 확인, 프로그램 행 배타 잠금과 소유·삭제 확인을 모은다. 잠그는 순서는 research R11이고, 시각은 잠근 뒤에 구한다(T007)
- [X] T020 [US1] 저장 `{main}program/ProgramForm.java`, `ProgramService.java`(등록, 수정): 주소가 바뀐 저장만 트랜잭션 밖에서 소유, 호스트 상태, `version`을 먼저 확인하고 주소를 찾은 뒤, 잠그고 다시 확인한다. 카테고리와 사진은 공유 잠금으로 확인한다. 일정이 있을 때의 유형과 소요 시간 규칙은 만들지 않는다. 단위 B가 테스트(T030)를 먼저 쓰고 더한다(T010~T012, T017, T019, research R2, R4)
- [X] T021 [US1] 공개와 비공개 `{main}program/ProgramPublication.java`: 저장한 내용으로 빠진 항목을 모두 모아 답한다. 필수 항목 목록은 한 곳에 두고 T020의 "한 번 공개한 뒤의 저장"과 함께 쓴다(T010, T014, research R2)
- [X] T022 [US1] 삭제와 복제 `{main}program/ProgramDeletion.java`, `ProgramCopy.java`. 복제는 원본의 카테고리를 먼저 읽어 공유 잠금한 뒤 원본을 잠그고 다시 읽으며, 그사이 카테고리가 바뀌었으면 409 `CONFLICT_MODIFIED`다(T015, research R9)
- [X] T023 [US1] 목록과 상세 `{main}program/ProgramQuery.java`(QueryDSL), `ProgramDetail.java`, `ProgramSummary.java`. 상세의 `guestVisibility`는 `GuestVisibility`를 쓰고 둘 다 해당하면 `CATEGORY_HIDDEN`이 먼저다(T009, T018)
- [X] T024 [US1] `{main}program/HostProgramController.java`에 contracts/program-api.md 1장의 8개를, `{main}common/address/HostAddressController.java`에 3장의 1개를 만든다(T013, T020~T023)
- [X] T025 [US1] `{main}category/CategoryService.java`의 삭제가 카테고리 행을 배타 잠금한 뒤 프로그램을 세게 하고, `AdminCategoryList.java`와 카테고리를 돌려주는 다른 API에 두 수를 더한다. 003의 테스트를 맞춘다(T016)
- [X] T026 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만들고, 타입이 바뀐 A-14 화면의 타입 검사가 통과하는지 확인한다

**Checkpoint**: T010~T018과 기존 서버 테스트가 모두 통과한다. 007이 `GuestVisibility` 위에서 시작할 수 있다.

---

## Phase 4: User Story 1 · 단위 B — 서버 일정 (Priority: P1)

**Goal**: 호스트가 일정을 등록·변경·취소·삭제한다(FR-002, FR-004, FR-006, FR-007, FR-012).

**Independent Test**: 과정형 프로그램에 회차 4개인 일정을 등록하면 일정 하나로 저장되고, 상세의 `guestVisibility`가 `VISIBLE`이 된다. 취소하면 취소 탭으로 가고 `NO_UPCOMING_SCHEDULE`이 된다.

**구현 브랜치**: `feat/006-server-schedule`

### Tests for 단위 B (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T027 [P] [US1] 회차 규칙 테스트 `{test}program/schedule/ScheduleSessionRuleTest.java`: 단회형에 2개, 과정형에 1개는 400(`sessions`), 과정형 2·4·100개는 성공, 101개는 400. 지금, 1년 뒤 같은 시각보다 1분 뒤, 뒤바뀐 순서, 겹침은 400(`sessions[n].startAt`). 1분 뒤, 1년 뒤 같은 시각, 끝과 시작이 같음, 마지막 회차가 1년을 넘음, 다른 일정과 겹침은 성공(FR-002, FR-004, 시나리오 2, research R4)
- [X] T028 [P] [US1] 일정 API 테스트 `{test}program/schedule/ScheduleApiTest.java`: 등록, 조회, 수정, 정원 변경, 취소, 삭제. 정원 0은 400, 1과 100,000은 성공, 2,147,483,648은 400. 유형이나 소요 시간이 없으면 422 `SCHEDULE_PROGRAM_INCOMPLETE`. 첫 회차 시작 뒤 수정·정원 변경·취소는 422 `SCHEDULE_ALREADY_STARTED`, 취소된 일정은 409 `ALREADY_PROCESSED`. 취소 사유 없음과 501자는 400. 예정·취소된 일정은 삭제된다. 정지 중 등록은 `HOST_SUSPENDED`, 나머지는 성공. 다른 프로그램의 일정 번호는 404. 목록은 행마다 따로 조회하지 않는지 질의 수로 확인한다(FR-004, FR-006, FR-007)
- [X] T029 [P] [US1] 상태와 탭 테스트 `{test}program/schedule/ScheduleStatusTest.java`: 마감 시각, 첫 회차, 마지막 회차의 직전과 정각에서 `bookingClosed`, `started`, `status`가 바뀐다. 진행 중인 과정형은 예정 탭이다. 탭마다 정렬이 맞다. 마감 24시간으로 20시간 전에 조회하면 `bookingClosed`가 참이고 3시간으로 바꾸면 바로 거짓(FR-012, 시나리오 9, research R5)
- [X] T030 [P] [US1] 유형과 소요 시간 테스트 `{test}program/ProgramScheduleRuleTest.java`: 일정이 있을 때와 취소만 남았을 때 유형 변경은 400, 모두 지우면 성공. 예정 일정이 겹치게 늘리면 400, 맞닿게 늘리거나 취소·종료된 일정만 겹치면 성공. 일정이 있으면 유형과 소요 시간을 비울 수 없다. 거절은 400 `VALIDATION_FAILED`(`type`, `durationMinutes`)다(FR-002, FR-004, research R4)
- [X] T031 [P] [US1] 동시 처리 테스트 `{test}program/schedule/ScheduleConcurrencyTest.java`: 과정형의 가운데 회차만 바꾼 뒤 옛 `version`으로 수정, 정원 변경, 취소, 삭제하면 모두 409 `CONFLICT_MODIFIED`. 첫 일정 등록과 유형 변경, 일정 등록과 소요 시간 변경, 일정 등록과 프로그램 삭제를 동시에 해도 규칙이 깨지지 않는다. 프로그램 행을 잠가 둔 채 취소를 부르고 시계를 첫 회차 뒤로 옮긴 뒤 풀면 `SCHEDULE_ALREADY_STARTED`(001 FR-022, research R5, R11)

### Implementation for 단위 B

- [X] T032 [US1] `{main}common/response/ErrorCode.java`에 `SCHEDULE_PROGRAM_INCOMPLETE`, `SCHEDULE_ALREADY_STARTED`(422)를 더한다
- [X] T033 [US1] 회차 규칙 `{main}program/schedule/SessionRules.java`: 회차 수, 분 단위, 순서, 겹침, 지금부터 1년(KST 달력). `{main}program/ProgramService.java`의 저장에 일정이 남아 있을 때의 유형 변경 거절(`type`), 끝나지 않은 일정의 회차가 겹치는 소요 시간 거절(`durationMinutes`), 둘을 비우는 저장의 거절을 더하고 같은 겹침 계산을 쓴다(T027, T030, research R4)
- [X] T034 [US1] 일정 저장 `{main}program/schedule/ScheduleForm.java`, `ScheduleService.java`: 등록, 수정, 정원 변경, 취소, 삭제. 프로그램 행을 먼저 잠그고 시각은 잠근 뒤에 구한다. `sessions`가 지금과 같으면 회차 일시의 규칙을 확인하지 않는다. 메서드 하나가 트랜잭션 하나이고 008과 009가 붙을 인터페이스는 만들지 않는다(T028, T031~T033, contracts/program-api.md 6장)
- [X] T035 [US1] 목록과 응답 `{main}program/schedule/ScheduleQuery.java`, `ScheduleDetail.java`: 탭, 정렬, 상태 계산, 회차마다 끝 시각(T029)
- [X] T036 [US1] `{main}program/schedule/HostScheduleController.java`에 contracts/program-api.md 2장의 7개를 만들고 `{test}program/ProgramAccessTest.java`에 더한다(T034, T035)
- [X] T037 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만든다

**Checkpoint**: T027~T031과 기존 서버 테스트가 모두 통과한다.

---

## Phase 5: User Story 1 · 단위 C — 서버 호스트·회원과 잇기 (Priority: P1)

**Goal**: 정지, 그만두기, 탈퇴, 개인정보 삭제, 사진 정리, 관리자 조회에 프로그램을 잇는다(FR-010, 005 FR-003, FR-008, 004 FR-004).

**Independent Test**: 공개 프로그램 둘이 있는 호스트를 정지하면 모두 비공개가 되고 해제해도 비공개다. 공개 프로그램이 있으면 탈퇴와 그만두기가 거절된다. 탈퇴 7일 뒤 프로그램 데이터와 사진 파일이 0건이다.

**구현 브랜치**: `feat/006-server-integration`

### Tests for 단위 C (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T038 [P] [US1] 정지 테스트 `{test}program/HostSuspensionProgramTest.java`: 정지하면 공개 프로그램이 모두 비공개가 되고 `version`이 오르며 해제해도 비공개다. 작성 중은 그대로다. 정지와 공개를 동시에 해도 정지된 호스트의 공개 프로그램은 0건(005 SC-002, research R3)
- [X] T039 [P] [US1] 탈퇴와 그만두기 테스트 `{test}program/HostLeaveProgramTest.java`: 공개 프로그램이 있으면 탈퇴는 422 `MEMBER_WITHDRAWAL_BLOCKED`, 그만두기는 422 `HOST_RESIGN_BLOCKED`이고 둘 다 `reasons`에 `PUBLIC_PROGRAM`. 비공개로 바꾸면 성공. 공개와 동시에 해도 탈퇴 유예나 그만둔 호스트의 공개 프로그램은 0건(004 FR-004, 005 FR-008)
- [X] T040 [P] [US1] 사진 정리 테스트 `{test}program/ProgramImageCleanupTest.java`: 24시간이 지나면 어느 프로그램에도 없는 사진만 행과 파일이 지워진다. 복제본에만 남은 사진과 삭제 표시된 프로그램의 사진은 남는다. 정리와 붙이기를 동시에 해도 붙은 사진의 파일이 없는 경우는 없다. 007 단위 A가 먼저 병합됐으면 줄인 사진 두 장의 파일도 함께 지워진다(research R8, 007 research R8)
- [X] T041 [P] [US1] 개인정보 삭제 테스트: `{test}member/withdrawal/MemberPurgeJobTest.java`에 프로그램, 일정(취소 사유 포함), 회차, 사진을 더한다. 사진 정리까지 돌리면 그 호스트의 프로그램 데이터와 사진 파일이 0건이고 다른 호스트의 것은 남는다(004 SC-001, research R9)
- [X] T042 [P] [US1] 관리자 조회 테스트 `{test}host/suspension/AdminHostProgramTest.java`: 목록과 상세의 `publicProgramCount`, `GET /api/admin/hosts/{memberId}/programs`는 등록일 최신순이고 삭제 표시된 것은 빠진다. 없는 호스트는 404, 콘텐츠 담당은 403, 회원은 401. 호스트 목록의 공개 프로그램 수를 행마다 따로 조회하지 않는지 질의 수로 확인한다(research R13)

### Implementation for 단위 C

- [X] T043 [US1] `{main}common/response/ErrorCode.java`에 `MEMBER_WITHDRAWAL_BLOCKED`(422)를 더한다([004 member-api](../004-member-account/contracts/member-api.md) 4장)
- [X] T044 [US1] `{main}program/ProgramHostEvents.java`에 호스트의 공개 프로그램이 있는지, 모두 비공개로 바꾸기(번호 순서로 잠금), 호스트 데이터 삭제를 모은다. `{main}host/suspension/HostSuspensionService.java`의 정지, `{main}host/resignation/HostResignationService.java`와 `ResignBlockReason.java`, `{main}member/withdrawal/WithdrawalService.java`가 같은 트랜잭션에서 부르게 한다(T038, T039, T043)
- [X] T045 [US1] `{main}member/withdrawal/MemberPurgeService.java`에서 005의 `HostMemberCleanup` 뒤에 T044의 삭제를 부르고, 그 회원이 올린 `PROGRAM` 사진에 지울 표시를 남긴다(T041, data-model 5장)
- [X] T046 [US1] 005의 `{main}host/profile/ProfileImageCleanup.java`와 `ProfileImageCleanupJob.java`를 `PROGRAM`까지 넓힌다. 용도마다 붙은 곳을 확인하는 질의가 다르다. 이름이 맞지 않게 되므로 `{main}image/ImageCleanup.java`, `ImageCleanupJob.java`로 옮기고 005의 테스트를 맞춘다. 007 단위 A가 먼저 병합됐으면 `PROGRAM` 사진도 007의 `ImageFiles`로 지워 줄인 사진까지 함께 지운다. 나중이면 007 T006이 옮긴 파일을 고친다(T040, T041, 007 research R8)
- [X] T047 [US1] `{main}host/suspension/HostAdminQuery.java`와 `AdminHostController.java`에 공개 프로그램 수와 프로그램 목록 API를 더하고 `@BackofficeOnly`를 단다. `{test}host/HostAccessTest.java`에 새 API를 더한다(T042)
- [X] T048 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만든다. 새 API가 contracts/program-api.md의 17개와 같은지 확인한다

**Checkpoint**: T038~T042와 기존 서버 테스트가 모두 통과한다. quickstart 2장의 모든 행이 통과한다.

---

## Phase 6: User Story 1 · 단위 D — 호스트 센터 화면 (Priority: P1)

**Goal**: 호스트가 H-03~H-06에서 프로그램과 일정을 관리한다(FR-001~FR-012).

**Independent Test**: Playwright로 등록 → 빠진 항목 안내 → 공개 → 과정형 일정 등록 → "손님에게 보임"이 실제 서버에서 통과한다.

**구현 브랜치**: `feat/006-web-host`

### Tests for 단위 D ⚠️

- [X] T049 [P] [US1] H-04 테스트 `web/src/components/program/ProgramForm.test.tsx`: 일정이 있으면 유형 잠금, 지금 카테고리가 목록에 없으면 "이름 (숨김)", `guestVisibility`마다 "손님에게 보임"·"카테고리 숨김"·"예약 가능한 일정 없음", 빠진 항목은 칸마다 보이고 첫 칸으로 이동. 운영자 비공개와 정지 중에는 "공개하기"를 누를 수 없고 사유가 보인다. 주소 확인이 503이면 입력이 남는다(spec H-04, contracts/screens.md 2장)
- [X] T050 [P] [US1] H-06 테스트 `web/src/components/program/ScheduleForm.test.tsx`: 단회형은 회차 칸 하나, 과정형은 2개부터 더하고 뺀다. 소요 시간으로 끝 시각이 보인다. 복사하면 정원과 시각만 채워지고 날짜는 비어 있다(spec H-06)
- [X] T051 [P] [US1] 사진 순서 테스트 `web/src/components/image/ImagePicker.test.tsx`: 끌기와 키보드로 순서를 바꾸고 첫 번째에 "대표"가 보인다. 한 장만 받을 때는 순서 바꾸기가 없다(FR-001, research R8)
- [X] T052 [US1] Playwright `web/e2e/host-program.spec.ts`: 등록 → 빠진 항목 안내 → 주소와 사진 → 공개 → 과정형 일정 등록 → "손님에게 보임". 일정 복사, 정원 변경, 취소(사유), 탭 이동. 복제와 삭제, 막힌 삭제의 안내. 002 T046의 실제 서버 환경과 `sample` 주소를 쓰고, 005 T051의 승인된 호스트를 만드는 흐름을 함께 쓴다(quickstart 3장)

### Implementation for 단위 D

- [X] T053 [P] [US1] `packages/shared/src/status/labels.ts`에 프로그램(작성 중, 공개, 비공개, 운영자 비공개)과 일정(예정, 예약 마감, 종료, 취소)을 더한다. 유형(단회형, 과정형), 난이도(입문, 초급, 중급, 고급), 확정 방식(자동 확정, 호스트 승인)의 이름도 여기에만 두고 007과 008이 함께 쓴다. "삭제됨"은 008·011이 더한다. 색은 `web/src/components/display/programStatusTone.ts`에 두고 ui-design 2장 "프로그램과 일정 상태 색"을 따른다(001 FR-014)
- [X] T054 [P] [US1] 가격 표시 테스트를 `packages/shared/src/format/format.test.ts`에 먼저 더하고 `packages/shared/src/format/price.ts`를 만들어 `index.ts`에 내보낸다: 0원은 "무료", 그 밖은 `formatMoney`(FR-009)
- [X] T055 [US1] `web/src/components/image/ImagePicker.tsx`에 순서 바꾸기와 "대표" 표시를 더한다. 여러 장일 때만 보인다. 005의 프로필 사진과 001의 e2e 화면은 그대로 돌아야 한다. 화면 참고: ui-design 8장, 시안 H-04(T051)
- [X] T056 [P] [US1] 주소 검색 창 `web/src/components/program/AddressDialog.tsx`: 검색, 페이지, 고르기. 고르면 도로명주소가 채워지고 상세 주소로 초점을 옮긴다. 결과 없음과 503을 안내한다. 화면 참고: ui-design 8장 확인 창(contracts/screens.md 2장)
- [X] T057 [US1] H-03 `web/src/app/host/(center)/programs/page.tsx`: 005의 호스트 센터 메뉴에 "프로그램"을 더한다. 조건과 표시 항목은 spec H-03이고 공개 상태인데 일정이 0개면 "예약 가능한 일정 없음"을, `categoryHidden`이면 "카테고리 숨김"을 보인다. 복제, 삭제(확인 창), 막힌 삭제의 안내, 정지 중에 막는 버튼. 화면 참고: ui-design 8장 표, 시안 H-03(차이는 contracts/screens.md 3장)(T053, T054)
- [X] T058 [US1] H-04 `web/src/app/host/(center)/programs/new/page.tsx`, `programs/[id]/page.tsx`와 `web/src/components/program/ProgramForm.tsx`: 저장, 공개(저장하지 않은 입력이 있으면 저장한 뒤 공개), 비공개로 바꾸기, 손님에게 보이는지 표시("카테고리 숨김" 포함), 이탈 경고, 동시 수정 안내. 상세 주소 칸 아래에 층과 호수를 적으라고 안내한다. 1회 최대 인원은 상한이 없으므로 "수 고르기"가 아니라 숫자 입력 칸으로 둔다. 처음 저장하면 주소를 바꾼다. 화면 참고: ui-design 8·9장, 시안 H-04(T049, T055, T056)
- [X] T059 [US1] H-05 `web/src/app/host/(center)/programs/[id]/schedules/page.tsx`: 예정·지난·취소 탭을 주소에 담는다. 정원 변경, 취소(005의 `ReasonDialog`), 삭제, 행마다 복사. `started`와 `status`로 보일 동작을 정한다. 유형이나 소요 시간이 없으면 H-04로 안내한다. 예약 수와 손님 안내는 두지 않는다. 화면 참고: ui-design 8장 표, 시안 H-05(T053, T057)
- [X] T060 [US1] H-06 `web/src/app/host/(center)/programs/[id]/schedules/new/page.tsx`, `schedules/[scheduleId]/page.tsx`와 `web/src/components/program/ScheduleForm.tsx`: `copyFrom`이면 정원과 시각을 채운다. 시작했거나 취소된 일정의 주소는 H-05로 보낸다. 이탈 경고와 동시 수정 안내를 둔다. 화면 참고: ui-design 8장, 시안 H-06(T050, T059)

**Checkpoint**: T049~T052, T054가 통과한다. H-03~H-06을 문서, 시안과 비교했다([docs/ui/README.md](../../docs/ui/README.md)).

---

## Phase 7: User Story 1 · 단위 E — 관리자 콘솔과 탈퇴 안내 (Priority: P1)

**Goal**: 관리자 화면에 프로그램 수와 목록을 보이고, 막힌 탈퇴와 그만두기, 입점 승인 전 회원을 안내한다(005 FR-003, 003 FR-001, 시나리오 5).

**Independent Test**: 쓰는 카테고리는 A-14에서 삭제할 수 없고 숨길 때 영향 수가 보인다. 공개 프로그램이 있는 호스트가 탈퇴하면 이유와 할 일이 보인다.

**구현 브랜치**: `feat/006-admin-notices` (Phase 7과 8을 함께)

### Tests for 단위 E ⚠️

- [X] T061 [P] [US1] A-14 테스트 `web/src/app/admin/(console)/categories/page.test.tsx`: 숨김을 켜면 "공개 프로그램 N개가 손님에게 안 보이게 됩니다", 0개면 없음. 쓰는 프로그램이 있으면 삭제를 누를 수 없고 숨김만 할 수 있다고 알린다. `CATEGORY_IN_USE`면 알리고 다시 읽는다(003 FR-001, 003 시나리오 2)
- [X] T062 [P] [US1] E-02 테스트 `web/src/components/error/Forbidden.test.tsx`: 호스트 센터에서만 C-14로 가는 "입점 신청 상태 보기"가 보인다(시나리오 5)

### Implementation for 단위 E

- [X] T063 [US1] A-14 `web/src/app/admin/(console)/categories/page.tsx`: 쓰는 수, 숨김 경고, 막힌 삭제. 삭제가 늘 되는 것으로 되어 있는 003의 `web/e2e/admin-inline-edit.spec.ts`와 `mockApi.ts`를 함께 고친다. 화면 참고: ui-design 8장 표, 시안 A-14(T061)
- [X] T064 [P] [US1] A-06 `web/src/app/admin/(console)/hosts/page.tsx`에 공개 프로그램 수를, A-07 `hosts/[memberId]/page.tsx`에 프로그램 목록과 정지 확인 창의 "공개 프로그램 N개가 비공개로 바뀝니다"를 더한다. A-11로 가는 링크는 두지 않는다. 화면 참고: ui-design 8·9장, 시안 A-06·A-07(contracts/screens.md 3장)
- [X] T065 [P] [US1] `web/src/components/error/ErrorPanel.tsx`가 더할 링크를 받게 하고 `Forbidden.tsx`가 호스트 센터에서만 C-14 링크를 넘긴다. 화면 참고: 시안 E-02(T062, 005 contracts/screens.md 2장)
- [X] T066 [P] [US1] 웹의 막힌 이유 안내: C-18 `web/src/app/(customer)/me/edit/WithdrawDialog.tsx`와 H-09 `web/src/app/host/(center)/profile/ResignSection.tsx`에서 `PUBLIC_PROGRAM`이면 비공개로 바꾸라는 안내와 H-03 링크를 보인다. 화면 참고: ui-design 8장 확인 창
- [X] T067 [P] [US1] 앱 C-18의 탈퇴 확인 창(`mobile/src/components/member/`)에서 `MEMBER_WITHDRAWAL_BLOCKED`의 `PUBLIC_PROGRAM`이면 웹 호스트 센터에서 비공개로 바꾸라고 알린다. 화면 참고: ui-design 8장 확인 창

**Checkpoint**: T061과 T062가 통과하고 기존 e2e가 그대로 돈다. 바꾼 화면을 문서, 시안과 비교했다. 앱은 Android 실기기로 확인했다.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: 전체를 quickstart로 확인하고 문서를 맞춘다.

- [X] T068 [quickstart.md](quickstart.md) 2·3장의 모든 행이 테스트나 직접 확인에 있는지 대조하고, 빠진 것이 있으면 더한다. 4장의 행은 그 spec으로 넘긴다고 PR에 적는다
- [X] T069 `local` 서버로 처음부터 공개까지 직접 등록하며 단회형 10분, 과정형(회차 4개) 15분 안인지 잰다(SC-001). `juso`로 띄워 실제 주소 검색을 확인하고 서버 로그에 승인키가 없는지 본다. 다른 점이 있으면 `specs/006-program-schedule/quickstart.md`를 고친다
  - 2026-12-27 확인: 사람이 직접 등록해 단회형은 10분, 과정형(회차 4개)은 15분 안에 공개했다. 실제 주소 검색이 되고 서버 로그에 승인키가 없다

---

## Dependencies & Execution Order

### 단위별 PR

| 단위 | 브랜치 | 포함 | 시작 조건 |
|---|---|---|---|
| A 서버 프로그램 | `feat/006-server-program` | Phase 1~3 (T001~T026) | 005 단위 A 병합. T001과 T006은 승인키 필요 |
| B 서버 일정 | `feat/006-server-schedule` | Phase 4 (T027~T037) | 단위 A 병합 |
| C 서버 호스트·회원과 잇기 | `feat/006-server-integration` | Phase 5 (T038~T048) | 단위 B, 005 단위 B 병합 |
| D 호스트 센터 화면 | `feat/006-web-host` | Phase 6 (T049~T060) | 단위 B, 005 단위 D 병합 |
| E 관리자 콘솔과 탈퇴 안내 | `feat/006-admin-notices` | Phase 7~8 (T061~T069) | 단위 C와 D 병합. T067만 004 단위 D도 필요 |

- 단위 나누기는 2026-12-25에 사용자가 확인했다.
- 단위는 A → B → C → D → E 순서로 진행한다. C와 D는 서로 기대지 않아 함께 진행할 수 있다. 구현 브랜치는 이 문서가 develop에 병합된 뒤 만든다.
- 005 단위 C(A-06, A-07)와 004 단위 C(C-11), 002 단위 C(실제 서버 e2e)는 005 단위 D의 앞선 조건이라 따로 적지 않았다.
- 단위 C가 병합되기 전에는 정지와 탈퇴가 프로그램에 닿지 않는다. 그동안 운영에 배포하지 않는다.
- 승인키를 받기 전에는 T001과 T006을 뺀 나머지를 `sample`로 먼저 진행할 수 있다. 단위 A의 PR은 두 작업까지 끝낸 뒤 병합한다.

### Within Each Unit

- 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다. 작업 브랜치에서는 실패 상태의 `test` 커밋을 허용한다(git 규칙).
- Phase 1·2: T001 → T006. T002 → T005. T004 → T007 → T008 → T009.
- 단위 A: T019 → T020 → T021 → T022 → T023 → T024 → T025 → T026.
- 단위 A가 병합되고 단위 B가 병합되기 전에는 일정을 만드는 API가 없어, 유형과 소요 시간 규칙이 없어도 어긋난 데이터가 생기지 않는다.
- 단위 B: T032 → T033 → T034 → T035 → T036 → T037.
- 단위 C: T043 → T044 → T045 → T046 → T047 → T048.
- 단위 D: T053~T056을 먼저 하고 T057 → T058 → T059 → T060. T052는 화면이 모두 있어야 통과한다.
- 단위 E: 화면은 서로 기대지 않는다. T068과 T069는 마지막에 한다.

### Parallel Opportunities

- 단위 A의 테스트 T010~T018, 단위 B의 테스트 T027~T031, 단위 C의 테스트 T038~T042는 각각 함께 쓴다.
- 단위 D: T049~T051을 함께, T053, T054, T056을 함께 진행한다.
- 단위 E: T061과 T062를 함께, T064~T067을 함께 진행한다.

---

## Parallel Example: 단위 A

```text
Task: "저장과 공개 테스트 {test}program/ProgramApiTest.java"
Task: "주소 테스트 {test}program/ProgramAddressTest.java"
Task: "삭제와 복제 테스트 {test}program/ProgramDeleteCopyTest.java"
Task: "카테고리 테스트 {test}category/CategoryInUseTest.java"
```

---

## Implementation Strategy

### MVP First (단위 A)

1. Phase 1과 2로 주소 검색, 테이블, 손님에게 보이는 조건, 테스트 기반을 만든다.
2. 단위 A로 호스트가 프로그램을 만들어 공개하게 한다.
3. **STOP and VALIDATE**: T010~T018 통과를 확인한다.

손님에게 보이려면 일정이 있어야 하므로, 007이 쓸 수 있는 데이터는 단위 B까지 끝나야 갖춰진다.

### Incremental Delivery

단위마다 Checkpoint를 확인하고 PR을 하나씩 develop에 병합한다. 수용 시나리오 1의 손님 목록은 007에서, 예약이 있어야 하는 시나리오 3·4·8·10은 008에서 확인한다(quickstart 4장).

---

## Notes

- 업무 규칙을 구현한 곳에는 `// 006 FR-0xx: …` 근거 주석을 남긴다(CLAUDE.md 주석 규칙).
- 007~012가 붙을 곳은 서비스 메서드로만 남기고 인터페이스를 미리 만들지 않는다(contracts/program-api.md 6장).
- 구현하다 plan의 결정이 바뀌면 research와 plan을 먼저 고치고 사용자에게 보고한다.

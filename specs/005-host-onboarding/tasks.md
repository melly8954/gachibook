---

description: "005 호스트 입점·프로필 구현 작업 목록"
---

# Tasks: 호스트 입점·프로필

**Input**: `specs/005-host-onboarding/`의 설계 문서

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: constitution IV에 따라 상태 전이, 활동명 중복, 동시 처리, 권한, 탈퇴 삭제는 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다.
화면 테스트는 quickstart 2장의 핵심 흐름만 둔다.

**Organization**: spec의 사용자 시나리오는 US1(호스트 입점 신청과 운영자 심사) 하나다. 범위가 커서 네 단위로 나누고, 단위마다 구현 브랜치와 PR 하나를 둔다([docs/git-convention.md](../../docs/git-convention.md) 브랜치 규칙).
단위와 순서는 아래 "Dependencies"에 있다.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 다른 파일을 다루고 끝나지 않은 작업에 기대지 않아 함께 진행할 수 있다
- **[US1]**: spec의 User Story 1
- 서버 Java 패키지는 `server/src/main/java/com/gachibook/`(아래에서 `{main}`), 서버 테스트는 `server/src/test/java/com/gachibook/`(아래에서 `{test}`)로 줄여 쓴다.
- 마이그레이션 파일의 `V<다음>`은 구현할 때 develop의 다음 번호다.
- 004가 만드는 파일의 이름은 [004 tasks](../004-member-account/tasks.md)를 따랐다. 구현된 이름이 다르면 그 코드를 따른다.

---

## Phase 1: Setup

**Purpose**: 오류 코드를 더한다. 새 의존성과 환경 변수는 없다.

**구현 브랜치**: `feat/005-server-onboarding` (Phase 1~3을 함께. 004 단위 B가 develop에 병합된 뒤 시작한다)

- [X] T001 `{main}common/response/ErrorCode.java`에 `HOST_NAME_TAKEN`(422)을 손님·호스트용 해요체 문구로 더한다. 관리자용 문구 칸도 채운다. `HOST_RESIGN_BLOCKED`는 단위 B가 더한다(contracts/host-api.md 4장)

---

## Phase 2: Foundational (모든 단위가 기대는 부품)

**Purpose**: 호스트와 심사 테이블, 입력값, 활동명 등록, 테스트 기반을 만든다.

- [X] T002 마이그레이션 `server/src/main/resources/db/migration/V<다음>__host.sql`: data-model 1~4장의 `host`, `host_review`, `host_name`을 만든다. 열은 문서 그대로다: `kind` `varchar(10)`(`INDIVIDUAL`, `BUSINESS`), `activity_name` `varchar(30) COLLATE "C"`, `intro` `varchar(1000)`, `phone` `varchar(11)`, `business_name` `varchar(100)`, `business_number` `char(10)`, `host.member_id` "겹칠 수 없다", `host.status` `varchar(10)`(`ACTIVE`, `SUSPENDED`, `RESIGNED`), `type` `varchar(12)`(`ONBOARDING`, `NAME_CHANGE`), `host_review.status` `varchar(10)`(`PENDING`, `APPROVED`, `REJECTED`), `reject_reason` `varchar(500)`, `name_key` `varchar(60)` 기본 키. 구분과 사업자 정보, 상태와 처리 열, 종류와 1장의 열이 맞는지 CHECK로 막고, `status = 'PENDING'`인 행은 `member_id`마다 하나인 부분 유일 인덱스를 둔다. `member_id`는 `member`, `reviewed_by`는 `operator_account`, `profile_image_id`는 `stored_image`의 외래 키다. PostgreSQL은 외래 키로 가리키는 테이블을 함께 비우지 않으면 `truncate`를 거절하므로, 같은 커밋에서 `{test}support/MemberApiTestBase.java`의 `truncate` 목록에 `host`, `host_review`, `host_name`을, `OperatorApiTestBase.java`의 목록에 `host_review`를 더한다
- [X] T003 [P] 입력값 테스트 `{test}host/profile/HostInputTest.java`를 먼저 쓰고 `{main}host/profile/HostPhone.java`, `BusinessNumber.java`, `ActivityName.java`를 만든다. 연락처는 하이픈과 공백을 빼고 "`0`으로 시작하는 9~11자리", 사업자등록번호는 하이픈을 빼고 "숫자 10자리". 활동명은 "1~30자"이고, 보이는 값은 NFC·앞뒤 공백 제거·이어진 공백 하나로, 비교용 값은 공백을 모두 빼고 소문자로 만든다. "흙과 손"·"흙과손"·"흙 과 손"의 비교용 값이 같고, 풀어 쓴 한글(NFD)도 같다. 소문자로 바꾸면 길어지는 `İ` 30자의 비교용 값도 60자를 넘지 않는다(research R3, R10)
- [X] T004 엔티티와 저장소 `{main}host/profile/Host.java`, `HostStatus.java`, `HostKind.java`, `HostInfo.java`(data-model 1장의 열 묶음), `HostRepository.java`, `{main}host/review/HostReview.java`, `ReviewType.java`, `ReviewStatus.java`, `HostReviewRepository.java`. `Host`와 `HostReview`는 `MutableEntity`를 상속한다. 개인으로 저장하면 상호와 사업자등록번호를 비운다(T002, T003)
- [X] T005 활동명 등록 `{main}host/review/ActivityNameRegistry.java`와 엔티티·저장소: 등록과 풀기. 새 이름을 먼저 등록하고 옛 이름을 나중에 지운다. 이미 자기 것이면 그대로 두고, 남의 것이면(유일 제약 위반 포함, `ConstraintViolations`) 422 `HOST_NAME_TAKEN`이다. 이름이 같은지는 모두 비교용 값으로 본다(T004, research R3)
- [X] T006 테스트 기반 `{test}support/HostApiTestBase.java`: 004의 `MemberApiTestBase` 위에 승인된 호스트와 역할별로 로그인한 운영자를 만드는 도우미를 둔다. 호스트 관련 테이블은 T002에서 고친 `MemberApiTestBase`가 비우므로 따로 비우지 않고, 운영자 관련 테이블만 `host_review`와 함께 한 `truncate`로 비운다(T002, T004, plan "이미 있는 코드와 맞추기")

**Checkpoint**: T003과 기존 서버 테스트가 모두 통과하고 서버가 `local`로 뜬다.

---

## Phase 3: User Story 1 · 단위 A — 서버 입점 신청과 심사 (Priority: P2) 🎯 MVP

**Goal**: 회원이 입점을 신청하고 운영자가 승인하거나 반려한다. 승인되면 호스트 API를 쓸 수 있다(FR-001, FR-002, FR-004, SC-001).

**Independent Test**: 신청 → 승인 → 같은 로그인으로 `GET /api/host/me`가 200이다. 반려하면 사유가 보이고 바로 다시 신청된다.

**구현 브랜치**: `feat/005-server-onboarding`

### Tests for 단위 A (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T007 [P] [US1] 신청 테스트 `{test}host/review/HostApplicationApiTest.java`: 신청하면 201 `PENDING`, 승인 전에는 `GET /api/host/me`가 403. 사업자인데 상호 없음, 번호 9자리, 짧은 연락처, 31자 활동명, 1,001자 소개는 400 `VALIDATION_FAILED`(`field` 확인). 하이픈은 빼고 저장하고, 개인이면 사업자 정보를 저장하지 않는다. `NONE`, `PENDING`, `REJECTED`, `APPROVED`의 응답 모양이 contracts/host-api.md 1장과 같다. 심사 중이거나 승인된 회원의 신청은 409 `ALREADY_PROCESSED`(FR-001, FR-004, research R2)
- [X] T008 [P] [US1] 심사 테스트 `{test}host/review/HostReviewApiTest.java`: 승인하면 다시 로그인하지 않아도 `GET /api/host/me`가 200이고 `GET /api/me`의 `host`가 참. 반려하면 사유와 이전 내용이 보이고 여러 번 다시 신청된다. 사유가 없거나 501자면 400. 이미 처리한 심사는 409 `ALREADY_PROCESSED`와 `currentStatus`, 옛 `version`은 409 `CONFLICT_MODIFIED`. 처리 API의 `data`는 `null`이다(FR-002, 수용 시나리오 2·3)
- [X] T009 [P] [US1] 심사 목록 테스트 `{test}host/review/HostReviewListTest.java`: 상태를 생략하면 심사 중만 오래된 순, `ALL`이면 전체. 종류, 활동명(띄어쓰기와 대소문자를 무시하고 지금 이름과 요청한 이름 모두에서), 기간의 양 끝 날짜로 거른다. 페이지와 정렬은 001 api-common 3장. 대기 건수가 처리한 만큼 준다(spec A-04, research R11)
- [X] T010 [P] [US1] 활동명 중복 테스트 `{test}host/review/ActivityNameTest.java`: 활동 중·심사 중인 이름과 띄어쓰기·대소문자만 다른 이름은 422 `HOST_NAME_TAKEN`. 정지·그만둔 호스트의 이름은 상태를 직접 저장해 확인한다. 반려된 이름은 다른 회원이 쓸 수 있다. 같은 이름으로 다시 입점해 승인된 뒤에도 다른 회원은 `HOST_NAME_TAKEN`이다(FR-001, research R3)
- [X] T011 [P] [US1] 동시 처리 테스트 `{test}host/review/HostReviewConcurrencyTest.java`: 같은 회원의 동시 신청은 하나만 201이고 다른 하나는 409. 두 회원이 같은 이름을 동시에 신청하면 하나만 성공. 승인과 반려를 동시에 하면 하나만 성공. 신청과 탈퇴를 동시에 해도 탈퇴한 회원의 심사 중 요청이 남지 않는다. 순서는 `ConcurrentRequests`로 고정한다(001 FR-022, research R5)
- [X] T012 [P] [US1] 권한 테스트 `{test}host/HostAccessTest.java`: 단위 A의 관리자 API 전부에 회원과 로그인 안 한 요청은 401, 콘텐츠 담당은 403. `/api/host/me`는 호스트가 아닌 회원과 그만둔 호스트에게 403, 정지된 호스트에게 200. 신청 API는 로그인하지 않으면 401. 단위 B가 API를 더할 때마다 이 테스트의 목록에 더한다(SC-001, 수용 시나리오 4)
- [X] T013 [P] [US1] 탈퇴와 심사 테스트 `{test}host/review/HostReviewWithdrawalTest.java`: 심사 중인 회원이 탈퇴하면 목록과 건수에서 사라지고 상세와 승인은 404이며, 그 이름을 다른 회원이 쓸 수 있다. 철회해도 되살아나지 않고 다시 신청할 수 있다. 7일이 지나 개인정보를 지우면 `host`, `host_review`, `host_name`에 그 회원의 행이 없다. 004 `{test}member/withdrawal/MemberPurgeJobTest.java`의 "모든 테이블" 확인에도 호스트 데이터를 더한다(FR-002, FR-008, 004 SC-001)

### Implementation for 단위 A

- [X] T014 [US1] 회원 행 잠금과 상태 확인을 `{main}host/profile/HostLock.java`에 모은다: `member`를 잠그고 → `host_review` → `host` → `host_name` 순서로 다시 읽는다. 신청처럼 회원이 부르는 처리는 회원이 `ACTIVE`인지도 확인한다(research R5)
- [X] T015 [US1] `{main}host/review/HostApplicationService.java`와 `HostApplicationController.java`에 `GET`·`POST /api/me/host-application`을 만든다. 상태는 research R2의 표 순서대로 계산하고 저장하지 않는다(T005, T014, T007)
- [X] T016 [US1] `{main}host/review/HostReviewService.java`: 입점 신청의 승인과 반려. 승인은 `host`를 만들거나 되돌리고 `approved_at`을 적으며 이전 활동명을 푼다. 상태를 먼저 보고 그다음 `version`을 본다. 반려 사유는 "1~500자". 운영자 ID를 인자로 받고 메서드 하나가 트랜잭션 하나다(T008, T010, research R3, R4)
- [X] T017 [US1] 목록 조회 `{main}host/review/HostReviewQuery.java`(QueryDSL)와 `{main}host/review/AdminHostReviewController.java`에 목록, 대기 건수, 상세, 승인, 반려 5개를 만들고 `@BackofficeOnly`를 단다. 입점 신청 상세에는 다시 입점 표시(`returning`)를 넣는다(T009, contracts/host-api.md 3장)
- [X] T018 [US1] 004의 `{main}member/account/MemberAccountStatusReader.java`가 회원과 `host`를 한 번에 읽어 `ACTIVE`·`SUSPENDED`면 `HOST` 역할을 더하게 한다. `{main}member/account/MyInfoController.java`와 `MyInfoService.java`의 내 정보 응답에 `host`를 더하고 004의 테스트를 맞춘다(research R5, R12)
- [X] T019 [US1] `{main}host/profile/HostCenterController.java`에 `GET /api/host/me`(`activityName`, `status`)를 만든다. `suspension`은 단위 B가 더한다(T018)
- [X] T020 [US1] `{main}member/withdrawal/WithdrawalService.java`의 탈퇴에 심사 중인 요청 취소를, `{main}member/withdrawal/MemberPurgeService.java`에 호스트 데이터 삭제를 더한다. 처리는 `{main}host/profile/HostMemberCleanup.java`에 두고 같은 트랜잭션에서 부른다(T013, research R4, data-model 7장)
- [X] T021 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만든다

**Checkpoint**: T007~T013과 기존 서버 테스트가 모두 통과한다. 006이 승인된 호스트 위에서 시작할 수 있다.

---

## Phase 4: User Story 1 · 단위 B — 서버 호스트 관리 (Priority: P2)

**Goal**: 호스트가 프로필과 활동명을 관리하고 그만둔다. 운영자가 호스트를 조회하고 정지·해제한다(FR-003, FR-005, FR-006, FR-008).

**Independent Test**: 활동명 변경을 요청해 승인하면 바뀐다. 정지하면 사유가 `GET /api/host/me`에 보이고 그만둘 수 없다. 해제하고 그만두면 호스트 API가 403이고, 다시 입점해 승인되면 이전 프로필이 그대로다.

**구현 브랜치**: `feat/005-server-host`

### Tests for 단위 B (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T022 [P] [US1] 프로필 테스트 `{test}host/profile/HostProfileApiTest.java`: 저장, 옛 `version`은 409 `CONFLICT_MODIFIED`, `activityName`을 넣어도 그대로. 남이 올린 사진과 `PROGRAM` 용도 사진은 400(`profileImageId`), 자기 사진 붙이기와 빼기는 반영. CSRF 헤더가 없으면 403 `CSRF_INVALID`(FR-005)
- [X] T023 [P] [US1] 활동명 변경 테스트 `{test}host/review/NameChangeApiTest.java`: 승인 전에는 기존 이름, 승인 뒤 새 이름과 변경 이력. 승인되면 바꾸기 전 이름을 다른 회원이 쓸 수 있다. 다시 요청하면 목록에 마지막 요청 하나만 남고 이전 요청의 이름이 풀린다. 반려하면 사유가 보인다. 지금과 똑같은 이름은 400, 띄어쓰기만 바꾼 요청은 받는다. 그것을 승인하거나 반려한 뒤에도 다른 회원은 `HOST_NAME_TAKEN`. 운영자가 읽은 뒤 다시 요청된 심사를 옛 `version`으로 승인하면 409. 심사 중인 이름을 두 회원이 서로 맞바꿔 동시에 요청해도 500이 없다. 탈퇴하면 변경 요청도 취소된다(FR-006, research R3, R4)
- [X] T024 [P] [US1] 정지 테스트 `{test}host/suspension/HostSuspensionApiTest.java`: 정지, 해제, 이력 두 줄(시각, 운영자, 정지는 사유). 사유 없는 정지는 400. 이미 정지했거나 그만둔 호스트는 409와 `currentStatus`. 호스트가 프로필을 고친 직후에도 정지된다. 정지 중 프로필 수정, 활동명 변경 요청, `POST /api/host/images`는 된다. 탈퇴 유예 중에도 정지되고 철회하면 정지 그대로다. 유예 중인 호스트도 목록에 보인다(FR-003, research R5, R6)
- [X] T025 [P] [US1] 그만두기 테스트 `{test}host/resignation/HostResignationApiTest.java`: 정지 중에는 조회와 요청 모두 `SUSPENDED`이고 요청은 422 `HOST_RESIGN_BLOCKED`. 그만두면 호스트 API는 403, `GET /api/me`는 200, 심사 중인 변경 요청과 그 이름이 없어진다. 다시 신청하는 양식에 이전 프로필이 있고, 승인되면 사진까지 그대로이며 승인일이 새로 적힌다. 다시 입점해 반려되면 `REJECTED`와 신청했던 내용이 보인다. 정지와 그만두기를 동시에 하면 하나만 처리된다(FR-008, 수용 시나리오 7)
- [X] T026 [P] [US1] 호스트 목록과 상세 테스트 `{test}host/suspension/AdminHostApiTest.java`: 상태, 활동명, 회원 이름, 승인 기간으로 거르고 활동명 가나다순. 목록의 연락처는 `010-****-5678`, `02-****-4567` 모양이고 상세는 원본이다. 상세에 정지 이력과 활동명 변경 이력(다시 입점하며 바꾼 이름 포함)이 최신순으로 있다. 삭제 예정 시각이 지난 회원의 호스트는 목록에 없고 404(spec A-06, A-07, 011 FR-004)
- [X] T027 [P] [US1] 사진 정리 테스트 `{test}host/profile/ProfileImageCleanupTest.java`: 바꾼 사진과 저장하지 않은 사진은 24시간 직전에는 남고 직후에 행과 파일이 지워진다. 쓰는 사진과 `PROGRAM` 사진은 남는다. 두 장 중 한 장의 파일 삭제가 실패해도 다른 한 장은 지워지고, 실패한 것은 다음 번에 지워진다. 붙이기와 동시에 돌아도 붙은 사진의 파일이 없는 경우는 없다. 개인정보가 지워진 회원의 사진은 24시간을 기다리지 않는다(research R9)

### Implementation for 단위 B

- [X] T028 [US1] 마이그레이션 `server/src/main/resources/db/migration/V<다음>__host_suspension.sql`: `host_suspension`(`action` `varchar(10)`은 `SUSPENDED`·`RELEASED`, `reason` `varchar(500)`은 "정지면 1~500자, 해제면 비어 있음"을 CHECK로, `operator_id`는 `operator_account`의 외래 키)과 `stored_image.delete_requested_at`(data-model 5·6장). `{main}image/StoredImage.java`에 지울 표시를 더한다. T002와 같은 이유로 `{test}support/MemberApiTestBase.java`, `OperatorApiTestBase.java`, `HostApiTestBase.java`의 `truncate` 목록에 `host_suspension`을 더한다
- [X] T029 [US1] `{main}common/response/ErrorCode.java`에 `HOST_RESIGN_BLOCKED`(422)를 더한다
- [X] T030 [P] [US1] `{main}common/storage/FileStorage.java`에 `delete(key)`를 더하고 `LocalFileStorage.java`에 구현한다. 없는 파일을 지워도 성공이다. 테스트는 `{test}common/storage/LocalFileStorageTest.java`에 둔다(constitution V)
- [X] T031 [US1] `{main}host/profile/HostProfileService.java`와 `HostProfileController.java`에 `GET`·`PUT /api/host/profile`을 만든다. 사진은 공유 잠금으로 읽어 용도와 올린 회원을 확인한다(T022, T028, research R9)
- [X] T032 [US1] 활동명 변경 요청 `{main}host/review/NameChangeService.java`와 `PUT /api/host/activity-name-request`를 만들고, `HostReviewService.java`의 승인·반려와 관리자 상세에 `NAME_CHANGE`를 더한다. 심사 중이면 같은 행의 이름과 요청 시각을 바꾼다. 프로필 응답에 `nameRequest`를 넣는다(T031, T023, research R4)
- [X] T033 [US1] 정지와 해제 `{main}host/suspension/HostSuspension.java`, `HostSuspensionRepository.java`, `HostSuspensionService.java`. `version`은 받지 않는다. `GET /api/host/me`에 `suspension`을 더하고 사유는 마지막 정지 행에서 읽는다. `{main}host/profile/HostMemberCleanup.java`의 삭제에 `host_suspension`을 더한다. 006이 프로그램 비공개를 더할 수 있게 메서드 하나로 끝내되 인터페이스는 만들지 않는다(T024, T028, research R5, R7)
- [X] T034 [P] [US1] 연락처 가림 `{main}common/privacy/PhoneMask.java`와 `{test}common/privacy/PhoneMaskTest.java`: 앞 번호와 끝 4자리만 남긴다. `02`는 두 자리, 그 밖은 세 자리를 앞 번호로 본다(research R11)
- [X] T035 [US1] `{main}host/suspension/HostAdminQuery.java`(QueryDSL)와 `AdminHostController.java`에 목록, 상세, 정지, 해제 4개를 만들고 `@BackofficeOnly`를 단다. 공개 프로그램 수와 프로그램 목록은 만들지 않는다(006)(T026, T033, T034)
- [X] T036 [US1] 그만두기 `{main}host/resignation/HostResignationService.java`, `HostResignationController.java`, `ResignBlockReason.java`. 이유는 `SUSPENDED`만 두고 006과 008이 더한다(T025, T029, T032, research R8)
- [X] T037 [US1] 사진 정리 `{main}host/profile/ProfileImageCleanup.java`와 `ProfileImageCleanupJob.java`: 1시간마다 ShedLock으로 한 번만 돌고, 사진 한 장마다 트랜잭션 하나로 잠금 → 붙은 곳 재확인 → 행 삭제 → 파일 삭제 순서로 처리한다. `HostMemberCleanup.java`의 삭제에 그 회원이 올린 `PROFILE` 사진의 지울 표시를 더한다(T027, T030, T031, T033, research R9)
- [X] T038 [US1] `{test}host/HostAccessTest.java`에 단위 B의 API를 모두 더하고, `{test}member/withdrawal/MemberPurgeJobTest.java`의 호스트 데이터에 정지 이력과 프로필 사진을 더한다(SC-001, 004 SC-001)
- [X] T039 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만든다. 관리자와 호스트 API가 contracts/host-api.md의 17개와 같은지 확인한다

**Checkpoint**: T022~T027과 기존 서버 테스트가 모두 통과한다. quickstart 1장의 모든 행이 통과한다.

---

## Phase 5: User Story 1 · 단위 C — 관리자 콘솔 화면 (Priority: P2)

**Goal**: 운영자가 A-04~A-07에서 심사하고 호스트를 정지·해제한다(FR-002, FR-003, FR-006).

**Independent Test**: 운영 담당으로 로그인해 심사 대기 건수를 보고, 신청을 승인·반려하고, 호스트를 정지했다가 해제한다. 콘텐츠 담당에게는 메뉴가 없다.

**구현 브랜치**: `feat/005-web-admin`

### Tests for 단위 C ⚠️

- [X] T040 [P] [US1] 메뉴 건수 테스트 `web/src/components/admin/HostReviewCount.test.tsx`: 처리한 뒤와 화면을 옮길 때 다시 읽는다. 0이면 숫자가 없다. 백오피스 묶음이 없는 운영자는 건수를 부르지 않는다(FR-002)
- [X] T041 [P] [US1] 심사 목록 조건 테스트 `web/src/app/admin/(console)/host-reviews/page.test.tsx`: 주소에 상태가 없으면 "상태: 심사 중"이 적용 중으로 보이고, 해제하면 `status=ALL`, 전체 초기화는 처음 모습이다(contracts/screens.md 2장, 001 FR-019)

### Implementation for 단위 C

- [X] T042 [US1] 상태 이름을 `packages/shared/src/status/labels.ts`에 더한다: 심사(심사 중, 승인, 반려)와 호스트(활동 중, 활동 정지, 그만둠). 색은 `web/src/components/display/hostStatusTone.ts`에 두고 ui-design 2장 "입점 상태 색"을 따른다(001 FR-014)
- [X] T043 [P] [US1] 지역 번호 표시 테스트를 `packages/shared/src/format/phone.test.ts`에 먼저 더하고 `phone.ts`를 고친다: `021234567`은 `02-123-4567`, `0212345678`은 `02-1234-5678`, `0311234567`은 `031-123-4567`, `07012345678`은 `070-1234-5678`. 004의 휴대폰 표시는 그대로다(research R10)
- [X] T044 [US1] 메뉴 옆 숫자를 `web/src/components/layout/ManageFrame.tsx`의 메뉴 항목에 더하고, `web/src/components/admin/HostReviewCount.tsx`를 만들어 `AdminMenu.tsx`의 백오피스에 "입점 신청"과 "호스트"를 더한다. 화면 참고: ui-design 6장, 시안 A-04(T040)
- [X] T045 [P] [US1] 사유 입력 창 `web/src/components/feedback/ReasonDialog.tsx`: 001의 확인 창에 사유 칸(필수, 500자)을 더한다. 대상과 결과를 알리고 처리 버튼은 처리 이름의 위험 버튼이다. 화면 참고: ui-design 8장 확인 창
- [X] T046 [US1] A-04 `web/src/app/admin/(console)/host-reviews/page.tsx`: 조건과 표시 항목은 spec A-04, 활동명 변경은 "현재 → 요청". 화면 참고: ui-design 8장 표, 시안 A-04(차이는 contracts/screens.md 3장)(T041, T042, T044)
- [X] T047 [US1] A-05 `web/src/app/admin/(console)/host-reviews/[id]/page.tsx`: 신청 내용, 다시 입점 표시, 활동명 변경 이력, 승인, 반려. 처리한 뒤 상세와 대기 건수를 다시 읽는다. `CONFLICT_MODIFIED`와 `ALREADY_PROCESSED`는 contracts/screens.md 2장대로 한다. 화면 참고: ui-design 8·9장, 시안 A-05(T043, T045, T046)
- [X] T048 [P] [US1] A-06 `web/src/app/admin/(console)/hosts/page.tsx`: 조건과 표시 항목은 spec A-06. 공개 프로그램 수는 두지 않는다. 화면 참고: ui-design 8장 표, 시안 A-06(T042, T044)
- [X] T049 [US1] A-07 `web/src/app/admin/(console)/hosts/[memberId]/page.tsx`: 프로필, 정지·해제 이력, 활동명 변경 이력, 정지(사유), 해제. 프로그램 목록과 회원 상세 링크는 두지 않는다. 화면 참고: ui-design 8·9장, 시안 A-07(T043, T045, T048)

**Checkpoint**: T040, T041, T043이 통과한다. A-04~A-07을 문서, 시안과 비교했다([docs/ui/README.md](../../docs/ui/README.md)).

---

## Phase 6: User Story 1 · 단위 D — 손님 웹과 호스트 센터 화면 (Priority: P2)

**Goal**: 회원이 C-14에서 신청하고, 호스트가 H-01로 들어와 H-02와 H-09를 쓴다(FR-004~FR-008).

**Independent Test**: Playwright로 신청 → 반려 → 다시 신청 → 승인 → 호스트 센터가 실제 서버에서 통과한다.

**구현 브랜치**: `feat/005-web-host` (Phase 6과 7을 함께)

### Tests for 단위 D ⚠️

- [X] T050 [P] [US1] C-14 테스트 `web/src/app/(customer)/me/host-application/HostApplication.test.tsx`: 여섯 상태의 모습, 사업자를 고를 때만 상호와 사업자등록번호 칸, 반려와 그만둠의 채워진 양식, `HOST_NAME_TAKEN`은 활동명 칸 아래, `ALREADY_PROCESSED`면 상태를 다시 읽음(spec C-14)
- [X] T051 [US1] Playwright `web/e2e/host-onboarding.spec.ts`: C-14 신청 → A-04 → A-05 반려 → 다시 신청 → 승인 → 호스트 센터. H-01에서 호스트는 `next`로, 호스트가 아닌 회원은 C-14로. 호스트가 아닌 회원이 로그인한 채 `/host`를 열면 E-02. 정지 → H-02와 H-09에 정지 안내 → 해제. 002 T046과 004 T053의 실제 서버 환경을 쓰고 테스트마다 다른 이메일과 활동명을 쓴다(quickstart 2장)

### Implementation for 단위 D

- [X] T052 [US1] 호스트 센터의 뼈대를 `web/src/app/host/(center)/layout.tsx`로 옮긴다. `web/src/app/host/`의 첫 화면, `[...rest]`, `not-found.tsx`, `error.tsx`와 001의 e2e 화면도 함께 옮겨 E-01이 메뉴 안에 보이게 한다. 상단 바에 활동명을, 본문 맨 위에 정지 안내 `web/src/components/host/SuspensionNotice.tsx`(사유와 할 수 있는 일)를 둔다. 메뉴에 "호스트 프로필"을 더한다. `GET /api/host/me`가 403이면(호스트가 아닌 회원, 그만둔 호스트) 본문 대신 E-02를 보인다. `/host`를 여는 001의 e2e를 로그인 확인에 맞춘다. 화면 참고: ui-design 6장, 시안 H-02(contracts/screens.md 1·2장)
- [X] T053 [US1] H-01 `web/src/app/host/login/page.tsx`: 004 C-07의 양식과 탈퇴 철회 창을 `web/src/app/(customer)/login/page.tsx`에서 `web/src/components/member/LoginForm.tsx`로 빼서 함께 쓴다. 지금은 `web/src/lib/member/useEnter.ts`와 `web/src/components/member/GuestOnly.tsx`가 손님 웹의 주소로만 보내므로, 보낼 곳을 화면이 정할 수 있게 고친다. C-07의 동작은 그대로이고 004의 웹 테스트가 통과한다. "로그인 유지", 재설정 링크, 연속 실패, 탈퇴 철회도 같다. 성공했거나 이미 로그인했으면 `GET /api/me`의 `host`로 `next`·`/host` 또는 C-14로 보낸다. 화면 참고: ui-design 8·9장, 시안 H-01(T052)
- [X] T054 [P] [US1] H-02 `web/src/app/host/(center)/page.tsx`: 요약 영역의 자리만 둔다. 화면 참고: 시안 H-02(처리할 예약과 최근 공지는 만들지 않는다)(FR-007, T052)
- [X] T055 [US1] C-14 `web/src/app/(customer)/me/host-application/page.tsx`, `HostApplicationForm.tsx`: 상태별 모습, 연락처가 확정 예약 손님에게 보인다는 안내, 이탈 경고. 휴대폰 폭에서는 주 버튼을 화면 아래에 고정한다. 호스트 정보 칸은 `web/src/components/host/HostInfoFields.tsx`로 만들어 H-09와 함께 쓴다. 화면 참고: ui-design 2·5·6·8·9장, 시안 C-14·C-14s·C-14a·CW-14·CW-14s·CW-14a(T050)
- [X] T056 [US1] H-09 `web/src/app/host/(center)/profile/page.tsx`, `NameChangeForm.tsx`: 프로필 저장(동시 수정 안내), `ImagePicker`(`PROFILE`, 1장), 활동명 변경 요청과 심사 중·반려 표시. 알림 설정은 두지 않는다(009). 화면 참고: ui-design 6·8장, 시안 H-09(T052, T055)
- [X] T057 [US1] H-09의 그만두기 `web/src/app/host/(center)/profile/ResignSection.tsx`: 막는 이유를 보이고 버튼을 막는다. 확인 창에 보관되는 것과 다시 입점하는 방법을 알린다. 성공하면 C-14로 보낸다. 화면 참고: ui-design 8장 확인 창, 시안 H-09(T056, research R8)
- [X] T058 [P] [US1] 웹 C-11 `web/src/app/(customer)/me/page.tsx`에 `host`가 참이면 "호스트 센터", 아니면 "호스트 입점 신청" 줄을 더한다. 화면 참고: 시안 CW-11·CW-11h(contracts/screens.md 2장)
- [X] T059 [P] [US1] 앱 C-11 `mobile/src/app/(tabs)/me.tsx`에 웹의 C-14를 휴대폰 브라우저로 여는 줄을 더한다. 호스트이면 호스트 센터는 PC 웹에서 쓸 수 있다고 알린다. 004 단위 D가 병합된 뒤에 한다. 화면 참고: 시안 C-11(research R13)

**Checkpoint**: T050과 T051이 통과한다. C-14는 라이트·다크, 휴대폰 폭과 넓은 화면으로, H-01·H-02·H-09는 라이트로 문서, 시안과 비교했다.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: 전체를 quickstart로 확인하고 문서를 맞춘다.

- [X] T060 [quickstart.md](quickstart.md) 1·2장의 모든 행이 테스트나 직접 확인에 있는지 대조하고, 빠진 것이 있으면 더한다. 앱의 안내는 Android 실기기로 본다. 3장의 행은 그 spec으로 넘긴다고 PR에 적는다
- [X] T061 `local` 서버로 신청부터 그만두고 다시 입점하기까지 해 보며 서버 로그에 연락처와 사업자 정보가 없는지 확인하고, 다른 점이 있으면 `specs/005-host-onboarding/quickstart.md`를 고친다(plan Constraints)

---

## Dependencies & Execution Order

### 단위별 PR

| 단위 | 브랜치 | 포함 | 시작 조건 |
|---|---|---|---|
| A 서버 입점 신청과 심사 | `feat/005-server-onboarding` | Phase 1~3 (T001~T021) | 004 단위 B 병합 |
| B 서버 호스트 관리 | `feat/005-server-host` | Phase 4 (T022~T039) | 단위 A 병합 |
| C 관리자 콘솔 화면 | `feat/005-web-admin` | Phase 5 (T040~T049) | 단위 B, 002 단위 C, 004 단위 C 병합 |
| D 손님 웹과 호스트 센터 화면 | `feat/005-web-host` | Phase 6~7 (T050~T061) | 단위 C 병합. T059만 004 단위 D도 필요 |

- 단위 나누기는 2026-12-25에 사용자가 확인했다.
- 단위는 A → B → C → D 순서로 진행한다. 구현 브랜치는 이 문서가 develop에 병합된 뒤 만든다.
- 단위 C가 004 단위 C를 기다리는 것은 연락처 표시 함수(004 T052)를 함께 쓰기 때문이다.
- 012가 끝나기 전에는 관리 기능을 운영에 배포하지 않는다(012 Assumptions).

### Within Each Unit

- 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다. 작업 브랜치에서는 실패 상태의 `test` 커밋을 허용한다(git 규칙).
- Phase 2: T002 → T004 → T005, T006. T003은 T004보다 먼저 끝낸다.
- 단위 A: T014 → T015 → T016 → T017 → T018 → T019 → T020 → T021.
- 단위 B: T028 → T029 → T031 → T032 → T033 → T035 → T036 → T037 → T038 → T039. T030은 T037 전에, T034는 T035 전에 끝낸다.
- 단위 C: T042와 T044를 먼저 하고 화면을 만든다.
- 단위 D: T052를 먼저 한다. T051은 화면이 모두 있어야 통과한다.

### Parallel Opportunities

- 단위 A의 테스트 T007~T013, 단위 B의 테스트 T022~T027은 각각 함께 쓴다.
- 단위 B: T030과 T034는 다른 작업과 함께 진행한다.
- 단위 C: T043과 T045를 함께, T044 뒤에 T046과 T048을 함께 진행한다.
- 단위 D: T054, T058, T059는 함께 진행할 수 있다(T054는 T052 뒤).

---

## Parallel Example: 단위 A

```text
Task: "신청 테스트 {test}host/review/HostApplicationApiTest.java"
Task: "심사 목록 테스트 {test}host/review/HostReviewListTest.java"
Task: "활동명 중복 테스트 {test}host/review/ActivityNameTest.java"
Task: "권한 테스트 {test}host/HostAccessTest.java"
```

---

## Implementation Strategy

### MVP First (단위 A)

1. Phase 1과 2로 테이블, 입력값, 활동명 등록, 테스트 기반을 만든다.
2. 단위 A로 회원이 신청하고 운영자가 승인하면 호스트가 되게 한다. 006의 서버 작업이 여기에 기댄다.
3. **STOP and VALIDATE**: T007~T013 통과를 확인한다.

### Incremental Delivery

단위마다 Checkpoint를 확인하고 PR을 하나씩 develop에 병합한다. 정지할 때 프로그램을 비공개로 바꾸는 일과 그만두기의 나머지 조건은 006과 008이 더하므로, SC-002는 그때 확인한다(quickstart 3장).

---

## Notes

- 업무 규칙을 구현한 곳에는 `// 005 FR-0xx: …` 근거 주석을 남긴다(CLAUDE.md 주석 규칙).
- 006, 008, 009, 012가 붙을 곳은 서비스 메서드로만 남기고 인터페이스를 미리 만들지 않는다.
- 구현하다 plan의 결정이 바뀌면 research와 plan을 먼저 고치고 사용자에게 보고한다.

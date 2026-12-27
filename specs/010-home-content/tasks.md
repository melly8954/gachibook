---

description: "010 손님 첫 화면·공지 구현 작업 목록"
---

# Tasks: 손님 첫 화면·공지

**Input**: `specs/010-home-content/`의 설계 문서

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: constitution IV에 따라 보이는 조건과 경계 시각, 공지의 상태 전이, 권한, 알림을 한 번만 보내는 것은 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다.
화면 테스트는 quickstart 3장의 것만 둔다. 서버 테스트의 자세한 입력과 기대 결과는 quickstart 1·2장의 같은 이름 행을 따른다.

**Organization**: spec의 사용자 시나리오는 US1(콘텐츠 담당의 첫 화면·공지 관리) 하나다. 범위가 커서 여섯 단위로 나누고, 단위마다 구현 브랜치와 PR 하나를
둔다([docs/git-convention.md](../../docs/git-convention.md) 브랜치 규칙). 단위와 순서는 아래 "Dependencies"에 있다.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 다른 파일을 다루고 끝나지 않은 작업에 기대지 않아 함께 진행할 수 있다
- **[US1]**: spec의 User Story 1
- 서버 Java 패키지는 `server/src/main/java/com/gachibook/`(아래에서 `{main}`), 서버 테스트는 `server/src/test/java/com/gachibook/`(아래에서 `{test}`)로 줄여 쓴다.
- 마이그레이션 파일의 `V<다음>`은 구현할 때 develop의 다음 번호다.
- R1~R11은 [research.md](research.md)의 절이다.

---

## Phase 1: Setup

**Purpose**: 오류 코드를 더한다. 새 의존성과 환경 변수는 없다.

**구현 브랜치**: `feat/spec-010-server-notice` (Phase 1~3을 함께)

- [X] T001 `{main}common/response/ErrorCode.java`에 `RECOMMENDATION_DUPLICATED`(422, "이미 추천에 있는 프로그램을 추가함")를 관리자용 합니다체 문구로 더한다. 손님·호스트용 문구 칸도 채운다(contracts/home-api.md 4장)

---

## Phase 2: Foundational (공지의 테이블과 테스트 기반)

**Purpose**: 공지 테이블과 상태, 테스트 기반을 만든다. 배너가 공지를 가리키므로 배너보다 먼저다.

- [X] T002 마이그레이션 `server/src/main/resources/db/migration/V<다음>__notice.sql`: data-model 1·2장의 `notice`, `notice_image`를 만든다. 열은 문서 그대로다: `title` `varchar(100)` "비어 있을 수 없다", `body` `text`, `audience` `varchar(10)`(`ALL`, `HOST`), `pinned`·`operational` `boolean`, `status` `varchar(10)`(`DRAFT`, `PUBLISHED`, `HIDDEN`), `publish_at` `timestamptz`. "`DRAFT`이면 `publish_at`이 없고, 나머지는 있다"를 CHECK로 막는다. 인덱스 (`pinned`, `publish_at`, `id`)는 `PUBLISHED`인 행만이다. `notice_image`의 기본 키는 두 열이고 공지를 지우면 함께 지운다. `image_id`에 인덱스를 둔다. 알림 열 두 개는 만들지 않는다(단위 F)
- [X] T003 [P] 상태 테스트 `{test}notice/NoticeStatusTest.java`를 먼저 쓴다: quickstart 1장의 "공지 상태" 행. 보이는 상태 네 가지마다 모든 처리를 시도해 data-model 1장의 전이만 되고, 나머지는 `ALREADY_PROCESSED`와 `currentStatus`이며 아무것도 바뀌지 않는다. 게시 시각 직전은 `SCHEDULED`, 정각부터 `PUBLISHED`다(R3)
- [X] T004 엔티티와 저장소 `{main}notice/Notice.java`, `NoticeStatus.java`(저장하는 셋), `NoticeDisplayStatus.java`(보이는 넷), `NoticeAudience.java`, `NoticeRepository.java`(배타 잠금 조회 포함). `Notice`는 `MutableEntity`를 상속하고 상태는 메서드로만 바뀐다. 제목은 앞뒤 공백을 빼고 NFC로 저장한다(T002, T003, R3, R4)
- [X] T005 테스트 기반 `{test}notice/NoticeTestBase.java`: 회원, 호스트, 역할별 운영자(`CONTENT`, `OPERATIONS`, `SUPER_ADMIN`)와 상태·대상별 공지를 만드는 도우미를 두고 테스트마다 공지를 비운다. PostgreSQL은 외래 키로 가리키는 테이블을 함께 비우지 않으면 `truncate`를 거절하므로, `stored_image`를 `truncate`하는 기존 테스트가 있으면 `notice_image`를 함께 적는다. `delete from stored_image`를 쓰는 `{test}image/ImageUploadValidationTest.java`, `{test}host/profile/ProfileImageCleanupTest.java`, `{test}program/ProgramImageCleanupTest.java`는 그 앞에서 `notice_image`를 비운다(T002)

**Checkpoint**: T003과 기존 서버 테스트가 통과하고 서버가 `local`로 뜬다.

---

## Phase 3: User Story 1 · 단위 A — 서버 공지 (Priority: P2) 🎯 MVP

**Goal**: 콘텐츠 담당이 공지를 작성, 게시, 예약, 숨김하고, 손님과 호스트가 자기에게 맞는 공지를 읽는다(FR-003).

**Independent Test**: 전체 공지와 호스트 대상 공지를 게시하면 `GET /api/notices`에는 전체 공지만, `GET /api/host/notices`에는 둘 다 나온다.

**구현 브랜치**: `feat/spec-010-server-notice`

### Tests for 단위 A (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T006 [P] [US1] 관리 테스트 `{test}notice/AdminNoticeApiTest.java`: 등록, 수정, 숨김, 다시 보이기, 삭제와 목록의 조건(`audience`, `status`, `operational`, `keyword`), 게시 시각 최신순, "게시 시각이 없는 작성 중 공지는 목록의 맨 앞". 입력은 R10대로 제목 "앞뒤 공백을 빼고 1~100자", 본문 "1~50,000자". 게시 전 공지에 `publish`가 없으면 400(`publish`), 지난 예약 시각은 400(`publish.at`). 게시한 공지를 고쳐도, 다시 보이게 해도 게시 시각은 그대로다. `version`이 다르면 409이고, 상태도 맞지 않으면 `ALREADY_PROCESSED`가 먼저다
- [X] T007 [P] [US1] 경계 테스트 `{test}notice/NoticeScheduleBoundaryTest.java`: quickstart 1장의 "예약 게시의 경계" 행. 숨김과 수정을 동시에 하면 뒤의 요청은 409다(R3, 001 FR-022)
- [X] T008 [P] [US1] 손님·호스트 조회 테스트 `{test}notice/NoticeReadApiTest.java`: quickstart 1장의 "공지의 대상", "볼 수 없는 공지", "정렬과 이어 부르기", "제목 검색" 행. 호스트 센터 목록의 쪽 번호와 `audience`도 확인한다(시나리오 3, R4)
- [X] T009 [P] [US1] 본문 이미지 테스트 `{test}notice/NoticeBodyImageTest.java`: quickstart 1장의 "본문 이미지" 행. `![a](<image:12>)`와 참조형은 찾지 않는다. 다른 운영자가 올린 `NOTICE` 사진은 붙일 수 있다. 수정으로 뺀 사진은 `notice_image`에서 빠진다(R5, R6)
- [X] T010 [P] [US1] 권한 테스트 `{test}notice/NoticeAccessTest.java`: quickstart 1장의 "권한" 행 가운데 공지 API. 손님 API 둘은 로그인 없이 200, 관리자 API는 최고 관리자와 콘텐츠 담당만 200, 운영 담당 403, 회원 401, 호스트 API는 호스트가 아닌 회원 403(001 FR-023, 002 FR-001)
- [X] T011 [P] [US1] 공지 사진 테스트: `{test}image/ImageResizeTest.java`에 `NOTICE`의 줄인 사진 두 장을, `{test}notice/NoticeImageCleanupTest.java`에 quickstart 1장 "사진 정리" 행의 공지 부분을 쓴다(R5)

### Implementation for 단위 A

- [X] T012 [US1] `{main}image/ImagePurpose.java`의 `NOTICE`를 줄인 사진을 만드는 용도로 바꾸고, `{main}image/ImageCleanup.java`와 `ImageCleanupJob.java`에 `notice_image`에 없고 올린 지 24시간이 지난 `NOTICE` 사진의 정리를 더한다. `BANNER`는 단위 C까지 그대로 둔다(T004, T011, R5)
- [X] T013 [US1] 본문 사진 `{main}notice/NoticeImages.java`: 본문에서 `](image:<번호>`를 찾아 번호를 모으고, "서로 다른 번호가 10개를 넘거나 붙일 수 없는 사진이면 400 `VALIDATION_FAILED`(`body`)"로 답한다. 사진 행을 공유 잠금한 뒤 `notice_image`를 본문에 맞춘다(T009, T012, R6)
- [X] T014 [US1] `{main}notice/NoticeService.java`와 요청 `NoticeForm.java`: 등록, 수정, 숨김, 다시 보이기, 삭제. 공지 행을 배타 잠금한 뒤에 시각을 구해 상태를 정한다. 공개 메서드 하나가 트랜잭션 하나다(012가 붙는 곳, contracts/home-api.md 5장)(T006, T007, T013)
- [X] T015 [US1] 조회 `{main}notice/NoticeQuery.java`(QueryDSL): 손님 목록(커서는 고정, 게시 시각, `id`), 호스트 목록, 관리 목록, 상세. 제목 검색은 `{main}program/search/`의 단어 나누기를 함께 쓸 수 있게 옮기거나 같은 규칙으로 부른다. 규칙을 두 번 구현하지 않는다(T008, R4)
- [X] T016 [US1] 컨트롤러 `{main}notice/NoticeController.java`(손님 2개), `HostNoticeController.java`(2개), `AdminNoticeController.java`(`@CmsOnly`, 7개. `recipient-count`는 단위 F)를 만들고 `{main}common/security/PublicApis.java`에 `GET /api/notices`, `GET /api/notices/{id}`를 근거 번호와 함께 더한다(T010, T014, T015)
- [X] T017 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만들고 contracts/home-api.md 1~3장의 공지 API와 같은지 확인한다(T016)

**Checkpoint**: T006~T011이 통과한다. 화면 없이 공지의 작성부터 조회까지 API로 된다.

---

## Phase 4: User Story 1 · 단위 B — 웹 공지 (Priority: P2)

**Goal**: 콘텐츠 담당이 A-18, A-19에서 공지를 관리하고, 손님은 C-12, C-13, 호스트는 H-10에서 읽는다(FR-003).

**Independent Test**: 이미지가 있는 전체 공지와 호스트 대상 공지를 콘솔에서 게시하면 손님 웹에는 전체 공지만, 호스트 센터에는 둘 다 보인다.

**구현 브랜치**: `feat/spec-010-web-notice`

### Tests for 단위 B (먼저 쓰고 실패를 확인한다) ⚠️

- [ ] T018 [P] [US1] 본문 해석 테스트 `packages/shared/src/richText/parseRichText.test.ts`에 quickstart 3장의 "본문 이미지의 해석" 행을 더하고, 본문에서 번호를 찾는 함수의 테스트 `packages/shared/src/richText/bodyImageIds.test.ts`를 쓴다. 서버의 T009와 같은 입력을 쓴다(R6)
- [ ] T019 [P] [US1] A-19 테스트 `web/src/components/notice/NoticeForm.test.tsx`: 상태별 버튼과 게시 시각 칸, 이미지 넣기(설명을 받고, 비우면 꾸밈 이미지)와 미리보기, 게시 전 공지만 삭제, 삭제의 확인 창, `ALREADY_PROCESSED`일 때 입력 유지(spec A-19, contracts/screens.md 2장)
- [ ] T020 [P] [US1] H-10 테스트 `web/src/app/host/(center)/notices/page.test.tsx`: `open`으로 연 공지가 첫 쪽에 없어도 펼쳐지고, 404면 안내하고 목록은 그대로다. 호스트 대상 표시(R4, spec H-10)

### Implementation for 단위 B

- [ ] T021 [US1] `packages/shared/src/richText/types.ts`에 이미지 블록을, `parseRichText.ts`에 사진 목록 옵션을 더하고 `bodyImageIds.ts`를 만들어 `packages/shared/src/index.ts`에서 내보낸다. "문단 안의 이미지 가운데 `image:<번호>`이고 목록에 있는 것만 이미지 블록으로 바꾼다." 목록을 넘기지 않으면 약관의 결과가 그대로다(T018, R6)
- [ ] T022 [US1] `web/src/components/richText/RichText.tsx`가 사진 목록을 받아 이미지 블록을 그린다. 크기를 미리 잡아 불러오는 동안 글이 밀리지 않게 한다. 약관 화면은 고치지 않는다(T021)
- [ ] T023 [P] [US1] `packages/shared/src/status/labels.ts`에 공지의 보이는 상태 이름(작성 중, 게시 예약, 게시, 숨김)과 대상 이름을 더하고, 색은 `web/src/components/display/noticeStatusTone.ts`에 둔다. 화면 참고: ui-design 2장(001 FR-014)
- [ ] T024 [US1] A-18 `web/src/app/admin/(console)/notices/page.tsx`: 조건 네 가지와 표. 목록이 비었거나 검색 결과가 없을 때의 안내를 둔다(001 FR-013). `web/src/components/admin/AdminMenu.tsx`의 CMS 묶음에 "공지"를 카테고리 다음, 약관 앞에 더한다. 화면 참고: ui-design 6장·8장 표, 시안 A-18(차이는 contracts/screens.md 3장)(T023)
- [ ] T025 [US1] A-19 `web/src/app/admin/(console)/notices/new/page.tsx`, `notices/[id]/page.tsx`, `web/src/components/notice/NoticeForm.tsx`: 본문 옆 미리보기는 `web/src/components/terms/TermsForm.tsx`의 방식을 따르고, 미리보기에 넘기는 사진은 T021의 함수로 찾은 것만이다. "이미지 넣기"는 본문 칸 위에 두고 `NOTICE`로 올려 커서 자리에 넣는다. 저장은 아래 고정 막대, 삭제와 숨김은 제목 줄이다. 이탈 경고와 동시 수정 안내를 둔다. 운영 안내 칸에는 서비스 이용에 필요한 안내에만 쓰고 이벤트·홍보에는 쓰지 않는다고 적는다. 알림이 간다는 안내와 인원은 단위 F가 더한다. 화면 참고: ui-design 6·8장, 시안 A-19(차이는 contracts/screens.md 3장)(T019, T022, T023)
- [ ] T026 [P] [US1] C-12 `web/src/app/(customer)/notices/page.tsx`: 제목 검색은 `keyword` 쿼리에 담고 `CursorList`로 잇는다. 게시일은 날짜만("12월 18일", 올해가 아니면 연도). 목록이 비었거나 검색 결과가 없을 때의 안내를 둔다(001 FR-013). 화면 참고: ui-design 6·8장, 시안 C-12·CW-12
- [ ] T027 [US1] C-13 `web/src/app/(customer)/notices/[id]/page.tsx`: 볼 수 없으면 E-01, `{id}`가 숫자가 아니어도 E-01이다. 화면 참고: ui-design 6·8장, 시안 C-13·CW-13(T022)
- [ ] T028 [US1] H-10 `web/src/app/host/(center)/notices/page.tsx`: `keyword`, `page`, `size`, `open`을 주소에 담고 펼칠 때 상세를 부른다. 목록이 비었거나 검색 결과가 없을 때의 안내를 둔다(001 FR-013). `web/src/components/host/HostCenter.tsx`의 메뉴 "예약" 다음에 "공지"를 더한다. 화면 참고: ui-design 6·8장, 시안 H-10(차이는 contracts/screens.md 3장)(T020, T022, T023)
- [ ] T029 [P] [US1] 웹 설정 `web/src/app/(customer)/settings/page.tsx`의 "안내"에 "공지사항" 줄을 약관 앞에 더한다(004 C-17, contracts/screens.md 1장)

**Checkpoint**: T018~T020이 통과한다. C-12, C-13을 라이트·다크, 휴대폰 폭과 넓은 화면으로, A-18, A-19, H-10을 라이트로 문서, 시안과 비교했다([docs/ui/README.md](../../docs/ui/README.md)).

---

## Phase 5: User Story 1 · 단위 C — 서버 배너, 추천, 홈 (Priority: P2)

**Goal**: 콘텐츠 담당이 배너와 추천을 관리하고, 홈 API가 지금 보일 것만 준다(FR-001, FR-002, FR-004).

**Independent Test**: 배너와 추천을 등록하면 `GET /api/home`에 나오고, 프로그램을 비공개로 바꾸거나 노출 기간이 끝나면 다음 조회부터 빠진다.

**구현 브랜치**: `feat/spec-010-server-home`

### 단위 C의 테이블과 테스트 기반

- [ ] T030 [US1] 마이그레이션 `server/src/main/resources/db/migration/V<다음>__home_content.sql`: data-model 3·4장의 `banner`, `recommended_program`을 만든다. `alt_text` `varchar(100)` "비어 있을 수 없다", `link_type` `varchar(10)`(`NONE`, `PROGRAM`, `CATEGORY`, `NOTICE`), "`link_type`과 맞지 않는 대상 열은 비어 있다", "`ends_at`이 뒤", `banner.display_order` "1~9999. 겹칠 수 있다", `recommended_program.program_id` "유일"을 제약으로 둔다. 배너의 대상 셋은 `on delete set null`, 추천은 `on delete cascade`다. `category`나 `program`을 비우는 기존 테스트의 `truncate`(`{test}category/CategoryTestBase.java`, `{test}support/MemberApiTestBase.java`, `{test}image/ImageUploadValidationTest.java`, `{test}terms/TermsConsentServiceTest.java` 등)를 모두 찾아 새 테이블을 함께 적는다. T005에서 고친 `delete from stored_image` 테스트 세 개는 그 앞에서 `banner`도 비운다
- [ ] T031 [US1] 테스트 기반 `{test}home/HomeTestBase.java`: `{test}support/ProgramApiTestBase.java` 위에 배너, 추천, 상태별 프로그램과 공지를 만드는 도우미를 둔다(T030)

### Tests for 단위 C (먼저 쓰고 실패를 확인한다) ⚠️

- [ ] T032 [P] [US1] 배너 노출 테스트 `{test}home/banner/BannerVisibilityTest.java`: quickstart 1장의 "배너 기간", "배너의 대상" 행. A-15의 `status`와 홈의 결과가 같다(시나리오 1, R1)
- [ ] T033 [P] [US1] 배너 관리 테스트 `{test}home/banner/AdminBannerApiTest.java`: quickstart 1장의 "배너 입력" 행. 등록, 수정, 삭제, 처음 순서 값, 순서가 같으면 먼저 등록한 것이 앞. 대상을 바꾸지 않는 수정은 대상이 삭제 표시됐거나, 호스트 대상으로 바뀐 공지이거나, `linkId`가 `null`이어도 된다(R10, contracts/home-api.md 3장)
- [ ] T034 [P] [US1] 대상 삭제 테스트 `{test}home/HomeTargetDeletionTest.java`: quickstart 1장의 "대상이 지워짐" 행. 예약 기록이 있는 프로그램의 추천 줄은 `hostActivityName`이 `null`인 `DELETED`로 남고 빼기와 순서 바꾸기가 된다(R2, 004 SC-001)
- [ ] T035 [P] [US1] 추천 관리 테스트 `{test}home/recommend/AdminRecommendationApiTest.java`: quickstart 1장의 "추천 순서" 행과 추가, 기간 수정, 빼기. 작성 중과 삭제 표시된 프로그램은 추가할 수 없다. `program-options`는 제목이나 활동명으로 20개까지이고 `visible`은 배너의 조건과 같다(R7)
- [ ] T036 [P] [US1] 홈 테스트 `{test}home/HomeApiTest.java`: quickstart 1장의 "추천의 노출", "추천 상태와 홈의 일치", "곧 열리는 프로그램", "홈의 조회 수" 행(시나리오 2, FR-004, R7, R8)
- [ ] T037 [P] [US1] 권한 테스트 `{test}home/HomeAccessTest.java`: quickstart 1장의 "권한" 행 가운데 홈, 배너, 추천, `program-options`(001 FR-023, 002 FR-001)
- [ ] T038 [P] [US1] 배너 사진 테스트: `{test}image/ImageResizeTest.java`의 "배너는 줄인 사진을 만들지 않는다"를 반대로 바꾸고, `{test}home/banner/BannerImageCleanupTest.java`에 quickstart 1장 "사진 정리" 행의 배너 부분을 쓴다(R5)

### Implementation for 단위 C

- [ ] T039 [US1] 배너 `{main}home/banner/Banner.java`, `BannerLinkType.java`, `BannerStatus.java`, `BannerRepository.java`: R1 표의 순서(`ENDED`, `UPCOMING`, `TARGET_HIDDEN`, `LIVE`)로 상태를 정한다. 프로그램의 조건은 `{main}program/GuestVisibility.java`의 `exceptSchedule()`이다(T030, T032)
- [ ] T040 [US1] `{main}image/ImagePurpose.java`의 `BANNER`를 줄인 사진을 만드는 용도로 바꾸고 `ImageCleanup.java`, `ImageCleanupJob.java`에 배너에 없는 `BANNER` 사진의 정리를 더한다(T038, T039)
- [ ] T041 [US1] `{main}home/banner/BannerService.java`, `BannerQuery.java`, `AdminBannerController.java`(`@CmsOnly`, API 6개): 사진을 붙일 때 공유 잠금하고, 목록은 800px, 상세는 1,600px 주소를 준다. 변경하는 공개 메서드 하나가 트랜잭션 하나다(T033, T034, T039, T040)
- [ ] T042 [US1] 추천 `{main}home/recommend/RecommendedProgram.java`, `RecommendationStatus.java`, `RecommendedProgramRepository.java`, `RecommendationQuery.java`: R7 표의 순서로 줄의 상태를 정한다. 프로그램과 호스트가 없는 줄도 빠지지 않게 외부 조인한다. 보이는 조건은 `GuestVisibility.all(now)`다(T030, T034, T036)
- [ ] T043 [US1] `{main}home/recommend/RecommendationService.java`, `AdminRecommendationController.java`(API 5개), `ProgramOptionQuery.java`와 `GET /api/admin/program-options`: 순서는 `{main}common/persistence/OrderChange.java`, 유일 제약 위반(`ConstraintViolations`)은 `RECOMMENDATION_DUPLICATED`로 답한다(T001, T035, T042)
- [ ] T044 [US1] `{main}program/search/ProgramSearchService.java`에 "예약 가능한 것만"과 "가까운 일정순"의 앞 N개를 건수 없이 주는 메서드를 더한다. 시각은 인자로 받는다(T036, R8)
- [ ] T045 [US1] `{main}home/HomeService.java`, `HomeController.java`(`GET /api/home`): 한 시각으로 배너, 추천 6개(`{main}program/search/ProgramCardService.java`의 카드), 곧 열리는 프로그램 5개를 만든다. `PublicApis.java`에 한 줄 더한다. 캐시를 두지 않는다(T036, T037, T041, T043, T044)
- [ ] T046 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만들고 contracts/home-api.md와 같은지 확인한다(T045)

**Checkpoint**: T032~T038과 기존 서버 테스트가 통과한다. quickstart 1장의 모든 행이 통과한다.

---

## Phase 6: User Story 1 · 단위 D — 배너·추천 관리와 웹 홈 (Priority: P2)

**Goal**: 콘텐츠 담당이 A-15~A-17에서 첫 화면을 꾸미고, 손님이 웹의 C-01에서 본다(FR-001, FR-002, FR-004).

**Independent Test**: 콘솔에서 배너와 추천을 등록하면 손님 홈에 보이고, 프로그램을 비공개로 바꾸면 추천에서 빠진다.

**구현 브랜치**: `feat/spec-010-web-home`

### Tests for 단위 D (먼저 쓰고 실패를 확인한다) ⚠️

- [ ] T047 [P] [US1] 배너 넘기기 계산과 경로 테스트 `packages/shared/src/home/banner.test.ts`: 다음과 이전(마지막 다음은 처음, 처음 앞은 마지막), 복제본의 자리에서 원래 자리 찾기, 종류별 이동 경로, `NONE`은 없음, 2:1에서 "1% 넘게 차이 나면" 알림(R5, R11, contracts/screens.md 2장)
- [ ] T048 [P] [US1] 배너 부품 테스트 `web/src/components/home/BannerCarousel.test.tsx`: quickstart 3장의 "배너 넘기기"와 "배너 자동 넘김" 행의 웹 부분. 화살표로 넘긴 뒤 초점이 배너 묶음에 남는다(spec C-01, R11)
- [ ] T049 [P] [US1] 홈 테스트 `web/src/app/(customer)/Home.test.tsx`: quickstart 3장의 "카테고리 8개와 9개", "배너·추천·곧 열리는 프로그램이 없는 홈", "카테고리만 실패했을 때" 행의 웹 부분
- [ ] T050 [P] [US1] A-16 테스트 `web/src/components/home/BannerForm.test.tsx`: 2:1이 아닌 이미지의 안내와 미리보기(저장은 된다), 보이지 않는 대상의 안내, 삭제의 확인 창
- [ ] T051 [US1] Playwright `web/e2e/home-content.spec.ts`: quickstart 3장의 첫 행(배너·추천·공지 등록 → 손님 홈과 공지, 호스트 센터 → 프로그램 비공개 → 추천에서 빠짐). 실제 서버 환경(`web/e2e/realServer.ts`)을 쓴다. 단위 D의 화면이 모두 있어야 통과한다

### Implementation for 단위 D

- [ ] T052 [US1] `packages/shared/src/home/banner.ts`(다음 번호, 복제본의 원래 자리, 갈 경로, 2:1 확인)를 만들어 `index.ts`에서 내보내고, `packages/shared/src/status/labels.ts`에 배너의 노출 상태와 추천 줄의 상태 이름을 더한다. 색은 `web/src/components/display/homeStatusTone.ts`에 둔다(T047, R1, R7)
- [ ] T053 [US1] A-15 `web/src/app/admin/(console)/banners/page.tsx`: 연결 대상의 종류와 이름(지워졌으면 이름 없음), 노출 상태. 목록이 비었을 때의 안내를 둔다(001 FR-013). `web/src/components/admin/AdminMenu.tsx`에 "배너", "추천 프로그램"을 카테고리와 공지 사이에 더한다. 화면 참고: ui-design 6장·8장 표, 시안 A-15(차이는 contracts/screens.md 3장)(T052)
- [ ] T054 [US1] A-16 `web/src/app/admin/(console)/banners/new/page.tsx`, `banners/[id]/page.tsx`, `web/src/components/home/BannerForm.tsx`, `LinkTargetField.tsx`: 사진은 `ImagePicker`(`BANNER`, 한 장), 미리보기는 2:1. 프로그램은 `program-options`, 공지는 `GET /api/admin/notices?audience=ALL`로 찾는다. 이탈 경고와 동시 수정 안내를 둔다. 화면 참고: ui-design 6·8장, 시안 A-16(차이는 contracts/screens.md 3장)(T050, T053)
- [ ] T055 [US1] A-17 `web/src/app/admin/(console)/recommended-programs/page.tsx`: `ReorderableTable`로 순서를 바꾸고 행 자리에서 기간을 고친다. 줄마다 상태를 보이고, 빼기는 확인 창 없이 처리한다. 추가하거나 뺀 뒤 전체를 다시 부른다. 목록이 비었을 때와 찾은 프로그램이 없을 때의 안내를 둔다(001 FR-013). 화면 참고: ui-design 6·8장, 시안 A-17(차이는 contracts/screens.md 3장)(T052)
- [ ] T056 [P] [US1] `web/src/components/program/ProgramCard.tsx`에 추천의 좁은 2열 모양과 곧 열리는 프로그램의 가로 모양을 더한다. C-02의 모양은 그대로다. 화면 참고: ui-design 8장 "카드"
- [ ] T057 [US1] 배너 `web/src/components/home/BannerCarousel.tsx`: 5초 자동 넘김, 멈춤과 재생, 이전·다음, 키보드, 손으로 넘기기. 앞뒤에 복제본을 두어 끝없이 이어지게 하고, 복제본은 `inert`로 초점과 낭독을 막는다. 멈추는 조건은 spec C-01, 번호 상태, 초점과 마우스의 구분, `prefers-reduced-motion`, 다시 불러왔을 때의 처리는 R11을 따른다. 번호를 알리는 영역은 직접 넘겼을 때만 켠다. 보이지 않는 배너에는 초점이 가지 않는다. 화면 참고: ui-design 8장 "배너"(T048, T052)
- [ ] T058 [US1] C-01 `web/src/app/(customer)/page.tsx`, `Home.tsx`, `web/src/components/home/CategoryGrid.tsx`: 배너 → 카테고리 → 추천 → 곧 열리는 프로그램 순. 넓은 화면은 배너 왼쪽, 카테고리 오른쪽이고 배너가 없으면 카테고리가 폭을 채운다. 돌아올 때마다 다시 부른다(SC-001). 홈의 TODO를 지운다. 화면 참고: ui-design 6·8장, 시안 C-01·C-01d·CW-01·CW-01d(차이는 contracts/screens.md 3장)(T049, T056, T057)

**Checkpoint**: T047~T051이 통과한다. 휴대폰 폭의 웹에서 배너를 손으로 밀어 양 끝이 이어지는 것을 확인했다(quickstart 3장). C-01을 라이트·다크, 휴대폰 폭과 넓은 화면으로, A-15~A-17을 라이트로 문서, 시안과 비교했다.

---

## Phase 7: User Story 1 · 단위 E — 앱 홈과 공지 (Priority: P2)

**Goal**: 손님이 앱에서도 같은 홈과 공지를 본다(FR-003, FR-004, 001 FR-003).

**Independent Test**: 웹 콘솔에서 배너와 공지를 고친 뒤 앱으로 돌아오면 바뀐 내용이 보인다.

**구현 브랜치**: `feat/spec-010-app`

### Tests for 단위 E (먼저 쓰고 실패를 확인한다) ⚠️

- [ ] T059 [P] [US1] 앱 홈 테스트 `mobile/src/components/home/HomeScreen.test.tsx`: T048, T049와 같은 행의 앱 부분. 움직임 줄이기나 화면 읽기 도구를 쓰면 멈춘 상태로 시작하고, 다른 화면이나 백그라운드에서는 넘어가지 않는다(spec C-01, R11)
- [ ] T060 [P] [US1] `mobile/src/components/richText/RichText.test.tsx`에 이미지 블록과 약관의 결과가 그대로인지를 더한다(R6)

### Implementation for 단위 E

- [ ] T061 [US1] `mobile/src/components/richText/RichText.tsx`가 사진 목록을 받아 이미지 블록을 그린다(T060)
- [ ] T062 [US1] C-12 `mobile/src/app/notices/index.tsx`, C-13 `mobile/src/app/notices/[id].tsx`와 `mobile/src/app/settings.tsx`의 "공지사항" 줄. 내용은 빈 목록과 검색 결과 없음의 안내까지 웹과 같고 다시 보일 때 새로 읽는다. 화면 참고: ui-design 6·8장, 시안 C-12·C-13(T061)
- [ ] T063 [P] [US1] `mobile/src/components/program/ProgramCard.tsx`에 T056과 같은 두 모양을 더한다. 화면 참고: ui-design 8장 "카드"
- [ ] T064 [US1] C-01 `mobile/src/app/(tabs)/index.tsx`, `mobile/src/components/home/HomeScreen.tsx`, `BannerCarousel.tsx`, `CategoryGrid.tsx`: 계산과 경로는 `packages/shared/src/home/banner.ts`를 쓴다. 배너의 규칙은 T057과 같고, 한 장의 폭은 화면이 아니라 배너 칸의 실제 폭이며, 움직임 줄이기와 복제본에서 원래 자리로 옮길 때는 `scrollTo`에 `animated: false`를 준다. 복제본은 `importantForAccessibility="no-hide-descendants"`와 `focusable={false}`로 막는다. `useRefetchOnFocus`로 다시 부른다. 홈의 TODO를 지운다. 화면 참고: ui-design 6·8장, 시안 C-01·C-01d(차이는 contracts/screens.md 3장)(T059, T062, T063)
- [ ] T065 [US1] Android 실기기로 quickstart 3장의 "앱의 홈과 공지"와 배너를 손으로 미는 행을 확인하고 결과를 PR에 적는다. 다르면 `mobile/src/components/home/`을 고친다(SC-001)(T064)

**Checkpoint**: T059, T060이 통과한다. 앱의 C-01, C-12, C-13을 라이트·다크로 문서, 시안과 비교했다.

---

## Phase 8: User Story 1 · 단위 F — 운영 안내 알림 (Priority: P2)

**Goal**: 운영 안내 공지가 게시되면 대상 회원에게 알림이 한 번 간다(FR-003, 시나리오 4).

**Independent Test**: 운영 안내 공지를 내일 9시로 예약하고 시계를 옮겨 작업을 부르면 모든 `ACTIVE` 회원의 알림함에 한 번 쌓이고, 다시 불러도 늘지 않는다.

**구현 브랜치**: `feat/spec-010-notice-alert` (Phase 8과 9를 함께. 009의 알림함이 develop에 병합된 뒤 시작한다)

### 단위 F의 테이블

- [ ] T066 [US1] 마이그레이션 `server/src/main/resources/db/migration/V<다음>__notice_alert.sql`: `notify_due` "`boolean`, 기본 `false`", `notified_at`과 "있으면 `notify_due`는 `false`다(DB 제약)"를 더한다. 게시 예약 상태인 운영 안내 공지만 `true`로 채운다(data-model 1장)

### Tests for 단위 F (먼저 쓰고 실패를 확인한다) ⚠️

- [ ] T067 [P] [US1] 알림 테스트 `{test}notice/alert/NoticeAlertJobTest.java`: quickstart 2장의 "예약 공지의 알림", "보내지 않는 경우", "숨겼다 다시 보임", "알림과 `version`", "함께 처리" 행. 작업은 직접 부른다(R9)
- [ ] T068 [P] [US1] 받는 사람 테스트 `{test}notice/alert/NoticeRecipientTest.java`: quickstart 2장의 "받는 사람" 행. 인원 API는 최고 관리자와 콘텐츠 담당만 부른다
- [ ] T069 [P] [US1] 마이그레이션 테스트 `{test}notice/alert/NoticeAlertMigrationTest.java`: quickstart 2장의 "마이그레이션 때 있던 공지" 행

### Implementation for 단위 F

- [ ] T070 [US1] `{main}notice/Notice.java`와 `NoticeService.java`가 R9 표대로 `notify_due`를 바꾼다. 숨김과 다시 보이기는 바꾸지 않는다. 관리자 응답에 `notifyDue`, `notifiedAt`을 더한다(T066, T067)
- [ ] T071 [US1] `{main}notice/alert/NoticeRecipients.java`와 `GET /api/admin/notices/recipient-count`: 전체 공지는 `ACTIVE` 회원, 호스트 대상은 그 가운데 호스트가 `ACTIVE`이거나 `SUSPENDED`인 회원이다. 보내기와 인원 세기가 같은 조건을 쓴다(T068)
- [ ] T072 [US1] `{main}notice/alert/NoticeAlertSender.java`(한 건을 잠그고 다시 확인해 009의 알림함 메서드를 같은 트랜잭션에서 부른다. 두 열만 update 문으로 바꾸고 `version`과 `updated_at`은 올리지 않는다)와 `NoticeAlertJob.java`(1분마다, ShedLock). 한 건이 실패해도 나머지는 계속하고 공지 ID만 로그에 남긴다. 연결 주소는 전체 공지 C-13, 호스트 대상 `/host/notices?open={id}`다(T069, T070, T071)
- [ ] T073 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만든다(T072)
- [ ] T074 [US1] A-19 `web/src/components/notice/NoticeForm.tsx`와 `NoticeForm.test.tsx`: 운영 안내를 켜면 대상과 인원을 보이고, 예약이면 보낼 때의 인원과 다를 수 있다고 적는다. 이미 게시된 공지는 새로 켜도 알림이 가지 않는다는 안내, 숨긴 공지의 `notifyDue`가 참이면 "다시 보이기" 옆의 안내를 둔다. 화면 참고: ui-design 8장(spec A-19, contracts/screens.md 2장)(T073)

**Checkpoint**: T067~T069와 기존 서버 테스트가 통과한다. quickstart 2장의 모든 행이 통과한다.

---

## Phase 9: Polish & Cross-Cutting Concerns

**Purpose**: 전체를 quickstart로 확인하고 문서를 맞춘다.

- [ ] T075 [quickstart.md](quickstart.md) 1~3장의 모든 행이 테스트나 직접 확인에 있는지 대조하고, 빠진 것이 있으면 더한다. 4장의 행은 그 spec으로 넘긴다고 PR에 적는다
- [ ] T076 `local` 서버와 웹, 앱으로 콘솔의 등록부터 손님 화면까지 해 보며 다음 조회에 바로 반영되는지 확인하고(SC-001), 실행 방법이나 결과가 다르면 `specs/010-home-content/quickstart.md`를 고친다

---

## Dependencies & Execution Order

### 단위별 PR

| 단위 | 브랜치 | 포함 | 시작 조건 |
|---|---|---|---|
| A 서버 공지 | `feat/spec-010-server-notice` | Phase 1~3 (T001~T017) | 이 문서가 develop에 병합됨 |
| B 웹 공지 | `feat/spec-010-web-notice` | Phase 4 (T018~T029) | 단위 A 병합 |
| C 서버 배너, 추천, 홈 | `feat/spec-010-server-home` | Phase 5 (T030~T046) | 단위 A 병합 |
| D 배너·추천 관리와 웹 홈 | `feat/spec-010-web-home` | Phase 6 (T047~T058) | 단위 B, C 병합 |
| E 앱 | `feat/spec-010-app` | Phase 7 (T059~T065) | 단위 D 병합 |
| F 운영 안내 알림과 마무리 | `feat/spec-010-notice-alert` | Phase 8~9 (T066~T076) | 단위 B와 009의 알림함 병합. T075, T076은 단위 E도 필요 |

- 단위 나누기는 2026-12-27에 사용자가 확인했다.
- 단위는 A → B → C → D → E → F 순서로 진행한다. B와 C는 서로 기대지 않아 함께 진행할 수 있다.
- 001~007과 008의 서버, 호스트 센터 화면은 develop에 병합됐다.
- 009도 `HostCenter.tsx`의 메뉴와 홈의 위쪽 바를 고친다. 늦게 병합하는 쪽이 맞춘다.
- 단위 F가 끝나기 전에는 운영 안내로 표시해도 알림이 가지 않는다. 010은 여섯 단위가 끝나기 전에 운영에 배포하지 않는다.

### Within Each Unit

- 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다. 작업 브랜치에서는 실패 상태의 `test` 커밋을 허용한다(git 규칙).
- Phase 2: T002 → T004, T005. T003은 T004보다 먼저 쓴다.
- 단위 A: T012 → T013 → T014 → T015 → T016 → T017.
- 단위 B: T021 → T022 → T025, T027, T028. T023 → T024, T025, T028.
- 단위 C: T030 → T031 → 테스트 → T039 → T040 → T041 → T042 → T043 → T044 → T045 → T046.
- 단위 D: T052 → T053 → T054, T055. T056, T057 → T058. T051은 마지막에 통과한다.
- 단위 E: T061 → T062 → T064 → T065. T063은 T064보다 먼저다.
- 단위 F: T066 → 테스트 → T070 → T071 → T072 → T073 → T074.

### Parallel Opportunities

- 단위 A: T006~T011을 함께 쓴다.
- 단위 B: T018~T020을 함께 쓰고, T023, T026, T029는 다른 작업과 함께 진행한다.
- 단위 C: T031 뒤에 T032~T038을 함께 쓴다.
- 단위 D: T047~T050을 함께 쓰고, T056은 다른 작업과 함께 진행한다.
- 단위 E: T059, T060, T063을 함께 진행한다.
- 단위 F: T066 뒤에 T067~T069를 함께 쓴다.

---

## Parallel Example: 단위 A

```text
Task: "관리 테스트 {test}notice/AdminNoticeApiTest.java"
Task: "경계 테스트 {test}notice/NoticeScheduleBoundaryTest.java"
Task: "손님·호스트 조회 테스트 {test}notice/NoticeReadApiTest.java"
Task: "본문 이미지 테스트 {test}notice/NoticeBodyImageTest.java"
Task: "권한 테스트 {test}notice/NoticeAccessTest.java"
```

---

## Implementation Strategy

### MVP First (단위 A와 B)

1. Phase 1과 2로 공지의 테이블과 상태를 만든다.
2. Phase 3으로 공지의 서버를, Phase 4로 웹 화면을 만든다.
3. **STOP and VALIDATE**: 대상과 게시 시각에 따라 맞는 사람에게만 보이는지 확인한다. 배너와 추천 없이도 공지를 쓸 수 있다.

### Incremental Delivery

단위마다 Checkpoint를 확인하고 PR을 하나씩 develop에 병합한다. A와 B로 공지가, C와 D로 웹의 첫 화면이, E로 앱이 갖춰지고, F로 알림이 붙는다.

---

## Notes

- 업무 규칙을 구현한 곳에는 `// 010 FR-00x: …` 근거 주석을 남긴다(CLAUDE.md 주석 규칙).
- 009, 012가 붙을 곳은 서비스 메서드로만 남기고 인터페이스를 미리 만들지 않는다(contracts/home-api.md 5장).
- 구현하다 plan의 결정이 바뀌면 research와 plan을 먼저 고치고 사용자에게 보고한다.

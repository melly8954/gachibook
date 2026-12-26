---

description: "007 프로그램 탐색 구현 작업 목록"
---

# Tasks: 프로그램 탐색

**Input**: `specs/007-program-search/`의 설계 문서

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: constitution IV에 따라 보이는 조건, 일정 상태와 경계 시각, 임박 표시, 정렬과 커서는 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다.
화면 테스트는 quickstart 3장의 핵심 흐름만 둔다.

**Organization**: spec의 사용자 시나리오는 US1(손님의 프로그램 탐색) 하나다. 범위가 커서 다섯 단위로 나누고, 단위마다 구현 브랜치와 PR 하나를 둔다([docs/git-convention.md](../../docs/git-convention.md) 브랜치 규칙).
단위와 순서는 아래 "Dependencies"에 있다.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 다른 파일을 다루고 끝나지 않은 작업에 기대지 않아 함께 진행할 수 있다
- **[US1]**: spec의 User Story 1
- 서버 Java 패키지는 `server/src/main/java/com/gachibook/`(아래에서 `{main}`), 서버 테스트는 `server/src/test/java/com/gachibook/`(아래에서 `{test}`)로 줄여 쓴다.
- 마이그레이션 파일의 `V<다음>`은 구현할 때 develop의 다음 번호다.
- 005와 006이 만드는 파일의 이름은 [005 tasks](../005-host-onboarding/tasks.md)와 [006 tasks](../006-program-schedule/tasks.md)를 따랐다. 구현된 이름이 다르면 그 코드를 따른다.

---

## Phase 1: Setup

**Purpose**: 줄인 사진을 만들었는지 적을 열을 더한다. 서버의 새 의존성은 없다.

**구현 브랜치**: `feat/spec-007-server-images` (Phase 1~2를 함께. 005 단위 B가 develop에 병합된 뒤 시작한다)

- [X] T001 마이그레이션 `server/src/main/resources/db/migration/V<다음>__stored_image_resized.sql`과 `{main}image/StoredImage.java`에 `resized`(`boolean`, 기본 `false`)를 더한다. 이미 있는 행은 `false`로 남는다(data-model 2장)

---

## Phase 2: Foundational · 단위 A — 작은 사진

**Purpose**: 카드, 상세, 링크 미리보기가 쓸 줄인 사진을 만들고 정리한다(research R8).

- [X] T002 [P] 줄인 사진 테스트 `{test}image/ImageResizeTest.java`를 먼저 쓴다: `PROGRAM`과 `PROFILE`에 JPG, 투명한 PNG, WEBP, 세로 사진, 방향 정보가 있는 JPG를 올리면 긴 변이 800px, 1,600px인 JPG 두 장이 `<원본 위치에서 확장자를 뺀 값>-800.jpg`, `-1600.jpg`로 저장되고 `resized`가 참이다. 투명한 곳은 흰색이다. 작은 사진은 키우지 않는다. 구한 가로·세로가 실제 파일과 같다. `BANNER`는 만들지 않는다. 원본의 형식과 올리기 응답은 그대로다
- [X] T003 [P] 사진 지우기 테스트를 `{test}host/profile/ProfileImageCleanupTest.java`에 먼저 더한다. 006 T046이 먼저 병합됐으면 `{test}program/ProgramImageCleanupTest.java`에도 더한다: `resized`가 참이면 세 파일이, 거짓이면 원본이 지워진다. 셋 중 하나를 지우다 실패하면 다음 번에 모두 지워진다(005 research R9)
- [X] T004 크기 줄이기 `{main}image/ImageProcessor.java`와 `ImageResizer.java`: 사진을 한 번만 풀어 원본과 두 장을 만든다. 품질 0.85, 투명은 흰 바탕이다. 가로·세로를 구하는 함수 하나를 만들기와 주소 고르기가 함께 쓴다(T001, T002)
- [X] T005 저장과 주소 `{main}image/ImageUploadService.java`와 `ImageFiles.java`: 세 파일을 모두 저장한 뒤 DB에 남긴다. `ImageFiles`에 크기별 주소와 가로·세로(`resized`가 거짓이면 원본의 것), 사진 한 장의 파일 모두 지우기를 둔다(T004)
- [X] T006 `{main}host/profile/ProfileImageCleanup.java`가 `ImageFiles`로 지우게 하고, 호스트 프로필 API의 사진 주소를 800px로 바꾼다. 006 T046이 먼저 병합됐으면 고칠 파일은 `{main}image/ImageCleanup.java`이고 `PROGRAM` 사진도 함께 된다. 나중이면 006 T046이 `ImageFiles`를 쓴다(T003, T005)

**Checkpoint**: T002, T003과 기존 서버 테스트가 모두 통과한다.

---

## Phase 3: User Story 1 · 단위 B — 서버 조회 (Priority: P1) 🎯 MVP

**Goal**: 로그인하지 않은 방문자가 API로 공개 프로그램을 찾고 상세와 지역 목록을 본다(FR-001).

**Independent Test**: 공개·비공개·일정 없는 프로그램을 두고 로그인 없이 목록을 부르면 시작 전 일정이 있는 공개 프로그램만 가까운 일정순으로 나오고, 상세에 일정별 회차 일시와 잔여석이 있다.

**구현 브랜치**: `feat/spec-007-server-search`

- [X] T007 [US1] 시험(research R2): 첫 회차 시작에서 `booking_close_hours`시간을 뺀 시각을 QueryDSL 템플릿의 Hibernate 시각 계산식으로 비교할 수 있는지 `{test}program/search/CloseTimeExpressionTest.java`로 확인한다. 안 되면 그 부분만 PostgreSQL 함수로 바꾸고 결과를 `specs/007-program-search/research.md` R2에 적는다
- [X] T008 [US1] `{main}common/response/ErrorCode.java`에 `PROGRAM_UNAVAILABLE`(404, `details.categoryId`)을 더하고, `{main}common/security/PublicApis.java`에 `GET /api/programs`, `GET /api/programs/{id}`, `GET /api/program-regions`를 근거 주석과 함께 더한다(contracts/program-search-api.md)

### Tests for 단위 B (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T009 [P] [US1] 일정 상태와 임박 표시 단위 테스트 `{test}program/search/ScheduleViewTest.java`: 마감 직전·정각, 시작 직전·정각, 마감 0시간. 정원 10에 잔여 4·3, 정원 100에 잔여 3·2, 정원 2,147,483,647. 마감까지 48시간·48시간 1초. 만석이면서 마감이면 `CLOSED`. 임박 둘 다 해당하면 둘 다, `OPEN`이 아니면 임박 표시가 없다(research R1)
- [X] T010 [P] [US1] 보이는 조건 테스트 `{test}program/search/ProgramSearchVisibilityTest.java`: 로그인 없이 세 API가 200. 작성 중, 비공개, 운영자 비공개, 삭제 표시, 숨긴 카테고리, 일정 없음, 취소·시작된 일정뿐인 프로그램이 모든 정렬과 조건의 목록, 건수, 지역 목록 어디에도 없다(시나리오 1~3, SC-001)
- [X] T011 [P] [US1] 카드 테스트 `{test}program/search/ProgramCardTest.java`: 마감된 일정과 신청 가능한 일정이 섞이면 신청 가능한 가장 가까운 일정과 나머지 신청 가능한 일정 수, 모두 마감이면 가장 가까운 시작 전 일정과 `CLOSED`. 세종은 `regionName`이 시·도다. 대표 사진은 800px 주소다. 프로그램 1개와 10개일 때 SQL 수가 같다(spec "프로그램 카드", research R2)
- [X] T012 [P] [US1] 조건 테스트 `{test}program/search/ProgramSearchFilterTest.java`: 키워드(두 단어, 단어마다 다른 항목, 일부, 영문 대소문자, `%`와 `_`, NFD로 적은 한글, 공백뿐, 100·101자), 카테고리·난이도·가격대 여러 개, 가격 구간의 하한은 포함·상한은 미포함, 시·도만, 시·군·구 여러 개, 세종, 없는 번호는 0건, 조건을 섞으면 모두 맞는 것만. "예약 가능한 것만"은 시나리오 6대로다(시나리오 6·7, research R3, R9)
- [X] T013 [P] [US1] 날짜 조건 테스트 `{test}program/search/ProgramSearchDateTest.java`: 양 끝 날(KST 자정 경계) 포함, 하나만 보내기, 지난 날짜, 뒤집힌 기간은 400(`dateTo`). 카드의 일정, "외 N개", 순서가 기간 안의 일정만 본다. 기간 안은 마감이고 밖은 신청 가능하면 `bookableOnly`에서 빠진다(C-02)
- [X] T014 [P] [US1] 정렬과 커서 테스트 `{test}program/search/ProgramSearchCursorTest.java`: 네 정렬로 25개를 끝까지 부르면 빠지거나 겹치지 않는다. 같은 값은 번호가 큰 것 먼저. 건수는 첫 응답에만 있다. 첫 쪽 뒤 `MutableClock`으로 일부를 마감시켜도 빠지는 것이 없다. 깨진 커서와 다른 정렬의 커서는 400 `BAD_REQUEST`, 없는 정렬은 400 `VALIDATION_FAILED`(research R4)
- [X] T015 [P] [US1] 두 판단의 비교 테스트 `{test}program/search/BookableConsistencyTest.java`: 마감과 시작의 경계를 섞은 많은 일정에서 조회식이 고른 신청 가능한 일정과 T009의 코드가 정한 `OPEN`이 모두 같다. 008이 예약이 있는 자료를 더할 수 있게 자료 만들기를 나눈다(research R2)
- [X] T016 [P] [US1] 상세 테스트 `{test}program/search/ProgramViewTest.java`: 단회형, 과정형(회차 순서), 일정 여럿(가까운 순), 일정 없음은 200과 빈 배열. 사진은 순서대로 1,600px 주소와 크기, `previewImageUrl`은 800px. 비공개, 운영자 비공개, 삭제 표시, 숨긴 카테고리는 404 `PROGRAM_UNAVAILABLE`과 `categoryId`(숨겼거나 없으면 `null`), 작성 중과 없는 번호는 `NOT_FOUND`. 운영자 비공개 사유가 응답에 없다. 사업자 호스트의 연락처, 상호, 사업자등록번호, 회원 번호가 응답 어디에도 없고, 고친 소개와 사진은 바로 보인다(시나리오 4, research R5, R6, 005 FR-005)
- [X] T017 [P] [US1] 지역 테스트 `{test}program/search/ProgramRegionApiTest.java`: 코드 순, 세종은 빈 `regions`, 같은 코드에 이름이 둘이면 가장 최근에 수정한 프로그램의 이름(research R9)

### Implementation for 단위 B

- [X] T018 [US1] 일정 상태 `{main}program/search/ScheduleView.java`와 `RemainingSeats.java`: 예약 마감 시각, 잔여석, 상태, 임박 표시를 정한다. 잔여석은 007에서 정원과 같고 008이 더할 자리다. 임박 계산은 `long`이다(T009, research R1)
- [X] T019 [US1] 조건과 커서 `{main}program/search/ProgramSearchCondition.java`, `ProgramSort.java`, `ProgramCursor.java`: 요청의 값 검사, 키워드 나누기와 `%`·`_` 처리, KST 날짜를 시각으로 바꾸기, 커서 적기와 읽기(T012~T014, contracts/program-search-api.md 1장)
- [X] T020 [US1] 목록 조회 `{main}program/search/ProgramSearchQuery.java`(QueryDSL): 006의 `GuestVisibility` 전체 조건에 화면의 조건을 더하고, 프로그램마다 묶어 정렬해 11개를 읽는다. 날짜 조건은 조인하는 일정에 건다. 건수는 첫 요청에만 같은 조건과 시각으로 센다. 신청 가능한 일정의 조건식은 이 파일의 메서드 하나에 두어 008이 예약의 합을 더하게 한다(T007, T010, T015, T019, research R2~R4)
- [X] T021 [US1] 카드 `{main}program/search/ProgramCard.java`와 `ProgramCardService.java`: 번호 목록을 받아 사진, 카테고리, 시작 전 일정을 한 번에 읽어 받은 순서대로 카드를 만든다. 그사이 보이지 않게 된 프로그램은 뺀다. 010도 이 메서드를 쓴다(T011, T018, T020)
- [X] T022 [US1] 상세 `{main}program/search/ProgramView.java`와 `ProgramViewService.java`: `GuestVisibility`의 일정 조건을 뺀 부분을 쓰고, 맞지 않으면 처음 공개한 시각으로 두 404를 가른다. 손님용 호스트 정보는 전용 타입이다(T016, T018, research R5, R6)
- [X] T023 [US1] 지역 `{main}program/search/ProgramRegions.java`(T017, T020)
- [X] T024 [US1] `{main}program/search/ProgramSearchController.java`에 세 API를 만든다(T008, T020~T023)
- [X] T025 [US1] 006의 `{main}program/ProgramSummary.java`를 만드는 곳에서 H-03 대표 사진의 주소를 800px로 바꾼다. 006의 목록 테스트를 맞춘다(T005)
- [X] T026 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만들고 웹과 앱의 타입 검사를 통과시킨다(T024)

**Checkpoint**: T007, T009~T017과 기존 서버 테스트가 모두 통과한다. 로그인 없이 세 API를 불러 계약과 비교했다. 010의 서버가 카드 위에서 시작할 수 있다.

---

## Phase 4: User Story 1 · 단위 C — 웹 목록·검색 (Priority: P1)

**Goal**: 손님이 웹의 C-02에서 키워드와 조건으로 프로그램을 찾고 최근 검색어를 다시 쓴다(FR-001, FR-004).

**Independent Test**: 실제 서버에서 "목공 원데이"로 찾고 필터와 정렬을 바꾸면 결과와 주소가 함께 바뀌고, 새로 고쳐도 같은 조건이 남는다.

**구현 브랜치**: `feat/spec-007-web-list`

### Tests for 단위 C ⚠️

- [X] T027 [P] [US1] 공통 함수 테스트를 먼저 쓴다: `packages/shared/src/format/dateRange.test.ts`(월요일, 토요일, 일요일, 연말의 "오늘", "이번 주말", "다음 주"), `packages/shared/src/program/recentSearches.test.ts`(맨 앞으로 옮기기, 공백 정리, 10개 제한, 하나·모두 지우기, 읽을 수 없는 값), `packages/shared/src/program/duration.test.ts`("50분", "2시간", "2시간 30분")(research R10, R11, contracts/screens.md 5장)
- [X] T028 [P] [US1] 목록 부품 테스트 `web/src/components/list/CursorList.test.tsx`: 두 쪽에 같은 항목이 있으면 한 번만 보이고, 첫 쪽이 비어도 다음이 있으면 빈 안내 대신 이어 부른다(research R2, R4)
- [X] T029 [P] [US1] 주소의 조건 테스트 `packages/shared/src/program/searchParams.test.ts`: 여러 값, 기본값 빼기, 받을 수 없는 값 빼기, 다른 시·도를 고르면 시·군·구 비우기, 목록에 없는 카테고리·가격 구간·지역 빼기, 초기화는 정렬을 남김(contracts/screens.md 2장)
- [X] T030 [US1] Playwright `web/e2e/program-search.spec.ts`: 006 T052의 흐름으로 만든 프로그램으로 검색 → 필터(조건 표시, 하나씩 해제, 초기화) → 정렬 → 결과 없음. 조건 위의 결과 건수와 현재 정렬이 맞고, 아래로 내린 뒤 조건이나 정렬을 바꾸면 처음부터 보인다. 두 브라우저가 같은 DB에서 함께 돌므로 제목에 테스트마다 다른 낱말을 넣는다. 최근 검색어 다시 검색과 지우기. 조건을 바꾼 뒤 다른 화면에 다녀오면 조건과 보던 자리가 남는다. 저장이 막힌 브라우저에서도 검색은 된다(001 FR-008, FR-018, FR-019, quickstart 3장)

### Implementation for 단위 C

- [X] T031 [P] [US1] `packages/shared`에 `format/dateRange.ts`, `program/recentSearches.ts`(넣기·지우기 규칙만), `program/duration.ts`, `program/categoryOrder.ts`(카테고리 번호로 순서 찾기, 없으면 0. 색을 고르는 것은 이미 있는 `Photo`의 `categoryOrder`가 한다)를 만들고 `index.ts`에 내보낸다. 임박·마감 표시 이름을 `status/labels.ts`에 더한다. 난이도, 유형, 일정 상태의 이름은 006 T053이 더한 것을 쓴다(T027, 001 FR-014)
- [X] T032 [US1] `web/src/components/list/CursorList.tsx`를 고친다: `itemKey`로 겹친 것을 빼고, 다음 쪽이 없을 때만 빈 안내를 보인다. 001의 e2e 화면은 그대로 돌아야 한다(T028)
- [X] T033 [P] [US1] 카드 `web/src/components/program/ProgramCard.tsx`: 대표 사진(없으면 카테고리 색과 아이콘), 왼쪽 위 배지, 카테고리 · 지역, 난이도 · 소요 시간, 가격(006의 가격 함수), 일시와 "외 N개". 화면 참고: ui-design 8장, 시안 C-02(차이는 contracts/screens.md 4장)(T031)
- [X] T034 [P] [US1] 검색창과 최근 검색어 `web/src/components/program/SearchBox.tsx`와 `web/src/lib/program/recentSearchStore.ts`(`localStorage`의 `gb_recent_searches`, 막히면 빈 목록). 고르면 바로 검색하고, 하나도 없으면 목록을 띄우지 않는다. 화면 참고: ui-design 8장 "입력 칸", 시안 C-02, CW-02(T031, FR-004)
- [X] T035 [US1] 조건 `packages/shared/src/program/searchParams.ts`와 `web/src/components/program/ProgramFilters.tsx`: 카테고리, 날짜(빠른 선택과 기간), 지역, 예약 가능한 것만, 난이도, 가격대. 화면 참고: ui-design 8장 "필터 고르기"(T029, T031)
- [X] T036 [US1] C-02 `web/src/app/(customer)/programs/page.tsx`: 조건이 담긴 주소를 `CursorList`의 `key`로 주고, 조건을 바꿀 때는 방문 기록을 쌓지 않고 목록의 처음부터 보인다. 목록 위에 적용 중인 조건, 현재 정렬, 결과 건수를 둔다(001 FR-018, FR-019). `customerTabs.ts`의 007 TODO를 지운다. 화면 참고: ui-design 5장·8장, 시안 C-02, C-02b, CW-02, CW-02b(T030, T032~T035, research R10)

**Checkpoint**: T027~T030과 기존 e2e가 통과한다. C-02를 라이트·다크, 휴대폰 폭·넓은 화면으로 문서, 시안과 비교했다([docs/ui/README.md](../../docs/ui/README.md)).

---

## Phase 5: User Story 1 · 단위 D — 웹 상세·지도·미리보기 (Priority: P1)

**Goal**: 손님이 C-03에서 일정, 장소, 호스트를 보고 링크를 공유한다(FR-001~FR-003).

**Independent Test**: 목록에서 카드를 눌러 상세를 열면 일정별 회차와 남은 자리, 주소가 보이고, 수집기 이름으로 받은 첫 HTML에 제목, 사진, 가격과 지역이 있다.

**구현 브랜치**: `feat/spec-007-web-detail`

- [ ] T037 [US1] 시험(research R7): 사용자가 받은 카카오 JavaScript 키로 `localhost`, PC의 IP로 연 웹, Android 실기기의 웹뷰에서 지도와 주소 검색이 되는지, 주소 검색이 어느 한도에 집계되는지, Next.js 개발 서버가 PC의 IP로 연 요청을 막는지(`allowedDevOrigins`) 확인한다. 웹뷰는 `mobile/`에서 임시 화면으로 보고 커밋하지 않는다. 결과를 `specs/007-program-search/research.md` R7에 적는다. 앱에서 안 되면 T044, T045, T056을 멈추고 사용자와 다시 정한다. 키는 문서와 커밋에 남기지 않는다. 카카오톡 링크 미리보기 수집기의 이름(User-Agent)도 카카오의 공식 문서에서 확인해 R12에 적는다. 찾지 못하면 그렇게 적고, T041은 일반 수집기로만 시험하며 카카오톡은 배포한 뒤에 확인한다

### Tests for 단위 D ⚠️

- [X] T038 [P] [US1] 회차 표기 테스트 `packages/shared/src/program/sessions.test.ts`: 단회형, "4회 · 1/4·1/11·1/18·1/25 오후 2:00", 시각이 다른 회차, 올해가 아닌 회차, 해가 바뀌는 회차(contracts/screens.md 5장)
- [X] T039 [P] [US1] 지도 테스트 `web/src/components/program/PlaceMap.test.tsx`: `none`, 스크립트 실패, 주소를 못 찾음, 10초 초과에서 지도 자리가 없고 주소는 보인다(research R7). 화면에 들어오기 전에는 불러오지 않는다(시나리오 5, FR-002)
- [X] T040 [US1] Playwright `web/e2e/program-detail.spec.ts`: 목록 → 상세 → 뒤로(조건과 자리 유지). 마감된 일정은 고를 수 없고, 5개를 넘으면 "더 보기", 일정이 없으면 안내. 볼 수 없는 프로그램의 안내와 "같은 카테고리 보기", 없는 번호와 숫자가 아닌 주소는 E-01. 링크 복사와 실패 안내. 제목은 T030처럼 테스트마다 다르게 한다(시나리오 4, contracts/screens.md 3장)
- [X] T041 [US1] Playwright `web/e2e/program-preview.spec.ts`: `facebookexternalhit`와 T037에서 확인한 카카오톡 수집기 이름으로 받은 첫 HTML의 `<head>`에 제목, 800px 사진의 절대 주소, "45,000원 · 마포구"가 있다. 0원은 "무료". 볼 수 없는 프로그램은 기본 미리보기이고 프로그램 제목이 없다. 서버가 3초 안에 답하지 않거나 실패하는 경우는 실제 서버로 만들 수 없으므로 `web/src/lib/program/fetchPreview.test.ts`에서 확인한다(FR-003, research R12)

### Implementation for 단위 D

- [X] T042 [P] [US1] `packages/shared/src/program/sessions.ts`(회차 표기)와 `packages/shared/src/copy/bookingPolicy.ts`(취소 규정과 현장 결제 안내)를 만들어 내보낸다. 문구는 008 FR-006과 001의 해요체를 따르고 008의 C-04가 함께 쓴다(T038, research R13)
- [X] T043 [US1] 웹 설정: `web/next.config.ts`에 `/embed/map`의 `frame-ancestors 'none'`을 더하고, 웹이 `WEB_BASE_URL`(기본 `http://localhost:3000`, 서버와 같은 이름)을 읽게 한다. `web/playwright.config.ts`의 웹 서버에도 넣는다. `WEB_BASE_URL`, `NEXT_PUBLIC_MAP_PROVIDER`(기본 `none`), `NEXT_PUBLIC_KAKAO_MAP_KEY`의 이름은 `web/.env.example`에 적는다(웹은 루트 `.env`를 읽지 않는다). 값이 비어 있어도 기본값을 쓴다. `allowedDevOrigins`와 `htmlLimitedBots`는 T037과 T041에서 필요할 때만 더한다. 뒤의 것은 기본 이름도 함께 적는다(quickstart 1장)
- [X] T044 [US1] 지도 `web/src/lib/map/MapProvider.ts`(요소와 도로명주소를 받아 그리거나 실패를 알림), `kakaoMap.ts`, `noMap.ts`와 `web/src/components/program/PlaceMap.tsx`: 끌기와 확대는 끄고 상세 주소는 보내지 않는다. 좌표를 저장하지 않는다. 008의 C-06이 같은 부품을 쓴다(T037, T039, T043, constitution V)
- [X] T045 [US1] 지도 전용 화면 `web/src/app/embed/layout.tsx`와 `web/src/app/embed/map/page.tsx`: 메뉴 없이 지도만 그린다. 주소는 200자까지 받고 글자로 보이지 않는다. 다 그림과 실패를 웹뷰에 알리고 `none`이면 바로 실패를 알린다(T044, research R7)
- [X] T046 [P] [US1] 사진 넘겨 보기 `web/src/components/program/ProgramPhotos.tsx`: 최대 10장, 키보드로도 넘긴다. 화면 참고: ui-design 4·8장, 시안 C-03, CW-03
- [X] T047 [P] [US1] 일정 목록 `web/src/components/program/ScheduleList.tsx`: 회차, "N자리 남음", "정원 마감", "예약 마감", 5개 뒤 "더 보기", 일정 고르기. 고른 일정을 부모가 알 수 있게 해 008이 "예약하기"를 붙인다. "예약하기"는 두지 않는다. 화면 참고: ui-design 8장 "칩과 상태 배지", 시안 C-03, CW-03(차이는 contracts/screens.md 4장)(T042, research R13)
- [X] T048 [US1] C-03 `web/src/app/(customer)/programs/[programId]/page.tsx`: 표시 항목은 spec C-03이다. `PROGRAM_UNAVAILABLE`을 상태 코드보다 먼저 보고, 링크 복사를 둔다. 폴더 이름은 008의 C-04와 같은 `[programId]`여야 한다. 화면 참고: ui-design 5·6·8장, 시안 C-03, CW-03(차이는 contracts/screens.md 4장)(T040, T044, T046, T047)
- [X] T049 [US1] 링크 미리보기: 같은 `page.tsx`의 `generateMetadata`와 `web/src/lib/program/fetchPreview.ts`가 `API_ORIGIN`으로 상세를 3초까지 기다려 부른다. 서비스 기본 미리보기는 `web/src/app/(customer)/layout.tsx`에 둔다(T041, T043, T048)

**Checkpoint**: T038~T041과 기존 e2e가 통과한다. 키를 넣고 실제 지도를 확인했다. C-03을 라이트·다크, 휴대폰 폭·넓은 화면으로 문서, 시안과 비교했다.

---

## Phase 6: User Story 1 · 단위 E — 앱 화면 (Priority: P1)

**Goal**: 손님이 앱에서 C-02와 C-03을 쓰고 기기 공유 창으로 링크를 보낸다(FR-001~FR-004).

**Independent Test**: Android 실기기에서 로그인하지 않고 검색 → 필터 → 상세 → 공유가 이어진다.

**구현 브랜치**: `feat/spec-007-mobile` (Phase 6과 7을 함께)

### Tests for 단위 E ⚠️

- [X] T050 [P] [US1] 목록 부품과 최근 검색어 테스트 `mobile/src/components/list/CursorList.test.tsx`, `mobile/src/lib/program/recentSearchStore.test.ts`: 겹친 항목은 한 번만, 빈 첫 쪽은 이어 부름. AsyncStorage가 실패하면 빈 목록이고 검색은 된다(research R4, R11)
- [X] T051 [P] [US1] 지도 테스트 `mobile/src/components/program/PlaceMap.test.tsx`: 실패 알림, 열리지 않음, 10초 초과에서 지도 자리가 없고 주소는 보인다. 지도 안의 바깥 링크는 휴대폰 브라우저로 연다(시나리오 5, FR-002)

### Implementation for 단위 E

- [X] T052 [US1] `mobile/package.json`에 `react-native-webview`를 `npx expo install`로 Expo SDK에 맞는 버전으로 더하고 `mobile/src/components/category/CategoryIcon.tsx`를 만든다. 아이콘 목록은 웹의 `CategoryIcon.tsx`와 같다(003 plan에서 넘어옴)
- [X] T053 [US1] `mobile/src/components/list/CursorList.tsx`를 웹과 같은 규칙으로 고친다(T050)
- [X] T054 [P] [US1] `mobile/src/components/program/`에 `ProgramCard.tsx`, `ProgramFilters.tsx`, `SearchBox.tsx`와 `mobile/src/lib/program/recentSearchStore.ts`(AsyncStorage)를 만든다. 규칙은 `packages/shared`의 함수를 쓴다. 화면 참고: ui-design 8장, 시안 C-02, C-02b(T031, T050, T052)
- [X] T055 [US1] C-02 `mobile/src/app/(tabs)/programs.tsx`: 조건을 경로의 쿼리에 담고, 바꾸면 목록의 처음부터 보인다. 목록 위에 적용 중인 조건, 현재 정렬, 결과 건수를 둔다(001 FR-018, FR-019). `(tabs)/_layout.tsx`와 이 파일의 007 TODO를 지운다. 화면 참고: ui-design 6·8장, 시안 C-02, C-02b(T053, T054)
- [X] T056 [US1] 지도 `mobile/src/components/program/PlaceMap.tsx`: `{webUrl}/embed/map?address=`를 웹뷰로 연다(T037, T045, T051, T052)
- [X] T057 [US1] C-03 `mobile/src/app/programs/[programId].tsx`와 `mobile/src/components/program/`의 `ProgramPhotos.tsx`, `ScheduleList.tsx`: 하단 탭을 숨기고, 공유는 React Native `Share`로 웹 주소를 보낸다. 볼 수 없는 프로그램, 일정 없음은 웹과 같다. "예약하기"는 두지 않는다. 화면 참고: ui-design 6·8장, 시안 C-03(T042, T054, T056)

**Checkpoint**: T050, T051과 앱의 타입 검사, lint가 통과한다. Android 실기기에서 C-02, C-03, 상세에 다녀온 뒤 조건과 보던 자리가 남는 것, 지도, 공유 창, 라이트·다크를 확인했다.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: 전체를 quickstart로 확인하고 문서를 맞춘다.

- [X] T058 quickstart 2장과 3장을 처음부터 실행하고 결과가 다르면 고친다. 카카오톡으로 보낸 링크의 미리보기는 배포한 뒤에 확인할 것으로 `specs/007-program-search/quickstart.md`에 남긴다
- [X] T059 [P] 구현하며 바뀐 이름과 결정을 `specs/007-program-search/`의 문서에 맞춘다. 008과 010이 붙을 곳(contracts/program-search-api.md 5장)의 실제 클래스 이름을 적는다

---

## Dependencies & Execution Order

### 단위별 PR

| 단위 | 브랜치 | 포함 | 시작 조건 |
|---|---|---|---|
| A 작은 사진 | `feat/spec-007-server-images` | Phase 1~2 (T001~T006) | 005 단위 B 병합 |
| B 서버 조회 | `feat/spec-007-server-search` | Phase 3 (T007~T026) | 단위 A, 006 단위 B 병합 |
| C 웹 목록·검색 | `feat/spec-007-web-list` | Phase 4 (T027~T036) | 단위 B, 006 단위 D 병합 |
| D 웹 상세·지도·미리보기 | `feat/spec-007-web-detail` | Phase 5 (T037~T049) | 단위 C 병합. T037은 카카오 키와 Android 실기기 필요 |
| E 앱 화면 | `feat/spec-007-mobile` | Phase 6~7 (T050~T059) | 단위 D 병합 |

- 단위 나누기는 2026-12-25에 사용자가 확인했다.
- 단위는 A → B → C → D → E 순서로 진행한다. 구현 브랜치는 이 문서가 develop에 병합된 뒤 만든다.
- 단위 C가 006 단위 D를 기다리는 것은 가격 함수와 상태 이름(006 T053, T054), 프로그램을 만드는 e2e 흐름(006 T052)을 함께 쓰기 때문이다.
- 카카오 키를 받기 전에는 T037과 지도의 `kakao` 구현을 뺀 나머지를 `none`으로 먼저 진행할 수 있다. 단위 D의 PR은 두 작업까지 끝낸 뒤 병합한다.
- 008의 C-04 진입과 C-06의 지도는 단위 D(웹)와 E(앱) 뒤에, 010의 서버는 단위 B 뒤에 시작한다.

### Within Each Unit

- 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다. 작업 브랜치에서는 실패 상태의 `test` 커밋을 허용한다(git 규칙).
- 단위 A: T001 → T004 → T005 → T006. T002와 T003은 T001 뒤에 먼저 쓴다.
- 단위 B: T007, T008 → 테스트 → T018 → T019 → T020 → T021 → T022 → T023 → T024 → T026. T025는 T005 뒤면 언제든 한다.
- 단위 C: T031 → T032~T035 → T036. T030은 화면이 있어야 통과한다.
- 단위 D: T037을 가장 먼저 한다. T042, T043 → T044 → T045, T046·T047 → T048 → T049.
- 단위 E: T052 → T053 → T054 → T055, T056 → T057.

### Parallel Opportunities

- 단위 A의 테스트 T002, T003, 단위 B의 테스트 T009~T017은 각각 함께 쓴다.
- 단위 C: T027~T029를 함께, T031 뒤에 T033과 T034를 함께 진행한다.
- 단위 D: T038과 T039를 함께, T046과 T047을 함께 진행한다(T047은 T042 뒤).
- 단위 E: T050과 T051을 함께 쓴다.

---

## Parallel Example: 단위 B

```text
Task: "보이는 조건 테스트 {test}program/search/ProgramSearchVisibilityTest.java"
Task: "조건 테스트 {test}program/search/ProgramSearchFilterTest.java"
Task: "정렬과 커서 테스트 {test}program/search/ProgramSearchCursorTest.java"
Task: "상세 테스트 {test}program/search/ProgramViewTest.java"
```

---

## Implementation Strategy

### MVP First (단위 A와 B)

1. 단위 A로 줄인 사진을 만든다. 카드와 상세의 주소가 여기에 기댄다.
2. 단위 B로 로그인 없이 찾고 보는 API를 연다. 010의 서버 작업이 여기에 기댄다.
3. **STOP and VALIDATE**: T009~T017 통과를 확인한다.

손님이 화면으로 쓰려면 단위 D까지 끝나야 한다.

### Incremental Delivery

단위마다 Checkpoint를 확인하고 PR을 하나씩 develop에 병합한다. 예약이 있어야 하는 잔여석과 "정원 마감"의 실제 흐름(시나리오 4), C-04로 가는 이동은 008에서 확인한다(quickstart 4장).

---

## Notes

- 업무 규칙을 구현한 곳에는 `// 007 FR-00x: …` 근거 주석을 남긴다(CLAUDE.md 주석 규칙).
- 008과 010이 붙을 곳은 서비스 메서드로만 남기고 인터페이스를 미리 만들지 않는다.
- 구현하다 plan의 결정이 바뀌면 research와 plan을 먼저 고치고 사용자에게 보고한다.

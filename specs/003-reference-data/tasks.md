---

description: "003 기준 데이터 구현 작업 목록"
---

# Tasks: 기준 데이터(카테고리·약관·가격 구간)

**Input**: `specs/003-reference-data/`의 설계 문서

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: constitution IV에 따라 역할, 7일 규칙, 자정 전환, 가입 동의, 겹침(동시 요청 포함)은 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다.
화면 테스트는 quickstart 3장의 핵심 흐름만 둔다.

**Organization**: spec의 사용자 시나리오는 US1(콘텐츠 담당의 카테고리·약관·가격 구간 관리) 하나다. 범위가 커서 US1을 다섯 단위(Phase 3~7)로 나누고,
단위마다 구현 브랜치와 PR 하나를 둔다([docs/git-convention.md](../../docs/git-convention.md) 브랜치 규칙). 단위 구성은 2026-12-24 사용자가 확인했다. 단위 사이의 순서는 아래 "Dependencies"에 있다.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 다른 파일을 다루고 끝나지 않은 작업에 기대지 않아 함께 진행할 수 있다
- **[US1]**: spec의 User Story 1
- 경로는 [plan.md](plan.md) "Project Structure"를 따른다. 서버 Java 패키지는 `server/src/main/java/com/gachibook/`(아래에서 `{main}`), 서버 테스트는 `server/src/test/java/com/gachibook/`(아래에서 `{test}`)로 줄여 쓴다.
- 관리자 화면 경로는 `web/src/app/admin/`으로 적는다. 002 T050이 develop에 있으면 `web/src/app/admin/(console)/` 아래에 만든다. 주소는 같다.
- 마이그레이션 파일의 `V<다음>`은 구현할 때 develop의 다음 번호다. 001의 `V1__stored_image.sql`(T067)과 002의 번호를 먼저 확인한다.

---

## Phase 1: Setup (먼저 시험할 것)

**Purpose**: 문서로 확인하지 못한 조합(research R5)을 먼저 시험한다. 막히면 research와 plan을 고친 뒤 진행한다.

**구현 브랜치**: `feat/003-category-price-api` (Phase 1~3을 함께)

- [X] T001 시험(research R5): `mdast-util-from-markdown`, `micromark-extension-gfm-table`, `mdast-util-gfm-table`을 `packages/shared`에 임시로 넣고, 표와 굵게가 있는 본문이 `mobile/`의 Android 묶음(`expo export`)과 앱 Jest에서 해석되는지 확인한다. Jest 설정이 필요하면 `mobile/jest.config.js`에 넣을 값을 찾는다. 결과를 `specs/003-reference-data/research.md` R5에 적고 임시 코드는 지운다

---

## Phase 2: Foundational (서버 단위가 함께 쓰는 것)

**Purpose**: 단위 A와 B의 테스트와 오류 처리가 함께 기대는 부품을 만든다.

- [X] T002 [P] 테스트에서 시각을 바꾸는 시계 `{test}support/MutableClock.java`를 만든다. 001의 `Clock` 빈(`{main}common/time/ClockConfig.java`)을 대신하고 시간대는 `Asia/Seoul`이다. 테스트가 끝나면 원래 시각으로 돌린다
- [X] T003 [P] DB 제약 위반에서 제약 이름을 꺼내는 도구 `{main}common/persistence/ConstraintViolations.java`를 만든다. 서비스가 이 이름을 보고 기능별 오류로 바꾼다. 모르는 제약이면 원래 예외를 그대로 던진다(research R9)
- [X] T004 [P] 두 요청을 정해진 순서로 겹쳐 실행하는 도구 `{test}support/ConcurrentRequests.java`를 만든다. 우연에 기대지 않고 겹침을 재현하는 데 쓴다(quickstart 2장)

**Checkpoint**: 기존 서버 테스트가 모두 통과한다.

---

## Phase 3: User Story 1 · 단위 A — 카테고리와 가격 구간 서버 (Priority: P2) 🎯 MVP

**Goal**: 카테고리와 가격 구간을 관리하고 손님이 조회하는 API를 만든다(FR-001, FR-003, SC-001).

**Independent Test**: 테스트 전용 인증으로 quickstart 2장의 역할, 로그인 없이 조회, 처음 넣는 데이터(카테고리·가격 구간), 순서와 숨김, 이름 겹침, 목록 밖 아이콘, 순서 충돌, 가격 구간 겹침, 빈틈 행이 통과한다.

**구현 브랜치**: `feat/003-category-price-api` (Phase 1~3을 함께)

### Tests for 단위 A (먼저 쓰고 실패를 확인한다) ⚠️

각 테스트는 시작할 때 자기 테이블을 처음 데이터로 되돌린다. 테스트가 실제 HTTP로 요청하므로 트랜잭션 롤백으로는 되돌릴 수 없다.

- [X] T005 [P] [US1] 카테고리 관리 테스트 `{test}category/AdminCategoryApiTest.java`: 운영 담당은 403 `FORBIDDEN`, 콘텐츠 담당과 최고 관리자는 성공, 로그인 없이는 401. 추가하면 맨 뒤에 붙는다. 숨긴 카테고리와 같은 이름, 공백·대소문자만 다른 이름은 422 `CATEGORY_NAME_DUPLICATED`. 빈 이름과 21자 이름은 400 `VALIDATION_FAILED`, 없는 아이콘은 400 `BAD_REQUEST`. 옛 `version`으로 수정·삭제하면 409 `CONFLICT_MODIFIED`
- [X] T006 [P] [US1] 카테고리 순서 테스트 `{test}category/CategoryOrderTest.java`: 전체 목록을 새 순서로 보내면 바뀐다. 그사이 항목이 추가·삭제·수정됐거나 일부만 보내거나 같은 항목을 두 번 보내면 409 `CONFLICT_MODIFIED`이고 순서는 그대로다(research R8)
- [X] T007 [P] [US1] 카테고리 동시 추가 테스트 `{test}category/CategoryConcurrencyTest.java`: 같은 이름을 동시에 추가하면 하나만 저장되고 다른 하나는 500이 아니라 422 `CATEGORY_NAME_DUPLICATED`다
- [X] T008 [P] [US1] 가격 구간 관리 테스트 `{test}pricerange/AdminPriceRangeApiTest.java`: 역할은 T005와 같다. 겹치는 구간은 422 `PRICE_RANGE_OVERLAPPED`, 맞닿은 구간은 성공. 음수 하한, 하한 이하의 상한은 400 `VALIDATION_FAILED`(상한 오류의 `field`는 `upperBound`). 동시에 겹치는 구간을 추가하면 하나만 저장되고 다른 하나는 422. 순서 바꾸기의 충돌은 T006과 같다
- [X] T009 [P] [US1] 빈틈 테스트 `{test}pricerange/PriceRangeGapsTest.java`: 빈틈 없음은 빈 배열, 가운데가 빔, 0원부터 시작하지 않음, 마지막 상한이 있음(`to`가 `null`), 구간이 하나도 없음(0부터 끝없이). 표시 순서가 하한 순서와 달라도 결과가 같다(research R9)
- [X] T010 [P] [US1] 손님 조회 테스트 `{test}category/PublicCategoryApiTest.java`, `{test}pricerange/PublicPriceRangeApiTest.java`: 로그인 없이 200. 바꾼 순서가 다음 조회에 바로 보이고 숨긴 카테고리는 없다. 응답의 `Cache-Control`에 `no-store`가 있다(SC-001, research R12)
- [X] T011 [P] [US1] 처음 데이터 테스트 `{test}category/ReferenceDataSeedTest.java`: 빈 스키마에 Flyway를 새로 돌려 카테고리 4개(공예, 요리, 베이킹, 드로잉·미술)와 가격 구간 5개가 research R3의 값과 순서로 들어가는지 본다. 다른 테스트가 바꾼 데이터에 영향받지 않게 스키마를 따로 쓴다

### Implementation for 단위 A

- [X] T012 [P] [US1] 카테고리 마이그레이션 `server/src/main/resources/db/migration/V<다음>__category.sql`: 공통 열과 `name` `varchar(20)`, `icon` `varchar(30)`, `display_order` `integer`, `hidden` `boolean` "기본 `false`". `lower(name)`에 고유 인덱스. 처음 카테고리 4개와 아이콘(data-model 2장 끝)을 넣는다
- [X] T013 [P] [US1] 가격 구간 마이그레이션 `server/src/main/resources/db/migration/V<다음>__price_range.sql`: 공통 열과 `lower_bound` `integer` "0 이상", `upper_bound` `integer` "비울 수 있음, 하한보다 크다", `display_order` `integer`. `int4range(lower_bound, upper_bound)`의 배타 제약. 처음 구간 5개를 넣는다(research R3)
- [X] T014 [P] [US1] 아이콘 enum `{main}category/CategoryIcon.java`: data-model 2장의 24개 값
- [X] T015 [US1] 카테고리 엔티티와 저장소 `{main}category/Category.java`(`MutableEntity` 상속), `CategoryRepository.java`(표시 순서, 같으면 `id` 순)
- [X] T016 [US1] 카테고리 서비스 `{main}category/CategoryService.java`: 추가·수정·순서·삭제·조회. 이름은 "앞뒤 공백을 지운 뒤 1~20자". 변경은 공개 메서드 하나가 트랜잭션 하나다(research R7). `VersionCheck`로 요청의 `version`을 비교하고, 고유 인덱스 위반은 `CATEGORY_NAME_DUPLICATED`로 바꾼다. 사용 중 삭제 거절은 006이 더하므로 만들지 않는다
- [X] T017 [US1] 가격 구간 엔티티와 저장소 `{main}pricerange/PriceRange.java`, `PriceRangeRepository.java`
- [X] T018 [US1] 가격 구간 서비스와 빈틈 계산 `{main}pricerange/PriceRangeService.java`, `PriceRangeGaps.java`: 배타 제약 위반은 `PRICE_RANGE_OVERLAPPED`로 바꾼다. 변경 응답도 전체 목록과 `gaps`를 돌려준다(contracts/api.md 2장)
- [X] T019 [US1] `{main}common/response/ErrorCode.java`에 `CATEGORY_NAME_DUPLICATED`, `PRICE_RANGE_OVERLAPPED`(모두 422)를 더한다. 문구는 관리자 콘솔 말투(합니다체, ui-design 9장)로 쓴다
- [X] T020 [US1] 관리자 API `{main}category/AdminCategoryController.java`, `{main}pricerange/AdminPriceRangeController.java`: contracts/api.md 2장의 10개. 역할은 최고 관리자와 콘텐츠 담당이다. 002 T015의 `@CmsOnly`가 develop에 있으면 그것을 쓰고, 없으면 `@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CONTENT')")`를 단다
- [X] T021 [US1] 손님 API `{main}category/CategoryController.java`, `{main}pricerange/PriceRangeController.java`를 만들고 `{main}common/security/PublicApis.java`에 `GET /api/categories`, `GET /api/price-ranges`를 근거 번호(001 FR-023)와 함께 더한다
- [X] T022 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만든다

**Checkpoint**: T005~T011이 통과한다. 006, 007, 010이 카테고리와 가격 구간을 쓸 수 있다.

---

## Phase 4: User Story 1 · 단위 B — 약관 서버 (Priority: P2)

**Goal**: 약관 버전 관리, 손님 조회, 가입 동의 처리를 만든다(FR-002, SC-002).

**Independent Test**: 시계를 바꿔 가며 quickstart 2장의 7일 규칙, 자정의 전환, 시행된 버전 보호, 시행 예정은 하나, 가입 동의 행이 통과한다.

**구현 브랜치**: `feat/003-terms-api`

### Tests for 단위 B ⚠️

- [X] T023 [P] [US1] 약관 관리 테스트 `{test}terms/AdminTermsApiTest.java`: 역할은 T005와 같다. 시행일이 오늘 + 6일이면 등록과 수정 모두 400 `VALIDATION_FAILED`(`field`는 `effectiveDate`), + 7일이면 성공. 빈 본문과 50,001자는 400. 현재·이전 버전의 수정과 삭제는 422 `TERMS_ALREADY_EFFECTIVE`. 시행 예정이 있을 때 등록하면 422 `TERMS_UPCOMING_EXISTS`와 `details.upcomingId`. 옛 `version`은 409. 목록에는 `body`가 없고 `versionNo` 말고 다른 정렬은 400이다
- [X] T024 [P] [US1] 현재 버전 테스트 `{test}terms/TermsStatusTest.java`: 시행일 전날 23:59:59에는 이전 버전이, 시행일 00:00:00에는 새 버전이 현재다. 상태 세 가지가 data-model 3장과 같다. 다른 종류의 버전은 영향을 주지 않는다(수용 시나리오 3)
- [X] T025 [P] [US1] 약관 동시 처리 테스트 `{test}terms/TermsConcurrencyTest.java`: 두 등록이 모두 가장 큰 번호의 행을 읽은 뒤 저장하게 순서를 고정하면 하나만 저장되고 다른 하나는 422 `TERMS_UPCOMING_EXISTS`다. 한쪽이 먼저 커밋한 뒤 다른 쪽이 저장하는 순서도 확인한다(research R2). 자정에 걸려 7일 제약에 걸린 등록은 500이 아니라 400이다
- [X] T026 [P] [US1] 가입 동의 테스트 `{test}terms/TermsConsentServiceTest.java`: 두 문서의 현재 버전이면 두 건이 기록된다. 이전 버전, 시행 예정 버전, 다른 종류, 없는 ID가 하나라도 있으면 422 `TERMS_OUTDATED`이고 한 건도 남지 않는다. 트랜잭션 없이 부르면 실패한다. 부르는 쪽이 롤백하면 동의 기록도 남지 않는다(SC-002, 수용 시나리오 4)
- [X] T027 [P] [US1] 손님 약관 조회 테스트 `{test}terms/PublicTermsApiTest.java`: 로그인 없이 세 종류의 현재 버전과 시행 예정 버전(없으면 `null`)을 준다. 이전 버전은 없다. 없는 종류는 404 `NOT_FOUND`. 빈 스키마에 Flyway를 새로 돌리면 세 종류의 v1이 있고 시행일은 2026-12-24다

### Implementation for 단위 B

- [X] T028 [US1] 약관 마이그레이션 `server/src/main/resources/db/migration/V<다음>__terms.sql`: `terms_version`(`type` `varchar(20)`, `version_no` `integer`, `body` `text`, `effective_date` `date`, `(type, version_no)` 고유, "`effective_date`는 게시한 날(KST) + 7일 이후" 제약)과 `terms_consent`(`member_id` `bigint`, `terms_version_id` 외래 키, `(member_id, terms_version_id)` 고유)를 만든다. `member_id`의 외래 키는 004가 더한다. 세 종류의 v1 초안을 만든 시각 2026-12-17, 시행일 2026-12-24로 넣고 본문 첫머리에 초안이라고 밝힌다(research R3)
- [X] T029 [P] [US1] 종류와 상태 enum `{main}terms/TermsType.java`(`TERMS_OF_SERVICE`, `PRIVACY_CONSENT`, `PRIVACY_POLICY`), `{main}terms/TermsStatus.java`(`UPCOMING`, `CURRENT`, `PREVIOUS`)
- [X] T030 [US1] 엔티티와 저장소 `{main}terms/TermsVersion.java`, `TermsConsent.java`(`RecordEntity` 상속), `TermsVersionRepository.java`, `TermsConsentRepository.java`: 가장 큰 번호의 행 하나를 읽는 조회, 수정용 잠금 조회, 동의용 공유 잠금 조회를 둔다
- [X] T031 [US1] 약관 서비스 `{main}terms/TermsService.java`: 상태는 저장하지 않고 공통 시계의 오늘(KST)로 정한다(research R1). 등록은 가장 큰 번호의 행을 한 번만 읽어 시행 예정 여부와 다음 번호를 정한다. 수정·삭제는 행을 잠근 뒤 오늘을 구해 판단한다. `body`는 "비어 있을 수 없고 50,000자 이하". 고유 제약과 7일 제약의 위반은 research R2대로 바꾼다
- [X] T032 [US1] 가입 동의 서비스 `{main}terms/TermsConsentService.java`: 두 행을 공유 잠금으로 읽은 뒤 오늘을 구해 현재 버전인지 판단하고 두 건을 기록한다. 부르는 쪽의 트랜잭션이 반드시 있어야 한다(contracts/api.md 4장, research R4)
- [X] T033 [US1] `{main}common/response/ErrorCode.java`에 `TERMS_UPCOMING_EXISTS`, `TERMS_ALREADY_EFFECTIVE`(관리자 말투)와 `TERMS_OUTDATED`(손님 말투, 해요체)를 더한다. 모두 422다
- [X] T034 [US1] 관리자 API `{main}terms/AdminTermsController.java`: contracts/api.md 2장의 5개. 목록은 `PageQuery`와 `PageResponse`를 쓰고 기본 정렬은 `versionNo,desc`다. 역할 표시는 T020과 같다
- [X] T035 [US1] 손님 API `{main}terms/TermsController.java`를 만들고 `{main}common/security/PublicApis.java`에 `GET /api/terms/{type}`을 더한다. 없는 종류는 공통 처리의 400이 아니라 404로 답한다
- [X] T036 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만든다

**Checkpoint**: T023~T027이 통과한다. SC-002의 서버 쪽 판단이 끝났고, 004가 가입 동의를 붙일 수 있다.

---

## Phase 5: User Story 1 · 단위 C — 약관 보기 웹·앱 (Priority: P2)

**Goal**: 마크다운 본문을 공통으로 해석하고, 손님이 웹과 앱에서 약관을 본다(FR-002, C-15).

**Independent Test**: 로그인하지 않고 웹과 Android 실기기에서 세 약관의 현재 버전과 시행 예정 버전을 볼 수 있고, 허용하지 않은 내용은 보이지 않는다.

**구현 브랜치**: `feat/003-terms-view`

### Tests for 단위 C ⚠️

- [X] T037 [P] [US1] 마크다운 해석 테스트 `packages/shared/src/richText/parseRichText.test.ts`: research R5 표의 모든 행. 제목, 번호·글머리 목록, 표, 굵게, 줄바꿈, `http`·`https`·`mailto` 링크는 남는다. `javascript:` 링크는 글자만, HTML 블록은 안의 글자까지, 문단 안 태그는 태그만, 문단 안 `<script>`는 안의 글자까지 사라진다. 이미지는 없어지고, 기울임·인용·코드는 글자만 남는다
- [X] T038 [P] [US1] 날짜 표기 테스트 `packages/shared/src/format/date.test.ts`: 손님 "2027년 1월 15일", 관리 "2027-01-15". 시각이 붙지 않고, 기기 시간대를 KST가 아닌 값으로 두어도 같다(research R11)
- [X] T039 [P] [US1] Playwright 약관 보기 테스트 `web/e2e/terms-view.spec.ts`: 종류를 바꾸면 본문과 시행일이 바뀐다. `?version=upcoming`은 시행 예정 버전을, 없으면 현재 버전을 보인다. `/terms`는 이용약관, 없는 종류는 E-01이다. API 응답은 흉내 낸다
- [X] T040 [P] [US1] 앱 약관 화면 테스트 `mobile/src/components/richText/RichText.test.tsx`: 제목, 목록, 표, 링크가 그려진다

### Implementation for 단위 C

- [X] T041 [US1] 마크다운 해석 `packages/shared/src/richText/parseRichText.ts`와 결과 타입 `packages/shared/src/richText/types.ts`: 세 패키지를 `packages/shared/package.json`에 넣고, 허용 서식만 담은 자체 타입으로 바꿔 돌려준다. 웹과 앱이 mdast를 직접 다루지 않게 한다. `packages/shared/src/index.ts`에 내보낸다
- [X] T042 [P] [US1] 날짜 표기 `packages/shared/src/format/date.ts`를 만들고 `packages/shared/src/index.ts`에 내보낸다
- [X] T043 [P] [US1] 약관 종류·상태의 이름과 경로 대응 `packages/shared/src/terms/terms.ts`: `service`, `privacy-consent`, `privacy-policy`와 API `type`, 상태 이름 "시행 예정", "현재", "이전"(data-model 3장, contracts/screens.md 1장)
- [X] T044 [US1] 웹 본문 부품 `web/src/components/richText/RichText.tsx`: React 요소로만 그리고 `dangerouslySetInnerHTML`을 쓰지 않는다. 넓은 표는 표만 가로로 스크롤한다. 화면 참고: ui-design 3장, 마크다운 본문 모양이 `ui-design.md`에 정해졌으면 그것을 따른다
- [X] T045 [US1] 웹 약관 보기 `web/src/app/(customer)/terms/page.tsx`, `web/src/app/(customer)/terms/[type]/page.tsx`(C-15): 종류 선택, 현재·시행 예정 전환, 버전과 시행일. 화면 참고: ui-design 5·8·9장, 시안 C-15·CW-15
- [X] T046 [US1] 앱 본문 부품 `mobile/src/components/richText/RichText.tsx`: T001에서 정한 Jest 설정을 `mobile/jest.config.js`에 넣는다. 넓은 표는 표만 가로로 스크롤한다
- [X] T047 [US1] 앱 약관 보기 `mobile/src/app/terms/index.tsx`, `mobile/src/app/terms/[type].tsx`(C-15): 내용은 웹과 같다. 라이트·다크를 모두 지원한다. 화면 참고: ui-design 2·6장, 시안 C-15

**Checkpoint**: T037~T040이 통과하고, Android 실기기에서 C-15를 라이트·다크로 확인했다. 실제 화면을 문서, 시안과 비교했다([docs/ui/README.md](../../docs/ui/README.md)).

---

## Phase 6: User Story 1 · 단위 D — 카테고리와 가격 구간 관리 화면 (Priority: P2)

**Goal**: 관리자 콘솔에서 카테고리(A-14)와 가격 구간(A-25)을 목록 안에서 관리한다(FR-001, FR-003).

**Independent Test**: 두 화면에서 추가, 수정, 순서 바꾸기, 삭제가 되고, 겹침·충돌·빈틈이 알맞은 자리에 보인다.

**구현 브랜치**: `feat/003-admin-category-price`

### Tests for 단위 D ⚠️

- [X] T048 [P] [US1] 가격 구간 문구 테스트 `packages/shared/src/format/priceRange.test.ts`: research R10 표의 모든 행과 처음 구간 5개(무료, 3만 원 미만, 3만~5만 원, 5만~10만 원, 10만 원 이상)
- [X] T049 [P] [US1] Playwright 목록 안 편집 테스트 `web/e2e/admin-inline-edit.spec.ts`: A-14에서 이름을 고쳐 저장하고, 겹침(422)은 이름 칸 아래에, 409는 안내와 함께 입력이 남은 채 보인다. 순서는 키보드로도 바뀌고, 한 행을 고치는 동안에는 바꿀 수 없다. 항목이 11개여도 페이지 번호 없이 모두 보인다. API 응답은 흉내 낸다

### Implementation for 단위 D

- [X] T050 [P] [US1] 가격 구간 문구 `packages/shared/src/format/priceRange.ts`를 만들고 `packages/shared/src/index.ts`에 내보낸다(research R10)
- [X] T051 [P] [US1] 카테고리 아이콘 부품 `web/src/components/category/CategoryIcon.tsx`: `lucide-react`를 `web/package.json`에 넣고, API 타입의 아이콘 값마다 하나씩 연결한다. 빠진 값이 있으면 타입 검사가 실패해야 한다(research R6)
- [X] T052 [US1] 순서 바꾸기 부품 `web/src/components/list/ReorderableTable.tsx`: 끌기와 키보드로 바꾸고, 행을 고치는 중이면 막는다. 라이브러리 없이 만들며, 필요해지면 tech-stack 5장을 먼저 고친다(research R8). 화면 참고: 시안 A-14·A-25, 행 편집 모양이 `ui-design.md`에 정해졌으면 그것을 따른다
- [X] T053 [US1] 카테고리 관리 `web/src/app/admin/categories/page.tsx`(A-14): 이름, 아이콘 고르기, "숨김" 전환, 순서, 추가, 삭제. 확인 창은 두지 않는다(FR-001). 쓰는 프로그램 수와 숨김 경고는 006이 더한다. 고치는 중에 나가면 이탈 경고를 보인다. 화면 참고: ui-design 2장 카테고리 색·8장 표, 시안 A-14(차이는 contracts/screens.md 2장)
- [X] T054 [US1] 가격 구간 관리 `web/src/app/admin/price-ranges/page.tsx`(A-25): 하한, 상한(비우면 상한 없음), 순서, 표시 문구, 추가, 삭제. 빈틈이 있으면 표 위에 범위를 알린다. 화면 참고: ui-design 8장 표, 시안 A-25(차이는 contracts/screens.md 2장)

**Checkpoint**: T048~T049가 통과한다. 실제 화면을 문서, 시안과 비교했다.

---

## Phase 7: User Story 1 · 단위 E — 약관 관리 화면 (Priority: P2)

**Goal**: 관리자 콘솔에서 약관 버전을 보고 등록·수정·삭제한다(FR-002, A-20~A-22).

**Independent Test**: 미리보기를 보며 새 버전을 등록하면 목록에 "시행 예정"으로 보이고, 고치거나 지울 수 있다. 시행된 버전은 읽기만 된다.

**구현 브랜치**: `feat/003-admin-terms` (Phase 7과 Phase 8을 함께)

### Tests for 단위 E ⚠️

- [X] T055 [P] [US1] Playwright 약관 관리 테스트 `web/e2e/admin-terms.spec.ts`: 본문을 쓰면 미리보기가 바뀌고, 등록하면 목록에 "시행 예정"으로 보인다. 시행 예정이 이미 있으면 그 버전의 수정으로 안내한다. 삭제는 확인 창을 거친다. 시행된 버전의 수정 주소는 상세로 간다. API 응답은 흉내 낸다

### Implementation for 단위 E

- [X] T056 [P] [US1] 약관 버전 목록 `web/src/app/admin/terms/page.tsx`(A-20): 종류 탭과 페이지를 주소에 담고(001 FR-008), 버전, 시행일, 상태를 보인다. 화면 참고: ui-design 8장 표·탭, 시안 A-20(차이는 contracts/screens.md 2장)
- [X] T057 [US1] 약관 양식 부품 `web/src/components/terms/TermsForm.tsx`: 본문 옆에 `RichText` 미리보기를 두고, 시행일은 오늘(KST) + 7일부터 고르게 한다. 최종 판단은 서버가 한다. 이탈 경고와 동시 수정 안내를 붙인다. 화면 참고: ui-design 8장 입력 칸, 시안 A-22
- [X] T058 [US1] 새 버전 등록과 수정 `web/src/app/admin/terms/new/page.tsx`, `web/src/app/admin/terms/[id]/edit/page.tsx`(A-22): `TERMS_UPCOMING_EXISTS`는 `details.upcomingId`의 수정 화면으로 안내한다
- [X] T059 [US1] 약관 버전 상세 `web/src/app/admin/terms/[id]/page.tsx`(A-21): 본문, 버전, 시행일. 시행 예정이면 수정과 삭제(확인 창, 001 FR-010)를 둔다. `TERMS_ALREADY_EFFECTIVE`면 안내하고 다시 불러온다. 화면 참고: ui-design 8장 확인 창, 시안 A-21

**Checkpoint**: T055가 통과한다. 실제 화면을 문서, 시안과 비교했다.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: 전체를 quickstart로 확인하고 문서를 맞춘다.

- [X] T060 관리자 콘솔 왼쪽 메뉴에 카테고리, 약관, 가격 구간을 더한다. 세 항목은 CMS 묶음에 넣는다(ui-design 6장, 002 FR-003). 파일은 002 T050의 `web/src/components/admin/AdminMenu.tsx`이므로 002의 화면 단위가 develop에 있어야 한다
- [X] T061 002가 develop에 있으면 콘텐츠 담당과 운영 담당으로 실제 로그인해 다섯 관리 화면의 허용과 거절을 확인하고, 결과를 PR에 적는다([quickstart.md](quickstart.md) 1장)
- [X] T062 [quickstart.md](quickstart.md) 2·3장의 모든 행을 실행해 결과를 확인한다. 4장의 행은 그 spec으로 넘긴다고 PR에 적는다. 실제 이름이 다르면 quickstart를 고친다

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: 바로 시작한다. T001의 결과가 단위 C의 방법을 정한다.
- **Foundational (Phase 2)**: 바로 시작한다. 단위 A와 B의 테스트를 막는다. 필요한 001의 단위 A·B는 develop에 있다.
- **단위 A 카테고리와 가격 구간 서버 (Phase 3)**: Phase 2 뒤.
- **단위 B 약관 서버 (Phase 4)**: Phase 2가 단위 A의 PR에 들어 있으므로 단위 A 뒤.
- **단위 C 약관 보기 (Phase 5)**: 단위 B, 001의 웹 공통 화면과 앱 공통 화면 뒤.
- **단위 D 카테고리와 가격 구간 관리 화면 (Phase 6)**: 단위 A, 001의 웹 공통 화면 뒤.
- **단위 E 약관 관리 화면 (Phase 7)**: 단위 B와 C(본문 부품) 뒤.
- **Polish (Phase 8)**: 모든 단위 뒤. T060과 T061은 002도 필요하다.

### 단위별 PR

| 단위 | 브랜치 | 포함 |
|---|---|---|
| A | `feat/003-category-price-api` | Phase 1, 2, 3 |
| B | `feat/003-terms-api` | Phase 4 |
| C | `feat/003-terms-view` | Phase 5 |
| D | `feat/003-admin-category-price` | Phase 6 |
| E | `feat/003-admin-terms` | Phase 7, 8 |

### Within Each Unit

- 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다(constitution IV). 작업 브랜치에서는 실패 상태의 `test` 커밋을 허용한다(git 규칙).
- 서버는 마이그레이션·enum → 엔티티 → 서비스 → 컨트롤러 → API 타입 순서다.
- 단위가 끝나면 Checkpoint를 확인하고 PR을 연다.

### Parallel Opportunities

- Phase 2: T002~T004는 함께 진행한다.
- 단위 A: 테스트 T005~T011, 구현 T012~T014는 각각 함께 진행한다. 카테고리(T015, T016)와 가격 구간(T017, T018)도 서로 기대지 않는다.
- 단위 B: 테스트 T023~T027은 함께 진행한다.
- 단위 C: 테스트 T037~T040, 구현 T042와 T043은 함께 진행한다. 웹(T044, T045)과 앱(T046, T047)은 T041~T043 뒤에 함께 진행한다.
- 단위 B와 D는 단위 A 뒤에 함께 진행할 수 있다. D는 001의 웹 공통 화면이 있어야 한다.

---

## Parallel Example: 단위 A

```text
# 테스트를 함께 쓴다
Task: "카테고리 관리 테스트 {test}category/AdminCategoryApiTest.java"
Task: "가격 구간 관리 테스트 {test}pricerange/AdminPriceRangeApiTest.java"
Task: "빈틈 테스트 {test}pricerange/PriceRangeGapsTest.java"

# 서로 기대지 않는 구현을 함께 한다
Task: "카테고리 마이그레이션 V<다음>__category.sql"
Task: "가격 구간 마이그레이션 V<다음>__price_range.sql"
Task: "CategoryIcon enum {main}category/CategoryIcon.java"
```

---

## Implementation Strategy

### MVP First (단위 A)

1. T001의 시험을 마친다. 막히면 research와 plan을 고친 뒤 진행한다.
2. Phase 2와 단위 A를 마친다. 006, 007, 010이 기대는 카테고리와 가격 구간이 여기서 생긴다.
3. **STOP and VALIDATE**: T005~T011 통과를 확인한다.

### Incremental Delivery

1. 단위 A → 단위 B는 001의 화면 단위를 기다리지 않고 진행한다.
2. 001의 웹·앱 공통 화면이 병합되면 단위 C와 D를 진행하고, C 뒤에 단위 E를 진행한다.
3. 단위 B가 끝나면 004가 가입 동의를 붙일 수 있다.

---

## Notes

- [P] = 다른 파일, 끝나지 않은 작업에 기대지 않음
- 다른 spec으로 넘긴 것은 만들지 않는다(constitution III). 목록은 [research.md](research.md) "다른 plan에 넘기는 것"에 있다.
- 운영 기록은 012를 만들 때 붙인다. 변경을 서비스의 공개 메서드 밖에서 하지 않는다(research R7).
- 업무 규칙을 구현한 곳에는 `// 003 FR-00x: …` 근거 주석을 남긴다(CLAUDE.md 주석 규칙).
- "화면 참고"의 시안은 참고 자료이고 기준은 문서다. 보는 방법과 비교 절차는 [docs/ui/README.md](../../docs/ui/README.md)를 따른다.
- 표의 머리줄 고정과 세로 스크롤, 행 안 편집, 마크다운 본문의 공통 모양은 별도 작업에서 `ui-design.md`에 정한다. 단위 C, D, E를 시작할 때 정해졌는지 먼저 확인한다.

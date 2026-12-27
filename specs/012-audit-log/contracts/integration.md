# 다른 spec과 만나는 곳

기록은 아래 서비스 메서드에 붙는다. 방식은 [research.md](../research.md) R2, 적는 값은 [data-model.md](../data-model.md)를 따른다.
기존 API의 요청과 성공 응답은 바뀌지 않는다. 기록하지 못했을 때 `TEMPORARY_ERROR`(500, 503)가 더해질 뿐이다.

## 1. 작업 기록 (FR-001)

| spec | 서비스 | 메서드 | 고치는 것 |
|---|---|---|---|
| 002 | `OperatorAccountService` | `create`, `update`, `resetPassword`, `resetOtp`, `deactivate`, `activate` | `create`에 요청한 운영자를 더한다 |
| 003 | `CategoryService` | `create`, `update`, `reorder`, `delete` | 운영자를 더한다 |
| 003 | `PriceRangeService` | `create`, `update`, `reorder`, `delete` | 운영자를 더한다 |
| 003 | `TermsService` | `create`, `update`, `delete` | 운영자를 더한다. `create`는 안에서 연 트랜잭션(`insert`)에서 남긴다 |
| 005 | `HostReviewService` | `approve`, `reject` | `approve`는 첫 입점이면 중간에 끝난다. 그 길에서도 남긴다 |
| 005 | `HostSuspensionService` | `suspend`, `release` | `ProgramHostEvents.unpublishAll`이 비공개한 프로그램의 제목을 돌려주게 한다 |
| 010 | `BannerService` | `create`, `update`, `delete` | 운영자를 더한다 |
| 010 | `RecommendationService` | `create`, `updatePeriod`, `reorder`, `delete` | 운영자를 더한다 |
| 010 | `NoticeService` | `create`, `update`, `hide`, `show`, `delete` | 운영자를 더한다 |
| 011 | `ProgramHiding` | `hide`, `release` | |
| 012 | 점검 표시 | 표시 | |

- 바꾸기 전 값은 엔티티를 바꾸기 전에 읽어 둔다.
- 시스템이 하는 처리(최초 최고 관리자 만들기, 자동 거절, 공지 알림 등)는 남기지 않는다.

남기지 않는 관리자 API와 이유:

| API | 이유 |
|---|---|
| 사진 올리기 | 붙이는 처리(배너, 공지)가 기록된다 |
| 내 비밀번호 변경, 로그인 단계의 비밀번호 변경과 OTP 등록, 갱신, 로그아웃 | FR-001의 작업이 아니다. 로그인 성공과 실패만 남긴다(FR-003) |

## 2. 접근 기록 (FR-002, FR-012)

| 화면 | API | `kind` | 적는 것 | 고치는 것 |
|---|---|---|---|---|
| A-05 | `GET /api/admin/host-reviews/{id}` | `DETAIL` | 신청한 회원 | 조회와 기록을 묶는 서비스 메서드를 만들고 운영자를 받는다 |
| A-06 | `GET /api/admin/hosts` | `SEARCH` | `memberName`이 있을 때. 이름 | 위와 같음 |
| A-07 | `GET /api/admin/hosts/{memberId}` | `DETAIL` | 그 회원 | 위와 같음 |
| A-08 | `GET /api/admin/members` | `SEARCH` | `name`이나 `email`이 있을 때. 적힌 항목마다 | `AdminMemberService.find`, 읽기 전용을 푼다 |
| A-08 | `POST /api/admin/members/exports`, `/original-exports` | `EXPORT` | 조건, 건수, 원본 여부, 사유 | `MemberExportService.create` |
| A-09 | `GET /api/admin/members/{memberId}` | `DETAIL` | 그 회원 | `AdminMemberService.get`, 읽기 전용을 푼다 |
| A-12 | `GET /api/admin/bookings` | `SEARCH` | `guestName`이나 `guestPhone`이 있을 때 | `AdminBookingService.find`, 읽기 전용을 푼다 |
| A-12 | `POST /api/admin/bookings/exports`, `/original-exports` | `EXPORT` | 조건, 건수, 원본 여부, 사유 | `BookingExportService.create` |
| A-13 | `GET /api/admin/bookings/{id}` | `DETAIL` | 예약자. 탈퇴한 예약자도 회원 번호로 늘 남긴다. FR-002는 여는 것 자체를 기록한다 | `AdminBookingService.get`, 읽기 전용을 푼다 |
| A-26 | [audit-api.md](audit-api.md) 6장 | `SEARCH` | 이름 | |
| H-07 | `GET /api/host/bookings` | `LIST`, `SEARCH` | 보인 예약자, 검색어 | 조회와 기록을 묶는 서비스 메서드를 만든다 |
| H-08 | `GET /api/host/bookings/{id}`와 상세를 돌려주는 처리 5개(확정, 거절, 취소, 노쇼, 철회) | `DETAIL` | 예약자 | 위와 같음. 처리는 커밋한 뒤 이 메서드로 상세를 읽는다 |

- 활동명, 프로그램 제목, 예약 번호로만 찾은 관리자 콘솔 목록은 남기지 않는다. FR-002가 정한 항목은 이름, 이메일, 연락처다.
- 여러 건 확정(`POST /api/host/bookings/confirmations`)은 건수만 돌려주므로 남기지 않는다.
- A-23과 A-24는 직원 정보라 대상이 아니다(spec Assumptions).
- A-07의 프로그램 목록, A-09의 예약 이력, A-11, 건수(공지의 받는 사람 수 포함), 조건 고르기에는 원본 개인정보가 없어 남기지 않는다.
- 카테고리, 약관, 가격 구간, 배너, 추천(고를 프로그램 찾기 포함), 공지의 조회와 내 계정 조회는 회원의 개인정보가 없어 남기지 않는다.
- 012의 파기 기록, 점검, 조건 고르기 조회는 이름으로 찾지 않으므로 남기지 않는다.

## 3. 로그인 (FR-003, 002 operator-api 5장)

| 기록 | 붙는 곳 |
|---|---|
| 성공 | `OperatorLoginService.finishStep`에서 단계가 `ACTIVE`일 때 |
| 실패 | `OperatorLoginAttempts`(새로 만듦)가 `login`, `verifyOtp`, `confirmOtpEnrollment`의 `LoginRejectedException`을 받을 때 |

`OperatorLoginService`의 클래스 주석은 기록을 각 처리와 같은 트랜잭션에 붙인다고 적혀 있다. 실패 기록은 다르므로 함께 고친다.

## 4. 개인정보 삭제 (FR-004, FR-009, 004 member-api 5장)

`MemberPurgeService.purge`에 [data-model.md](../data-model.md) 6장의 두 단계를 더하고, 정리 부품 네 개가 지운 항목을 돌려주게 한다.

## 5. 화면 안내

원본이 보이는 A-05, A-07, A-09, A-13에 열 때마다 기록이 남는다는 안내를 더한다. A-08과 A-12에는 검색과 내려받기가 기록된다는 안내를 더한다(011 research에서 넘어옴).
원본 내려받기의 사유 칸과 점검 메모 칸에는 개인정보를 적지 말라는 안내를 더한다(research R5).

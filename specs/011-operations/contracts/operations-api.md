# 운영 관리 API 계약

응답 래퍼, 상태 코드, 목록, 일시 형식은 [001 api-common](../../001-common-foundation/contracts/api-common.md)을 따른다. 아래에는 `data`에 담는 내용만 적는다.
원본 내려받기는 `@SuperAdminOnly`, 나머지는 모두 `@BackofficeOnly`다. 콘텐츠 담당은 403, 로그인하지 않았으면 401이다.

- 기간은 `2026-12-20` 형식의 KST 날짜이고 양 끝을 포함한다. 정렬 값이 같으면 `id` 순이다.
- 글로 찾는 조건은 일부만 맞아도 된다. 연락처는 하이픈과 공백을 뺀 숫자로 찾고, 숫자가 아니면 결과가 없다.
- 탈퇴한 회원의 이름, 이메일, 연락처, 활동명은 `null`이다([research.md](../research.md) R5).

## 1. 회원 (A-08, A-09)

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/admin/members` | 아래 조건, `page`, `size`, `sort` | 200, 관리 목록 |
| `GET /api/admin/members/{memberId}` | | 200, 회원 상세 |
| `GET /api/admin/members/{memberId}/bookings` | `page`, `size` | 200, 관리 목록. 신청 최신순 |
| `POST /api/admin/members/exports` | 목록과 같은 조건(쿼리) | 200, 파일 |
| `POST /api/admin/members/original-exports` | 목록과 같은 조건(쿼리), 본문 `reason` | 200, 파일과 비밀번호 |

- 조건: `name`, `email`, `joinedFrom`, `joinedTo`, `host`(참·거짓), `status`(`ACTIVE`, `WITHDRAWING`). 이메일은 대소문자를 가리지 않는다.
- 정렬: `name`(가나다순)뿐이다.
- 행: `memberId`, `name`, `maskedEmail`, `maskedPhone`, `joinedAt`, `host`, `status`, `deletionScheduledAt`(탈퇴 유예가 아니면 `null`).
- 회원 상세: `memberId`, `name`, `email`, `phone`, `joinedAt`, `status`, `withdrawnAt`, `deletionScheduledAt`, `hostState`, `hostRecorded`, `consents`.
  - `hostState`는 005의 입점 상태(`NONE`, `PENDING`, `REJECTED`, `APPROVED`, `SUSPENDED`, `RESIGNED`)다. `hostRecorded`가 참이면 A-07이 있다.
  - `consents`: `type`, `versionNo`, `consentedAt`. 동의한 시각의 최신순이다.
- 예약 이력의 행: `id`, `bookingNumber`, `programTitle`, `programDeleted`, `firstSessionStartAt`, `sessionCount`, `people`, `status`, `requestedAt`.

## 2. 프로그램 (A-10, A-11)

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/admin/programs` | 아래 조건, `page`, `size`, `sort` | 200, 관리 목록 |
| `GET /api/admin/programs/filter-options` | | 200, `categories`: `id`, `name`, `hidden`. 표시 순서대로, 숨긴 것 포함 |
| `GET /api/admin/programs/{id}` | | 200, 운영자용 프로그램 상세 |
| `GET /api/admin/programs/{id}/schedules` | `tab`(`UPCOMING` 기본, `PAST`, `CANCELLED`), `page`, `size` | 200, 006의 일정 목록과 같은 모양과 순서 |
| `POST /api/admin/programs/{id}/hiding` | `reason` | 200, `null` |
| `POST /api/admin/programs/{id}/hiding-release` | | 200, `null` |

- 조건: `tab`(`OPERATING` 기본, `DELETED`), `activityName`, `status`(`DRAFT`, `PUBLIC`, `PRIVATE`, `OPERATOR_HIDDEN`), `categoryId`, `title`, `createdFrom`, `createdTo`. `PRIVATE`에는 운영자 비공개가 들어가지 않는다(006과 같음).
- 정렬: `createdAt`뿐이고 최신순이다.
- 행: `id`, `title`, `coverImageUrl`, `hostMemberId`, `hostActivityName`, `categoryName`, `categoryHidden`, `status`, `guestVisibility`, `createdAt`, `deletedAt`. 카테고리는 비어 있을 수 있다.
- 상세: 006의 프로그램 상세에서 `version`을 빼고 `hostMemberId`, `hostActivityName`, `createdAt`, `deletedAt`, `availableActions`(`HIDE`, `RELEASE` 가운데 지금 할 수 있는 것)를 더한다.
- `guestVisibility`는 006 program-api 1장과 같다. 삭제 표시되었으면 `null`이다.
- 삭제 표시된 프로그램도 조회된다. `availableActions`는 비어 있다.

## 3. 예약 (A-12, A-13)

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/admin/bookings` | 아래 조건, `page`, `size`, `sort` | 200, 관리 목록 |
| `GET /api/admin/bookings/{id}` | | 200, 운영자용 예약 상세 |
| `POST /api/admin/bookings/exports` | 목록과 같은 조건(쿼리) | 200, 파일 |
| `POST /api/admin/bookings/original-exports` | 목록과 같은 조건(쿼리), 본문 `reason` | 200, 파일과 비밀번호 |

- 조건: `activityName`, `programTitle`, `status`, `dateBasis`(`FIRST_SESSION`, `REQUESTED`)와 `from`·`to`, `bookingNumber`, `guestName`, `guestPhone`. 기간이 있는데 `dateBasis`가 없으면 `VALIDATION_FAILED`다.
- 정렬: `requestedAt`(처음 값, 최신순), `firstSessionStartAt`.
- 행: `id`, `bookingNumber`, `programTitle`, `programDeleted`, `hostActivityName`, `firstSessionStartAt`, `sessionCount`, `guestName`, `maskedGuestPhone`, `people`, `status`, `requestedAt`.
- 상세
  - `id`, `bookingNumber`, `status`, `people`, `initialPeople`, `unitPrice`, `estimatedAmount`, `requestedAt`, `lastChangedAt`, `rejectDueAt`(신청됨만), `reason`(008과 같음)
  - `program`: `id`, `title`, `coverImageUrl`, `deleted`. `sessionStartAts`
  - `host`: `memberId`, `activityName`. `guest`: `memberId`, `name`, `email`, `phone`. 탈퇴한 회원이면 `host`나 `guest`가 `null`이다
  - `histories`: `createdAt`, `kind`, `actor`, `status`, `people`, `reason`(`code`, `text`. 둘 다 없으면 `null`). 최신순이다

## 4. 파일 응답

성공하면 래퍼 없이 파일을 준다. 실패는 래퍼다.

| 헤더 | 값 |
|---|---|
| `Content-Type` | `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet` |
| `Content-Disposition` | `attachment`. 이름은 `회원목록_20261227_1400.xlsx`, `예약목록_원본_20261227_1400.xlsx` 모양이고 시각은 KST다 |
| `Cache-Control` | `no-store` |
| `X-File-Password` | 원본일 때만. 16자 |

| 파일 | 열 |
|---|---|
| 회원 | 이름, 이메일, 연락처, 가입일, 호스트 여부, 상태, 삭제 예정일 |
| 예약 | 예약 번호, 프로그램, 호스트, 첫 회차 일시, 예약자 이름, 예약자 연락처, 인원, 상태, 신청 시각 |

| 칸 | 적는 값 |
|---|---|
| 가입일, 삭제 예정일 | `2026-12-27`(KST). 탈퇴 유예가 아니면 삭제 예정일은 빈칸 |
| 첫 회차 일시, 신청 시각 | `2026-12-27 14:00`(KST) |
| 호스트 여부 | `예`, `아니요` |
| 상태 | 관리자 콘솔 화면과 같은 이름(`packages/shared`의 `STATUS_LABELS`, 예약은 008 FR-007의 관리용 이름) |
| 연락처 | 가린 파일은 `010-****-5678`, 원본은 `010-1234-5678` |
| 탈퇴한 회원 | 예약자 이름과 호스트 칸은 `탈퇴한 회원`, 예약자 연락처는 빈칸 |

결과가 0건이면 머리 행만 있는 파일을 준다. 화면은 0건이면 버튼을 막으므로 그사이 결과가 없어졌을 때만 생긴다.
순서는 목록의 처음 정렬이다. `page`, `size`, `sort`를 보내도 쓰지 않는다.

## 5. 006의 API에 더하는 것

| API | 바뀌는 것 |
|---|---|
| `POST /api/host/programs/{id}/copy` | 운영자가 비공개한 프로그램이면 422 `PROGRAM_OPERATOR_HIDDEN` |

## 6. 오류 코드

| 상태 | `code` | 언제 | `details` |
|---|---|---|---|
| 422 | `PROGRAM_OPERATOR_HIDDEN`(006) | 비공개 중인 프로그램의 복제. 문구는 "운영자가 비공개한 프로그램이라 복제할 수 없어요." | `reason`: 비공개 사유 |
| 422 | `EXPORT_LIMIT_EXCEEDED` | 내려받을 건수가 상한을 넘음 | `limit` |
| 409 | `ALREADY_PROCESSED` | 작성 중·이미 비공개한·삭제된 프로그램의 비공개, 비공개하지 않았거나 삭제된 프로그램의 해제 | `currentStatus`: 006의 상태 또는 `DELETED` |
| 400 | `VALIDATION_FAILED` | 사유가 비었거나 500자 초과, 기준 없는 기간, 허용하지 않는 정렬과 개수 | |
| 404 | `NOT_FOUND` | 없는 것, 탈퇴한 회원의 상세 | |

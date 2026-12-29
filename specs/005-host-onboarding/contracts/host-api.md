# 호스트 API 계약

응답 래퍼, 상태 코드, 목록, 동시 수정, 일시 형식은 [001 api-common](../../001-common-foundation/contracts/api-common.md)을 따른다.
아래에는 `data`에 담는 내용만 적는다. 로그인 없이 여는 API는 없다.

## 1. 입점 신청 (회원, C-14)

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/me/host-application` | | 200, 입점 상태 |
| `POST /api/me/host-application` | 호스트 정보 | 201, 입점 상태. 신청할 수 없는 상태면 409 `ALREADY_PROCESSED`(`currentStatus`는 `state` 값) |

호스트 정보:

```json
{
  "kind": "BUSINESS", "activityName": "흙과손", "intro": "…", "phone": "02-123-4567",
  "businessName": "흙과손 공방", "businessNumber": "123-45-67890"
}
```

입점 상태:

```json
{ "state": "REJECTED", "content": { }, "requestedAt": "…", "rejectReason": "…" }
```

- `state`는 `NONE`, `PENDING`, `REJECTED`, `APPROVED`, `SUSPENDED`, `RESIGNED`다([research.md](../research.md) R2).
- `content`는 호스트 정보다. `PENDING`과 `REJECTED`면 그 신청, `RESIGNED`면 보관한 프로필이고, 그 밖에는 `null`이다.
- 응답의 `phone`과 `businessNumber`는 어느 API든 숫자만이다. 요청에는 하이픈을 넣어도 된다.
- `requestedAt`은 `PENDING`과 `REJECTED`, `rejectReason`은 `REJECTED`에만 있다.

004의 `GET /api/me` 응답에는 `host`(참·거짓)를 더한다. 내 정보를 돌려주는 다른 API(`PUT /api/me`, `PUT /api/me/password`)도 같다.

## 2. 호스트 센터 (호스트)

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/host/me` | | 200, `activityName`, `status`, `suspension` |
| `GET /api/host/profile` | | 200, 프로필 |
| `PUT /api/host/profile` | `kind`, `intro`, `phone`, `businessName`, `businessNumber`, `profileImageId`, `spaceImageIds`, `version` | 200, 프로필 |
| `PUT /api/host/activity-name-request` | `activityName` | 200, 프로필. 심사 중인 요청이 있으면 새 이름으로 바꾼다 |
| `GET /api/host/resignation` | | 200, `blockedReasons`. 비어 있으면 그만둘 수 있다 |
| `POST /api/host/resignation` | | 200, `null` |

- `status`는 `ACTIVE`, `SUSPENDED`다. `suspension`은 정지 중일 때만 `{ "reason", "suspendedAt" }`이고 아니면 `null`이다.
- 프로필은 호스트 정보에 `profileImage`(001의 올리기 응답과 같은 모양 또는 `null`. 주소와 크기는 긴 변 800px로 줄인 사진의 것이다. 007 research R8), `spaceImages`(같은 모양의 배열), `nameRequest`, `version`을 더한 것이다.
- `nameRequest`는 마지막 활동명 변경 요청의 `{ "activityName", "status", "rejectReason", "requestedAt" }`이다. 요청이 없거나 마지막 요청이 승인되었으면 `null`이다.
- `PUT /api/host/profile`에 `activityName`을 넣어도 무시한다. `spaceImageIds`는 보이는 순서대로 3개까지이고 없으면 빈 배열이다. 같은 사진을 두 번 넣을 수 없다.
- 사진 올리기는 `POST /api/host/images`(001)를 쓴다. 정지 중에도 쓸 수 있다.

## 3. 관리자 콘솔 (최고 관리자, 운영 담당)

| API | 요청 | 성공 |
|---|---|---|
| `GET /api/admin/host-reviews` | 아래 조건 | 200, 관리 목록 |
| `GET /api/admin/host-reviews/pending-count` | | 200, `count` |
| `GET /api/admin/host-reviews/{id}` | | 200, 심사 상세 |
| `POST /api/admin/host-reviews/{id}/approval` | `version` | 200, `null` |
| `POST /api/admin/host-reviews/{id}/rejection` | `version`, `reason` | 200, `null` |
| `GET /api/admin/hosts` | 아래 조건 | 200, 관리 목록 |
| `GET /api/admin/hosts/{memberId}` | | 200, 호스트 상세 |
| `POST /api/admin/hosts/{memberId}/suspension` | `reason` | 200, `null` |
| `POST /api/admin/hosts/{memberId}/suspension-release` | | 200, `null` |

| 목록 | 조건 | 정렬(처음 값) | 행 |
|---|---|---|---|
| 심사 | `type`, `status`(생략하면 `PENDING`, 전체는 `ALL`), `requestedFrom`, `requestedTo`, `activityName` | `requestedAt`(오래된 순) | `id`, `type`, `activityName`, `previousActivityName`, `memberName`, `requestedAt`, `status` |
| 호스트 | `status`, `activityName`, `memberName`, `approvedFrom`, `approvedTo` | `activityName`(가나다순), `approvedAt` | `memberId`, `activityName`, `memberName`, `maskedPhone`, `status`, `approvedAt` |

- 처리 API는 내용을 돌려주지 않고 화면이 상세를 다시 읽는다. 개인정보 원본을 주는 곳을 상세 조회로 좁혀 012의 접근 기록이 빠지지 않게 한다.
- `maskedPhone`은 `010-****-5678`, `02-****-4567` 모양이다.
- 기간은 `2026-12-20` 형식의 KST 날짜이고 양 끝을 포함한다. 정렬 값이 같으면 `id` 순이다.
- 심사 상세: `id`, `type`, `status`, `memberId`, `memberName`, `requestedAt`, `rejectReason`, `version`.
  - 입점 신청이면 `content`(호스트 정보)와 `returning`(다시 입점인지), 활동명 변경이면 `activityName`, `previousActivityName`, `nameHistory`를 더한다.
- 호스트 상세: `memberId`, `memberName`, `status`, `approvedAt`, 호스트 정보, `profileImage`, `suspensions`, `nameHistory`.
  - `suspensions`: `action`, `reason`, `operatorName`, `createdAt`. 최신순이다.
  - `nameHistory`: `previousActivityName`, `activityName`, `operatorName`, `reviewedAt`. 최신순이다.

## 4. 오류 코드

| 상태 | `code` | 언제 | `details` |
|---|---|---|---|
| 422 | `HOST_NAME_TAKEN` | 다른 회원이 쓰거나 심사받는 활동명 | |
| 422 | `HOST_RESIGN_BLOCKED` | 그만둘 수 없음 | `reasons`: 5장의 값 중 해당하는 것 모두 |
| 400 | `VALIDATION_FAILED` | 입력 규칙 위반, 지금과 같은 활동명(`activityName`), 붙일 수 없는 사진(`profileImageId`, `spaceImageIds`), 4장이 넘거나 겹친 공간 사진(`spaceImageIds`) | |
| 409 | `ALREADY_PROCESSED` | 이미 처리한 심사, 지금 상태에서 할 수 없는 신청·정지·해제 | `currentStatus` |
| 409 | `CONFLICT_MODIFIED` | 프로필이 먼저 바뀜, 심사 중인 활동명이 그사이 바뀜 | |

## 5. 다른 spec이 붙는 곳

| 서비스 메서드 | 붙는 것 |
|---|---|
| 정지 | 공개 프로그램을 비공개로(006), 알림(009), 작업 기록(012) |
| 해제, 승인, 반려 | 알림(009), 작업 기록(012) |
| 그만두기와 막는 이유 조회 | `PUBLIC_PROGRAM`(006), `HOST_ACTIVE_BOOKING`(008). 005는 `SUSPENDED`만 만든다 |
| 심사 상세, 호스트 상세, 회원 이름으로 찾은 호스트 목록 | 접근 기록(012 FR-002) |
| 심사 중인 요청 취소(004의 탈퇴가 부른다) | 없음 |
| 호스트 데이터 삭제(004 `MemberPurgeService`가 부른다) | 파기 기록의 지운 항목(012 FR-004) |

- 변경은 모두 서비스의 공개 메서드에서 하고, 메서드 하나가 트랜잭션 하나다. 처리한 운영자를 인자로 받는다.

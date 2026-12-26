# Implementation Plan: 프로그램·일정

**Branch**: `docs/006-program-schedule` | **Date**: 2026-12-25 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/006-program-schedule/spec.md`

## Summary

활동 중인 호스트가 호스트 센터에서 프로그램을 만들어 공개하고(FR-001~FR-003, FR-005, FR-008, FR-009, FR-012), 일정을 등록·변경·취소하고(FR-004, FR-006, FR-007),
프로그램을 복제하거나 삭제한다(FR-010, FR-011).

기술 접근:

- 저장하는 상태는 작성 중·공개·비공개뿐이다. 일정의 상태, 예약 마감, 손님에게 보이는지는 요청할 때 서버가 계산한다(R1, R5, R6).
- 공개와 일정 추가는 호스트의 회원 행을 함께 잠가 정지·탈퇴·그만두기와 엇갈리지 않게 한다(R3).
- 프로그램과 그 일정의 변경은 프로그램 행 하나를 잠가 차례로 처리한다(R11).
- 주소 검색은 서버가 행정안전부 API를 인터페이스 뒤에서 부르고, 지역도 서버가 정한다(R7).
- 003, 004, 005가 006으로 넘긴 조건과 표시를 붙인다(R3, R9, R10, R13).
- 예약이 있어야 하는 제약은 만들지 않고, 008이 붙을 곳만 정한다(R12).

결정의 근거는 [research.md](research.md)에 있다.

## Technical Context

**Language/Version**: tech-stack 3장을 따른다(Java 21, TypeScript)

**Primary Dependencies**: 001~005의 구성을 그대로 쓴다. 외부 호출은 Spring의 `RestClient`를 쓰며 더하는 라이브러리는 없다

**Storage**: PostgreSQL 18. 새 테이블 네 개(`program`, `program_image`, `program_schedule`, `schedule_session`)

**Testing**: tech-stack 6장. 시각은 공통 시계를 바꿔, 주소 검색은 `sample` 구현과 가짜 HTTP 서버로 확인한다

**Target Platform**: 웹(호스트 센터, 관리자 콘솔), API 서버. 앱은 탈퇴가 막힌 이유의 안내만 더한다

**Project Type**: API 서버 + 웹 앱 + 모바일 앱 (한 저장소)

**Performance Goals**: spec에 수치 목표가 없다(SC-001은 사람이 등록하는 시간이다). 목록은 행마다 따로 조회하지 않는다

**Constraints**: 자동 테스트는 Docker와 외부 서비스 없이 돈다. 주소 검색은 3초 안에 답하거나 실패로 본다. 승인키는 로그에 남기지 않는다

**Scale/Scope**: 화면 4개(H-03~H-06), 새 API 17개, 기존 화면에 더하는 것 6개(A-06, A-07, A-14, C-18, H-09, 호스트 센터의 E-02)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 원칙 | 확인 | 결과 |
|---|---|---|
| I. 업무 규칙의 단일 원천 | 공개 조건, 일정 상태, 예약 마감, 손님에게 보이는지, 지역을 서버가 정한다. 화면이 계산하는 것은 H-06의 끝 시각 미리 보기뿐이다 | 통과 |
| II. 서버 측 권한 강제 | 호스트 API는 `HOST` 역할과 소유 확인, 관리자 API는 `@BackofficeOnly`로 막는다. 정지 여부는 잠근 뒤 다시 읽는다 | 통과 |
| III. 확정된 범위만 구현 | 예약, 안내, 운영자 비공개의 처리, 손님 화면은 만들지 않고 넘길 곳을 적었다. 새로 정한 규칙은 spec에 먼저 적었다 | 통과 |
| IV. 핵심 규칙 테스트 우선 | 상태 전이, 회차 규칙, 동시 처리, 권한, 삭제는 테스트를 먼저 쓴다. 화면 테스트는 핵심 흐름 세 개다 | 통과 |
| V. 외부 연동 분리 | 주소 검색을 `AddressSearch` 뒤에 두고 설정으로 고른다 | 통과 |
| 개발 환경 제약 | 자동 테스트와 e2e는 `sample` 구현으로 돈다. 개발 PC는 승인키가 없으면 `sample`로 띄운다 | 통과 |
| 기술 문서 준수 | 주소 검색 업체를 tech-stack 7장에 적었다 | 통과 |
| 개발 절차: 독립 검토 | 2026-12-25 `plan-reviewer`가 두 번 검토했다(1차 높음 0, 중간 6, 낮음 8. 고친 뒤 새 검토자의 2차 높음 0, 중간 5, 낮음 9). 원문으로 확인해 모두 반영했고, 결정이 필요한 것은 두 번 모두 세 가지씩 사용자와 정했다(아래 "사용자와 정한 것"). 주요 결정과 위험 후보를 적은 메모를 함께 넘겼다 | 통과 |
| 개발 절차: 구현 전 analyze | 2026-12-25 `/speckit-analyze`로 대조했다(CRITICAL 1, MEDIUM 4, LOW 5). 유형·소요 시간 규칙의 구현이 테스트보다 앞서던 작업 순서(원칙 IV)를 포함해 모두 반영했다 | 통과 |

Phase 1 설계 뒤 다시 확인: 통과. 설계 문서가 위 판단을 바꾸지 않는다.

## 사용자와 정한 것 (2026-12-25)

| 항목 | 결정 | 적은 곳 |
|---|---|---|
| 주소 검색 업체 | 행정안전부 도로명주소 API | tech-stack 7장, spec Assumptions |
| 탈퇴한 호스트의 프로그램 | 예약 기록이 없으면 모두 지우고, 있으면 제목·유형·일정만 남긴다. 끝 시각을 구할 소요 시간도 함께 남긴다 | spec FR-010 |
| 소요 시간을 늘려 회차가 겹칠 때 | 저장을 거절한다 | spec FR-004 |
| 진행 중인 과정형 일정 | 마지막 회차가 시작될 때까지 예정 탭에 둔다 | spec H-05 |
| 일정을 모두 지운 뒤의 유형 | 다시 바꿀 수 있다 | spec FR-002 |
| 상세 주소 | 공개할 때도 선택 입력 | spec FR-005 |
| 활성 예약이 있을 때의 소요 시간 | 바꿀 수 없다. 거절은 008이 만든다 | spec FR-001 |
| 한 번 공개한 뒤의 필수 항목 | 비공개 상태에서도 비울 수 없다 | spec FR-005 |
| 첫 회차가 시작된 일정의 정원 | 바꿀 수 없다 | spec FR-006 |

그 밖의 값(글자 수, 소요 시간 1~1,440분, 회차 100개, 3초)은 plan의 기본값이다.

## Project Structure

### Documentation (this feature)

```text
specs/006-program-schedule/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── program-api.md       # 프로그램, 일정, 주소 검색 API와 오류 코드
│   └── screens.md           # 경로, 응답에 따른 화면, 시안과 다른 곳
└── tasks.md                 # /speckit-tasks에서 만든다
```

### Source Code (repository root)

```text
server/src/main/java/com/gachibook/
├── common/
│   ├── address/             # AddressSearch, juso와 sample 구현
│   └── response/            # 고침: ErrorCode
├── program/                 # 프로그램, 사진 연결, 공개·삭제·복제, 손님에게 보이는 조건
│   └── schedule/            # 일정, 회차
├── category/                # 고침: 프로그램 수, 사용 중 삭제 거절
├── host/                    # 고침: 정지, 그만두기, 관리자 목록·상세
├── image/                   # 고침: 005의 사진 정리를 옮겨 와 프로그램 사진까지 넓힌다
└── member/                  # 고침: 탈퇴 거절, 개인정보 삭제

server/src/main/resources/db/migration/   # 테이블 네 개

packages/shared/src/         # 상태 이름, 가격 표시("무료")

web/src/
├── app/host/(center)/programs/           # H-03~H-06
├── components/program/                   # 프로그램·일정 양식, 주소 검색 창
├── components/image/ImagePicker.tsx      # 고침: 순서 바꾸기, 대표 표시
├── components/error/                     # 고침: 호스트 센터 E-02의 C-14 링크
└── app/admin/(console)/                  # 고침: hosts(A-06, A-07), categories(A-14)

mobile/src/components/member/ # 고침: 탈퇴가 막힌 이유
```

**Structure Decision**: 001의 기능별 패키지 구조를 따라 `program` 패키지를 더한다. 주소 검색은 파일 저장, 메일과 같이 `common` 아래에 둔다.

### 이미 있는 코드와 맞추기

- `ImagePicker`는 005의 프로필 사진과 001의 e2e 화면도 쓴다. 순서 바꾸기는 여러 장일 때만 보이게 한다.
- `ErrorPanel`에는 버튼을 더할 자리가 없다. 더할 링크를 받을 수 있게 하고, 호스트 센터의 E-02에서만 C-14 링크를 넘긴다.
- 사진 정리는 005의 작업이 `PROFILE`만 고르던 것을 넓힌다. 용도마다 붙은 곳을 확인하는 질의가 다르다.
- `packages/shared`의 `formatMoney`는 0원을 처리하지 않는다. 새 가격 함수가 이 함수를 감싼다.
- 테스트 기반의 `truncate`는 목록에 없는 테이블이 외래 키로 가리키면 거절된다. 새 테이블을 만드는 커밋에서 `member`와 `category`를 비우는 목록도 고친다.
- 003의 A-14 화면과 e2e에는 삭제가 늘 되는 것으로 되어 있다. 쓰는 수와 막힌 삭제를 더하며 함께 고친다.

### 앞서 있어야 하는 것

| 필요한 것 | 작업 |
|---|---|
| 회원 행 잠금, 탈퇴와 개인정보 삭제 서비스, 스케줄러와 ShedLock | 004 단위 A·B |
| 호스트와 승인, 테스트용 호스트를 만드는 도구 | 005 단위 A |
| 정지, 그만두기, 관리자 호스트 API, 사진 정리 | 005 단위 B |
| 카테고리 API와 A-14 | 003(병합됨) |
| A-06, A-07 화면 | 005 단위 C |
| 호스트 센터 뼈대와 H-09 | 005 단위 D |
| 실제 서버로 도는 e2e 환경 | 002 단위 C |
| C-18의 탈퇴 | 004 단위 C(웹), 단위 D(앱) |

프로그램과 일정의 서버는 005 단위 A 뒤에, 정지·탈퇴·그만두기·사진 정리와 잇는 일은 005 단위 B 뒤에 시작한다. 화면은 그 화면이 있는 단위 뒤에 시작한다.

## Complexity Tracking

constitution 위반이 없어 비워 둔다.

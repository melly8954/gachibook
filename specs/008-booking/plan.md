# Implementation Plan: 예약

**Branch**: `docs/008-booking` | **Date**: 2026-12-25 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/008-booking/spec.md`

## Summary

손님이 일정을 골라 예약을 신청하고(FR-001~FR-004, FR-013) 기한 안에 취소하거나 인원을 줄인다(FR-006, FR-015). 호스트는 예약을 확정, 거절, 취소하고
노쇼를 표시한다(FR-004, FR-010, FR-014). 기한이 지난 신청은 자동으로 거절되고 마지막 회차가 시작된 예약은 완료된다(FR-005, FR-008).

기술 접근:

- 신청은 일정 행을 잠그고 활성 예약의 인원을 더해 정원을 지킨다. 차지한 인원은 따로 저장하지 않는다(R1).
- 회원, 프로그램, 일정, 예약 순으로 잠가 탈퇴, 정지, 비공개, 일정 취소와 엇갈리지 않게 한다(R2).
- 상태는 한 곳에서만 바꾸고 바꿀 때마다 이력을 남긴다(R5, R9). 기한도 한 곳에서 계산한다(R6).
- 자동 거절과 완료는 10분마다 도는 작업이 처리한다(R7).
- 006과 007이 비워 둔 예약 관련 제약과 잔여석 표시를 008이 더한다([contracts/integration.md](contracts/integration.md) 2장).

결정의 근거는 [research.md](research.md)에 있다.

## Technical Context

**Language/Version**: tech-stack 3장을 따른다(Java 21, TypeScript)

**Primary Dependencies**: 001~007의 구성을 그대로 쓴다. 더하는 것은 없다

**Storage**: PostgreSQL 18. 새 테이블 두 개(`booking`, `booking_history`)와 시퀀스 하나

**Testing**: tech-stack 6장. 동시 신청은 내장 PostgreSQL에서, 기한은 공통 시계를 바꿔 확인한다

**Target Platform**: 웹(손님 웹, 호스트 센터), Android 앱(손님), API 서버

**Project Type**: API 서버 + 웹 앱 + 모바일 앱 (한 저장소)

**Performance Goals**: spec에 응답 시간 목표가 없다. 같은 일정의 신청만 차례로 처리하고 다른 일정은 기다리지 않게 한다(R1)

**Constraints**: 자동 테스트는 Docker 없이 돈다. 예약자의 이름, 연락처, 사유 글은 로그에 남기지 않는다

**Scale/Scope**: 화면 5개(C-04~C-06은 웹과 앱, H-07과 H-08은 웹), 새 API 16개, 예약 작업 1개, 006·007 화면과 API의 보완(탈퇴한 호스트의 프로그램 처리 포함)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 원칙 | 확인 | 결과 |
|---|---|---|
| I. 업무 규칙의 단일 원천 | 신청 조건, 전이, 기한, 금액을 서버가 정한다. 화면은 서버가 준 `availableActions`와 기한을 보인다. C-04에서 인원을 바꿀 때의 금액만 화면이 곱하고, 기록되는 값은 서버가 계산한다 | 통과 |
| II. 서버 측 권한 강제 | 손님은 자기 예약, 호스트는 자기 프로그램의 예약만 읽고 바꾼다. 남의 것은 404다. 호스트 API는 `HOST` 역할로 막는다 | 통과 |
| III. 확정된 범위만 구현 | 알림, 운영자 조회와 비공개는 만들지 않고 붙을 곳을 적었다. 시안에만 있는 진행 내역은 만들지 않는다. 006에 더하는 것은 006이 008 뒤에 적용한다고 적은 것이고, 007의 잔여석도 008의 규칙이 원천이다. 신청할 때의 가격 확인은 spec에 먼저 더했다 | 통과 |
| IV. 핵심 규칙 테스트 우선 | 정원, 전이, 기한, 권한, 겹침, 개인정보 삭제는 테스트를 먼저 쓴다. 화면 테스트는 핵심 흐름 두 개다 | 통과 |
| V. 외부 연동 분리 | 새 외부 연동이 없다. 지도는 007의 부품을 쓴다. 알림을 위한 내부 인터페이스를 미리 만들지 않는다 | 통과 |
| 개발 환경 제약 | 새 서비스가 없다. 앱은 실기기로 확인한다 | 통과 |
| 기술 문서 준수 | 잠금은 PostgreSQL, 작업은 Spring 스케줄러와 ShedLock, 목록 조회는 QueryDSL을 쓴다(tech-stack 4장, 8장) | 통과 |
| 개발 절차: 독립 검토 | 2026-12-25 `plan-reviewer`가 검토했다(높음 1, 중간 5, 낮음 11). 원문으로 확인해 모두 반영하거나 넘길 곳에 적었고, 결정이 필요한 것은 사용자와 정했다(아래 "사용자와 정한 것"). 고친 뒤 새 검토자가 한 번 더 검토했다(높음 0, 중간 5, 낮음 9). 이 지적도 모두 반영했다. 두 번 모두 주요 결정이나 고친 곳을 적은 메모를 함께 넘겼다 | 통과 |

Phase 1 설계 뒤 다시 확인: 통과. 설계 문서가 위 판단을 바꾸지 않는다.

## 사용자와 정한 것 (2026-12-25)

| 항목 | 결정 | 적은 곳 |
|---|---|---|
| 신청하는 사이 바뀐 가격 | 거절하고 새 금액을 보인 뒤 다시 신청하게 한다 | spec C-04 |
| 첫 회차가 시작된 일정 | 회차 일시를 바꿀 수 없다 | 006 spec FR-007 |
| C-04의 이탈 경고 | 보인다 | spec Clarifications |
| 기한이 지난 신청이 남은 일정의 취소 | 그 신청도 호스트 취소로 바꾼다 | spec Assumptions |
| 호스트가 탈퇴할 때 손님이 쓴 사유 글 | 함께 지운다 | spec Clarifications, data-model 4장 |
| 자동 거절과 완료의 반영 | 10분마다 확인한다. 그만큼 늦게 반영되는 것을 받아들인다 | spec Assumptions |

그 밖의 값(사유의 글자 수, 한 번에 확정하는 50건, 예약 번호의 모양)은 plan의 기본값이다.

## Project Structure

### Documentation (this feature)

```text
specs/008-booking/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── booking-api.md       # 손님과 호스트 API, 오류 코드
│   ├── integration.md       # 006·007 등 다른 spec과 만나는 곳
│   └── screens.md           # 경로, 응답에 따른 화면, 시안과 다른 곳
└── tasks.md                 # /speckit-tasks에서 만든다
```

### Source Code (repository root)

```text
server/src/main/java/com/gachibook/
├── common/response/         # 고침: ErrorCode
├── booking/
│   ├── core/                # 예약, 이력, 상태 전이, 기한, 자리 계산, 예약 번호
│   ├── guest/               # 신청, 내 예약, 손님 취소, 인원 줄이기
│   ├── host/                # 호스트 목록과 상세, 확정·거절·취소·노쇼, 여러 건 확정
│   └── job/                 # 자동 거절과 완료
├── member/                  # 고침: 탈퇴 거절, 개인정보 삭제
├── host/resignation/        # 고침: 그만두기 거절
└── program/                 # 고침: 006의 일정·프로그램 제약, 예약 수, 개인정보 삭제
    └── search/              # 고침: 007의 잔여석

server/src/main/resources/db/migration/   # 테이블 두 개, 시퀀스

packages/shared/src/         # 상태 이름, 예상 금액 계산

web/src/
├── app/(customer)/programs/[programId]/        # 고침: C-03의 "예약하기" 버튼
├── app/(customer)/programs/[programId]/book/   # C-04
├── app/(customer)/bookings/                    # C-05, C-06
├── app/(customer)/me/edit/                     # 고침: C-18의 탈퇴 창
├── app/host/(center)/                          # 고침: 메뉴의 "예약"과 처리 대기 건수
│   ├── bookings/                               # H-07, H-08
│   ├── programs/                               # 고침: H-03~H-06의 예약 수와 잠금
│   └── profile/                                # 고침: H-09의 그만두기
└── components/                                 # 인원 고르기, 표의 여러 건 고르기. 고침: 006의 프로그램·일정 양식

mobile/src/
├── app/programs/[programId]                    # 고침: C-03의 "예약하기" 버튼
├── app/programs/[programId]/book               # C-04
├── app/(tabs)/bookings                         # C-05
├── app/bookings/[id]                           # C-06
└── components/                                 # 예약 양식과 상세, 인원 고르기. 고침: C-18의 탈퇴 창
```

**Structure Decision**: 001의 기능별 패키지 구조를 따라 `booking` 패키지를 더한다. 전이와 자리 계산은 손님, 호스트, 작업, 006이 함께 부르므로 `core`에 모은다.

### 앞서 있어야 하는 것

| 필요한 것 | 어디서 |
|---|---|
| 회원 로그인, 탈퇴와 개인정보 삭제, 스케줄러와 ShedLock | 004 |
| 호스트 상태, 그만두기, 호스트 센터 뼈대와 메뉴 숫자 | 005 |
| 프로그램과 일정의 데이터, API, 화면 | 006 |
| C-03과 지도 부품, 앱의 프로그램 상세 | 007 |

[contracts/integration.md](contracts/integration.md)는 병합된 006, 007의 plan과 대조했다(2026-12-25). 단위별 시작 조건은 [tasks.md](tasks.md)의 "Dependencies"에 있다.

서버의 `core`와 `guest`는 006의 서버 뒤에, C-04의 진입과 C-06의 지도는 007 뒤에 시작한다.

## Complexity Tracking

constitution 위반이 없어 비워 둔다.

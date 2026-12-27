# Implementation Plan: 운영 관리

**Branch**: `docs/spec-011-operations` | **Date**: 2026-12-27 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/011-operations/spec.md`

## Summary

운영자가 모든 회원, 프로그램, 예약을 조회하고(FR-001, FR-003, FR-004) 문제가 있는 프로그램을 비공개로 내린다(FR-001).
회원과 예약 목록을 가린 값으로, 최고 관리자는 원본으로도 내려받는다(FR-005). 대시보드는 자리만 둔다(FR-002).

기술 접근:

- 비공개는 006이 만든 사유 열에 적는다(R1). 새 신청만 막고 이미 들어온 예약은 호스트가 평소처럼 처리한다(R2).
- 이메일과 연락처는 서버가 가려서 준다. 목록 응답에는 원본이 없다(R6).
- 파일은 엑셀이고 원본은 엑셀 자체의 AES 암호화를 건다. 비밀번호는 서버가 만들어 한 번 보인다(R7, R8).
- 기록(012)과 알림(009)은 처리마다 하나인 서비스 메서드에 붙는다([contracts/integration.md](contracts/integration.md)).

결정의 근거는 [research.md](research.md)에 있다.

## Technical Context

**Language/Version**: tech-stack 3장을 따른다(Java 21, TypeScript)

**Primary Dependencies**: 서버에 Apache POI(`poi-ooxml`)를 더한다. 웹에 더하는 것은 없다

**Storage**: PostgreSQL 18. 새 테이블과 열, 마이그레이션이 없다

**Testing**: tech-stack 6장. 내려받은 파일은 테스트에서 POI로 다시 읽어 확인한다

**Target Platform**: 웹(관리자 콘솔, 호스트 센터의 보완), API 서버

**Project Type**: API 서버 + 웹 앱 (한 저장소). 앱은 바뀌지 않는다

**Performance Goals**: spec에 응답 시간 목표가 없다. 10,000건 원본 파일을 개발 PC에서 2~3초에 만드는 것을 시험했다(R7)

**Constraints**: 자동 테스트는 Docker 없이 돈다. 이름, 이메일, 연락처, 열기 비밀번호는 로그에 남기지 않고, 가리지 않은 값을 디스크에 평문으로 쓰지 않는다

**Scale/Scope**: 관리자 화면 7개, 새 API 15개, 006의 복제와 H-03 보완, A-07의 링크. 한 번에 내려받는 것은 10,000건까지

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 원칙 | 확인 | 결과 |
|---|---|---|
| I. 업무 규칙의 단일 원천 | 가리기, 비공개할 수 있는지, 상한을 서버가 정한다. 화면은 `availableActions`를 따른다 | 통과 |
| II. 서버 측 권한 강제 | 모든 API에 역할 표시를 단다. 원본 내려받기는 다른 API로 나눠 최고 관리자만 허용한다 | 통과 |
| III. 확정된 범위만 구현 | 지표, 회원 정지, 운영자의 예약 처리는 만들지 않는다. 시안에만 있는 처리 이력도 만들지 않는다. 새로 정한 규칙은 011, 006, 008의 spec에 먼저 적었다 | 통과 |
| IV. 핵심 규칙 테스트 우선 | 권한, 비공개와 해제, 동시 처리, 가리기, 내려받기는 테스트를 먼저 쓴다. 화면 테스트는 핵심 흐름 두 개다 | 통과 |
| V. 외부 연동 분리 | 새 외부 연동이 없다. 파일 만들기는 내부 로직이라 추상화하지 않는다 | 통과 |
| 개발 환경 제약 | 새 서비스가 없다 | 통과 |
| 기술 문서 준수 | 파일 형식과 라이브러리를 tech-stack 4.5와 8장에 적었다 | 통과 |
| 개발 절차: 독립 검토 | 2026-12-27에 받아 반영했다. 아래 "독립 검토" | 통과 |

Phase 1 설계 뒤 다시 확인: 통과. 설계 문서가 위 판단을 바꾸지 않는다.

## 사용자와 정한 것 (2026-12-27)

| 항목 | 결정 | 적은 곳 |
|---|---|---|
| 내려받는 파일의 형식 | 가린 것과 원본 모두 엑셀 | spec FR-005, R7 |
| 원본의 열기 비밀번호 | 서버가 만들어 화면에 한 번 보인다 | spec FR-005, R8 |
| 비공개할 수 있는 상태 | 공개와 비공개. 작성 중은 뺀다 | spec FR-001, R1 |
| 비공개한 프로그램의 복제 | 해제할 때까지 거절한다 | 006 FR-011, R3 |
| 비공개한 프로그램의 신청됨 | 호스트가 확정할 수 있다. 스스로 비공개, 활동 정지와 같은 규칙으로 통일 | spec FR-001, R2 |

그 밖의 값(상한 10,000건, 호스트와 프로그램을 이름으로 찾는 것)은 plan의 기본값이다.

## Project Structure

### Documentation (this feature)

```text
specs/011-operations/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── operations-api.md    # 관리자 API, 파일 응답, 006 API의 변경, 오류 코드
│   ├── integration.md       # 006·008·009·012와 만나는 곳
│   └── screens.md           # 경로, 응답에 따른 화면, 시안과 다른 곳
└── tasks.md                 # /speckit-tasks에서 만든다
```

### Source Code (repository root)

```text
server/build.gradle                          # poi-ooxml
server/src/main/java/com/gachibook/
├── common/
│   ├── export/              # 엑셀 만들기, 암호화, 파일 응답, 상한
│   ├── privacy/             # 이메일 가리기
│   └── response/            # 고침: ErrorCode
├── member/
│   ├── account/             # 고침: 탈퇴 신청 시각 읽기
│   └── admin/               # A-08, A-09, 회원 내려받기
├── program/                 # 비공개와 해제. 고침: Program, 복제
│   ├── admin/               # A-10, A-11
│   └── schedule/            # 고침: 운영자용 일정 조회
└── booking/
    ├── core/                # 고침: 확정의 잠금
    ├── host/                # 고침: 확정
    └── admin/               # A-12, A-13, 회원의 예약 이력, 예약 내려받기

packages/shared/src/status/                  # 회원 상태, 이력 주체의 이름

web/src/
├── app/admin/(console)/page.tsx             # 고침: A-02
├── app/admin/(console)/members/             # A-08, A-09
├── app/admin/(console)/programs/            # A-10, A-11
├── app/admin/(console)/bookings/            # A-12, A-13
├── app/admin/(console)/hosts/               # 고침: A-07의 링크
├── app/host/(center)/                       # 고침: H-03의 복제
├── components/admin/                        # 메뉴, 내려받기 버튼과 비밀번호 창
└── lib/api/client.ts                        # 고침: 파일 받기
```

**Structure Decision**: 001의 기능별 패키지 구조를 따라 관리자 조회를 각 기능의 `admin`에 둔다. 비공개와 해제는 `Program`의 상태를 바꾸는 메서드가 패키지 안에만 열려 있어 006의 공개와 같은 패키지에 둔다.

### 앞서 있어야 하는 것

| 필요한 것 | 어디서 | 지금(2026-12-27) |
|---|---|---|
| 관리자 콘솔, 역할 표시, 목록 부품 | 002, 005 | 병합됨 |
| 프로그램, 일정, 호스트 센터 예약 화면 | 006, 008 | 병합됨 |
| 알림 저장 | 009의 단위 A | 구현 전. 문서는 병합됨 |
| 손님 홈의 배너와 추천 | 010의 단위 C | 구현 전. 문서는 병합됨 |

알림과 배너·추천의 확인을 뺀 나머지는 지금 시작할 수 있다. 알림은 011의 마지막 작업으로 009의 단위 A가 병합된 뒤에 붙이고, 그 전에는 011을 끝난 것으로 보지 않는다.

## 독립 검토

2026-12-27에 `plan-reviewer`가 원문과 대조해 12건(높음 1, 중간 5, 낮음 6)을 찾았고, 모두 원문에서 확인한 뒤 반영했다.

| 지적 | 반영 |
|---|---|
| 비공개와 활동 정지가 겹치면 005 FR-003과 부딪힘, 일정 취소가 "거절만"의 예외인데 spec에 없음, 스스로 비공개한 프로그램에 미치는 결과 | 신청됨의 확정을 막지 않기로 해 모두 없어졌다(사용자 결정, R2) |
| 복제 거절이 006의 문서와 테스트에 반영되지 않음, 008 research와 계약이 옛 내용 | 006과 008의 문서를 고치고, 고칠 테스트를 적었다 |
| 회원 상태 색을 contracts에서 정함 | ui-design 2장으로 옮겼다 |
| 알림을 언제 붙이는지 없음 | 011의 마지막 작업으로 정했다 |
| 절 번호, 접속 위치, 확인 창의 근거, A-10 시안의 기간, 알림을 붙일 때의 잠금 확인 | 해당 문서를 고쳤다 |

반영한 뒤 다시 검토받지는 않았다.

## Complexity Tracking

constitution 위반이 없어 비워 둔다.


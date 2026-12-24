# Implementation Plan: 호스트 입점·프로필

**Branch**: `docs/005-host-onboarding` | **Date**: 2026-12-25 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/005-host-onboarding/spec.md`

## Summary

회원이 웹에서 호스트 입점을 신청하고 운영자가 심사한다(FR-001, FR-002, FR-004). 호스트는 호스트 센터에서 프로필을 고치고 활동명 변경을 요청하며(FR-005, FR-006),
그만둘 수 있다(FR-008). 운영자는 호스트의 활동을 정지하고 해제한다(FR-003).

기술 접근:

- 지금의 호스트 정보와 심사 요청을 나눠 저장하고, 입점 신청과 활동명 변경은 심사 요청 하나로 다룬다(R1, R4).
- 활동명은 등록 테이블 하나로 중복을 막는다(R3).
- 호스트 상태가 걸린 처리는 004가 정한 회원 행 잠금을 함께 써서, 006의 공개와 008의 예약이 정지와 엇갈리지 않게 한다(R5).
- 쓰지 않는 프로필 사진은 예약 작업이 지운다. 탈퇴한 회원의 사진도 같은 작업이 지운다(R9).
- 005는 006과 008이 있어야 하는 조건과 화면을 만들지 않고, 붙을 곳만 정한다.

결정의 근거는 [research.md](research.md)에 있다.

## Technical Context

**Language/Version**: tech-stack 3장을 따른다(Java 21, TypeScript)

**Primary Dependencies**: 001~004의 구성을 그대로 쓴다. 더하는 것은 없다

**Storage**: PostgreSQL 18. 새 테이블 네 개(`host`, `host_review`, `host_name`, `host_suspension`)와 `stored_image`의 열 하나

**Testing**: tech-stack 6장. 사진 정리의 기한은 공통 시계를 바꿔 확인한다

**Target Platform**: 웹(손님 웹, 호스트 센터, 관리자 콘솔), API 서버. 앱은 안내 한 줄만 더한다

**Project Type**: API 서버 + 웹 앱 + 모바일 앱 (한 저장소)

**Performance Goals**: spec에 수치 목표가 없다. 회원 요청마다의 조회 수를 늘리지 않는다(R5)

**Constraints**: 자동 테스트는 Docker 없이 돈다. 호스트 연락처와 사업자 정보는 로그에 남기지 않는다

**Scale/Scope**: 화면 8개(C-14, H-01, H-02, H-09, A-04~A-07), 새 API 17개, 예약 작업 1개

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 원칙 | 확인 | 결과 |
|---|---|---|
| I. 업무 규칙의 단일 원천 | 입점 상태, 활동명 중복, 그만둘 수 없는 이유, 연락처 가림을 서버가 정한다. 화면은 결과만 보인다 | 통과 |
| II. 서버 측 권한 강제 | 호스트 API는 `HOST` 역할, 관리자 API는 `@BackofficeOnly`로 막는다. 역할은 요청마다 DB에서 읽는다. 호스트와 회원은 자기 데이터만 다룬다 | 통과 |
| III. 확정된 범위만 구현 | 프로그램, 예약, 알림, 운영 기록이 있어야 하는 것은 만들지 않고 넘길 곳을 적었다. 정지 중 제한은 spec이 적은 것만 둔다 | 통과 |
| IV. 핵심 규칙 테스트 우선 | 상태 전이, 활동명 중복, 동시 처리, 권한, 탈퇴 삭제는 테스트를 먼저 쓴다. 화면 테스트는 핵심 흐름 세 개다 | 통과 |
| V. 외부 연동 분리 | 사진 삭제를 `FileStorage` 인터페이스에 더한다. 다른 spec을 위한 내부 인터페이스는 미리 만들지 않는다 | 통과 |
| 개발 환경 제약 | 새 외부 서비스가 없다. 앱은 실기기로 확인한다 | 통과 |
| 기술 문서 준수 | 예약 작업은 004가 만든 스케줄러와 ShedLock을 쓴다(tech-stack 4.3) | 통과 |
| 개발 절차: 독립 검토 | 2026-12-25 `plan-reviewer`가 검토했다(높음 0, 중간 5, 낮음 11). 원문으로 확인해 모두 반영했고, 결정이 필요한 것은 사용자와 정했다(아래 "사용자와 정한 것") | 통과 |

Phase 1 설계 뒤 다시 확인: 통과. 설계 문서가 위 판단을 바꾸지 않는다.

## 사용자와 정한 것 (2026-12-25)

| 항목 | 결정 | 적은 곳 |
|---|---|---|
| 정지 해제의 사유 | 받지 않는다 | spec FR-003 |
| 심사 중인 회원의 탈퇴 | 심사 중인 요청을 취소한다. 철회해도 되살아나지 않는다 | spec FR-002, 004 spec FR-004 |
| 탈퇴 유예 중인 호스트 | 정지와 해제를 할 수 있다 | spec FR-003 |
| 활동명 비교 | 띄어쓰기와 영문 대소문자를 무시한다 | spec FR-001 |
| 호스트 연락처 | 휴대폰, 지역 번호, 070 | spec FR-001 |

그 밖의 값(글자 수, 사진 정리의 24시간과 1시간)은 plan의 기본값이다. 정지된 호스트가 탈퇴한 뒤 새로 가입하는 경우는 막지 않으며, 004의 결정에서 나온 남는 위험으로 적었다(R5).

## Project Structure

### Documentation (this feature)

```text
specs/005-host-onboarding/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── host-api.md          # 입점 신청, 호스트 센터, 관리자 API와 오류 코드
│   └── screens.md           # 경로, 응답에 따른 화면, 시안과 다른 곳
└── tasks.md                 # /speckit-tasks에서 만든다
```

### Source Code (repository root)

```text
server/src/main/java/com/gachibook/
├── common/
│   ├── privacy/             # 연락처 가림
│   ├── storage/             # 고침: FileStorage.delete
│   └── response/            # 고침: ErrorCode
├── image/                   # 고침: StoredImage의 지울 표시
├── member/                  # 고침: HOST 역할, 내 정보의 host, 탈퇴할 때 심사 취소, 개인정보 삭제
└── host/
    ├── profile/             # 호스트, 호스트 센터 API, 프로필 사진 정리 작업
    ├── review/              # 입점 신청, 활동명 변경 요청, 심사, 활동명 등록
    ├── suspension/          # 정지, 해제, 이력, 관리자 호스트 목록과 상세
    └── resignation/         # 그만두기

server/src/main/resources/db/migration/   # 테이블 네 개, stored_image의 열

packages/shared/src/         # 상태 이름, 지역 번호 표시

web/src/
├── app/(customer)/me/host-application/   # C-14
├── app/host/                # login(H-01), (center)/(H-02, H-09)
├── app/admin/(console)/     # host-reviews(A-04, A-05), hosts(A-06, A-07)
└── components/layout/       # 고침: ManageFrame의 메뉴 옆 숫자

mobile/src/app/(tabs)/me     # 고침: 웹에서 신청하라는 안내
```

**Structure Decision**: 001의 기능별 패키지 구조를 따라 `host` 패키지를 더한다.

### 이미 있는 코드와 맞추기

- 001의 사진·권한 테스트는 가짜 회원 역할로 `HOST`를 준다. 004가 만드는 실제 구현과 함께 쓰는 테스트 기반에 승인된 호스트를 만드는 도구를 더한다.
- `web/src/app/host/layout.tsx`의 메뉴 뼈대를 `(center)/layout.tsx`로 옮긴다. 001의 호스트 센터 e2e 화면과 `[...rest]`, `not-found.tsx`, `error.tsx`도 함께 옮겨 E-01이 메뉴 안에 보이게 한다.
- 관리자 콘솔의 메뉴와 로그인 확인은 002 단위 C가 만든 `(console)` 레이아웃에 항목만 더한다.

### 앞서 있어야 하는 것

| 필요한 것 | 작업 |
|---|---|
| 회원, 로그인, 회원 행 잠금 | 004 단위 A |
| 탈퇴와 개인정보 삭제 서비스, 스케줄러와 ShedLock | 004 단위 B |
| 운영자 로그인과 역할 표시 | 002 단위 A(병합됨) |
| 관리자 콘솔 뼈대, 실제 서버로 도는 e2e 환경 | 002 단위 C |
| 로그인 양식 부품, 웹 C-11 | 004 단위 C |
| 앱 C-11 | 004 단위 D |

서버는 004 단위 B 뒤에, 웹 화면은 002 단위 C와 004 단위 C 뒤에, 앱의 안내는 004 단위 D 뒤에 시작한다.

## Complexity Tracking

constitution 위반이 없어 비워 둔다.

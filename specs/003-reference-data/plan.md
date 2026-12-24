# Implementation Plan: 기준 데이터(카테고리·약관·가격 구간)

**Branch**: `docs/003-reference-data` | **Date**: 2026-12-24 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/003-reference-data/spec.md`

## Summary

콘텐츠 담당과 최고 관리자가 관리자 콘솔에서 카테고리, 약관 세 종류, 가격 구간을 관리하고(FR-001~FR-003), 손님이 웹과 앱에서 약관을 본다(C-15).
카테고리와 가격 구간의 손님용 조회 API, 가입 때 쓸 약관 동의 처리도 만든다. 이것을 쓰는 화면은 004, 006, 007, 010이 만든다.

기술 접근:

- 약관의 현재 버전은 조회할 때 시행일과 오늘(KST)을 비교해 정한다. 예약 작업을 쓰지 않는다(research R1).
- 이름 겹침, 구간 겹침, 시행 예정 버전 하나는 서비스가 확인하고 DB 제약으로 한 번 더 막는다(research R2, R9).
- 마크다운은 `packages/shared`에서 한 번 해석해 허용 서식만 남기고, 웹과 앱이 각자 그린다(research R5).
- 세 가지 처음 데이터는 Flyway로 넣는다(research R3).

## Technical Context

**Language/Version**: tech-stack 3장을 따른다(Java 21, TypeScript)

**Primary Dependencies**: 001의 구성에 아이콘(`lucide-react`)과
마크다운 해석(`mdast-util-from-markdown`, `micromark-extension-gfm-table`, `mdast-util-gfm-table`)을 더한다

**Storage**: PostgreSQL 18. 테이블 네 개(`category`, `terms_version`, `terms_consent`, `price_range`)

**Testing**: tech-stack 6장. 날짜 규칙은 공통 시계를 바꿔 확인한다

**Target Platform**: 001 plan과 같다

**Project Type**: API 서버 + 웹 앱 + 모바일 앱 (한 저장소)

**Performance Goals**: 수치 목표가 없다. 데이터가 적어(카테고리·가격 구간 수십 건) 매번 조회한다

**Constraints**: 바뀐 내용이 다음 조회 때 바로 보여야 한다(SC-001). 자동 테스트는 Docker 없이 돈다

**Scale/Scope**: 화면 6개(C-15, A-14, A-20, A-21, A-22, A-25), 손님 API 3개, 관리자 API 15개

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 원칙 | 확인 | 결과 |
|---|---|---|
| I. 업무 규칙의 단일 원천 | 현재 버전, 7일 규칙, 겹침, 빈틈을 서버가 판단한다. 화면은 표시 문구와 서식만 다룬다 | 통과 |
| II. 서버 측 권한 강제 | 관리자 API마다 역할을 확인한다. 로그인 없이 여는 것은 001 FR-023의 조회 세 개다 | 통과 |
| III. 확정된 범위만 구현 | 프로그램 수, 가입 화면, 작업 기록은 만들지 않고 넘길 곳을 research에 적었다. 약관 첫 버전과 페이지 예외는 spec에 먼저 적었다 | 통과 |
| IV. 핵심 규칙 테스트 우선 | 역할, 7일 규칙, 자정 전환, 동의 거절, 겹침(동시 요청 포함)은 테스트를 먼저 쓴다 | 통과 |
| V. 외부 연동 분리 | 외부 연동이 없다. 006·012를 위한 인터페이스를 미리 만들지 않는다 | 통과 |
| 개발 환경 제약 | 새 보조 서비스가 없다. 앱은 실기기로 확인한다 | 통과 |
| 기술 문서 준수 | 새로 고른 라이브러리는 tech-stack 5장에 올렸고, 4.3의 예약 작업에서 약관 시행일을 뺐다(2026-12-24 사용자 결정) | 통과 |
| 개발 절차: 독립 검토 | 2026-12-24 `plan-reviewer`가 검토했다. 지적은 원문으로 확인해 반영했고, 반영하지 않은 것과 이유는 아래에 있다 | 통과 |

Phase 1 설계 뒤 다시 확인: 통과. 설계 문서가 위 판단을 바꾸지 않는다.

독립 검토에서 반영하지 않은 것:

- 001 FR-007에 페이지 예외를 적자는 제안: 예외는 그 화면을 담당하는 003 spec에만 둔다(2026-12-24 사용자 결정).
- `ui-design.md`에 공통 모양을 올리자는 제안: 003에서 하지 않고 별도 작업에서 정한다(2026-12-24 사용자 결정). 안건은 [contracts/screens.md](contracts/screens.md) 2장에 있다.

## Project Structure

### Documentation (this feature)

```text
specs/003-reference-data/
├── plan.md              # 이 문서
├── research.md          # Phase 0: 결정과 근거, 다른 plan에 넘기는 것
├── data-model.md        # Phase 1: 테이블 네 개, 약관 상태, 아이콘 목록
├── quickstart.md        # Phase 1: 검증 안내
├── contracts/
│   ├── api.md           # 손님·관리자 API, 오류 코드, 가입 동의 서비스
│   └── screens.md       # 화면 경로, 시안과 문서의 차이
└── tasks.md             # /speckit-tasks에서 만든다
```

### Source Code (repository root)

```text
server/src/main/java/com/gachibook/
├── category/                    # 카테고리, CategoryIcon, 손님·관리자 API
├── terms/                       # 약관 버전, 상태 판단, 동의 기록과 가입 동의 서비스, 손님·관리자 API
├── pricerange/                  # 가격 구간, 빈틈 계산, 손님·관리자 API
└── common/
    ├── response/ErrorCode.java  # 기능별 코드 5개를 더한다
    └── security/PublicApis.java # 손님 조회 3개를 더한다
server/src/main/resources/db/migration/   # 테이블과 처음 데이터

packages/shared/src/
├── richText/                    # 마크다운 해석과 허용 서식
├── terms/                       # 약관 종류와 경로 이름의 대응, 상태 이름
└── format/                      # 가격 구간 표시 문구, 시각 없는 날짜 표기

web/src/
├── app/(customer)/terms/        # C-15
├── app/admin/categories/        # A-14
├── app/admin/terms/             # A-20, A-21, A-22
├── app/admin/price-ranges/      # A-25
└── components/                  # 마크다운 본문, 카테고리 아이콘

mobile/src/
├── app/terms/                   # C-15
└── components/                  # 마크다운 본문
```

**Structure Decision**: 001의 구조를 그대로 쓰고, 서버는 기능별 패키지 세 개를 더한다. 세 데이터는 서로 기대지 않으므로 한 패키지로 묶지 않는다.
앱의 카테고리 아이콘 부품과 `lucide-react-native` 추가는 003 화면에서 쓰지 않으므로 007·010의 앱 화면을 만들 때 한다.

### 구현 순서의 전제

- 서버와 공통 패키지: 001의 서버 권한, 동시 수정과 목록이 develop에 있으면 시작할 수 있다.
- 화면: 001의 웹 공통 화면과 앱 공통 화면이 develop에 있어야 한다.
- 관리자 화면을 로그인해서 확인하는 일: 002가 있어야 한다.

## Complexity Tracking

constitution 위반이 없어 비워 둔다.

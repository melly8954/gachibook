# Implementation Plan: 프로그램 탐색

**Branch**: `docs/007-program-search` | **Date**: 2026-12-25 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/007-program-search/spec.md`

## Summary

손님이 로그인하지 않고 웹과 앱에서 공개 프로그램을 키워드와 조건으로 찾고(FR-001, FR-004), 상세에서 일정과 장소를 보고(FR-001, FR-002), 링크를 공유한다(FR-003).

기술 접근:

- 새 테이블 없이 006의 프로그램과 일정을 읽는다. 신청 가능 여부, 임박·마감 표시, 잔여석은 요청할 때 서버가 정한다(R1).
- 목록은 DB에서 프로그램마다 묶어 정렬하고 커서로 이어 부른다. 카드에 필요한 데이터는 한 번에 읽는다(R2, R4).
- 지도는 카카오맵을 인터페이스 뒤에 두고, 좌표를 저장하지 않는다. 앱은 웹의 지도 화면을 웹뷰로 보인다(R7).
- 프로그램과 프로필 사진을 올릴 때 크기를 줄인 JPG를 함께 만든다(R8).
- 예약이 있어야 하는 잔여석과 "예약하기"는 008이 붙을 곳만 정한다(R1, R13).

결정의 근거는 [research.md](research.md)에 있다.

## Technical Context

**Language/Version**: tech-stack 3장을 따른다(Java 21, TypeScript)

**Primary Dependencies**: 001~006의 구성을 그대로 쓴다. 더하는 것은 앱의 `react-native-webview`와 웹이 불러오는 카카오맵 JavaScript SDK와 카카오톡 공유용 카카오 JavaScript SDK다

**Storage**: PostgreSQL 18. 새 테이블은 없고 `stored_image`에 열 하나를 더한다. 최근 검색어는 기기에만 둔다

**Testing**: tech-stack 6장. 시각은 공통 시계를 바꿔 확인한다. 지도는 자동 테스트에서 부르지 않는다

**Target Platform**: 손님 웹, Android 앱, API 서버

**Project Type**: API 서버 + 웹 앱 + 모바일 앱 (한 저장소)

**Performance Goals**: spec에 수치 목표가 없다. 목록의 조회 수가 프로그램 수에 따라 늘지 않게 한다

**Constraints**: 자동 테스트는 Docker와 외부 서비스 없이 돈다. 카카오의 좌표는 저장하지 않는다. 호스트 연락처는 응답에 넣지 않는다

**Scale/Scope**: 화면 2개(C-02, C-03을 웹과 앱에), 지도 전용 웹 화면 1개, 새 API 3개

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 원칙 | 확인 | 결과 |
|---|---|---|
| I. 업무 규칙의 단일 원천 | 보이는 조건, 신청 가능 여부, 임박·마감, 잔여석을 서버가 정한다. 화면은 받은 값의 문구만 보이고, 빠른 날짜를 날짜 두 개로 바꾸는 것은 입력 편의다 | 통과 |
| II. 서버 측 권한 강제 | 네 API는 001 FR-023이 허용한 조회다. 볼 수 없는 프로그램은 서버가 거절하고, 손님에게 주지 않을 정보는 응답에 넣지 않는다 | 통과 |
| III. 확정된 범위만 구현 | 예약, 홈, 인기 검색어, 내 주변 검색은 만들지 않는다. 새로 정한 규칙은 spec에 먼저 적었다 | 통과 |
| IV. 핵심 규칙 테스트 우선 | 보이는 조건, 일정 상태와 경계 시각, 임박 표시, 정렬과 커서는 테스트를 먼저 쓴다. 화면 테스트는 핵심 흐름 세 개다 | 통과 |
| V. 외부 연동 분리 | 지도를 `MapProvider` 뒤에 두고 설정으로 고른다. 줄인 사진도 `FileStorage`로 저장한다 | 통과 |
| 개발 환경 제약 | 지도 없이(`none`) 개발하고 테스트한다. 앱은 실기기로 확인한다 | 통과 |
| 기술 문서 준수 | 지도 업체를 tech-stack 7장에 적었다 | 통과 |
| 개발 절차: 독립 검토 | 아래 "독립 검토" | 통과 |

Phase 1 설계 뒤 다시 확인: 통과. 설계 문서가 위 판단을 바꾸지 않는다.

## 사용자와 정한 것 (2026-12-25)

| 항목 | 결정 | 적은 곳 |
|---|---|---|
| 지도 업체 | 카카오맵 | tech-stack 7장, spec Assumptions |
| 날짜 조건의 기준 | 카드의 일정, 정렬, "예약 가능한 것만"이 모두 고른 기간의 일정만 본다 | spec C-02, "프로그램 카드" |
| 시작 전 일정이 없는 공개 프로그램의 상세 | 내용을 보이고 신청할 수 있는 일정이 없다고 안내한다 | spec FR-001, C-03 |
| 정원도 차고 예약 마감도 지난 일정 | "예약 마감"으로 보인다 | spec "프로그램 카드", C-03 |
| 카드의 "외 N개" | 카드에 나온 일정과 같은 종류의 나머지 일정만 센다 | spec "프로그램 카드" |

그 밖의 값(검색어 100자, 사진 800px·1,600px, 지도 10초, 미리보기 3초)은 plan의 기본값이다.

## 다른 plan과 맞출 것

006과 008의 plan은 007을 쓸 때 병합 전의 초안이었다. 문서는 006, 007, 008 순서로 병합한다. 지금은 모두 병합됐고, 병합된 문서와 다시 대조해 아래가 맞는 것을 확인했다(2026-12-25).

- 006: 테이블과 열 이름, `GuestVisibility`, FR-005의 예외
- 008: C-04의 경로, 잔여석을 더할 두 곳, C-03의 "예약하기" 버튼(웹과 앱), C-06이 쓰는 지도 부품, 함께 쓰는 문구와 회차 표기

## 독립 검토 (2026-12-25)

`plan-reviewer`가 높음 0건, 중간 5건, 낮음 12건을 찾았다. 원문과 대조해 모두 반영했다.

- 중간: 조건을 바꾼 뒤의 스크롤 복원, "예약하기" 버튼을 만드는 곳, 006 FR-005의 예외, 잔여석을 계산하는 두 자리, 목록에서 빠진 지역 조건
- 006과 008의 문서를 고쳐야 풀리던 두 가지(006 FR-005의 예외, "예약하기" 버튼)는 006과 008에 반영됐다.

## 구현 전 분석 (2026-12-25)

`/speckit-analyze`가 CRITICAL과 HIGH 0건, MEDIUM 7건, LOW 5건을 찾았고 모두 반영했다.

- 마감과 만석이 겹친 일정의 표시와 "외 N개"가 세는 일정은 사용자가 plan의 기본값대로 확정해 spec에 적었다.
- 사진 정리가 줄인 사진까지 지우도록 006 T040과 T046에도 적었다.

## Project Structure

### Documentation (this feature)

```text
specs/007-program-search/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── program-search-api.md   # 목록, 상세, 지역 API와 오류 코드
│   └── screens.md              # 경로, 응답에 따른 화면, 시안과 다른 곳
└── tasks.md
```

### Source Code (repository root)

```text
server/src/main/java/com/gachibook/
├── common/
│   ├── security/            # 고침: PublicApis(3개)
│   └── response/            # 고침: ErrorCode
├── image/                   # 고침: 줄인 사진 만들기, 주소 고르기, 함께 지우기
└── program/                 # 고침(006): H-03의 대표 사진 주소
    └── search/              # 목록, 상세, 지역, 카드, 일정 상태

server/src/main/resources/db/migration/   # stored_image의 열

packages/shared/src/         # 빠른 날짜, 회차·소요 시간 표기, 최근 검색어, 카테고리 색 순서, 안내 문구

web/src/
├── app/(customer)/programs/ # C-02, [programId](C-03, 메타 태그)
├── app/embed/map/           # 앱이 보이는 지도
├── components/program/      # 프로그램 카드, 필터, 일정 목록
├── components/list/         # 고침: CursorList의 겹침 제거
└── lib/map/                 # MapProvider, kakao와 none

mobile/src/
├── app/(tabs)/programs.tsx  # C-02
├── app/programs/[programId].tsx # C-03
├── components/program/      # 카드, 필터, 일정 목록, 지도(웹뷰)
├── components/category/     # 카테고리 아이콘(003이 넘긴 것)
└── components/list/         # 고침: CursorList의 겹침 제거
```

**Structure Decision**: 001의 기능별 패키지 구조를 따르고, 손님용 조회는 006의 `program` 아래 `search`로 나눈다. 카드 부품은 010도 쓴다.

### 이미 있는 코드와 맞추기

- 웹과 앱의 `CursorList`는 받은 쪽을 그대로 이어 붙인다. 001의 e2e와 개발 화면도 쓰므로 `itemKey`로 겹친 것만 빼고, 다음 쪽이 없을 때만 빈 목록 안내를 보인다.
- 웹의 `useScrollRestore`는 목록을 처음 열 때의 주소로 자리를 저장한다. C-02는 조건을 바꾸면 주소만 바뀌므로 그대로 쓰면 상세에서 돌아올 때 자리를 찾지 못한다(001 FR-008).
  조건이 담긴 주소를 `CursorList`의 `key`로 주어 다시 열리게 하고, e2e로 확인한다.
- `web/src/lib/list/listParams.ts`는 관리 목록용이다(쪽 번호, 값 하나씩). C-02의 여러 값 조건은 따로 만든다.
- 화면의 오류 분류(`errorKind`)는 404를 모두 E-01로 보낸다. C-03이 `PROGRAM_UNAVAILABLE`을 먼저 확인한다.
- 웹 `customerTabs.ts`와 앱 `(tabs)/_layout.tsx`의 007 TODO를 지운다.
- 줄인 사진을 만들면 올리는 시간이 늘어난다. 사진은 한 번만 풀어 세 파일을 만든다.

### 앞서 있어야 하는 것

| 필요한 것 | 작업 |
|---|---|
| 프로그램, 일정, 보이는 조건, 가격 표시 함수 | 006의 서버와 `packages/shared` |
| 호스트 프로필, 사진 정리 작업 | 005 단위 A·B |
| 카테고리, 가격 구간 조회 API | 003(병합됨) |
| 웹·앱 공통 화면과 목록 부품 | 001 단위 D·E(병합됨) |
| 실제 서버로 도는 e2e 환경 | 002 단위 C |

서버는 006의 프로그램·일정 서버 뒤에 시작한다. 줄인 사진은 005 단위 B 뒤면 006과 관계없이 먼저 만들 수 있다.

## Complexity Tracking

constitution 위반이 없어 비워 둔다.

# Implementation Plan: 손님 첫 화면·공지

**Branch**: `docs/spec-010-home-content` | **Date**: 2026-12-27 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/010-home-content/spec.md`

## Summary

콘텐츠 담당이 배너, 추천 프로그램, 공지를 관리하고(FR-001~FR-003), 손님은 웹과 앱의 홈과 공지에서, 호스트는 호스트 센터의 공지에서 본다(FR-003, FR-004).

기술 접근:

- 보이는지는 저장하지 않고 조회할 때의 시각과 연결 대상의 상태로 서버가 정한다. 프로그램의 조건은 006의 `GuestVisibility`를 쓴다(R1, R3, R7).
- 홈은 API 하나로 배너, 추천, 곧 열리는 프로그램을 준다. 카드와 목록은 007의 것을 쓴다(R8).
- 공지 본문의 이미지는 주소 대신 번호로 적고, 003의 마크다운 해석 함수를 넓혀 웹과 앱이 함께 쓴다(R6).
- 배너와 공지 사진도 줄인 JPG를 만들고 사진 정리에 넣는다(R5).
- 운영 안내 알림은 009의 알림함이 생긴 뒤 별도 단위로 붙인다(R9).

결정의 근거는 [research.md](research.md)에 있다.

## Technical Context

**Language/Version**: tech-stack 3장을 따른다(Java 21, TypeScript)

**Primary Dependencies**: 001~008의 구성을 그대로 쓴다. 더하는 라이브러리는 없다

**Storage**: PostgreSQL 18. 새 테이블 4개(`notice`, `notice_image`, `banner`, `recommended_program`)

**Testing**: tech-stack 6장. 시각은 공통 시계를 바꿔 확인한다

**Target Platform**: 손님 웹, Android 앱, 호스트 센터, 관리자 콘솔, API 서버

**Project Type**: API 서버 + 웹 앱 + 모바일 앱 (한 저장소)

**Performance Goals**: spec에 수치 목표가 없다. 홈의 조회 수가 배너와 추천의 수에 따라 늘지 않게 한다

**Constraints**: 바꾼 내용이 다음 조회에 바로 보여야 하므로(SC-001) 서버에 캐시를 두지 않는다. 자동 테스트는 Docker와 외부 서비스 없이 돈다

**Scale/Scope**: 화면 9개(C-01, C-12, C-13은 웹과 앱에, H-10, A-15~A-19)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 원칙 | 확인 | 결과 |
|---|---|---|
| I. 업무 규칙의 단일 원천 | 노출 기간, 보이는 조건, 6개 제한, 안 보이는 이유, 공지 상태를 서버가 정한다. 화면이 하는 2:1 안내는 거절하지 않는 입력 편의다 | 통과 |
| II. 서버 측 권한 강제 | 관리자 API는 `@CmsOnly`, 호스트 공지는 `/api/host/**`의 역할로 막는다. 호스트 대상 공지는 손님 API에서 404다 | 통과 |
| III. 확정된 범위만 구현 | 새로 정한 규칙은 spec에 먼저 적었다. 시안에만 있는 홈 검색창과 서식 버튼은 만들지 않는다. 바닥 영역은 2026-12-28 QA에서 넓은 화면에 두기로 했다(spec Clarifications) | 통과 |
| IV. 핵심 규칙 테스트 우선 | 보이는 조건과 경계 시각, 공지의 전이, 권한, 알림을 한 번만 보내는 것은 테스트를 먼저 쓴다. Playwright는 핵심 흐름 하나이고, 부품 테스트는 quickstart 3장의 것만 둔다 | 통과 |
| V. 외부 연동 분리 | 새 외부 연동이 없다. 사진은 `FileStorage`로 저장한다. 009를 위한 내부 인터페이스를 미리 만들지 않는다 | 통과 |
| 개발 환경 제약 | 새 서비스가 없다. 앱은 실기기로 확인한다 | 통과 |
| 기술 문서 준수 | 작업은 Spring 스케줄러와 ShedLock, 목록은 QueryDSL을 쓴다. tech-stack 4.3의 "공지 예약 게시"는 작업이 하는 일에 맞게 고쳤다(R3, R9) | 통과 |
| 개발 절차: 독립 검토 | 아래 "독립 검토" | 통과. 지적 12건을 반영했다 |

Phase 1 설계 뒤 다시 확인: 통과. 설계 문서가 위 판단을 바꾸지 않는다.

## 사용자와 정한 것 (2026-12-27)

| 항목 | 결정 | 적은 곳 |
|---|---|---|
| 배너가 연결한 프로그램에 예약 가능한 일정이 없을 때 | 상세를 볼 수 있으면 배너를 그대로 보인다 | spec FR-001 |
| 2:1이 아닌 배너 이미지 | 알리고 저장은 받는다 | spec FR-001, A-16 |
| 공지 삭제 | 게시 전인 공지만 | spec FR-003, A-19 |
| 확인 창 | 배너와 공지를 삭제할 때만 | spec A-16, A-17, A-19 |
| 알림이 나가기 전에 숨긴 운영 안내 공지 | 다시 보일 때 알림을 보낸다 | spec FR-003 |
| 배너 자동 넘김 | 저절로 넘긴다. 마지막 다음에 첫 배너가 이어진다. 버튼을 마우스로 눌러도 이어 넘긴다 | spec C-01 |

그 밖의 값은 plan의 기본값이다. 이 가운데 spec에도 적은 것은 같은 프로그램을 추천에 한 번만 넣는 것, A-17을 쪽으로 나누지 않는 것,
게시한 공지의 게시 시각을 바꿀 수 없는 것, 넓은 화면의 홈 배치, 배너를 넘기는 간격(5초)과 멈추는 조건이다.
앞의 네 가지는 사용자에게 확인을 요청했고 바꾸자는 의견이 없었다.

## 독립 검토 (2026-12-27)

`plan-reviewer`가 작성 맥락 없이 검토했다. 주요 결정과 위험 후보를 적은 메모를 함께 넘겼다. 높음 0건, 중간 5건, 낮음 7건, 결정 필요 2건이다.
원문과 코드로 확인했고 12건 모두 맞아 반영했다.

| 지적 | 반영한 곳 |
|---|---|
| 알림 열을 더할 때 게시 예약이던 운영 안내 공지의 알림이 빠짐 | R9, data-model 1장 |
| 알림 작업이 `version`을 올려 운영자에게 거짓 충돌이 남 | R9 |
| A-16에서 고른 프로그램이 보이는지 알 수 없음 | home-api 3장 `visible` |
| 활동명이 없는 추천 줄 | home-api 3장 |
| 사진 정리의 근거에 010이 빠짐 | tech-stack 4.3 |
| 삭제와 숨김 버튼의 자리, 배너의 모양이 기준 문서에 없음 | ui-design 6장, 8장 |
| 대상을 바꾸지 않는 배너 수정의 조건 | home-api 3장, data-model 3장 |
| 본문 이미지가 빠지지 않는다는 이유가 정확하지 않음 | R6 |
| 카테고리만 실패했을 때의 처리 | R8, screens 2장 |
| 비공개 프로그램을 추천에 받는 이유의 표현 | R7 |
| 게시한 뒤 대상을 바꾸는 경우 | R9 "남는 위험" |

결정 필요 2건은 사용자에게 물어 위 "사용자와 정한 것"에 적었다.

**추가 검토**: 배너 자동 넘김(R11, ui-design 8장)은 첫 검토 뒤에 정한 것이라 따로 한 번 더 검토받았다. 멈추는 조건과 기존 부품에 관한 메모를 함께 넘겼다.
높음 0건, 중간 5건, 낮음 7건, 결정 필요 2건이며 12건 모두 반영했다. 초점과 마우스의 범위, 번호를 정하는 방법, 배너가 바뀌었을 때, 멈춘 상태의 규칙은 spec C-01과 R11에,
확인할 것은 quickstart 3장에, 시안과 다른 곳은 screens 3장에 적었다. 결정 필요 2건은 사용자에게 물었다.
끝없이 이어지는 모양은 검토자가 만드는 부담이 가장 크다고 본 선택지다. 고른 뒤에 정한 복제본의 처리(R11)는 검토를 받지 않았으므로 T048, T059와 실기기로 확인한다.

## Project Structure

### Documentation (this feature)

```text
specs/010-home-content/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── home-api.md   # 홈, 공지, 배너, 추천 API와 오류 코드
│   └── screens.md    # 경로, 이동, 시안과 다른 곳
└── tasks.md          # /speckit-tasks가 만든다
```

### Source Code (repository root)

```text
server/src/main/java/com/gachibook/
├── common/
│   ├── security/     # 고침: PublicApis(3개)
│   └── response/     # 고침: ErrorCode
├── image/            # 고침: ImagePurpose, ImageCleanup, ImageCleanupJob
├── program/search/   # 고침: ProgramSearchService(곧 열리는 프로그램)
├── notice/           # 공지: 손님, 호스트, 관리자 API와 알림 작업
└── home/             # 홈 API
    ├── banner/       # 배너
    └── recommend/    # 추천 프로그램, 고를 프로그램 찾기

server/src/main/resources/db/migration/   # 새 테이블, 알림 열

packages/shared/src/  # richText(이미지 블록), home(배너 넘기기와 가는 경로), 상태 이름

web/src/
├── app/(customer)/page.tsx       # C-01
├── app/(customer)/notices/       # C-12, [id](C-13)
├── app/(customer)/settings/      # 고침: 공지사항 줄
├── app/host/(center)/notices/    # H-10
├── app/admin/(console)/banners/, recommended-programs/, notices/   # A-15~A-19
├── components/home/              # 배너, 카테고리, 배너 양식
├── components/notice/            # 공지 양식
├── components/program/           # 고침: ProgramCard(2열, 가로 모양)
├── components/richText/          # 고침: 이미지 블록
├── components/admin/AdminMenu.tsx, components/host/HostCenter.tsx   # 고침: 메뉴
└── e2e(web/e2e/)                 # 핵심 흐름 하나

mobile/src/
├── app/(tabs)/index.tsx          # C-01
├── app/notices/                  # C-12, [id](C-13)
├── app/settings.tsx              # 고침: 공지사항 줄
└── components/home/, components/program/, components/richText/
```

**Structure Decision**: 001의 기능별 패키지 구조를 따른다. 공지는 홈과 따로 쓰이므로 `notice`로 나눈다.

### 구현 순서

배너가 공지를 가리키므로 공지를 먼저 만든다. 아래는 큰 순서다. 단위, 브랜치, 시작 조건은 [tasks.md](tasks.md)의 "단위별 PR"이 원천이다.

| 순서 | 내용 | 앞서 있어야 하는 것 |
|---|---|---|
| 1 | 공지: 서버, 관리자 콘솔, 손님 웹, 호스트 센터 | 001~003(병합됨) |
| 2 | 배너와 추천: 서버, 관리자 콘솔. 홈 API | 1, 006~008의 서버(병합됨) |
| 3 | 홈: 손님 웹 | 2, 007의 카드(병합됨) |
| 4 | 앱: 홈, 공지 | 1, 2 |
| 5 | 운영 안내 알림: 서버, A-19의 인원 | 1, 009의 알림함 |

- 5가 끝나기 전에는 A-19의 운영 안내 칸에 알림이 간다고 적지 않는다.
- 008의 호스트 센터 화면(메뉴의 "예약")과 009가 `HostCenter.tsx`의 메뉴를 함께 고친다. 늦게 병합하는 쪽이 순서를 맞춘다.

### 이미 있는 코드와 맞추기

- `ImageCleanup.isUsed`는 `BANNER`, `NOTICE`를 늘 쓰는 것으로 본다. 정리 대상에 넣을 때 이 부분을 함께 바꾼다.
- `ImageResizeTest`의 "배너는 줄인 사진을 만들지 않는다"는 반대로 바꾼다. 007 quickstart의 같은 줄은 그때의 기록이라 두고 고치지 않는다.
- `ProgramCardService.getCards`는 겹치지 않는 번호를 받는다. 추천의 유일 제약이 이를 지킨다.
- `parseRichText`를 쓰는 곳은 약관의 웹과 앱이다. 사진 목록을 넘기지 않으면 결과가 같아야 한다.
- 웹과 앱의 홈은 지금 제목만 있는 임시 화면이다. TODO를 지운다.

## Complexity Tracking

constitution 위반이 없어 비워 둔다.

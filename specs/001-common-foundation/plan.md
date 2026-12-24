# Implementation Plan: 공통 기반

**Branch**: `docs/001-common-foundation` | **Date**: 2026-12-20 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/001-common-foundation/spec.md`

## Summary

모든 기능 spec이 올라설 공통 기반을 만든다. 저장소에 서버(`server/`), 웹(`web/`), 앱(`mobile/`)과 공통 패키지(`packages/`)의 뼈대를 세운다.
그 위에 다섯 역할의 구분과 서버의 권한 확인(FR-001, FR-002), 손님 웹·호스트 센터·관리자 콘솔·앱의 채널 분리(FR-003),
공통 화면 규칙(FR-004~FR-020), 사진 올리기(FR-021), 동시 수정 거절(FR-022), 로그인 전 방문자의 범위(FR-023)를 공통 부품으로 둔다.

기술 접근:

- 서버는 Spring Security에서 모든 요청을 기본으로 거부한다. 영역(손님·호스트·관리자)별 경로 규칙, 요청마다 DB에서 읽은 역할, 서비스의 소유 확인으로 권한을 판단한다.
- 웹은 Next.js 하나에 손님 웹(`/`), 호스트 센터(`/host`), 관리자 콘솔(`/admin`)을 둔다. 웹과 API는 같은 출처로 보이게 한다(개발에서는 Next.js가 `/api`를 Spring 서버로 전달).
- 동시 수정은 JPA 버전 열로 막고, 성공과 오류 응답은 모두 공통 래퍼 `ApiResult`로 돌려준다.
- 서버 설정은 Spring 프로필 `local`·`dev`·`prod`로 나누고, 테스트 전용 설정은 테스트 폴더에만 둔다(research R16).
- 기술 선택의 원천은 [docs/tech-stack.md](../../docs/tech-stack.md)이며, 이 plan은 그 문서가 001 plan으로 넘긴 것을 정한다. 결정의 근거는 [research.md](research.md)에 있다.

## Technical Context

**Language/Version**: Java 21, TypeScript (Node.js 26). 버전의 원천은 tech-stack 3장

**Primary Dependencies**: 서버 Spring Boot 4.2(Web, Security, Data JPA, Validation), QueryDSL, Flyway, springdoc-openapi.
웹 Next.js 16(App Router), Tailwind CSS, TanStack Query. 앱 Expo SDK 58(Expo Router), NativeWind, TanStack Query

**Storage**: PostgreSQL 18. 사진 파일은 파일 저장 인터페이스 뒤(개발 로컬 디스크, 운영 S3 호환)

**Testing**: 서버 JUnit 5 + Spring Boot 테스트 + 내장 PostgreSQL(zonky). 웹 Vitest + Testing Library, 핵심 흐름 Playwright(Chromium, WebKit).
앱 Jest + React Native Testing Library, Android 실기기

**Target Platform**: 서버는 JVM(Linux 서버 가정, 개발은 Windows). 웹은 [research.md](research.md) R1의 지원 브라우저. 앱은 Android 실기기

**Project Type**: API 서버 + 웹 앱 + 모바일 앱 (한 저장소)

**Performance Goals**: spec에 수치 목표가 없다. 1차 소규모 운영을 가정하며, 성능 목표는 필요한 spec의 plan에서 정한다

**Constraints**: 모든 일시는 KST(spec Assumptions). 개발 PC RAM 16GB, 자동 테스트는 Docker 없이(constitution "개발 환경 제약")

**Scale/Scope**: 1차 화면 56개(docs/ui/screens.md: 손님 16, 호스트 센터 11, 관리자 콘솔 26, 공통 오류 3), 역할 5개, 채널 4개(손님 웹, 앱, 호스트 센터, 관리자 콘솔)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 원칙 | 확인 | 결과 |
|---|---|---|
| I. 업무 규칙의 단일 원천 | 사진 형식·용량·가로세로, 동시 수정, 권한 판단을 서버에 둔다. 웹·앱의 사진 검사와 입력 검사는 편의용이며 최종 판단은 서버가 한다 | 통과 |
| II. 서버 측 권한 강제 | 모든 요청을 기본 거부하고 영역 규칙, 요청마다 DB에서 읽은 역할, 소유 확인으로 허용한다. 쿠키 요청에는 CSRF 방어를 둔다. 화면의 메뉴 숨김과 웹의 영역 이동 처리는 편의용으로만 둔다 | 통과 |
| III. 확정된 범위만 구현 | 계정·로그인(002, 004), 예약 등 다른 spec의 기능은 만들지 않고, 그 spec이 쓸 공통 부품만 만든다 | 통과 |
| IV. 핵심 규칙 테스트 우선 | 권한 거절(SC-001), 동시 수정 거절(SC-003), 사진 거절(FR-021)은 테스트를 먼저 쓴다. 화면 테스트는 오류 화면·로그인 복귀·이탈 경고 등 핵심 흐름만 | 통과 |
| V. 외부 연동 분리 | 파일 저장을 인터페이스(`FileStorage`) 뒤에 두고 설정으로 구현체를 고른다. 001은 로컬 구현만 만들고, S3 호환 구현은 배포 방식을 정할 때 만든다 | 통과 |
| 개발 환경 제약 | 개발 DB만 Docker로 띄우고, 테스트는 내장 PostgreSQL. 앱은 실기기 | 통과 |
| 기술 문서 준수 | tech-stack의 선택을 따른다. 001에서 새로 고른 라이브러리(스타일, 화면 데이터, 양식, API 타입 생성)와 `packages/` 구성은 tech-stack 2장·5장에, 서버 상태 확인(Actuator)은 4.4에 올렸다. 그 밖에는 tech-stack이 plan으로 넘긴 것(배치, 지원 브라우저, 이미지 처리 방식)만 정한다 | 통과 |
| 개발 절차: 독립 검토 | 2026-12-21 두 차례 검토했다. 1차는 작성 맥락이 없는 하위 에이전트, 2차는 `plan-reviewer`(공통 래퍼 집중 검토 포함)다. 지적은 원문으로 확인해 반영했고, 사용자 결정이 필요한 것은 사용자와 정했다. 다른 spec·plan으로 넘긴 것은 [research.md](research.md) "다른 plan에 넘기는 것"에 있다 | 통과 |

Phase 1 설계 뒤 다시 확인: 통과. 설계 문서([data-model.md](data-model.md), [contracts/](contracts/))가 위 표의 판단을 바꾸지 않는다.

## Project Structure

### Documentation (this feature)

```text
specs/001-common-foundation/
├── plan.md              # 이 문서
├── research.md          # Phase 0: 결정과 근거
├── data-model.md        # Phase 1: 역할, 공통 열, 올린 사진
├── quickstart.md        # Phase 1: 실행·검증 안내
├── contracts/
│   ├── api-common.md    # API 공통 계약: 영역 경로, 오류 응답, 목록, 동시 수정, 사진 올리기
│   └── web-routes.md    # 웹·앱의 영역 경로, 오류 화면, 로그인 복귀
└── tasks.md             # /speckit-tasks에서 만든다
```

### Source Code (repository root)

```text
server/                          # Spring Boot API (Gradle, Groovy DSL)
├── build.gradle
├── settings.gradle
└── src/
    ├── main/java/com/gachibook/
    │   ├── GachibookApplication.java
    │   ├── common/
    │   │   ├── security/        # 역할, 영역별 경로 규칙, 기본 거부, 로그인 주체, 역할·계정 상태를 읽는 인터페이스(002·004·005가 구현)
    │   │   ├── response/        # 공통 래퍼 ApiResult·ApiError, 오류 코드 enum, 예외 처리기, /error 처리기
    │   │   ├── persistence/     # 공통 열(id, version, 생성·수정 시각)
    │   │   ├── paging/          # 관리 목록(페이지)·손님 목록(이어 불러오기) 응답
    │   │   ├── time/            # KST 시계
    │   │   └── storage/         # FileStorage 인터페이스와 로컬 구현
    │   └── image/               # 사진 올리기 API, 형식·용량·가로세로 검사, 메타데이터 제거
    ├── main/resources/
    │   ├── application.yml          # 공통
    │   ├── application-local.yml    # 개발 PC
    │   ├── application-dev.yml      # 스테이징 (틀만)
    │   ├── application-prod.yml     # 운영
    │   └── db/migration/        # Flyway 변경 파일
    ├── test/java/com/gachibook/     # 공통 테스트 기반 클래스(test 프로필), 테스트 전용 인증, OpenAPI 명세 내보내기
    │   └── spike/               # tasks 첫 단계의 시험(research R15). 결과를 기록한 뒤 지운다
    └── test/resources/
        └── application-test.yml     # 테스트 전용: 내장 PostgreSQL, 가짜 외부 연동

web/                             # Next.js (App Router)
├── e2e/                         # Playwright 핵심 흐름 테스트(quickstart 4장)
└── src/
    ├── app/                     # 영역마다 루트 레이아웃과 [...rest](E-01)를 따로 둔다. app/layout.tsx는 없다(research R15)
    │   ├── (customer)/          # 손님 웹 /
    │   ├── host/                # 호스트 센터 /host
    │   └── admin/               # 관리자 콘솔 /admin
    ├── components/              # 공통 화면 부품(오류 화면, 목록 조건, 페이지, 확인 창, 토스트 등)
    └── lib/                     # API 호출, 로그인 복귀, 화면 모드, 이탈 경고

mobile/                          # Expo (Expo Router)
└── src/
    ├── app/                     # 화면(하단 탭 4개)
    ├── components/
    └── lib/

packages/
├── api-types/                   # OpenAPI 명세(openapi.json)와 거기서 만든 API 타입
├── shared/                      # 응답 해석(ApiResult 풀기, 오류 코드→화면), 일시·금액 표기(FR-005, FR-006), 상태 이름(FR-014), 사진 조건 상수
└── design-tokens/               # ui-design.md의 색·모서리·간격·글꼴 값 (Tailwind·NativeWind가 각자 읽음)

compose.yaml                     # 개발용 PostgreSQL 컨테이너
.env.example                     # 비밀값 예시(값은 비움). 실제 .env는 커밋하지 않음
pnpm-workspace.yaml              # web, mobile, packages/*
```

**Structure Decision**: tech-stack 2장의 한 저장소 구조에 `packages/`를 더한다. 웹과 앱이 함께 쓰는 표기 규칙, 디자인 값, API 타입을
한 곳에 두어 채널마다 표시가 어긋나지 않게 하기 위함이다(FR-003, FR-014). 서버는 기능별 패키지(`com.gachibook.<기능>`)로 나누고,
여러 기능이 함께 쓰는 것만 `common`에 둔다. 다른 spec은 자기 기능 패키지를 더한다.

## Complexity Tracking

constitution 위반이 없어 비워 둔다.

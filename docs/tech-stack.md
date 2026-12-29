# 기술 스택

가치북의 언어, 프레임워크, DB, 저장소 구조, 로그인 방식, 외부 연동, 테스트 도구를 정한다.
constitution "개발 환경 제약"에 따라 모든 plan은 이 문서를 따른다.
업무 규칙과 화면 동작은 기능 spec이 원천이고, 개발 원칙은 [constitution](../.specify/memory/constitution.md)이 원천이다.
이 문서는 그것을 구현할 기술만 정한다.

## 1. 전체 구성

Spring Boot API 서버 하나를 웹과 앱이 함께 쓴다.

| 구성 | 기술 | 쓰는 사람 |
|---|---|---|
| API 서버 | Spring Boot | 웹과 앱이 모두 호출한다. 업무 규칙과 권한 검사는 여기에만 둔다(constitution I, II) |
| 웹 | Next.js | 손님 웹, 호스트 센터(`/host`), 관리자 콘솔(`/admin`). 관리 화면은 웹 하나에서 진입 경로만 나눈다(001 Clarifications) |
| 모바일 앱 | Expo (React Native) | 손님. 1차는 Android만 지원한다(001 FR-003) |

- 웹 안에서 손님 웹, 호스트 센터, 관리자 콘솔을 어떻게 나누어 둘지는 001 plan에서 정한다.

## 2. 저장소 구조

한 저장소(이 저장소)에 서버, 웹, 앱을 폴더로 나눠 둔다.

| 폴더 | 내용 | 빌드 |
|---|---|---|
| `server/` | API 서버 | Gradle |
| `web/` | 웹 | pnpm 워크스페이스 |
| `mobile/` | 모바일 앱 | pnpm 워크스페이스 |
| `packages/` | 웹과 앱이 함께 쓰는 패키지: API 타입(`api-types`), 표기 함수(`shared`), 디자인 값(`design-tokens`) | pnpm 워크스페이스 |

- 웹, 앱, `packages/`는 하나의 pnpm 워크스페이스로 묶는다. 패키지를 나눈 이유와 각 패키지의 내용은 [001 research](../specs/001-common-foundation/research.md) R4에 있다.
- 문서(`docs/`, `specs/`, `.specify/`)는 지금 위치를 유지한다.

## 3. 버전

이 문서를 쓴 시점(2026-12)의 장기 지원판 또는 최신 안정판이다. 세부 패치 버전은 각 빌드 파일이 원천이다.
큰 버전(아래 표의 숫자)을 바꿀 때는 이 문서를 먼저 고친다.

| 항목 | 버전 | 비고 |
|---|---|---|
| Java | 21 | 장기 지원판(LTS) |
| Spring Boot | 4.2.x | |
| Gradle | Groovy DSL (`build.gradle`) | Gradle 자체 버전은 Gradle Wrapper가 원천 |
| PostgreSQL | 18 | |
| Node.js | 26 | 장기 지원판(LTS) |
| 패키지 관리 | pnpm | |
| TypeScript | 웹과 앱 모두 사용 | |
| Next.js | 16.x | |
| Expo SDK | 58 (React Native 0.88) | |

## 4. 서버

### 4.1 데이터

| 항목 | 선택 |
|---|---|
| DB | PostgreSQL |
| 데이터 접근 | Spring Data JPA(Hibernate). 조건이 바뀌는 검색·목록 조회는 QueryDSL(OpenFeign 커뮤니티판) |
| 스키마 변경 | Flyway. 스키마는 Flyway 변경 파일로만 바꾼다 |

- 개발용 DB는 Docker 컨테이너로 띄운다(constitution "개발 환경 제약"). 자동 테스트는 Docker 없이 돈다(6장).
- 운영 DB를 어디에 둘지는 배포 방식을 정할 때 함께 정한다.

### 4.2 로그인

JWT 토큰으로 로그인 상태를 유지한다. 권한 검사는 Spring Security로 서버에서 한다(constitution II).

| 항목 | 방식 |
|---|---|
| 접근 토큰 | 유효 시간을 짧게 둔 JWT. 요청마다 함께 보낸다 |
| 갱신 토큰 | 접근 토큰을 새로 받는 데 쓴다. 서버 DB에 저장해 서버가 지울 수 있게 한다 |
| 계정 확인 | 요청마다 계정이 아직 유효한지(비활성화, 비밀번호·OTP 초기화 여부) 서버가 확인한다 |
| 웹 보관 | 두 토큰 모두 HttpOnly 쿠키에 둔다. 쿠키를 쓰므로 위조 요청(CSRF) 방어를 함께 둔다 |
| 앱 보관 | 휴대폰의 암호화 저장소(expo-secure-store)에 두고 요청 헤더로 보낸다 |

- 요청마다 계정을 확인하는 이유: 운영자의 비활성화와 비밀번호·OTP 초기화는 그 운영자를 바로 로그아웃시켜야 한다(002 Clarifications).
  JWT는 발급하면 만료될 때까지 유효하므로, 토큰만으로는 이 조건을 맞출 수 없다.
- 로그인 유지(웹은 선택, 앱은 항상, 004), 관리자 콘솔의 자동 로그아웃(002 FR-004)은 갱신 토큰의 유효 시간과 보관 방식으로 만든다.
  토큰별 유효 시간은 002·004 plan에서 정한다.
- 웹이 쿠키로 토큰을 보내려면 웹과 API가 같은 사이트(도메인)에서 제공되어야 한다. 배치 방법은 001 plan에서 정한다.
- 운영자 2단계 로그인(002 FR-005)은 표준 TOTP(30초마다 바뀌는 6자리 코드)로 서버에서 검증한다. 외부 서비스는 쓰지 않는다.

### 4.3 시간에 맞춰 도는 작업

Spring 스케줄러로 주기적으로 DB를 보고 기한이 지난 건을 처리한다. 서버를 여러 대 띄워도 같은 작업이 한 번만 돌도록 ShedLock으로 DB에 잠금을 건다.
대상은 자동 거절(008 FR-005), 회차 전날 안내와 처리 기한 임박(009), 알림 90일 보관(009 FR-004), 탈퇴 7일 뒤 개인정보 삭제(004 FR-004),
게시 시각이 된 운영 안내 공지의 알림(010 FR-003), 보관 기간이 지난 운영 기록 삭제(012 FR-008), 쓰지 않는 사진 정리(005, 006, 010)이다.
작업별 주기와 정확한 시각은 각 spec의 plan에서 정한다. 푸시 발송(009)은 여러 서버가 나눠 보내도록 ShedLock 대신 행 잠금으로 나눈다.

### 4.4 서버 상태 확인

Spring Boot Actuator를 쓰고 `health`(상태 값)만 로그인 없이 공개한다. 상세 정보와 다른 Actuator 경로는 공개하지 않는다.
운영 배포의 상태 확인에도 이 경로를 쓴다. 근거는 001 research R5에 있다.

### 4.5 파일 만들기

목록 내려받기(011 FR-005)의 엑셀 파일은 Apache POI(`poi-ooxml`)로 만든다. 원본 파일은 엑셀 자체의 AES-256 암호화를 건다.
근거는 [011 research](../specs/011-operations/research.md) R7, R8에 있다.

## 5. 웹과 앱

| 항목 | 웹 | 앱 |
|---|---|---|
| 프레임워크 | Next.js (App Router) | Expo (Expo Router) |
| 언어 | TypeScript | TypeScript |
| 스타일 | Tailwind CSS | NativeWind |
| 글꼴 파일 | `pretendard` npm 패키지 | `pretendard` npm 패키지의 보통·굵게 파일을 `expo-font`로 읽는다 |
| 서버 데이터 불러오기 | TanStack Query | TanStack Query |
| 양식과 입력 검사 | React Hook Form, Zod | React Hook Form, Zod |
| 아이콘 | Lucide (`lucide-react`) | Lucide (`lucide-react-native`) |
| 마크다운 본문 | `packages/shared`에서 mdast(`mdast-util-from-markdown`과 표 확장)로 해석해 허용 서식만 남기고, 웹 부품으로 그린다 | 같은 해석 결과를 앱 부품으로 그린다 |
| API 타입 | 서버의 springdoc-openapi 명세에서 openapi-typescript로 생성 | 웹과 같음 |
| 검증 환경 | 공식 지원 브라우저는 001 plan에서 정한다 | Android 실기기. 에뮬레이터는 쓰지 않는다(constitution "개발 환경 제약") |

- 웹과 앱은 API 결과를 표시만 하고 업무 규칙을 다시 구현하지 않는다(constitution I).
- 링크 미리보기(007 FR-003)는 Next.js가 서버에서 만든 페이지의 메타 태그로 제공한다.

## 6. 테스트

| 대상 | 도구 |
|---|---|
| 서버 | JUnit 5, Spring Boot 테스트 도구. DB는 테스트가 시작될 때 띄우는 내장 PostgreSQL(zonky embedded-postgres)을 쓴다 |
| 웹 | 부품: Vitest, Testing Library. 핵심 흐름: Playwright |
| 앱 | Jest, React Native Testing Library. 실제 동작은 Android 실기기로 확인한다 |

- 웹, 앱, 공통 패키지는 ESLint로 코드 실수를 검사한다. React 훅 의존성 누락처럼 경고로 나오는 것도 실패로 처리한다.
  Next.js와 Expo 규칙이 쓰는 `eslint-plugin-react`가 ESLint 10을 지원할 때까지 9를 쓴다.
- 자동 테스트는 Docker 없이 돈다(constitution "개발 환경 제약"). 그래서 Docker가 필요한 Testcontainers는 쓰지 않는다.
- 서버 테스트에 H2 같은 다른 DB를 쓰지 않는 이유: 동시 신청에서 정원 초과 0건(008 SC-002)처럼 잠금 동작을 운영과 같은 DB로 확인해야 한다.
- 무엇을 테스트로 먼저 쓰는지는 constitution IV를 따른다.

## 7. 외부 연동

외부 서비스는 모두 인터페이스 뒤에 두고, 구현체는 설정으로 고른다(constitution V). 개발용 구현체를 두어 실제 서비스 없이도 개발할 수 있게 한다.

| 연동 | 근거 | 개발 | 운영 |
|---|---|---|---|
| 파일 저장(사진) | 001 FR-021 | 로컬 디스크 | S3 호환 API 스토리지. 업체는 배포 방식을 정할 때 고른다 |
| 계정 메일 | 004 | 서버 로그에 내용(인증 코드, 재설정 링크)을 남김 | Resend API |
| 앱 푸시 | 009 FR-001 | 서버 로그에 남김 | Expo 푸시 서비스. 앱은 `expo-notifications`를 쓰고 개발 빌드로 확인한다 |
| 브라우저 알림 | 009 FR-008 | 서버 로그에 남김 | 표준 Web Push(VAPID). 업체 없이 브라우저 푸시 서버로 바로 보낸다. 암호화와 서명은 zerodep-web-push-java를 쓴다 |
| 주소 검색 | 006 | 행정안전부 도로명주소 API(개발용 승인키). 자동 테스트와 e2e는 코드에 넣어 둔 예시 주소에서 찾음 | 행정안전부 도로명주소 API |
| 지도 | 007 FR-002 | 지도 없이 주소만 보임 | 카카오맵 JavaScript SDK. 앱은 웹의 지도 화면을 `react-native-webview`로 보인다 |
| 카카오톡 공유(PC 웹) | 007 C-03 | 키가 없으면 버튼을 두지 않음 | 카카오 JavaScript SDK. 지도와 같은 앱의 키를 쓴다 |

- 결제는 1차에 없다. 2차 후보는 [roadmap](roadmap.md)에 있다.

## 8. spec 요구와 기술 선택 확인

spec이 요구하는 것 가운데 기술 선택에 영향을 주는 것을 이 문서의 선택이 막지 않는지 확인한 표다. 요구의 내용은 각 spec이 원천이다.

| 필요한 것 | 근거 | 이 문서의 선택 | plan에서 정할 것 |
|---|---|---|---|
| 사진 올리기와 저장 | 001 FR-021 | 7장 파일 저장. 이미지 처리는 Java ImageIO에 webp-imageio(WEBP)와 metadata-extractor(방향 정보)를 더해 쓴다 | - |
| 앱 푸시, 브라우저 알림 | 009 FR-001, FR-008 | 7장 앱 푸시, 브라우저 알림. 근거와 지원 범위는 [009 research](../specs/009-notification/research.md) R7, R8에 있다 | - |
| 쓰는 중에 온 알림을 바로 보이기 | 009 FR-006 | Spring의 SSE. 근거는 [009 research](../specs/009-notification/research.md) R9에 있다 | - |
| 계정 메일 | 004 | 7장 계정 메일. 유효 시간은 [004 research](../specs/004-member-account/research.md) R4, R5에 있다 | - |
| 운영자 2단계 로그인 | 002 FR-005 | 4.2 TOTP. 코드 계산은 java-otp를 쓴다 | - |
| 주소 검색 | 006 | 7장 주소 검색. 근거는 [006 research](../specs/006-program-schedule/research.md) R7에 있다 | - |
| 지도 | 007 FR-002 | 7장 지도. 근거는 [007 research](../specs/007-program-search/research.md) R7에 있다 | - |
| 링크 미리보기 | 007 FR-003 | 5장 Next.js 메타 태그 | |
| 마크다운 본문과 미리보기 | 003 FR-002, 010 FR-003 | 5장 마크다운 본문. 근거는 [003 research](../specs/003-reference-data/research.md) R5, 공지 본문 이미지는 [010 research](../specs/010-home-content/research.md) R6에 있다 | - |
| 시간에 맞춰 도는 작업 | 4.3의 근거 | 4.3 Spring 스케줄러, ShedLock | 작업별 주기와 시각 |
| 동시 신청에서 정원 초과 0건 | 008 SC-002 | PostgreSQL의 잠금, 6장 내장 PostgreSQL 테스트 | 잠금 방식 |
| 동시 수정 거절 | 001 FR-022 | JPA의 버전 열(`@Version`) | |
| 고칠 수 없는 운영 기록, 1년·3년 보관 | 012 FR-007, FR-008 | PostgreSQL 트리거, 4.3. 근거는 [012 research](../specs/012-audit-log/research.md) R3, R4에 있다 | - |
| 목록 내려받기(열기 비밀번호를 건 파일) | 011 FR-005 | 4.5 Apache POI. 비밀번호 전달과 건수 상한은 [011 research](../specs/011-operations/research.md) R7, R8에 있다 | - |

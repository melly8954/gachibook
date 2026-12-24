# Implementation Plan: 운영자 계정·권한

**Branch**: `docs/002-operator-account` | **Date**: 2026-12-24 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/002-operator-account/spec.md`

## Summary

관리자 콘솔에 로그인하는 운영자 계정을 만든다. 최고 관리자가 계정과 역할을 관리하고(FR-001, FR-002), 운영자는 비밀번호와 OTP로 로그인해(FR-004, FR-005)
역할에 허용된 메뉴만 쓴다(FR-003). 계정 변경은 로그인해 있는 운영자에게도 바로 적용된다(FR-006).

기술 접근:

- 역할은 여러 개 가질 수 있다. 운영 담당과 콘텐츠 담당만 함께 지정할 수 있고, 조합 규칙은 서버와 DB가 함께 지킨다(R1).
- 비밀번호 → OTP → 비밀번호 변경 → OTP 등록 가운데 필요한 단계를 모두 마쳐야 로그인 주체가 생긴다. 그 전에는 로그인 단계 API만 쓸 수 있다(R2).
- 001이 만든 `PrincipalResolver`와 `AccountStatusReader`를 운영자용으로 구현한다. 요청마다 로그인 기록과 계정을 DB에서 확인한다(R3, R4).
- 30분 동안 쓰지 않으면 로그아웃되고, 5번 연속 실패하면 10분 동안 막는다(R3, R6).

결정의 근거는 [research.md](research.md)에 있다.

## Technical Context

**Language/Version**: Java 21, TypeScript (Node.js 26). 버전의 원천은 tech-stack 3장

**Primary Dependencies**: 001의 구성에 더하는 것: 서버 `spring-security-oauth2-jose`(JWT), `commons-codec`(Base32), `com.eatthepath:java-otp`(TOTP). 웹 `qrcode.react`(QR 코드)

**Storage**: PostgreSQL 18. 새 테이블 `operator_account`, `operator_session`, `login_failure`

**Testing**: 서버 JUnit 5 + 내장 PostgreSQL. 웹 Vitest, 핵심 흐름 Playwright

**Target Platform**: 관리자 콘솔(데스크톱 웹)과 API 서버. 앱은 해당 없음

**Project Type**: API 서버 + 웹 앱

**Performance Goals**: spec에 수치 목표가 없다. 요청마다 DB 조회 두 번(로그인 기록, 계정)이 더해진다

**Constraints**: 자동 테스트는 Docker 없이(constitution "개발 환경 제약"). 비밀번호와 OTP 비밀 값은 로그에 남기지 않는다(012 FR-005)

**Scale/Scope**: 화면 4개(A-01, A-03, A-23, A-24), API 18개, 운영자 수십 명 이하를 가정한다

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 원칙 | 확인 | 결과 |
|---|---|---|
| I. 업무 규칙의 단일 원천 | 역할 조합, 단계, 기한, 실패 제한을 서버가 판단한다. 웹은 서버가 준 단계와 메뉴 묶음을 표시만 한다 | 통과 |
| II. 서버 측 권한 강제 | 로그인을 마치지 않으면 로그인 주체가 없어 기본 거부에 걸린다. API마다 역할 표시를 달고, 메뉴 숨김은 편의용으로만 둔다 | 통과 |
| III. 확정된 범위만 구현 | 운영 기록(012), 대시보드(011), 다른 메뉴는 만들지 않는다. spec에 없던 역할 수와 동작은 사용자와 정해 spec을 먼저 고쳤다(아래 "사용자와 정한 것") | 통과 |
| IV. 핵심 규칙 테스트 우선 | 역할 거절, 로그인 단계, 기한, 실패 제한, 즉시 로그아웃, 최고 관리자 보호는 테스트를 먼저 쓴다(quickstart 3장). 화면 테스트는 처음 로그인과 로그인 복귀만 | 통과 |
| V. 외부 연동 분리 | 외부 서비스를 쓰지 않는다. TOTP는 서버 안에서 계산한다 | 해당 없음 |
| 개발 환경 제약 | 인증 앱은 휴대폰에서 쓰고, 자동 테스트는 코드로 값을 만든다 | 통과 |
| 기술 문서 준수 | tech-stack 4.2의 토큰 구조를 따른다. 고른 TOTP 라이브러리는 tech-stack 8장에 올렸다 | 통과 |
| 개발 절차: 독립 검토 | 2026-12-24 `plan-reviewer`가 검토했다(높음 2, 중간 9, 낮음 11). 같은 날 바뀐 부분과 tasks.md를 2차로 검토했다(높음 0, 중간 9, 낮음 11). 원문과 코드로 확인해 반영했고, 결정이 필요한 것은 사용자와 정했다(아래 "사용자와 정한 것") | 통과 |

## 사용자와 정한 것 (2026-12-24)

| 항목 | 결정 | 적은 곳 |
|---|---|---|
| 운영 기록을 붙이는 때 | 012를 만들 때. 012가 끝나기 전에는 운영에 배포하지 않는다 | 012 Assumptions |
| 비밀번호·OTP 등록 초기화와 비활성화의 확인 창 | 띄운다 | 001 FR-010 |
| 자동 로그아웃 | 30분 동안 쓰지 않으면 로그아웃 | research R3 |
| 로그인 최대 시간 | 12시간 | spec FR-004 |
| 연속 실패 제한 | 5번, 10분. 이메일 기준 | research R6 |
| 비밀번호를 바꾸면 | 그 운영자의 다른 로그인을 끝낸다 | spec FR-004 |
| 최고 관리자의 자기 비밀번호 초기화 | 거절하고 A-03에서 바꾼다 | spec FR-002 |
| 목록(A-23)의 운영자 이메일 | 가리지 않는다 | spec A-23 |

## Project Structure

### Documentation (this feature)

```text
specs/002-operator-account/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── operator-api.md      # 로그인 단계, 내 계정, 운영자 계정 API와 오류 코드
│   └── admin-screens.md     # 화면 경로, 단계별 이동, 메뉴
└── tasks.md                 # 구현 작업과 단위
```

### Source Code (repository root)

```text
server/src/main/java/com/gachibook/
├── common/
│   ├── security/            # 고침: PublicApis(로그인 단계 API), SecurityConfig(로그인 단계의 CSRF 검사), CSRF 이름 확정
│   │                        # 더함: 역할 표시 4개(AnyOperator, BackofficeOnly, CmsOnly, SuperAdminOnly)
│   ├── login/               # 004와 함께 쓰는 것: JWT 발급·검증, 비밀번호 규칙, 연속 실패 제한
│   └── response/            # 고침: ErrorCode에 기능별 코드와 관리자용 문구
└── operator/
    ├── account/             # 운영자 계정, 계정 관리 API, 내 계정 API, AccountStatusReader 구현
    ├── auth/                # 로그인 기록, 로그인 단계 API, PrincipalResolver 구현, TOTP와 암호화
    └── bootstrap/           # 최초 최고 관리자

server/src/main/resources/db/migration/   # 테이블 세 개. 번호는 구현할 때 001 다음 번호로 정한다

web/src/
├── app/admin/
│   ├── login/               # A-01 (메뉴 없음)
│   └── (console)/           # 메뉴와 로그인 확인이 있는 레이아웃. 001의 첫 화면과 E-01도 여기로 옮긴다
│       ├── account/         # A-03
│       └── operators/       # A-23, A-24(new, [id])
├── components/admin/        # 메뉴, 임시 비밀번호 창
└── lib/admin/               # 로그인 단계 이동, 토큰 갱신, 자동 로그아웃
```

**Structure Decision**: 001의 기능별 패키지 구조를 따라 `operator` 패키지를 더한다. 004도 똑같이 쓰도록 spec이 정한 비밀번호 규칙과 연속 실패 제한, 토큰 발급만 `common/login`에 둔다.
관리자 콘솔의 레이아웃 자체는 001 단위 D(T079)가 만들며, 002는 그 위에 메뉴와 로그인 상태를 더한다.

### 이미 있는 코드와 맞추기

- 001의 테스트는 운영자용 가짜 `PrincipalResolver`·`AccountStatusReader`를 등록한다. 002의 실제 구현이 더해지면 같은 종류가 둘이 되어 서버가 뜨지 않는다.
  `ApiTestBase`의 가짜는 실제 빈을 테스트용으로 바꿔 끼우는 방식(Spring의 `@TestBean`)으로 고친다. 회원용 가짜가 바뀌지 않게 빈 이름을 적고 인터페이스 타입으로 선언한다. 실제 빈이 생기는 작업에서 함께 고친다. 서버 코드에는 테스트용 설정을 두지 않는다.
- 002의 로그인 테스트는 실제 구현과 실제 `PublicApis`를 쓰는 별도 기반 클래스를 둔다. `ProbeController`의 `PublicApis`는 실제 목록을 덮기 때문이다.
- `application-test.yml`에 시험용 `JWT_SECRET`, `OTP_ENCRYPTION_KEY` 값을 둔다.
- `SecurityConfig`의 `hasRole('OPERATIONS')` 안내를 역할 표시 안내로, `application.yml`의 CSRF 이름 "002·004 plan에서 확정" 주석을 확정된 내용으로 고친다.

### 001에 기대는 것

| 필요한 것 | 001 작업 |
|---|---|
| 권한 규칙과 오류 응답 | 단위 A (병합됨) |
| 동시 수정, 이미 처리됨, 관리 목록 응답 | 단위 B |
| 운영자 사진 올리기 API(역할 표시를 달 대상) | 단위 C |
| 관리자 레이아웃, API 호출, 로그인 복귀, 양식·확인 창·목록 부품 | 단위 D |

그래서 002 서버는 001 단위 B와 C 뒤에, 002 웹은 001 단위 D 뒤에 시작한다.

## Complexity Tracking

constitution 위반이 없어 비워 둔다.

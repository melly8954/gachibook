# Implementation Plan: 회원 계정

**Branch**: `docs/004-member-account` | **Date**: 2026-12-24 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/004-member-account/spec.md`

## Summary

회원이 웹과 앱에서 가입하고 로그인하며(FR-001), 비밀번호를 재설정하고(FR-002), 자기 정보를 고치고(FR-003), 탈퇴한다(FR-004).

기술 접근:

- 002의 로그인 부품(토큰, 비밀번호 규칙, 연속 실패 제한)을 함께 쓰고, 001의 `PrincipalResolver`와 `AccountStatusReader`를 회원용으로 구현한다(R1, R3, R7).
- 웹은 쿠키, 앱은 본문으로 토큰을 받는다. API는 같고 헤더 하나로 나눈다(R2).
- 메일은 인터페이스 뒤에 두고 개발은 로그, 운영은 Resend를 쓴다(R6).
- 코드 요청, 재설정 요청, 로그인 실패로는 가입 여부가 드러나지 않는다(R4, R5).
- 탈퇴하고 7일이 지나면 예약 작업이 개인정보를 지우고 회원 번호만 남긴다(R8, R9).

결정의 근거는 [research.md](research.md)에 있다.

## Technical Context

**Language/Version**: tech-stack 3장을 따른다(Java 21, TypeScript)

**Primary Dependencies**: 001·002의 구성에 더하는 것: 서버 `shedlock-spring`과 `shedlock-provider-jdbc-template` 7.x, 앱 `expo-secure-store`

**Storage**: PostgreSQL 18. 새 테이블 여섯 개(`member`, `member_session`, `email_verification`, `password_reset`, `mail_send_limit`, `shedlock`)

**Testing**: tech-stack 6장. 기한은 공통 시계를 바꿔 확인하고 메일은 가짜 구현으로 받는다

**Target Platform**: 손님 웹, Android 앱, API 서버

**Project Type**: API 서버 + 웹 앱 + 모바일 앱 (한 저장소)

**Performance Goals**: spec에 수치 목표가 없다. 회원 요청마다 기본 키 조회 두 번(로그인 기록, 회원)이 더해진다

**Constraints**: 자동 테스트는 Docker 없이 돈다. 비밀번호, 코드, 토큰, 이메일은 로그에 남기지 않는다(`log` 메일만 예외. 운영에서는 쓰지 않는다)

**Scale/Scope**: 화면 7개(C-07~C-11, C-17, C-18, 웹과 앱), API 15개, 예약 작업 1개

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 원칙 | 확인 | 결과 |
|---|---|---|
| I. 업무 규칙의 단일 원천 | 기한, 횟수, 삭제 예정 시각, 가입 조건을 서버가 판단한다. 화면의 입력 검사는 편의용이다 | 통과 |
| II. 서버 측 권한 강제 | 로그인 없이 여는 API는 `/api/auth/**` 10개뿐이다. 나머지는 회원만 쓰며, 요청한 회원 자신의 데이터만 다룬다 | 통과 |
| III. 확정된 범위만 구현 | 탈퇴 거절 조건, 알림 설정, 호스트 링크, 파기 기록은 만들지 않고 넘길 곳을 research에 적었다 | 통과 |
| IV. 핵심 규칙 테스트 우선 | 가입 조건, 로그아웃 범위, 탈퇴 상태 전이, 삭제, 연속 실패, CSRF는 테스트를 먼저 쓴다. 화면 테스트는 핵심 흐름 세 개다 | 통과 |
| V. 외부 연동 분리 | 메일을 `MailSender` 뒤에 두고 설정으로 고른다. 다른 spec을 위한 내부 인터페이스는 미리 만들지 않는다 | 통과 |
| 개발 환경 제약 | 메일 서비스와 도메인 없이 개발할 수 있다. 앱은 실기기로 확인한다 | 통과 |
| 기술 문서 준수 | tech-stack 4.2, 4.3, 7장의 선택을 따른다. 유효 시간을 정해 8장을 고쳤다 | 통과 |
| 개발 절차: 독립 검토 | 2026-12-24 `plan-reviewer`가 검토했다(높음 0, 중간 6, 낮음 11). 원문으로 확인해 반영했고, 결정이 필요한 것은 사용자와 정했다(아래 "사용자와 정한 것"). tasks를 만든 뒤 바뀐 plan과 함께 다시 검토받아(높음 0, 중간 8, 낮음 7) 모두 반영했다 | 통과 |

Phase 1 설계 뒤 다시 확인: 통과. 설계 문서가 위 판단을 바꾸지 않는다.

## 사용자와 정한 것 (2026-12-24)

| 항목 | 결정 | 적은 곳 |
|---|---|---|
| 탈퇴 유예 중 비밀번호 재설정 | 허용. 재설정만으로 철회되지 않는다 | spec FR-002 |
| C-18의 수정 양식 | 같은 화면 안에서 펼친다. 넓은 화면은 C-11에서 창으로 연다 | spec C-11, C-18 |
| 탈퇴 뒤 약관 동의 기록 | 개인정보와 함께 지운다. 법의 보관 기준은 확인하지 않았다 | research R9 |
| 재설정 메일에서 앱을 바로 여는 것 | 배포할 때 연결한다 | research R5 |
| 연속 실패 제한 | 운영자와 같이 5번, 10분, 이메일 기준. 쓰던 기기의 예외는 두지 않는다 | research R7 |
| 웹 로그인 유지 기간 | 유지를 고르면 14일, 고르지 않으면 24시간. 마지막으로 쓴 때부터 센다 | research R1 |

그 밖의 유효 시간과 횟수(인증 코드, 재설정 링크, 발송 제한)는 plan의 기본값이다.

## Project Structure

### Documentation (this feature)

```text
specs/004-member-account/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── member-api.md        # 가입·로그인·재설정·내 정보·탈퇴 API와 오류 코드
│   └── screens.md           # 경로, 응답에 따른 화면, 시안과 다른 곳
└── tasks.md                 # /speckit-tasks에서 만든다
```

### Source Code (repository root)

```text
server/src/main/java/com/gachibook/
├── common/
│   ├── mail/                # MailSender, 로그·Resend 구현
│   ├── scheduling/          # 스케줄러와 ShedLock 설정
│   ├── security/            # 고침: PublicApis(10개), SecurityConfig(/api/auth/**의 CSRF 검사)
│   └── response/            # 고침: ErrorCode
└── member/
    ├── account/             # 회원, 내 정보, AccountStatusReader 구현
    ├── auth/                # 로그인 기록, 로그인·갱신·로그아웃, PrincipalResolver 구현
    ├── signup/              # 이메일 인증, 가입
    ├── passwordreset/       # 재설정
    └── withdrawal/          # 탈퇴, 철회, 개인정보 삭제 작업

server/src/main/resources/db/migration/   # 테이블 여섯 개, terms_consent의 외래 키

packages/shared/src/            # 연락처 표시(format), 웹과 앱이 함께 쓰는 입력 규칙과 오류 문구(member)

web/src/
├── app/(customer)/          # login, signup, password-reset, password-reset/confirm, me
└── lib/member/              # 로그인 상태, 토큰 갱신

mobile/src/
├── app/                     # 웹과 같은 경로. 내 정보는 (tabs)/me
└── lib/member/              # 토큰 보관, 로그인 상태, 토큰 갱신
```

**Structure Decision**: 001의 기능별 패키지 구조를 따라 `member` 패키지를 더한다. 메일과 예약 작업 설정은 009도 쓰므로 `common`에 둔다.

### 이미 있는 코드와 맞추기

- 001 테스트의 회원용 가짜 `PrincipalResolver`·`AccountStatusReader`가 실제 구현과 겹쳐 서버가 뜨지 않는다. 002가 운영자용에 쓴 방식(`@TestBean`)으로 바꾼다(002 plan "이미 있는 코드와 맞추기").
- 004의 테스트는 실제 로그인 구현과 실제 `PublicApis`를 쓰는 별도 기반 클래스를 둔다.
- 003의 동의 테스트는 회원 없이 `member_id`를 넣는다. 외래 키가 생기면 회원을 먼저 만들게 고친다.
- `application-local.yml`에 `gachibook.mail.type: log`, `application-dev.yml`과 `application-prod.yml`에 `resend`를 둔다. `.env.example`에 새 이름을 더한다.
- 공통 테스트 기반(`IntegrationTestBase`)에 가짜 `MailSender`를 둔다. `gachibook.mail.type`이 없으면 서버가 뜨지 않으므로 001~003의 서버 테스트에도 필요하다.

### 앞서 있어야 하는 것

| 필요한 것 | 작업 |
|---|---|
| 토큰, 비밀번호 규칙, 연속 실패 제한, 공통 로그인 오류 코드 | 002 단위 A |
| 가입 동의 서비스, 약관 조회 API | 003 단위 B |
| 약관 보기 화면(C-15) | 003 단위 C |
| 웹 공통 화면, 앱 공통 화면 | 001 단위 D, E |
| 실제 서버로 도는 e2e 환경, 웹의 토큰 갱신 | 002 단위 C |

서버는 002 단위 A와 003 단위 B 뒤에, 화면은 001 단위 D·E, 002 단위 C, 003 단위 C 뒤에 시작한다.

## Complexity Tracking

constitution 위반이 없어 비워 둔다.

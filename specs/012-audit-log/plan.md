# Implementation Plan: 운영 기록

**Branch**: `docs/spec-012-audit-log` | **Date**: 2026-12-27 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/012-audit-log/spec.md`

## Summary

운영자의 관리 작업, 개인정보 조회와 로그인, 개인정보 파기를 고칠 수 없는 기록으로 남기고(FR-001~FR-009, FR-012) 최고 관리자가
운영 기록 화면(A-26)에서 조회하고 달마다 점검을 표시한다(FR-010, FR-011).

기술 접근:

- 앞선 spec이 정해 둔 서비스 메서드에서 같은 트랜잭션으로 기록한다. 기록하지 못하면 처리도, 조회 응답도 나가지 않는다(R2).
- DB 트리거가 수정과 삭제를 막는다. 기간이 지난 삭제와 탈퇴한 회원의 글 비우기만 허용한다(R3).
- 회원은 번호로만 적고 이름은 볼 때 읽는다. 탈퇴하면 저절로 이름이 사라진다(R5).
- 모든 관리자 API를 표와 비교하는 테스트로 빠진 기록을 찾는다(R14).

결정의 근거는 [research.md](research.md)에 있다.

## Technical Context

**Language/Version**: tech-stack 3장을 따른다(Java 21, TypeScript)

**Primary Dependencies**: 더하는 것이 없다

**Storage**: PostgreSQL 18. 새 테이블 4개와 트리거, 마이그레이션 1개([data-model.md](data-model.md))

**Testing**: tech-stack 6장. 트리거와 기록 실패는 내장 PostgreSQL에서 실제로 확인한다

**Target Platform**: 웹(관리자 콘솔), API 서버

**Project Type**: API 서버 + 웹 앱 (한 저장소). 앱은 바뀌지 않는다

**Performance Goals**: SC-004(최고 관리자가 1분 안에 찾기). 응답 시간 목표는 spec에 없다. 처리와 조회마다 저장 한 번이 더해진다

**Constraints**: 자동 테스트는 Docker 없이 돈다. 비밀번호와 OTP 비밀 값은 기록에 넘기지 않는다(FR-005). 012가 끝나기 전에는 관리 기능을 운영에 배포하지 않는다

**Scale/Scope**: 화면 1개, 새 API 7개, 작업 종류 38개, 기존 서비스 약 15개에 기록을 붙인다

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 원칙 | 확인 | 결과 |
|---|---|---|
| I. 업무 규칙의 단일 원천 | 가리기, 보관 기간, 점검할 수 있는 달을 서버와 DB가 정한다. 화면은 받은 값을 보인다 | 통과 |
| II. 서버 측 권한 강제 | 새 API는 모두 `@SuperAdminOnly`다 | 통과 |
| III. 확정된 범위만 구현 | 내려받기, 이상 조회 알림은 만들지 않는다. 새로 정한 규칙은 spec에 먼저 적었다(아래 "사용자와 정한 것") | 통과 |
| IV. 핵심 규칙 테스트 우선 | 권한, 기록 실패, 수정·삭제 거절, 비우기, 가리기, 점검은 테스트를 먼저 쓴다. 화면 테스트는 핵심 흐름 두 개다 | 통과 |
| V. 외부 연동 분리 | 새 외부 연동이 없다. 기록은 내부 로직이라 인터페이스를 두지 않는다 | 통과 |
| 개발 환경 제약 | 새 서비스가 없다 | 통과 |
| 기술 문서 준수 | 수정·삭제를 막는 방법을 tech-stack 8장에 적었다 | 통과 |
| 개발 절차: 독립 검토 | 아래 "독립 검토" | 통과 |

Phase 1 설계 뒤 다시 확인: 통과. 설계 문서가 위 판단을 바꾸지 않는다.

## 사용자와 정한 것 (2026-12-27, 2026-12-28)

| 항목 | 결정 | 적은 곳 |
|---|---|---|
| 운영자 계정 작업 기록의 보관 | 3년. 나머지는 1년 | spec FR-008, R1, R4 |
| 탈퇴한 회원의 사유와 전후 값 | 개인정보를 지울 때 DB에서도 비운다 | spec FR-007, FR-009, R5 |
| 작업 기록의 접속 위치 | 남긴다 | spec FR-001, R7 |
| 호스트의 예약자 정보 조회 | 1차에 넣는다(H-07, H-08) | spec FR-012, R9 |
| 누구의 것인지 알 수 없는 글에 남는 탈퇴 회원의 정보 | 받아들이고 예외로 적는다. 입력하는 곳에 안내를 둔다 | spec FR-009, SC-003, R5 |
| 탈퇴 유예 중인 회원의 이름 | 보인다 | spec FR-009, data-model 7장 |

그 밖의 값(이름 검색어도 가림, 점검할 달 12개, 삭제 작업 04:50, 이름만 바꾼 계정 저장도 기록)은 plan의 기본값이다.

## Project Structure

### Documentation (this feature)

```text
specs/012-audit-log/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── audit-api.md         # 조회와 점검 API, 오류 코드
│   ├── integration.md       # 기록이 붙는 서비스 메서드
│   └── screens.md           # 경로, 응답에 따른 화면, 시안과 다른 곳
└── tasks.md                 # /speckit-tasks에서 만든다
```

### Source Code (repository root)

```text
server/src/main/resources/
├── application.yml                          # 고침: 삭제 작업의 주기
└── db/migration/V19__audit_log.sql          # 테이블 4개, 트리거. 번호는 만들 때 정한다
server/src/main/java/com/gachibook/
├── audit/                   # 새로 만듦
│   ├── action/              # 작업 기록의 저장, 작업 종류, 전후 값
│   ├── access/              # 접근 기록의 저장, 접속 위치
│   ├── purge/               # 파기 기록의 저장, 지운 항목, 탈퇴한 회원의 글 비우기
│   ├── check/               # 점검 표시
│   ├── admin/               # A-26의 조회 API
│   └── job/                 # 기간이 지난 기록의 삭제
├── common/privacy/          # 검색어 가리기
├── operator/                # 고침: 계정 작업, 로그인 성공과 실패
├── category/, pricerange/, terms/           # 고침: 작업 기록
├── home/, notice/                           # 고침: 작업 기록
├── host/                                    # 고침: 심사, 정지, 상세와 이름 검색, 지운 항목
├── program/                                 # 고침: 비공개, 정지 때 비공개한 제목, 지운 항목
├── booking/                                 # 고침: 관리자와 호스트의 조회, 내려받기, 지운 항목
├── notification/                            # 고침: 지운 항목
└── member/                                  # 고침: 관리자 조회, 내려받기, 개인정보 삭제

packages/shared/src/status/                  # 작업 종류, 화면, 로그인 결과의 이름

web/src/
├── app/admin/(console)/audit-logs/          # A-26
├── app/admin/(console)/{host-reviews,hosts,members,bookings}/   # 고침: 기록 안내
├── components/admin/                        # 고침: 메뉴, 원본 내려받기의 사유 안내
└── components/list/DataTable.tsx            # 고침: 행 펼치기
```

**Structure Decision**: 001의 기능별 패키지 구조를 따라 `audit`을 하나 더한다. 다른 기능은 `audit`의 저장 부품만 부르고, `audit`의 조회만 `member`와 `host`를 읽는다.

### 앞서 있어야 하는 것

| 필요한 것 | 어디서 | 지금(2026-12-27) |
|---|---|---|
| 기록이 붙을 서비스 전부 | 002, 003, 004, 005, 008, 010, 011 | 병합됨 |
| 알림, 기기, 일정 안내의 삭제 | 009 | 병합됨 |

지금 시작할 수 있다. 기존 서비스 여러 개를 고치므로 같은 때 진행하는 다른 브랜치와 겹칠 수 있다.

## 독립 검토

2026-12-28에 `plan-reviewer`가 작성 맥락 없이 검토했다. 높음 1건, 중간 6건, 낮음 8건을 원문과 대조해 반영했다.

| 지적 | 처리 |
|---|---|
| 예약자가 탈퇴한 A-13을 기록에서 뺀 것은 FR-002에 없는 예외 | 늘 기록한다(integration 2장) |
| 운영자의 이름과 이메일이 대상 이름 열에 들어가지 않음 | 320자로 늘리고 테스트를 더했다(data-model 1장) |
| H-07에서 유예 중인 손님이 빠질 수 있음 | 응답에 보인 것을 기준으로 한다(R9) |
| 유예 중 이름의 표시, 누구의 것인지 알 수 없는 글 | 사용자와 정해 spec에 적었다 |
| 점검 테스트가 서로 영향을 줌, "가장 오래된 기록"의 뜻 | data-model 5장, R12 |
| 행 펼치기가 기준 문서에 없음 | ui-design 8장 "표"에 적었다 |
| 503, OTP 단계의 이메일, 짧은 연락처, 여러 건 확정, spec 목록, 옛 주석 | R2, R8, R10, integration, spec Assumptions |
| flush가 필요한 곳을 적기 | 같은 트랜잭션이라 거절되면 기록도 되돌아가므로 flush를 더하지 않는다(R2). 첫 입점 승인의 중간 종료만 반영했다 |
| 배열과 `jsonb` 열을 확인하지 못함 | 구현의 첫 작업에서 확인하고 대안을 적어 두었다(R13) |

## Complexity Tracking

constitution 위반이 없어 비워 둔다.

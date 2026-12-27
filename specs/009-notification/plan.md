# Implementation Plan: 알림

**Branch**: `docs/spec-009-notification` | **Date**: 2026-12-27 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/009-notification/spec.md`

## Summary

예약과 심사에 일이 생기면 받는 회원의 알림함에 넣고(FR-001, FR-004), 앱 푸시와 브라우저 알림을 보내며(FR-001, FR-008), 화면을 보는 중이면 바로 알린다(FR-006).
호스트는 일정의 손님에게 안내를 보낸다(FR-007).

기술 접근:

- 알림함의 알림은 사건의 트랜잭션에 함께 저장하고, 푸시와 실시간 전달은 커밋한 뒤에 한다(R1). 발송이 실패해도 예약 처리에 닿지 않는다(FR-002).
- 푸시는 DB에 남긴 발송 행을 발송기가 집어 보내고 실패하면 다시 보낸다(R6).
- 기기는 로그인 기록에 딸려, 로그아웃하면 함께 사라진다(R5).
- 실시간 전달은 SSE이고 웹 전달 단계를 통과하는 것을 시험했다(R9).
- 손님 이름을 알림에 넣지 않아 탈퇴 뒤에 남지 않게 한다(R2).

결정의 근거는 [research.md](research.md)에 있다.

## Technical Context

**Language/Version**: tech-stack 3장을 따른다(Java 21, TypeScript)

**Primary Dependencies**: 서버에 `zerodep-web-push-java`(브라우저 알림 암호화), 앱에 `expo-notifications`를 더한다

**Storage**: PostgreSQL 18. 새 테이블 다섯 개(`notification`, `notification_device`, `push_delivery`, `notification_setting`, `schedule_announcement`)

**Testing**: tech-stack 6장. 외부 푸시 서버는 테스트 안의 가짜 서버로 대신한다

**Target Platform**: 웹(손님 웹, 호스트 센터), Android 앱(손님), API 서버. 브라우저 알림의 지원 범위는 R8

**Project Type**: API 서버 + 웹 앱 + 모바일 앱 (한 저장소)

**Performance Goals**: 확정·거절·취소 알림이 1분 이내에 닿는다(SC-001)

**Constraints**: 자동 테스트는 Docker와 외부 서비스 없이 돈다. 앱 푸시는 에뮬레이터 없이 실기기의 개발 빌드로 확인한다. 토큰, 구독 주소, 문구는 로그에 남기지 않는다

**Scale/Scope**: 화면 2개(C-16은 웹과 앱, H-11은 웹)와 기존 화면 6개의 보완, 웹·앱 뼈대의 알림 아이콘, 예약 작업 4개(전날 안내, 기한 임박, 발송과 영수증, 90일 정리)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 원칙 | 확인 | 결과 |
|---|---|---|
| I. 업무 규칙의 단일 원천 | 받는 사람, 문구, 연결 대상, 안내를 보낼 수 있는지를 서버가 정한다. 화면은 `targetPath`와 `sendable`을 따른다 | 통과 |
| II. 서버 측 권한 강제 | 자기 알림과 자기 일정만 읽고 바꾼다. 남의 것은 404다. 기기는 지금 로그인에만 등록된다 | 통과 |
| III. 확정된 범위만 구현 | 공지와 프로그램 비공개의 알림은 010과 011이 더한다. 브라우저 알림 끄기, iOS용 웹 앱 설정은 spec에 없어 만들지 않는다 | 통과. 알림함 배치, 기한 임박의 예외, 탈퇴할 때 안내 글을 비우는 것은 spec에 적었다 |
| IV. 핵심 규칙 테스트 우선 | 받는 사람, 한 번만 보내기, 하루 3번, 끝난 로그인, 권한, 개인정보 삭제는 테스트를 먼저 쓴다. 화면 테스트는 핵심 흐름 두 개다 | 통과 |
| V. 외부 연동 분리 | 앱 푸시와 브라우저 알림을 인터페이스 두 개 뒤에 두고 설정으로 고른다. 내부의 실시간 전달은 추상화하지 않는다 | 통과 |
| 개발 환경 제약 | 새 서비스가 없다. 개발 빌드는 PC의 Android SDK로 만들고 실기기로 확인한다 | 통과 |
| 기술 문서 준수 | Expo 푸시, Web Push(VAPID), Spring 스케줄러를 쓴다. 정한 라이브러리와 지원 범위를 tech-stack 7장·8장에 적었다 | 통과 |
| 개발 절차: 독립 검토 | `plan-reviewer`가 검토했다(2026-12-27). 지적 20건을 원문·코드와 대조해 모두 반영했다. iOS 브라우저 알림(12번)은 막지 않고 지원한다고 알리지 않는 것으로 했다 | 통과 |

Phase 1 설계 뒤 다시 확인: 통과. 설계 문서가 위 판단을 바꾸지 않는다.

## 사용자와 정한 것 (2026-12-27)

| 항목 | 결정 | 적은 곳 |
|---|---|---|
| 손님이 탈퇴했을 때 그 손님이 예약했던 일정의 안내 글 | 다른 손님에게 보낸 것까지 모두 비운다 | spec FR-007, R12, data-model 7장 |
| 활동명 변경과 활동 정지·해제 알림을 두는 곳 | 호스트 센터 알림함 | spec FR-004, R3 |
| 호스트 알림의 손님 이름 | 넣지 않고 예약 번호로 구분한다 | R2 |
| 신청할 때 이미 기한이 24시간 이내인 예약의 임박 알림 | 따로 보내지 않고 새 예약 알림에 기한을 적는다 | spec FR-001, R10 |

그 밖의 값(전날 안내 오전 10시, 다시 보내는 간격, 1시간 뒤 포기, 로그인이 만료된 브라우저에는 보내지 않는 것, 예약하기 전에 보낸 안내도 보이는 것)은 plan의 기본값이다.

## Project Structure

### Documentation (this feature)

```text
specs/009-notification/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── messages.md          # 종류마다의 문구, 연결 대상, 부르는 곳
│   ├── notification-api.md  # 알림함, 실시간 전달, 기기, 설정, 일정 안내, 오류 코드
│   └── screens.md           # 경로, 고치는 화면, 시안과 다른 곳
└── tasks.md                 # /speckit-tasks에서 만든다
```

### Source Code (repository root)

```text
server/src/main/java/com/gachibook/
├── common/push/             # 앱 푸시와 브라우저 알림의 인터페이스, 구현(log, expo, webpush)
├── common/response/         # 고침: ErrorCode
├── common/time/             # 고침: 문구에 쓰는 일시 표기
├── notification/
│   ├── core/                # 알림 저장, 종류, 문구, 개인정보 삭제
│   ├── inbox/               # 알림함 API, 읽음, 설정
│   ├── stream/              # 실시간 전달
│   ├── device/              # 받을 기기 등록
│   ├── delivery/            # 발송기, 다시 보내기, 영수증
│   ├── announcement/        # 일정 안내
│   └── job/                 # 전날 안내, 기한 임박, 90일 정리
├── booking/                 # 고침: 사건마다 알림, 손님 상세의 안내
├── host/                    # 고침: 심사와 정지의 알림
├── program/schedule/        # 고침: 보낸 안내 수
└── member/                  # 고침: 로그인을 연장하지 않는 확인, 개인정보 삭제

server/src/main/resources/   # 테이블 다섯 개, 환경마다의 푸시 설정

packages/shared/src/notification/   # 스트림 해석, 다시 연결 간격, 안 읽은 수 표시

web/
├── public/sw.js                              # 서비스 워커
└── src/
    ├── app/(customer)/notifications/         # C-16
    ├── app/(customer)/settings/              # 고침: C-17
    ├── app/(customer)/의 신청 결과, 예약 상세, 입점 상태   # 고침: C-04, C-06, C-14
    ├── app/host/(center)/notifications/      # H-11
    ├── app/host/(center)/profile/            # 고침: H-09
    ├── app/host/(center)/programs/[id]/schedules/   # 고침: H-05
    ├── components/notification/              # 알림 아이콘, 목록의 줄, 브라우저 알림 켜기
    ├── components/layout/, components/host/, components/feedback/   # 고침: 뼈대, 메뉴, 알림 안내
    └── lib/notification/                     # 스트림 연결, 구독

mobile/src/
├── app/notifications                         # C-16
├── app/settings, 예약 상세                   # 고침: C-17, C-06
├── components/layout/, components/feedback/  # 고침: 알림 아이콘, 알림 안내
└── lib/notification/                         # 스트림 연결, 푸시 등록, 연결 대상 열기
```

**Structure Decision**: 001의 기능별 패키지 구조를 따라 `notification` 패키지를 더한다. 외부 푸시는 004의 메일처럼 `common`에 둔다.

### 앞서 있어야 하는 것

| 필요한 것 | 어디서 | 지금(2026-12-27) |
|---|---|---|
| 로그인 기록, 개인정보 삭제, 스케줄러 | 004 | 병합됨 |
| 심사와 정지의 서비스 | 005 | 병합됨 |
| 예약의 서비스, 손님 웹의 C-04·C-06 | 008 | 병합됨 |
| 호스트 센터의 H-07·H-08, H-05의 예약 수, 메뉴의 처리 대기 신청 수(FR-003, 008 T056) | 008 | 병합됨 |
| 앱의 C-04~C-06 | 008 | 병합됨 |

앞서 있어야 하는 것이 모두 병합됐다. 단위의 순서는 [tasks.md](tasks.md)에 있다.

## Complexity Tracking

constitution 위반이 없어 비워 둔다.

---

description: "009 알림 구현 작업 목록"
---

# Tasks: 알림

**Input**: `specs/009-notification/`의 설계 문서

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: constitution IV에 따라 받는 사람, 한 번만 보내기, 하루 3번, 끝난 로그인, 권한, 개인정보 삭제는 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다.
화면 테스트는 quickstart 3장의 것만 둔다. 서버 테스트의 자세한 입력과 기대 결과는 quickstart 2장의 같은 이름 행을 따른다.

**Organization**: spec의 사용자 시나리오는 US1 하나다. 한 PR로는 커서 알림함, 발송과 실시간, 웹, 일정 안내, 앱으로 다섯 단위를 나누고,
단위마다 구현 브랜치와 PR 하나를 둔다([docs/git-convention.md](../../docs/git-convention.md) 브랜치 규칙). 단위와 순서는 아래 "Dependencies"에 있다.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 다른 파일을 다루고 끝나지 않은 작업에 기대지 않아 함께 진행할 수 있다
- **[US1]**: spec의 User Story 1
- 서버 Java 패키지는 `server/src/main/java/com/gachibook/`(아래에서 `{main}`), 서버 테스트는 `server/src/test/java/com/gachibook/`(아래에서 `{test}`)로 줄여 쓴다.
- 마이그레이션 파일의 `V<다음>`은 구현할 때 develop의 다음 번호다.
- 앱의 예약 화면 파일은 008 단위 E가 만든 이름을 따랐다.

---

## Phase 1: Setup

**Purpose**: 예약 작업의 스레드 수를 정한다. 새 라이브러리와 환경 변수는 단위 B가 더한다.

**구현 브랜치**: `feat/spec-009-server-inbox` (Phase 1~4를 함께)

- [X] T001 `server/src/main/resources/application.yml`에 예약 작업 스레드 수 3(`spring.task.scheduling.pool.size`)과 `gachibook.notification`의 작업 주기를 더한다: 전날 안내는 KST 매일 10:00~11:50에 10분마다, 기한 임박은 10분마다, 정리는 매일 04:30. 이유를 주석으로 남긴다(research R6, R10, R11)

---

## Phase 2: Foundational (모든 단위가 기대는 부품)

**Purpose**: 알림을 저장하고, 문구를 만들고, 설정을 읽는 부품을 만든다.

- [X] T002 마이그레이션 `server/src/main/resources/db/migration/V<다음>__notification.sql`: data-model 1·5장의 `notification`, `notification_setting`과 1장의 인덱스를 만든다. 열은 문서 그대로다: `inbox` `varchar(10)`, `kind` `varchar(30)`, `message` `varchar(300)`, `detail` `varchar(500)`, `target_path` `varchar(200)` "`/`로 시작한다", `dedupe_key` `varchar(60)` "겹칠 수 없다", `push_status` `varchar(10)`. `member_id`, `booking_id`, `announcement_id`에는 "외래 키를 두지 않는다". 같은 커밋에서 테스트 기반 `{test}support/MemberApiTestBase.java`의 `truncate` 목록에 두 테이블을 더한다(`notification_setting`이 `member`를 외래 키로 가리켜 함께 비우지 않으면 거절된다). 회원을 `delete`로 지우는 `{test}terms/TermsConsentServiceTest.java`도 남은 설정 때문에 실패하지 않게 `notification_setting`을 먼저 비운다
- [X] T003 [P] 문구 테스트 `{test}notification/core/NotificationMessageTest.java`를 먼저 쓴다: contracts/messages.md의 종류마다 문구, 푸시 제목, 경로가 표와 같다. 단회형과 "외 N회", 과정형 전날 안내의 회차, 받침이 있는 제목·없는 제목·한글이 아닌 제목의 조사, 001 FR-005의 일시 표기. quickstart "가장 긴 내용" 행의 길이가 열을 넘지 않는다. 어느 문구에도 손님 이름과 활동명이 들어갈 자리가 없다(research R1, R2)
- [X] T004 `{main}notification/core/NotificationKind.java`(data-model 2장의 종류, 알림함, 푸시를 끌 수 있는지), `Inbox.java`, `NotificationMessage.java`(문구와 경로), `{main}common/time/KoreanDateTime.java`(일시 표기)를 만든다(T003)
- [X] T005 엔티티와 저장소 `{main}notification/core/Notification.java`, `PushStatus.java`, `NotificationRepository.java`, `{main}notification/inbox/NotificationSetting.java`, `NotificationSettingRepository.java`를 만든다. 설정은 "행이 없으면 둘 다 켜진 것이다"(T002, T004)
- [X] T006 저장 `{main}notification/core/NotificationRecorder.java`: 부른 쪽의 트랜잭션 안에서만 쓴다(`MANDATORY`). 받는 회원이 `DELETED`가 아니면 `notification`에만 저장하고, 끈 종류는 `push_status`를 `NONE`으로 한다. 저장한 뒤 이벤트 `NotificationSaved`를 내어, 커밋된 뒤 할 일을 단위 B가 붙이게 한다. `dedupe_key`가 있는 알림은 `on conflict do nothing`으로 저장해, 이미 있으면 트랜잭션을 망가뜨리지 않고 넘어가고 이벤트도 내지 않는다(T005, research R1, R10, FR-002, FR-005)
- [X] T007 테스트 기반 `{test}support/NotificationApiTestBase.java`: `BookingApiTestBase` 위에 회원의 알림을 종류, 알림함, 문구, 경로로 읽는 도우미를 둔다. 예약과 심사는 이미 있는 도우미를 쓴다(T005)

**Checkpoint**: T003과 기존 서버 테스트가 통과하고 서버가 `local`로 뜬다.

---

## Phase 3: User Story 1 — 서버 사건마다의 알림 (Priority: P2) 🎯 MVP

**Goal**: 예약과 심사에 일이 생기면 받는 회원의 알림함에 하나씩 쌓인다(FR-001, FR-002).

**Independent Test**: 호스트가 신청을 확정하면 손님의 `notification`에 `BOOKING_CONFIRMED`가 하나 있고, 확정이 되돌려지면 없다.

**구현 브랜치**: `feat/spec-009-server-inbox`

### Tests (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T008 [P] [US1] 예약 사건 테스트 `{test}notification/core/BookingNotificationTest.java`: quickstart 2장의 "예약 사건의 알림", "처리가 되돌려짐", "탈퇴 유예 중의 알림"의 노쇼 부분(푸시가 없는 것은 T027). 자동 확정된 손님과 완료에는 알림이 없고, 여러 건 확정은 예약마다 하나다(시나리오 1, 2, 6)
- [X] T009 [P] [US1] 심사와 정지 테스트 `{test}notification/core/HostNotificationTest.java`: quickstart "심사와 정지의 알림"과 "탈퇴 유예 중의 알림"의 정지 부분. 입점 승인·반려는 `CUSTOMER`, 나머지는 `HOST`다(FR-004)
- [X] T010 [P] [US1] 시간 작업 테스트 `{test}notification/job/NotificationScheduleJobTest.java`: quickstart "회차 전날 안내", "처리 기한 임박", "푸시 설정"(끈 종류의 `push_status`가 `NONE`인 것까지)과 "정리" 행. 작업은 직접 부른다. 신청할 때 이미 24시간 이내인 예약에는 임박 알림이 없고 새 예약 알림의 `detail`에 기한이 있다(시나리오 3, 8, FR-005)

### Implementation

- [X] T011 [US1] 손님에게 가는 예약 알림을 붙인다: `{main}booking/host/HostBookingService.java`(확정, 거절, 취소, 노쇼 표시와 철회), `{main}booking/job/BookingAutoTransition.java`(`expire`), `{main}booking/core/ScheduleCancellation.java`(활성이었던 예약에만). 상태가 바뀐 뒤 같은 트랜잭션에서 T006을 부른다(T006, T008)
- [X] T012 [US1] 호스트에게 가는 예약 알림을 붙인다: `{main}booking/guest/BookingRequestService.java`(승인 방식과 자동 확정), `BookingChangeService.java`(취소의 사유, 인원 줄이기의 전후 인원)(T006, T008)
- [X] T013 [P] [US1] 심사와 정지의 알림을 붙인다: `{main}host/review/HostReviewService.java`(입점과 활동명 변경의 승인·반려), `{main}host/suspension/HostSuspensionService.java`(정지, 해제)(T006, T009)
- [X] T014 [US1] 시간 작업 `{main}notification/job/SessionReminderJob.java`, `BookingDueSoonJob.java`와 한 건을 처리하는 `TimedNotificationService.java`: 대상을 읽고, 한 건마다 다른 트랜잭션에서 예약을 공유 잠금해 상태를 다시 확인한 뒤 저장한다. 실패하면 예약 ID만 로그에 남기고 계속한다. ShedLock을 쓴다. 전날 안내는 정오가 지나면 만들지 않는다(T010, research R10)
- [X] T015 [US1] 정리 `{main}notification/job/NotificationCleanupJob.java`: 만든 지 90일이 지난 알림을 1,000건씩 나눠 지우고 잠긴 행은 건너뛴다(T010, research R11)

**Checkpoint**: T008~T010과 기존 서버 테스트가 통과한다.

---

## Phase 4: 단위 A 이어서 — 서버 알림함과 개인정보 삭제 (US1)

**Goal**: 회원이 자기 알림함을 읽고, 읽음을 표시하고, 푸시 설정을 바꾼다. 탈퇴하면 지워진다(FR-004, FR-005).

**Independent Test**: 손님이 `GET /api/notifications`로 자기 알림만 보고, 읽으면 안 읽은 수가 하나 준다.

**구현 브랜치**: `feat/spec-009-server-inbox`

### Tests (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T016 [P] [US1] 알림함 테스트 `{test}notification/inbox/NotificationInboxApiTest.java`: quickstart "알림함" 행. 손님은 커서, 호스트는 페이지 번호이고 `id` 큰 순이다. "모두 읽음"은 `lastId`까지만 바꾼다. 설정 API는 처음에 참이고 바꾼 값이 남는다(시나리오 4, 7)
- [X] T017 [P] [US1] 권한 테스트 `{test}notification/NotificationAccessTest.java`: quickstart "소유와 역할" 행. 이 단위의 API 전부를 목록에 넣고, 뒤의 단위는 API를 만들기 전에 이 목록에 먼저 더한다. 정지된 호스트는 쓸 수 있다
- [X] T018 [P] [US1] 개인정보 삭제 테스트 `{test}notification/core/NotificationPurgeTest.java`: quickstart "개인정보 삭제"의 알림 부분(일정 안내는 T061)과 "동시 처리"의 모두 읽음, 정리, 삭제. `{test}member/withdrawal/MemberPurgeJobTest.java`의 "모든 테이블" 확인에 이름을 넣은 사유의 알림을 더한다(004 SC-001)

### Implementation

- [X] T019 [US1] 알림함 `{main}notification/inbox/NotificationInbox.java`, `NotificationItem.java`, `NotificationCursor.java`: 목록 두 가지, 안 읽은 수, 읽음, 모두 읽음. 90일이 지난 알림은 없는 것으로 다루고, 남의 알림이나 다른 알림함의 알림은 404다. 여러 건은 번호 순서로 잠근다(T016)
- [X] T020 [US1] API `{main}notification/inbox/NotificationController.java`, `HostNotificationController.java`, `NotificationSettingController.java`, `HostNotificationSettingController.java`: contracts/notification-api.md 1장(스트림 제외)과 4장(T017, T019)
- [X] T021 [US1] 개인정보 삭제 `{main}notification/core/NotificationMemberCleanup.java`: 그 회원의 알림과 설정을 지우고, 그 회원이 예약한 건과 그 회원이 호스트인 프로그램의 예약에 관한 다른 회원의 알림은 번호 순서로 잠가 `detail`을 비운다. `{main}member/withdrawal/MemberPurgeService.java`가 사유를 비운 뒤에 부른다(T018, data-model 7장)
- [X] T022 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만들고 contracts/notification-api.md 1·4장과 대조한다

**Checkpoint**: T016~T018과 기존 서버 테스트가 모두 통과한다. 화면 없이 확정부터 읽음까지 API로 된다.

---

## Phase 5: 단위 B — 서버 푸시 (US1)

**Goal**: 커밋된 알림이 유효한 기기로 나가고, 실패하면 다시 보내며, 예약에는 영향이 없다(FR-001, FR-002, FR-008, SC-001).

**Independent Test**: 가짜 푸시 서버를 두고 확정하면 앱과 손님 웹 기기에 한 번씩 가고, 서버가 500이면 확정은 200이고 다음 시각에 다시 보낸다.

**구현 브랜치**: `feat/spec-009-server-push` (Phase 5~6을 함께)

- [X] T023 푸시 설정을 더한다: `server/build.gradle`에 `zerodep-web-push-java` 2.1.5, `server/src/main/resources/application.yml`에 `VAPID_*`, `EXPO_ACCESS_TOKEN`과 허용하는 구독 주소 목록(research R8), `application-local.yml`에 `gachibook.push.app.type: log`와 `web.type: log`, `application-dev.yml`과 `application-prod.yml`에 `expo`와 `webpush`. 개발 PC에서 실제 발송을 켜 두었어도 e2e가 푸시를 보내지 않게 `server/src/e2e/java/com/gachibook/e2e/E2eServer.java`에서 두 `type`을 `log`로 고정한다. `type`의 기본값은 두지 않는다. `.env.example`에 quickstart 1장의 서버 변수를 설명과 함께 더한다
- [X] T024 마이그레이션 `server/src/main/resources/db/migration/V<다음>__notification_push.sql`: data-model 3·4장의 `notification_device`(`session_id`는 `on delete cascade`, `address` `varchar(1000)` "겹칠 수 없다", (`session_id`, `channel`)은 하나), `push_delivery`("`device_id`는 외래 키를 두지 않는다", (`notification_id`, `device_id`)는 겹칠 수 없다). `{test}support/MemberApiTestBase.java`의 `truncate` 목록에 두 테이블을 더한다
- [X] T025 테스트 기반 `{test}support/FakePushServer.java`: 받은 요청을 모으고, 상태 코드와 지연을 정할 수 있는 JDK `HttpServer`. 앱 푸시와 브라우저 푸시가 함께 쓴다. 서버 기반 테스트에는 `FakeMailSender`처럼 `{test}support/FakePushSender.java`를 빈으로 둔다

### Tests (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T026 [P] [US1] 기기 등록 테스트 `{test}notification/device/NotificationDeviceApiTest.java`: quickstart "구독 주소 제한", 되풀이 등록, 앱과 웹 로그인이 서로의 API를 부르면 400, 공개 키가 없으면 `null`. T017의 목록에 기기 API를 더한다(contracts/notification-api.md 3장)
- [X] T027 [P] [US1] 받을 기기 테스트 `{test}notification/delivery/PushTargetTest.java`: quickstart "받을 기기" 행 전부. 기다리는 사이 다른 회원에게 옮겨진 기기는 `SKIPPED`다. 탈퇴 유예 회원과 끈 종류에는 가지 않는다(spec Edge Cases, FR-005, FR-008, research R5)
- [X] T028 [P] [US1] 발송기 테스트 `{test}notification/delivery/PushDispatcherTest.java`: quickstart "발송 실패가 예약에 닿지 않음"(실시간 부분은 T037), "다시 보내기", "발송기가 둘", "없어진 기기", "로그" 행. 다섯 번 다시 보내도 실패하면 `FAILED`다(시나리오 5, research R6)
- [X] T029 [P] [US1] 앱 푸시 전송 테스트 `{test}common/push/ExpoAppPushSenderTest.java`: 100건씩 묶기, 접근 토큰 헤더, 접수 응답과 영수증의 `DeviceNotRegistered`, 429와 5xx, 응답 10초 초과(research R7)
- [X] T030 [P] [US1] 브라우저 푸시 전송 테스트 `{test}common/push/WebPushSenderTest.java`: quickstart "브라우저 알림의 암호화" 행, 404와 410, 다른 주소로 옮기라는 응답을 따르지 않는다(research R8)

### Implementation

- [X] T031 [P] [US1] 앱 푸시 `{main}common/push/AppPushSender.java`(인터페이스), `LogAppPushSender.java`, `ExpoAppPushSender.java`, `PushProperties.java`: 연결 3초, 응답 10초. 로그에 토큰과 문구를 남기지 않는다(T023, T029)
- [X] T032 [P] [US1] 브라우저 푸시 `{main}common/push/WebPushSender.java`(인터페이스), `LogWebPushSender.java`, `VapidWebPushSender.java`: 본문에 알림 번호, 제목, 글, 경로를 담는다. 로그 규칙은 T031과 같다(T023, T030)
- [X] T033 [US1] 기기 `{main}notification/device/NotificationDevice.java`, `DeviceChannel.java`, `NotificationDeviceRepository.java`, `NotificationDeviceService.java`, `PushEndpointRule.java`, `NotificationDeviceController.java`, `HostNotificationDeviceController.java`: 지금 요청의 로그인 기록에 등록하고, 같은 주소가 있으면 새 로그인으로 옮긴다(T024, T026)
- [X] T034 [US1] 발송 `{main}notification/delivery/PushDelivery.java`, `PushDeliveryRepository.java`, `PushQueue.java`(펼치기, 집기, 결과 적기. 각각 짧은 트랜잭션), `PushDispatcher.java`(앱과 브라우저마다 전용 스레드 하나. 커밋된 뒤의 `NotificationSaved`로 깨우고, 스스로는 가장 가까운 `next_attempt_at`이나 20초 가운데 이른 때에 깬다): 외부를 부르는 동안 트랜잭션을 열지 않는다. 한 번에 집는 수와 다시 보내는 간격은 research R6 그대로다. `gachibook.scheduling.enabled`가 거짓이면 스레드를 띄우지 않고 테스트가 직접 부른다(T027, T028, T031, T032, T033)
- [X] T035 [US1] 영수증 확인 `{main}notification/delivery/PushReceiptJob.java`: 접수 15분 뒤 1,000건씩 조회해 실패를 적고, 없어진 기기를 지운다(T028, T034, research R7)

**Checkpoint**: T026~T030이 통과한다.

---

## Phase 6: 단위 B 이어서 — 서버 실시간 전달 (US1)

**Goal**: 화면을 보는 회원에게 새 알림과 안 읽은 수가 바로 간다. 연결은 로그인을 연장하지 않는다(FR-006).

**Independent Test**: 스트림을 연 채 확정하면 `notification` 이벤트가 오고, 로그아웃하면 1분 안에 `closed`가 온다.

**구현 브랜치**: `feat/spec-009-server-push`

### Tests (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T036 [P] [US1] 백그라운드 갱신 테스트 `{test}member/auth/BackgroundRefreshTest.java`: `background: true`면 유효한 로그인에 새 토큰을 주되 마지막 사용 시각이 그대로다. 되풀이해도 `WEB`은 24시간 뒤 401이다. 값이 없으면 지금과 같다(research R9)
- [X] T037 [P] [US1] 스트림 테스트 `{test}notification/stream/NotificationStreamTest.java`: quickstart "실시간 전달" 행 전부와 "발송 실패가 예약에 닿지 않음"의 끊긴 연결. 응답 헤더 `no-cache, no-transform`, 15초 줄, 두 알림함이 섞이지 않는 것도 본다. T017의 목록에 스트림 API를 더한다

### Implementation

- [X] T038 [US1] `{main}member/auth/MemberSessionService.java`에서 유효한지 확인하는 일과 사용 시각을 적는 일을 나눈다. `MemberAuthController.java`의 갱신에 선택 값 `background`를 더하고, `MemberPrincipalResolver.java`는 스트림 경로의 요청이면 사용 시각을 적지 않는다. 로그인 기록 여러 개가 유효한지 한 번에 읽는 조회도 더한다. 004 `specs/004-member-account/contracts/member-api.md`의 갱신 API에 `background`를 적는다(T036)
- [X] T039 [US1] 스트림 `{main}notification/stream/NotificationStreams.java`(회원마다 10개까지의 연결 목록, 보내는 전용 스레드, 15초 줄, 1분마다 로그인 확인)와 `NotificationStreamController.java`(손님, 호스트): 커밋된 뒤의 `NotificationSaved`로 보낸다. 이벤트는 contracts/notification-api.md 2장이다(T037, T038)
- [X] T040 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만들고 contracts/notification-api.md 1~4장과 대조한다

**Checkpoint**: T036, T037과 기존 서버 테스트가 모두 통과한다. `local` 서버와 `next build`·`next start`로 띄운 웹을 거쳐 `curl -N`으로 이벤트가 바로 오고 30초 넘게 끊기지 않는 것을 확인했다.

---

## Phase 7: 단위 C — 웹 알림함, 실시간 안내, 브라우저 알림 (US1)

**Goal**: 손님과 호스트가 웹에서 알림을 보고, 바로 안내받고, 브라우저 알림을 켠다(FR-003~FR-006, FR-008).

**Independent Test**: 손님이 신청하면 호스트 센터에 새로 열지 않아도 안내와 숫자가 보이고, 눌러 H-08로 간다.

**구현 브랜치**: `feat/spec-009-web`

### Tests ⚠️

- [X] T041 [P] [US1] 스트림 해석 테스트 `packages/shared/src/notification/eventStream.test.ts`를 먼저 쓴다: 나뉘어 온 줄, 빈 줄과 `:` 줄, 45초 무응답, 다시 연결 간격(1초부터 두 배씩, 최대 30초), 401 뒤 `background` 갱신 한 번, `closed` 뒤 멈춤(quickstart 3장, contracts/notification-api.md 2장)
- [X] T042 [P] [US1] 브라우저 알림 켜기 테스트 `web/src/components/notification/BrowserPushButton.test.tsx`: contracts/screens.md 3장의 상태 다섯 가지. 누를 때만 허용을 묻는다. 찾은 등록의 `scope`가 다르면 꺼진 것으로 본다. 같은 회원이 다시 로그인하면 묻지 않고 등록하고, 다른 회원이면 구독을 없앤다(research R5, R8)
- [X] T043 [US1] Playwright `web/e2e/notification.spec.ts`: quickstart 3장의 첫 행. 실제 서버를 쓰고 `web/e2e/members.ts`, `programs.ts`의 도우미로 회원과 프로그램을 만든다

### Implementation

- [X] T044 [US1] `packages/shared/src/notification/eventStream.ts`(플랫폼의 `fetch`를 받아 연결, 해석, 다시 연결)와 `unreadCount.ts`("99+")를 만들고 `packages/shared/src/index.ts`에서 내보낸다(T041)
- [X] T045 [US1] 웹 데이터 `web/src/lib/notification/notifications.ts`(조회 키, 목록, 안 읽은 수, 읽음)와 `web/src/lib/api/client.ts`의 `background` 갱신. 갱신은 이미 있는 "한 번만 보내기"를 함께 쓴다(T044)
- [X] T046 [US1] 짧은 안내 `web/src/components/feedback/Toast.tsx`에 알림 종류를 더한다: 종 아이콘, 두 줄까지, 약 3초, 안내 전체가 링크. 기존 성공과 실패는 그대로다. 화면 참고: ui-design 7장
- [X] T047 [US1] 실시간 연결 `web/src/components/notification/NotificationStream.tsx`: 손님 뼈대(로그인했을 때)와 `web/src/components/host/HostCenter.tsx`(호스트일 때)에 하나씩 둔다. 탭이 보일 때만 연결하고, 로그아웃하면 바로 끊고, 다시 로그인한 것이 확인되면 연결한다. 안내를 누르면 읽음으로 바꾸고 이동한다. `web/src/lib/form/useLeaveGuard.ts`는 링크만 막고 `router.push`는 막지 않으므로, 안내를 링크로 만들어 저장하지 않은 입력이 있으면 경고가 먼저 뜨게 한다. 경고에서 머무르면 읽음으로 바꾸지 않는다. 주소의 `#notification=ID`를 읽음으로 바꾸고 지운다(T045, T046, contracts/screens.md 2장, research R4)
- [X] T048 [US1] 알림 아이콘 `web/src/components/notification/NotificationBell.tsx`를 `web/src/components/layout/CustomerFrame.tsx`와 `ScreenHeader.tsx`(탭 화면만), `web/src/components/host/HostCenter.tsx`의 상단 바에 두고, 호스트 센터 메뉴에 "알림함"과 안 읽은 수를 더한다. 휴대폰 폭에서 아이콘이 둘이어도 제목이 가운데에 온다. 화면 참고: ui-design 6장과 8장 "알림 (알림함)", 시안 C-16·CW-16·H-11(T045)
- [X] T049 [US1] 목록의 줄 `web/src/components/notification/NotificationRow.tsx`와 C-16 `web/src/app/(customer)/notifications/page.tsx`: `CursorList`, 안 읽은 수와 "모두 읽음", 빈 목록의 프로그램 둘러보기, 끝의 90일 안내. 로그인하지 않았으면 C-07을 거친다. 화면 참고: ui-design 6장과 8장 "알림 (알림함)", 시안 C-16·CW-16(차이는 contracts/screens.md 4장)(T045)
- [X] T050 [US1] H-11 `web/src/app/host/(center)/notifications/page.tsx`: `PagedList`와 T049의 줄, 제목 줄의 "모두 읽음". 화면 참고: ui-design 8장 "알림 (알림함)", 시안 H-11(차이는 contracts/screens.md 4장)(T048, T049)
- [X] T051 [US1] 브라우저 알림 `web/public/sw.js`(보이기와 열기만. 알림 번호를 `tag`로 쓴다), `web/src/lib/notification/browserPush.ts`(영역마다 등록, 구독, 켠 회원 번호, 로그아웃 때 해제), `web/src/components/notification/BrowserPushButton.tsx`. 로그아웃은 `web/src/lib/member/session.ts`에 잇는다. `sw.js`는 브라우저가 오래 저장하지 않게 응답 헤더를 `web/next.config.ts`에 둔다(T042, T045, research R5, R8)
- [X] T052 [US1] 브라우저 알림 켜기와 푸시 설정을 화면에 둔다: C-16과 H-11의 목록 위, C-17 `web/src/app/(customer)/settings/page.tsx`(로그인했을 때 회차 전날 안내 푸시), H-09 `web/src/app/host/(center)/profile/page.tsx`(처리 기한 임박 푸시), C-04 결과 `web/src/app/(customer)/programs/[programId]/book/BookingResult.tsx`의 권유(브라우저마다 한 번). 설정은 `web/src/components/form/Switch.tsx`를 쓴다. 화면 참고: ui-design 8·9장, 시안 C-17·CW-17·H-09·C-04r·CW-04r(T049, T050, T051, FR-005, FR-008)
- [X] T053 [P] [US1] C-14 `web/src/app/(customer)/me/host-application/page.tsx`의 심사 중에 "결과는 알림으로 알려 드릴게요"를 더한다. 화면 참고: 시안 C-14(005 screens가 넘긴 것)

**Checkpoint**: T041~T043이 통과한다. 손님 화면은 라이트·다크와 두 폭으로, 호스트 화면은 라이트로 문서, 시안과 비교했다([docs/ui/README.md](../../docs/ui/README.md)). Chrome과 Edge에서 quickstart 3장의 브라우저 알림 행을 직접 확인했다.

---

## Phase 8: 단위 D — 일정 안내 (US1)

**Goal**: 호스트가 H-05에서 일정의 손님에게 안내를 보내고, 손님이 알림함과 C-06에서 본다(FR-007).

**Independent Test**: 안내를 세 번 보내면 손님 C-06에 최신순으로 보이고 네 번째는 거절된다.

**구현 브랜치**: `feat/spec-009-announcement`

- [X] T054 마이그레이션 `server/src/main/resources/db/migration/V<다음>__schedule_announcement.sql`: data-model 6장 그대로 `content` `varchar(500)` "앞뒤 공백을 뺀 1~500자. 개인정보를 지우면 비어 있음", `recipient_count` "1 이상". `program_schedule`과 `member`를 외래 키로 가리키므로, 두 테이블을 비우는 테스트의 `truncate` 목록(`{test}support/MemberApiTestBase.java`, `{test}category/CategoryTestBase.java`, `{test}image/ImageUploadValidationTest.java`, `{test}terms/TermsConsentServiceTest.java`)에 더한다

### Tests (먼저 쓰고 실패를 확인한다) ⚠️

- [X] T055 [P] [US1] 안내 보내기 테스트 `{test}notification/announcement/ScheduleAnnouncementApiTest.java`: quickstart "일정 안내" 행과 거절 순서(contracts/notification-api.md 6장), 정지와 동시에 보내기("동시 처리" 행). T017의 목록에 안내 API를 더한다(시나리오 10)
- [X] T056 [P] [US1] 안내가 보이는 범위 테스트 `{test}notification/announcement/AnnouncementViewTest.java`: quickstart "안내가 보이는 범위" 행. 일정 응답의 `announcementCount`와 `announceable`도 본다
- [X] T057 [P] [US1] H-05 안내 창 테스트 `web/src/app/host/(center)/programs/[id]/schedules/AnnouncementDialog.test.tsx`: 받을 손님 수, 남은 횟수, 글자 수, 오늘 3번 보낸 뒤 막힘, 보낼 수 없는 일정의 지난 안내 보기, 이탈 경고(contracts/screens.md 2장)

### Implementation

- [X] T058 [US1] `{main}notification/announcement/ScheduleAnnouncement.java`, `ScheduleAnnouncementRepository.java`, `ScheduleAnnouncementService.java`, `HostAnnouncementController.java`: 회원(공유) → 프로그램(공유) → 일정(배타) → 활성 예약(번호 순서, 공유)으로 잠그고, 조건을 확인하고, 안내와 손님마다의 알림(`announcement_id` 포함)을 함께 저장한다. `{main}common/response/ErrorCode.java`에 `ANNOUNCEMENT_*` 세 개(422)를 더한다(T054, T055, research R12)
- [X] T059 [US1] 006 일정 응답(`{main}program/schedule/ScheduleQuery.java`, `ScheduleDetail.java`)에 `announcementCount`와 `announceable`을 더한다. 목록에서 일정마다 따로 조회하지 않는다(T056, T058)
- [X] T060 [US1] 008 손님 예약 상세(`{main}booking/guest/MyBookingQuery.java`, `MyBookingDetail.java`)에 `announcements`를 더한다. 취소·거절된 예약에는 그 상태가 되기 전에 보낸 것만, 글을 비운 안내는 빼고 보인다(T056, T058)
- [X] T061 [US1] 개인정보 삭제: quickstart "개인정보 삭제"의 안내 부분을 `{test}notification/core/NotificationPurgeTest.java`에 먼저 더하고, `{main}notification/core/NotificationMemberCleanup.java`가 보낸 호스트의 안내를 지우고, 그 회원이 예약한 적이 있는 일정의 안내와 그 안내로 만든 모든 알림의 글을 비우게 한다. 순서는 `schedule_announcement` → `notification`이다(T058, data-model 7장)
- [X] T062 [US1] `pnpm gen:api`로 `packages/api-types/openapi.json`과 `packages/api-types/src/schema.ts`를 다시 만들고 contracts/notification-api.md 5·6장과 대조한다(T059, T060)
- [X] T063 [US1] H-05 `web/src/app/host/(center)/programs/[id]/schedules/page.tsx`에 보낸 안내 수와 "손님 안내" 버튼을, 같은 폴더에 `AnnouncementDialog.tsx`를 둔다. 글이 지워진 안내의 문구는 contracts/notification-api.md 5장이다. 화면 참고: ui-design 8·9장, 시안 H-05·H-05m(차이는 contracts/screens.md 4장)(T057, T062)
- [X] T064 [US1] C-06 `web/src/app/(customer)/bookings/[id]/BookingDetail.tsx`에 호스트가 보낸 안내를 보낸 시각과 함께 더하고, `BookingDetail.test.tsx`에 안내가 있을 때와 없을 때를 더한다. 화면 참고: ui-design 8장, 시안 C-06·CW-06(T062)
- [X] T065 [US1] Playwright `web/e2e/announcement.spec.ts`: quickstart 3장의 둘째 행(T063, T064)

**Checkpoint**: T055~T057, T065와 기존 서버 테스트가 모두 통과한다. quickstart 2장의 모든 행이 통과한다. H-05는 라이트로, C-06은 라이트·다크로 문서, 시안과 비교했다.

---

## Phase 9: 단위 E — 앱 (US1)

**Goal**: 손님이 앱에서 알림함을 보고, 푸시를 받고, 눌러 해당 화면을 연다(FR-001, FR-004~FR-006).

**Independent Test**: 앱이 꺼진 휴대폰에서 확정 푸시를 받아 누르면 C-06이 열린다.

**구현 브랜치**: `feat/spec-009-app` (Phase 9와 10을 함께)

- [ ] T066 [US1] `expo/fetch`의 스트림을 Android 실기기의 Expo Go에서 시험한다: 10분 넘게 받기, 뒤로 갔다 오기, 비행기 모드. 되는지를 `specs/009-notification/research.md` R9에 적는다. 안 되면 T070을 30초마다 안 읽은 수를 읽는 방식으로 바꾼다
- [X] T067 [US1] 개발 빌드를 준비한다: `pnpm expo install expo-notifications`, `mobile/app.config.ts`에 플러그인, `EXPO_PROJECT_ID`, `GOOGLE_SERVICES_JSON`(없으면 넣지 않아 Expo Go가 그대로 뜬다). `mobile/`의 빌드 산출물과 `google-services.json`을 `.gitignore`에 더하고, 앱 변수는 [quickstart.md](quickstart.md) 1장에 PowerShell로 넣는 방법까지 적는다. Expo와 Firebase 준비는 사용자가 한다(quickstart 1장, research R7)

### Tests ⚠️

- [X] T068 [P] [US1] 연결 대상 테스트 `mobile/src/lib/notification/openTarget.test.ts`를 먼저 쓴다: `/bookings/{id}`는 앱 화면, `/host`로 시작하는 경로와 `/me/host-application`은 웹 주소와 `#notification=ID`. `/`로 시작하지 않는 값은 열지 않는다(research R4)
- [X] T069 [P] [US1] 앱 푸시 등록 테스트 `mobile/src/lib/notification/push.test.ts`: Expo Go에서는 아무것도 하지 않는다. 권한은 한 번만 묻고 채널을 먼저 만든다. 로그아웃이 서버에 닿지 않아도 등록을 해제하고, 해제하지 못하면 다음에 켤 때 이어서 한다. 보는 중에 온 손님 푸시는 이미 보인 번호면 넘어간다(research R5, R7)

### Implementation

- [X] T070 [US1] 앱 데이터와 실시간 `mobile/src/lib/notification/notifications.ts`, `mobile/src/components/notification/NotificationStream.tsx`를 만들어 `mobile/src/app/_layout.tsx`에 두고, `mobile/src/lib/api/client.ts`에 `background` 갱신을, `mobile/src/components/feedback/Toast.tsx`에 알림 종류를 더한다. 앱이 앞에 있을 때만 연결한다. 화면 참고: ui-design 7장(T066, T068, T044)
- [X] T071 [US1] `mobile/src/lib/notification/openTarget.ts`와 `push.ts`: 권한, 채널, 토큰 등록, 앱을 보는 중의 처리, 눌러서 열기와 읽음. 등록은 로그인한 뒤와 앱을 켤 때, 해제는 `mobile/src/lib/member/session.ts`의 로그아웃에 잇는다(T067, T068, T069, T070)
- [X] T072 [US1] 알림 아이콘 `mobile/src/components/notification/NotificationBell.tsx`를 `mobile/src/components/layout/Screen.tsx`의 탭 화면에 두고, C-16 `mobile/src/app/notifications.tsx`와 `mobile/src/components/notification/NotificationRow.tsx`를 만든다. 내용과 동작은 웹과 같다. 화면 참고: ui-design 6장과 8장 "알림 (알림함)", 시안 C-16(T070)
- [X] T073 [P] [US1] C-17 `mobile/src/app/settings.tsx`에 회차 전날 안내 푸시를 더한다. 앱에 스위치 부품이 없으므로 `mobile/src/components/form/Switch.tsx`를 웹과 같은 모양으로 만든다. 화면 참고: ui-design 8장, 시안 C-17(FR-005)
- [X] T074 [P] [US1] C-06 `mobile/src/components/booking/BookingDetail.tsx`에 호스트가 보낸 안내를 더한다. 내용은 T064와 같다. 화면 참고: ui-design 8장, 시안 C-06

**Checkpoint**: T068, T069가 통과한다. Android 실기기의 개발 빌드에서 quickstart 3장의 앱 행(푸시 세 가지 상태, 비행기 모드 로그아웃, 실시간 안내, `gachibook://`)을 확인하고, C-16, C-17, C-06을 라이트·다크로 문서, 시안과 비교했다.

---

## Phase 10: Polish & Cross-Cutting Concerns

**Purpose**: 전체를 quickstart로 확인하고 문서를 맞춘다.

- [ ] T075 [quickstart.md](quickstart.md) 2·3장의 모든 행이 테스트나 직접 확인에 있는지 대조하고, 빠진 것이 있으면 더한다. 4장의 행은 그 spec으로 넘긴다고 PR에 적는다
- [ ] T076 [quickstart.md](quickstart.md) 3장대로 확정, 거절, 취소부터 기기에 뜰 때까지를 실기기와 브라우저에서 재고 1분 이내인지 PR에 적는다(SC-001)
- [ ] T077 실제 푸시를 켠 `local` 서버로 한 바퀴 돌며 서버 로그에 토큰, 구독 주소, 문구가 없는지 확인하고, 다른 점이 있으면 `specs/009-notification/quickstart.md`를 고친다(plan Constraints)

---

## Dependencies & Execution Order

### 단위별 PR

| 단위 | 브랜치 | 포함 | 시작 조건 |
|---|---|---|---|
| A 서버 알림함 | `feat/spec-009-server-inbox` | Phase 1~4 (T001~T022) | 이 문서가 develop에 병합됨 |
| B 서버 푸시와 실시간 | `feat/spec-009-server-push` | Phase 5~6 (T023~T040) | 단위 A 병합 |
| C 웹 | `feat/spec-009-web` | Phase 7 (T041~T053) | 단위 B 병합 |
| D 일정 안내 | `feat/spec-009-announcement` | Phase 8 (T054~T065) | 단위 C 병합 |
| E 앱과 마무리 | `feat/spec-009-app` | Phase 9~10 (T066~T077) | 단위 D 병합. Expo와 Firebase 준비 |

- 단위 나누기는 2026-12-27에 사용자가 확인했다.
- 008의 다섯 단위는 모두 병합됐다(2026-12-27).
- 단위 D의 서버 작업(T054~T062)은 단위 A만 있으면 되므로, 필요하면 B, C와 함께 진행할 수 있다.
- 단위 A만 병합된 동안 쌓인 `WAITING` 알림은 단위 B가 켜질 때 만든 지 1시간이 지났으면 보내지 않는다.
- 단위 E의 준비물이 늦어지면 T066, T068, T070, T072~T074를 Expo Go로 먼저 하고 T067, T069, T071을 나중에 한다.
- 009는 다섯 단위가 끝나기 전에 운영에 배포하지 않는다.

### Within Each Unit

- 테스트를 먼저 쓰고 실패를 확인한 뒤 구현한다. 작업 브랜치에서는 실패 상태의 `test` 커밋을 허용한다(git 규칙).
- 단위 A: T001 → T002 → T004 → T005 → T006 → T007 → T011 → T012 → T014 → T015 → T019 → T020 → T021 → T022. T003은 T004보다 먼저 쓴다.
- 단위 B: T023 → T024 → T025 → T031, T032 → T033 → T034 → T035 → T038 → T039 → T040.
- 단위 C: T044 → T045 → T046 → T047 → T048 → T049 → T050 → T051 → T052. T043은 T050까지 있어야 통과한다.
- 단위 D: T054 → T058 → T059 → T060 → T061 → T062 → T063 → T064 → T065.
- 단위 E: T066 → T067 → T070 → T071 → T072.

### Parallel Opportunities

- 단위 A: 테스트 T008~T010, T016~T018을 각각 함께 쓴다. T013은 T011, T012와 함께 진행한다.
- 단위 B: 테스트 T026~T030, T036~T037을 각각 함께 쓴다. T031과 T032를 함께 진행한다.
- 단위 C: T041과 T042를 함께 쓰고, T053은 다른 작업과 함께 진행한다.
- 단위 D: T055~T057을 함께 쓴다.
- 단위 E: T068과 T069를 함께 쓰고, T073과 T074는 다른 작업과 함께 진행한다.

---

## Parallel Example: 단위 B

```text
Task: "기기 등록 테스트 {test}notification/device/NotificationDeviceApiTest.java"
Task: "받을 기기 테스트 {test}notification/delivery/PushTargetTest.java"
Task: "발송기 테스트 {test}notification/delivery/PushDispatcherTest.java"
Task: "앱 푸시 전송 테스트 {test}common/push/ExpoAppPushSenderTest.java"
Task: "브라우저 푸시 전송 테스트 {test}common/push/WebPushSenderTest.java"
```

---

## Implementation Strategy

### MVP First (단위 A)

1. Phase 1과 2로 저장, 문구, 설정을 만든다.
2. Phase 3으로 사건마다 알림이 하나씩 쌓이게 한다.
3. **STOP and VALIDATE**: T008~T010과 기존 예약 테스트가 모두 통과하는지 본다. 잘 돌던 예약 처리를 고치는 단계이므로 여기서 먼저 확인한다.
4. Phase 4로 알림함 API와 개인정보 삭제를 더한다.

### Incremental Delivery

단위마다 Checkpoint를 확인하고 PR을 하나씩 develop에 병합한다. A와 B로 서버가 갖춰지고, C로 웹만 쓰는 회원의 흐름이 이어지며, D로 일정 안내가, E로 앱 푸시가 더해진다.

---

## Notes

- 업무 규칙을 구현한 곳에는 `// 009 FR-0xx: …` 근거 주석을 남긴다(CLAUDE.md 주석 규칙).
- 010의 공지와 011의 프로그램 비공개·해제 알림은 그 spec이 T004의 종류와 T006의 저장으로 더한다. 미리 만들지 않는다(research "다른 plan에 넘기는 것").
- 메뉴의 처리 대기 신청 수(FR-003)는 008 T056이 만들었다.
- 구현하다 plan의 결정이 바뀌면 research와 plan을 먼저 고치고 사용자에게 보고한다.

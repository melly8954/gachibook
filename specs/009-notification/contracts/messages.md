# 알림 문구와 연결 대상

알림 종류([data-model.md](../data-model.md) 2장)마다의 문구와 누르면 여는 경로다. 보내는 조건의 원천은 [spec.md](../spec.md) FR-001이다.

- 말투는 ui-design 9장, 일시 표기는 001 FR-005를 따른다. 서버에도 같은 모양의 일시 함수를 둔다.
- `{제목}`은 만들 때의 프로그램 제목, `{일시}`는 첫 회차 시작이고 과정형은 "외 N회"를 붙인다. `{번호}`는 예약 번호다.
- `message`는 짧은 안내에도 쓰므로 한 문장이고(ui-design 9장), 호스트 알림은 잘려도 보이도록 예약 번호를 앞에 둔다.
- 푸시의 제목은 아래 "푸시 제목", 본문은 `message`이고 `detail`이 있으면 줄을 바꿔 잇는다.

## 1. 손님 웹·앱 알림함

| 종류 | 부르는 곳 | 푸시 제목 | `message` | `detail` | 경로 |
|---|---|---|---|---|---|
| `BOOKING_CONFIRMED` | 호스트의 확정(008) | 예약 확정 | {제목} {일시} 예약이 확정됐어요. | | `/bookings/{id}` |
| `BOOKING_REJECTED` | 호스트의 거절(008) | 예약 거절 | {제목} 예약이 거절됐어요. | 사유 | `/bookings/{id}` |
| `BOOKING_EXPIRED` | 자동 거절(008) | 예약 거절 | {제목} 예약이 기한 안에 확정되지 않아 거절됐어요. | | `/bookings/{id}` |
| `BOOKING_CANCELLED_BY_HOST` | 호스트의 예약 취소(008) | 예약 취소 | 호스트가 {제목} 예약을 취소했어요. | 사유 | `/bookings/{id}` |
| `SCHEDULE_CANCELLED` | 일정 취소(006, 008) | 일정 취소 | {제목} {일시} 일정이 취소됐어요. | 사유 | `/bookings/{id}` |
| `SESSION_REMINDER` | 예약 작업 | 내일 일정 안내 | 내일 {그 회차의 일시}에 {제목}이(가) 있어요. | 도로명주소와 상세 주소 | `/bookings/{id}` |
| `SCHEDULE_ANNOUNCEMENT` | 일정 안내 보내기 | 호스트 안내 | {제목}의 호스트가 안내를 보냈어요. | 안내 글 | `/bookings/{id}` |
| `NO_SHOW_MARKED` | 노쇼 표시(008) | 불참 표시 | {제목} 예약이 참여하지 않은 것으로 표시됐어요. | | `/bookings/{id}` |
| `NO_SHOW_WITHDRAWN` | 노쇼 철회(008) | 불참 표시 철회 | {제목} 예약의 불참 표시가 철회됐어요. | | `/bookings/{id}` |
| `HOST_APPLICATION_APPROVED` | 입점 승인(005) | 입점 승인 | 호스트 입점이 승인됐어요. | | `/me/host-application` |
| `HOST_APPLICATION_REJECTED` | 입점 반려(005) | 입점 반려 | 호스트 입점 신청이 반려됐어요. | 사유 | `/me/host-application` |
| `NOTICE` | 전체 대상 운영 안내의 게시(010) | 공지사항 | {공지 제목} 공지가 올라왔어요. | | `/notices/{id}` |

- 과정형의 `SESSION_REMINDER`는 제목 뒤에 몇 회차인지 붙인다(예: "내일 12월 28일 (월) 오후 2:00에 4주 도자기 정규반 2회차가 있어요.").
- 조사는 제목의 마지막 글자에 맞춘다. 한글이 아니면 "이(가)"로 쓴다.
- 자동 확정된 예약은 신청 화면이 결과를 바로 보이므로 손님에게 알리지 않는다(FR-001).

## 2. 호스트 센터 알림함

| 종류 | 부르는 곳 | 푸시 제목 | `message` | `detail` | 경로 |
|---|---|---|---|---|---|
| `BOOKING_REQUESTED` | 신청, 호스트 승인 방식(008) | 새 예약 신청 | {번호} {제목} {일시}에 {n}명이 신청했어요. | {기한}까지 처리해 주세요. | `/host/bookings/{id}` |
| `BOOKING_AUTO_CONFIRMED` | 신청, 자동 확정(008) | 새 예약 | {번호} {제목} {일시}에 {n}명 예약이 확정됐어요. | | `/host/bookings/{id}` |
| `BOOKING_CANCELLED_BY_GUEST` | 손님의 취소(008) | 예약 취소 | {번호} 손님이 {제목} {일시} 예약을 취소했어요. | 고른 사유. 기타이고 글이 있으면 그 글 | `/host/bookings/{id}` |
| `BOOKING_PEOPLE_REDUCED` | 인원 줄이기(008) | 예약 인원 변경 | {번호} {제목} {일시} 예약 인원이 {a}명에서 {b}명으로 줄었어요. | | `/host/bookings/{id}` |
| `BOOKING_DUE_SOON` | 예약 작업 | 처리 기한 임박 | {번호} {제목} 예약 신청의 처리 기한이 다가와요. | {기한}까지 처리해 주세요. | `/host/bookings/{id}` |
| `NAME_CHANGE_APPROVED` | 활동명 변경 승인(005) | 활동명 변경 승인 | 활동명 변경이 승인됐어요. | | `/host/profile` |
| `NAME_CHANGE_REJECTED` | 활동명 변경 반려(005) | 활동명 변경 반려 | 활동명 변경 요청이 반려됐어요. | 사유 | `/host/profile` |
| `HOST_SUSPENDED` | 활동 정지(005) | 활동 정지 | 호스트 활동이 정지됐어요. | 사유 | `/host/profile` |
| `HOST_RELEASED` | 정지 해제(005) | 활동 정지 해제 | 활동 정지가 해제됐어요. | | `/host/profile` |
| `PROGRAM_HIDDEN` | 운영자의 프로그램 비공개(011) | 프로그램 비공개 | 운영자가 {제목} 프로그램을 비공개했어요. | 사유 | `/host/programs/{id}` |
| `PROGRAM_HIDING_RELEASED` | 비공개 해제(011) | 프로그램 비공개 해제 | {제목} 프로그램의 운영자 비공개가 해제됐어요. | 다시 공개하면 손님에게 보여요. | `/host/programs/{id}` |
| `HOST_NOTICE` | 호스트 대상 운영 안내의 게시(010) | 공지사항 | {공지 제목} 공지가 올라왔어요. | | `/host/notices?open={id}` |

- 부르는 곳은 008 [integration.md](../../008-booking/contracts/integration.md) 3장과 005 [host-api.md](../../005-host-onboarding/contracts/host-api.md) 5장의 서비스 메서드다. 여러 건 확정과 예약 작업은 한 건을 처리하는 메서드를 부르므로 따로 붙이지 않는다.

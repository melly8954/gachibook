# Data Model: 운영 관리

결정의 근거는 [research.md](research.md)에 있다. 새 테이블과 열은 없고 마이그레이션도 없다.

## 1. 운영자 비공개의 전이

006이 만든 `program.status`와 `program.operator_hidden_reason`을 쓴다.

| 처리 | 할 수 있는 때 | `status` | `operator_hidden_reason` |
|---|---|---|---|
| 운영자 비공개 | 공개, 비공개. 삭제 표시 없음 | `PRIVATE` | 사유 |
| 해제 | 운영자 비공개. 삭제 표시 없음 | `PRIVATE` 그대로 | 비움 |

- 사유는 앞뒤 공백을 뺀 1~500자다.
- 예약의 상태와 전이는 바뀌지 않는다(R2).

## 2. 조회만 하는 데이터

| 화면 | 읽는 것 |
|---|---|
| A-08, A-09 | `member`, `host`, `host_review`(입점 상태), `terms_consent`와 `terms_version`, `booking` |
| A-10, A-11 | `program`, `program_schedule`, `host`, `member`, `category`, `stored_image`, 활성 예약의 수 |
| A-12, A-13 | `booking`, `booking_history`, `program_schedule`, `program`, `host`, `member` |

- 내려받은 파일, 열기 비밀번호, 내려받기 사유는 저장하지 않는다(R8, R9).
- 인덱스는 더하지 않는다. 이름과 이메일은 일부 일치로 찾아 일반 인덱스가 쓰이지 않는다. 목록이 느려지면 그때 다시 본다.

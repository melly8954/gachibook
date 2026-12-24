# Data Model: 프로그램 탐색

007은 새 테이블을 만들지 않고 006, 005, 003의 데이터를 읽는다. 결정의 근거는 [research.md](research.md)에 있다.

## 1. 읽는 데이터

006의 이름은 병합 전 초안(2026-12-25)의 것이다. 006이 병합되면 맞춘다.

| 데이터 | 쓰는 열 | 쓰는 곳 |
|---|---|---|
| `program`(006) | `title`, `intro`, `category_id`, `host_member_id`, `price`, `level`, `type`, `duration_minutes`, `confirm_mode`, `inclusions`, `materials`, `road_address`, `detail_address` | 카드, 상세, 키워드, 필터 |
| | `region_code`, `sido`, `sigungu` | 지역 필터, 카드 |
| | `booking_close_hours` | 예약 마감 시각 |
| | `status`, `operator_hidden_reason`, `deleted_at` | 손님에게 보이는 조건(006 `GuestVisibility`) |
| | `first_published_at` | 최신순, `NOT_FOUND`와 `PROGRAM_UNAVAILABLE`의 구분 |
| `program_image`(006) | `position`, `image_id` | 대표 사진(0), 상세의 사진 순서 |
| `program_schedule`(006) | `capacity`, `first_start_at`, `cancelled_at` | 시작 전·신청 가능한 일정, 정렬 |
| `schedule_session`(006) | `session_no`, `start_at` | 상세의 회차 날짜 |
| `host`(005) | `activity_name`, `intro`, `profile_image_id` | 상세의 호스트, 키워드. 연락처와 사업자 정보는 읽지 않는다 |
| `category`(003) | `name`, `icon`, `hidden` | 카드, 상세, 보이는 조건 |
| `price_range`(003) | `lower_bound`(포함), `upper_bound`(미포함) | 가격대 필터 |

`host`는 `host_member_id`와 `member_id`로 잇는다. 1차에는 `program`의 부분 검색용 인덱스를 두지 않는다(R3).

## 2. 올린 사진 `stored_image`에 더하는 열

| 열 | 타입 | 규칙 |
|---|---|---|
| `resized` | `boolean`, 기본 `false` | 크기를 줄인 JPG 두 장(800px, 1,600px)을 만들었는지([research.md](research.md) R8) |

- 줄인 파일의 위치는 `storage_key`에서 정해지므로 저장하지 않는다. 예: `images/program/<UUID>.png` → `images/program/<UUID>-800.jpg`
- 이미 있는 행은 `false`로 남고 원본 주소를 쓴다.
- 마이그레이션 번호는 구현할 때 develop의 다음 번호를 쓴다.

## 3. 저장하지 않고 계산하는 값

규칙은 [research.md](research.md) R1에 있다.

| 값 | 정하는 데이터 |
|---|---|
| 예약 마감 시각 | `first_start_at` − `booking_close_hours`시간. 006 R5와 같다 |
| 잔여석 | `capacity`. 008이 활성 예약 인원의 합을 뺀다 |
| 일정의 상태(`OPEN`, `SOLD_OUT`, `CLOSED`), 임박 표시 | 지금 시각, 예약 마감 시각, 잔여석 |

## 4. 기기에 저장하는 값

| 이름 | 곳 | 내용 |
|---|---|---|
| `gb_recent_searches` | 웹 `localStorage`, 앱 AsyncStorage | 최근 검색어 문자열 최대 10개, 최신순(R11) |

지도의 좌표는 어디에도 저장하지 않는다(R7).

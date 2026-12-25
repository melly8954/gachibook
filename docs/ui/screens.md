# 화면 목록

1차 전체 화면의 ID와 담당 spec이다. 화면 ID가 겹치지 않게 하는 목록이며, 화면마다의 근거 FR과 요구사항(표시 항목, 검색 조건, 정렬, 동작)은
담당 spec에 있다. 레이아웃과 디자인은 [ui-design.md](ui-design.md)에서 다룬다.

## 화면의 기준

화면은 자기 주소(웹 주소, 앱 화면, 알림·메일 링크의 도착 지점)를 갖는 단위다. 확인 창, 사유 입력 창처럼 화면 위에 잠깐 뜨는
대화상자는 화면으로 세지 않는다. 모든 화면은 [001 공통 기반](../../specs/001-common-foundation/spec.md)의 공통 화면 규칙을 따른다.

| 유형 | 쓰는 경우 |
|---|---|
| 목록 + 읽기 상세 | 업무 처리 데이터. 상세에서 승인·거절·비공개 같은 처리를 한다 |
| 목록 + 상세 겸 양식 | 단순한 콘텐츠·설정. 상세를 열면 바로 수정 양식이다 |
| 목록 + 읽기 상세 + 등록 양식 | 게시 후 고칠 수 없는 데이터 |
| 목록 안 편집·펼침 | 항목이 짧고 다른 곳에서 바로 연결될 일이 없는 것 |
| 단일 | 목록이 없는 화면 |

다른 곳(배너, 앱 푸시, 메일)에서 특정 항목으로 바로 연결되는 경우에는 상세 화면을 반드시 따로 둔다.

화면 ID의 앞 글자는 영역이다(C 손님, H 호스트 센터, A 관리자 콘솔, E 공통 오류).

- 추가: 그 영역의 마지막 번호 다음 번호를 붙이고, 이 목록과 담당 spec에 적는다. 예: C-18까지 있으면 C-19
- 삭제: 이 목록과 담당 spec에서 지운다. 없앤 화면의 번호는 새 화면에 다시 붙이지 않는다.
  예: C-12를 없앤 뒤 새로 만드는 화면은 C-12가 아니라 C-19

## 손님 웹·앱 (18개)

웹과 앱이 같은 화면을 가진다. C-14만 웹 전용이다.

| ID | 화면 | 유형 | 담당 spec |
|---|---|---|---|
| C-01 | 홈 | 단일 | [010](../../specs/010-home-content/spec.md) 손님 첫 화면·공지 |
| C-02 | 프로그램 목록·검색 | 목록 | [007](../../specs/007-program-search/spec.md) 프로그램 탐색 |
| C-03 | 프로그램 상세 | 읽기 상세 | [007](../../specs/007-program-search/spec.md) 프로그램 탐색 |
| C-04 | 예약 신청 | 양식 | [008](../../specs/008-booking/spec.md) 예약 |
| C-05 | 내 예약 목록 | 목록 | [008](../../specs/008-booking/spec.md) 예약 |
| C-06 | 내 예약 상세 | 읽기 상세 | [008](../../specs/008-booking/spec.md) 예약 |
| C-07 | 로그인 | 단일 | [004](../../specs/004-member-account/spec.md) 회원 계정 |
| C-08 | 회원가입 | 양식 | [004](../../specs/004-member-account/spec.md) 회원 계정 |
| C-09 | 비밀번호 재설정 요청 | 양식 | [004](../../specs/004-member-account/spec.md) 회원 계정 |
| C-10 | 새 비밀번호 설정 | 양식 | [004](../../specs/004-member-account/spec.md) 회원 계정 |
| C-11 | 내 정보 | 단일 | [004](../../specs/004-member-account/spec.md) 회원 계정 |
| C-12 | 공지 목록 | 목록 | [010](../../specs/010-home-content/spec.md) 손님 첫 화면·공지 |
| C-13 | 공지 상세 | 읽기 상세 | [010](../../specs/010-home-content/spec.md) 손님 첫 화면·공지 |
| C-14 | 입점 신청·상태 | 단일 | [005](../../specs/005-host-onboarding/spec.md) 호스트 입점·프로필 |
| C-15 | 약관 보기 | 단일 | [003](../../specs/003-reference-data/spec.md) 기준 데이터(카테고리·약관·가격 구간) |
| C-16 | 알림함 | 목록 | [009](../../specs/009-notification/spec.md) 알림 |
| C-17 | 설정 | 단일 | [004](../../specs/004-member-account/spec.md) 회원 계정 |
| C-18 | 회원 정보 수정 | 상세 겸 양식 | [004](../../specs/004-member-account/spec.md) 회원 계정 |

## 호스트 센터 (11개)

| ID | 화면 | 유형 | 담당 spec |
|---|---|---|---|
| H-01 | 로그인 | 단일 | [005](../../specs/005-host-onboarding/spec.md) 호스트 입점·프로필 |
| H-02 | 첫 화면 | 단일 | [005](../../specs/005-host-onboarding/spec.md) 호스트 입점·프로필 |
| H-03 | 프로그램 목록 | 목록 | [006](../../specs/006-program-schedule/spec.md) 프로그램·일정 |
| H-04 | 프로그램 상세·등록·수정 | 상세 겸 양식 | [006](../../specs/006-program-schedule/spec.md) 프로그램·일정 |
| H-05 | 일정 목록 | 목록 | [006](../../specs/006-program-schedule/spec.md) 프로그램·일정 |
| H-06 | 일정 등록·수정 | 양식 | [006](../../specs/006-program-schedule/spec.md) 프로그램·일정 |
| H-07 | 예약 목록 | 목록 | [008](../../specs/008-booking/spec.md) 예약 |
| H-08 | 예약 상세 | 읽기 상세 | [008](../../specs/008-booking/spec.md) 예약 |
| H-09 | 호스트 프로필 | 상세 겸 양식 | [005](../../specs/005-host-onboarding/spec.md) 호스트 입점·프로필 |
| H-10 | 공지 | 목록 안 펼침 | [010](../../specs/010-home-content/spec.md) 손님 첫 화면·공지 |
| H-11 | 알림함 | 목록 | [009](../../specs/009-notification/spec.md) 알림 |

## 관리자 콘솔 (26개)

역할에 따라 보이는 메뉴가 다르다(002 운영자 계정·권한).

| ID | 화면 | 유형 | 담당 spec |
|---|---|---|---|
| A-01 | 로그인 | 단일 | [002](../../specs/002-operator-account/spec.md) 운영자 계정·권한 |
| A-02 | 대시보드 | 단일 | [011](../../specs/011-operations/spec.md) 운영 관리 |
| A-03 | 내 계정 | 상세 겸 양식 | [002](../../specs/002-operator-account/spec.md) 운영자 계정·권한 |
| A-04 | 입점 신청 목록 | 목록 | [005](../../specs/005-host-onboarding/spec.md) 호스트 입점·프로필 |
| A-05 | 입점 신청 상세 | 읽기 상세 | [005](../../specs/005-host-onboarding/spec.md) 호스트 입점·프로필 |
| A-06 | 호스트 목록 | 목록 | [005](../../specs/005-host-onboarding/spec.md) 호스트 입점·프로필 |
| A-07 | 호스트 상세 | 읽기 상세 | [005](../../specs/005-host-onboarding/spec.md) 호스트 입점·프로필 |
| A-08 | 회원 목록 | 목록 | [011](../../specs/011-operations/spec.md) 운영 관리 |
| A-09 | 회원 상세 | 읽기 상세 | [011](../../specs/011-operations/spec.md) 운영 관리 |
| A-10 | 프로그램 목록 | 목록 | [011](../../specs/011-operations/spec.md) 운영 관리 |
| A-11 | 프로그램 상세 | 읽기 상세 | [011](../../specs/011-operations/spec.md) 운영 관리 |
| A-12 | 예약 목록 | 목록 | [011](../../specs/011-operations/spec.md) 운영 관리 |
| A-13 | 예약 상세 | 읽기 상세 | [011](../../specs/011-operations/spec.md) 운영 관리 |
| A-14 | 카테고리 관리 | 목록 안 편집 | [003](../../specs/003-reference-data/spec.md) 기준 데이터(카테고리·약관·가격 구간) |
| A-15 | 배너 목록 | 목록 | [010](../../specs/010-home-content/spec.md) 손님 첫 화면·공지 |
| A-16 | 배너 상세·등록·수정 | 상세 겸 양식 | [010](../../specs/010-home-content/spec.md) 손님 첫 화면·공지 |
| A-17 | 추천 프로그램 관리 | 목록 안 편집 | [010](../../specs/010-home-content/spec.md) 손님 첫 화면·공지 |
| A-18 | 공지 목록 | 목록 | [010](../../specs/010-home-content/spec.md) 손님 첫 화면·공지 |
| A-19 | 공지 상세·등록·수정 | 상세 겸 양식 | [010](../../specs/010-home-content/spec.md) 손님 첫 화면·공지 |
| A-20 | 약관 버전 목록 | 목록 | [003](../../specs/003-reference-data/spec.md) 기준 데이터(카테고리·약관·가격 구간) |
| A-21 | 약관 버전 상세 | 읽기 상세 | [003](../../specs/003-reference-data/spec.md) 기준 데이터(카테고리·약관·가격 구간) |
| A-22 | 약관 새 버전 등록 | 양식 | [003](../../specs/003-reference-data/spec.md) 기준 데이터(카테고리·약관·가격 구간) |
| A-23 | 운영자 계정 목록 | 목록 | [002](../../specs/002-operator-account/spec.md) 운영자 계정·권한 |
| A-24 | 운영자 계정 상세·등록·수정 | 상세 겸 양식 | [002](../../specs/002-operator-account/spec.md) 운영자 계정·권한 |
| A-25 | 가격 구간 관리 | 목록 안 편집 | [003](../../specs/003-reference-data/spec.md) 기준 데이터(카테고리·약관·가격 구간) |
| A-26 | 운영 기록 | 목록 안 편집·펼침 | [012](../../specs/012-audit-log/spec.md) 운영 기록 |

## 공통 오류 화면 (3개)

자기 주소 없이, 요청한 주소에서 대신 보이는 화면이다. 레이아웃에서 가리키기 위해 ID를 둔다.

| ID | 화면 | 유형 | 담당 spec |
|---|---|---|---|
| E-01 | 찾을 수 없음 | 단일 | [001](../../specs/001-common-foundation/spec.md) 공통 기반 |
| E-02 | 권한 없음 | 단일 | [001](../../specs/001-common-foundation/spec.md) 공통 기반 |
| E-03 | 일시 오류 | 단일 | [001](../../specs/001-common-foundation/spec.md) 공통 기반 |

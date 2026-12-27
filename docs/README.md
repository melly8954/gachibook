# 문서 인덱스

프로젝트 기준 문서의 목록과 범위다. 작업에 필요한 문서만 골라 읽는다.

| 분류 | 문서 | 범위 |
|---|---|---|
| 화면 설계(UI) | [ui/](ui/README.md) | 1차 전체 화면 목록(`screens.md`), 디자인 규칙(`ui-design.md`), 화면 시안(`mockups/`) |
| 기술 | [tech-stack.md](tech-stack.md) | 기술 선택: 전체 구성, 저장소 구조, 버전, DB, 로그인 방식, 예약 작업, 테스트 도구, 외부 연동 (모든 plan이 따름) |
| 용어·범위 | [glossary.md](glossary.md) | 여러 spec이 함께 쓰는 용어(프로그램, 일정, 회차) |
| 용어·범위 | [roadmap.md](roadmap.md) | 1차 이후 차수별 후보 (1차 범위는 기능 spec이 원천) |
| 협업 | [git-convention.md](git-convention.md) | 커밋 메시지 형식, 브랜치 역할·이름·병합 방식, 워크트리, 마이그레이션 번호, PR 제목·본문 규칙 |
| 협업 | [git-checks.md](git-checks.md) | git 규칙과 코드를 확인하는 훅과 PR 검사: 켜는 방법, 검사 항목, e2e 판단 기준, 코드 검사 job, 걸렸을 때 해결 방법, 진척도 보기 |

## 기능 spec (1차)

구현 진척도는 `pnpm progress`로 본다. 자세한 내용은 [git-checks.md](git-checks.md) 7장에 있다.

번호는 spec을 구분하는 이름이며, 만드는 순서는 plan에서 정한다. 다른 spec이 있어야 적용되는 규칙은 각 spec의
Assumptions "다른 spec과의 관계"에 적었다.
각 spec의 FR 번호는 FR-001부터 매기며, 다른 spec의 요구사항은 `008 FR-006`처럼 spec 번호를 붙여 가리킨다.

| spec | 범위 |
|---|---|
| [001-common-foundation](../specs/001-common-foundation/spec.md) | 공통 기반: 역할과 권한 확인, 웹·앱·관리 화면 채널, 공통 화면 규칙, 오류 화면, 화면 모드 |
| [002-operator-account](../specs/002-operator-account/spec.md) | 운영자 계정·권한: 운영자 로그인, 역할별 메뉴, 운영자 계정 관리 |
| [003-reference-data](../specs/003-reference-data/spec.md) | 기준 데이터(카테고리·약관·가격 구간): 카테고리, 약관·개인정보처리방침, 가격 구간 |
| [004-member-account](../specs/004-member-account/spec.md) | 회원 계정: 회원 가입·로그인, 비밀번호 재설정, 내 정보, 탈퇴 |
| [005-host-onboarding](../specs/005-host-onboarding/spec.md) | 호스트 입점·프로필: 입점 신청·심사, 호스트 활동 정지, 호스트 프로필·활동명 변경, 호스트 센터 입구 |
| [006-program-schedule](../specs/006-program-schedule/spec.md) | 프로그램·일정: 프로그램·일정 등록과 관리, 가격, 삭제·복제 |
| [007-program-search](../specs/007-program-search/spec.md) | 프로그램 탐색: 프로그램 검색·필터, 프로그램 상세, 프로그램 카드 |
| [008-booking](../specs/008-booking/spec.md) | 예약: 예약 신청·확정·거절·취소·완료·노쇼, 인원 줄이기, 예약 상태(원천), 예약 목록 |
| [009-notification](../specs/009-notification/spec.md) | 알림: 알림함, 앱 푸시, 브라우저 알림, 알림 설정, 호스트의 일정 안내 |
| [010-home-content](../specs/010-home-content/spec.md) | 손님 첫 화면·공지: 손님 첫 화면, 배너, 추천 프로그램, 공지 |
| [011-operations](../specs/011-operations/spec.md) | 운영 관리: 관리자 콘솔 대시보드, 전체 호스트·프로그램·예약 조회, 운영자 비공개, 회원 조회, 개인정보 가림, 목록 내려받기 |
| [012-audit-log](../specs/012-audit-log/spec.md) | 운영 기록: 운영자 작업 기록, 개인정보 접근 기록(호스트의 예약자 조회 포함), 파기 기록, 최고 관리자용 조회 화면 |

## 관련 문서 (docs/ 밖)

| 문서 | 범위 |
|---|---|
| [constitution.md](../.specify/memory/constitution.md) | 개발 원칙의 원천 (Spec Kit) |
| [CLAUDE.md](../CLAUDE.md) | 저장소 진입 문서, 주석 규칙의 원천 |

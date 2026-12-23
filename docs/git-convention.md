# Git 규칙 (커밋·브랜치·PR)

이 저장소의 커밋, 브랜치, PR 규칙의 원천 문서다. 다른 문서는 이 내용을 복제하지 않고 이 문서를 참조한다.
규칙을 자동으로 확인하는 훅과 PR 검사는 [git-checks.md](git-checks.md)에 있다. 규칙을 바꾸면 `scripts/`의 검사도 함께 고친다.

## 커밋 규칙

### 1. 형식: `<type>(<scope>): <요약>`

- type
  - `feat`: 기능
  - `fix`: 버그
  - `refactor`: 동작 변화 없는 구조 개선
  - `test`: 테스트
  - `docs`: 문서
  - `chore`: 설정·의존성 등
  - `build`: 빌드
  - `ci`: CI 설정
- scope: `api`, `web`, `mobile`, `spec`, `docs` 중 하나. 여러 곳이면 생략한다.
- 요약: 한국어 명사형으로 끝낸다(추가, 수정, 삭제, 변경, 개선, 분리 등).
  `<type>(<scope>): `를 뺀 요약만 50자 이내, 끝에 마침표 없음.
  - 좋은 예: `feat(api): 예약 정원 초과 검사 추가`
  - 나쁜 예: `feat(api): 예약 정원 초과 검사를 추가했다` / `추가함` / `추가합니다`

### 2. 본문 (필요할 때)

- 요약과 한 줄 띄우고, 무엇을 했는지보다 왜 했는지를 쓴다.
- Spec Kit 작업이면 마지막 줄에 근거를 남긴다. 예: `Refs: specs/008-booking T012`

### 3. 단위

- 커밋 하나에 논리적인 변경 하나만 담는다.
- 작업 브랜치에서는 테스트를 먼저 쓴 실패 상태의 `test` 커밋을 허용한다(constitution 원칙 IV).
  develop에 병합하는 시점에는 e2e를 뺀 모든 테스트가 통과해야 한다.

### 4. 금지

- 비밀 정보(`.env`, 키, 토큰)와 빌드 산출물은 커밋하지 않는다.
- constitution 개정 커밋에는 상단 Sync Impact Report 주석을 지운 뒤 커밋한다.

### 5. Claude 작업

- Claude는 사용자가 요청할 때만 커밋하고, push는 별도로 요청받았을 때만 한다.

## 브랜치 규칙

### 1. 브랜치 역할

- `main` (운영): 운영에 배포되는 코드만 둔다. 직접 커밋하지 않는다.
- `develop` (개발 브랜치, 통합 겸 검증): 작업이 모이고 검증되는 곳이다.
  직접 커밋하지 않으며, 항상 빌드·테스트가 통과하는 상태를 유지한다.
- 작업 브랜치 (`feat/*`, `fix/*` 등): 작업마다 새로 만들고, develop에 병합한 뒤 삭제한다.
  실제 코드 커밋은 여기서 한다.

### 2. 작업 브랜치 이름: `<type>/<설명>`

- develop에서 분기한다.
- 영문 소문자, 숫자, 하이픈만 사용한다. 예: `fix/booking-capacity-check`
- Spec Kit 기능은 문서 작업과 구현 작업을 브랜치로 나눈다.
  - spec 문서(specify → clarify → plan → tasks): `docs/<spec 번호>-<이름>`
    예: `specs/008-booking` → `docs/008-booking`
  - 구현: `tasks.md`의 단위(사용자 시나리오 단계)마다 `<type>/<spec 번호>-<단위>`
    예: `feat/008-customer-booking`, `feat/008-cancel-complete`
  - 구현 브랜치는 해당 spec 문서가 develop에 병합된 뒤에 만든다.
- type: 커밋 type과 같은 목록을 쓴다.

### 3. 검증과 운영 반영

- develop에서 검증(e2e를 포함한 전체 테스트 통과, 핵심 사용자 흐름 확인)을 마친 뒤 main에 병합한다.
- 병합 시점: 하나의 단계(예: 1차)가 끝났을 때, 또는 기능 몇 개를 묶어 검증을 마쳤을 때.
- main에 병합할 때 버전 태그를 단다. 예: `v0.1.0`
- 운영 서버가 생기기 전까지 main 병합은 "검증을 마친 릴리스 지점"을 기록하는 의미로 쓴다.
  운영 서버가 생기면 main 병합이 곧 운영 배포다.
- 운영 중 급한 수정도 `fix/*` → develop → main 순서를 따른다.

### 4. 병합 방식

- 작업 브랜치 → develop: squash 병합 (작업 하나 = develop 커밋 하나)
- develop → main: 일반 병합(merge commit). squash하지 않는다.
- 원격 연결 후에는 PR로 병합하고, 연결 전에는 로컬에서 병합한다.
- 병합 전에 대상 브랜치를 기준으로 최신화하고 전체 테스트를 통과시킨다.
  develop에 병합할 때 e2e는 필수가 아니며, 필요한지는 PR마다 판단한다([git-checks.md](git-checks.md) "e2e 판단").

### 5. 최초 설정

- 저장소 최초 설정 커밋은 main에 직접 하고, 바로 develop을 분기한다.

## PR 규칙

- 제목은 커밋 제목과 같은 형식을 따른다. squash 병합하면 PR 제목과 본문이 develop 커밋이 되기 때문이다.
- 본문은 [PR 템플릿](../.github/pull_request_template.md)을 따른다. 웹이 아닌 방법으로 PR을 만들 때도 같다.
- 커밋에 적은 `Refs`는 squash하면 남지 않으므로, PR 본문의 "관련 작업"에도 적는다.
- develop → main PR은 제목과 본문 형식을 따르지 않아도 된다.

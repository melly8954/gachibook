# Git 검사 (훅과 PR 검사)

[git-convention.md](git-convention.md)의 규칙을 자동으로 확인하는 훅과 PR 검사, PR에서 도는 코드 검사를 설명한다.
규칙 자체는 git-convention이, PR 본문 항목은 [PR 템플릿](../.github/pull_request_template.md)이 원천이다.

## 1. 처음 한 번: 훅 켜기

저장소를 새로 받으면 gitleaks를 설치하고 훅을 켠다. 켜지 않으면 훅은 경고 없이 동작하지 않는다.
`pnpm install`을 하면 루트 `package.json`의 `prepare`가 훅을 켜므로, `git config` 명령은 서버만 작업할 때처럼 `pnpm install`을 하지 않는 경우에만 실행한다.

```powershell
winget install Gitleaks.Gitleaks
```

Mac:

```bash
brew install gitleaks
```

```shell
git config core.hooksPath .githooks
```

- 켜졌는지는 `git config core.hooksPath`로 확인한다. `.githooks`가 나오면 켜진 것이다.
- 같은 저장소의 워크트리는 설정을 함께 쓰므로 다시 켜지 않는다. 단, `.githooks/`가 없는 옛 브랜치에서는 동작하지 않으므로 develop을 병합한다.

git은 원래 `.git/hooks/`의 훅을 실행한다. 이 저장소가 `.githooks/`를 쓰는 이유는 다음과 같다.

| | `.git/hooks/` (기본) | `.githooks/` (이 저장소) |
|---|---|---|
| 커밋과 공유 | 안 됨. 받은 폴더에만 남는다 | 됨. 변경 기록도 남는다 |
| 켜는 방법 | 파일만 있으면 동작한다 | 받은 저장소마다 `pnpm install`이나 위 명령을 한 번 실행한다 |

## 2. 검사 구성

훅은 실수를 일찍 잡고, develop·main으로 가는 PR 검사는 훅을 켜지 않았거나 `--no-verify`로 건너뛴 것까지 다시 확인한다.

| 스크립트 (`scripts/`) | 훅 | PR 검사 job | 확인하는 것 |
|---|---|---|---|
| `check-secret.sh` | `pre-commit` | `check-secret` | 비밀 정보 (gitleaks), `.env` 파일 |
| `check-commit.sh` | `commit-msg` | `check-commit` | 커밋 제목 형식, 제목과 본문 사이 빈 줄 |
| `check-branch.sh` | `pre-push` | `check-branch` | 브랜치 이름. 훅은 main·develop 직접 push도 막는다 |
| `check-pr.sh` | 없음 | `check-pr` | 병합 방향, PR 제목과 본문 |
| `check-migration.sh` | 없음 | `check-migration` | 마이그레이션 번호(develop의 마지막 번호부터 1씩 이어지는지), 병합된 마이그레이션의 변경 |

- 여러 스크립트가 함께 쓰는 type·scope 목록과 제목 형식은 `scripts/git-rules.sh`에 있다.
- PR 검사는 `.github/workflows/git-checks.yml`이 develop·main으로 가는 PR에서 실행한다. 제목이나 본문만 고쳐도 다시 실행한다.
- gitleaks는 형식이 알려진 키 위주로 찾는다. 단순한 비밀번호나 PDF 같은 바이너리 안의 값은 놓칠 수 있다.
- develop → main PR은 병합 방향과 비밀 정보만 확인한다.
- job 이름은 보호 규칙의 필수 검사 이름으로 쓴다. 바꾸려면 보호 규칙도 함께 바꾼다.

## 3. 막는 것, 알리는 것, 사람이 보는 것

| 구분 | 기준 | 항목 |
|---|---|---|
| 실패 | 기계로 판정할 수 있고, 어기면 되돌리기 어렵거나 기록이 어긋난다 | 비밀 정보, 커밋·PR 제목 형식, 브랜치 이름, 병합 방향, PR 본문 필수 항목, e2e 판단, 마이그레이션 번호와 병합된 파일의 변경 |
| 경고 | 기계로 판정할 수 있지만 예외가 있다 | 제목의 spec 번호 앞에 `spec`이 없음, spec 번호가 있는 브랜치인데 관련 작업이 "없음", develop에 해당 spec의 `tasks.md`가 없음, constitution에 Sync Impact Report 주석이 남음, PR 본문에 안내문이 남음 |
| 사람 | 뜻을 읽어야 한다 | 요약이 명사형인지, 커밋 하나에 변경 하나인지, 본문이 충실한지, e2e 판단이 맞는지 |

## 4. e2e 판단

e2e는 느려서 develop PR마다 실행하지 않는다. 대신 PR마다 필요한지 판단해 "확인 내용"에 이유와 함께 적는다.
애매하면 필요로 본다.

| 필요 | 불필요 |
|---|---|
| 로그인, 권한, 예약, 취소 같은 핵심 흐름 변경 | 문서, 주석, 문구만 수정 |
| 서버와 웹이 주고받는 API 형식 변경 | 화면에 영향이 없는 내부 정리 |
| 화면 이동이나 공통 레이아웃 변경 | 서버 테스트로 충분히 확인되는 계산 규칙 |
| 주요 라이브러리 버전 변경 | 앱만 변경(e2e는 웹만 확인한다) |

- 적는 예
  - `e2e: 불필요 — 문서만 수정`
  - `e2e: 필요 — 예약 취소 흐름 변경. GitHub에서 실행 통과(<실행 링크>)`
  - `e2e: 필요 — 로그인 흐름 추가. 테스트 없음, 화면에서 직접 확인`
- 필요하다고 판단해도 실행할지는 작업자가 정한다. 검사는 판단과 이유가 적혀 있는지만 본다.
- 실행은 PR을 올린 뒤 GitHub에서 한다. develop PR에서는 자동으로 돌지 않으므로 직접 실행한다(5장). 여러 작업이 PC를 함께 쓰면 느려져 시간 초과로 실패하고,
  Safari 계열(webkit)은 PC에 없을 수 있기 때문이다. PC에서는 새로 쓴 테스트를 확인하거나 실패 원인을 찾을 때만 돌린다.
- 실행한 결과는 그 커밋의 PR 검사 목록에 `e2e (직접 실행)`으로 보인다. 커밋을 더 올리면 목록에서 사라지므로, 실행한 뒤 코드가 바뀌었으면
  다시 실행할지 판단한다. 결과는 실행 링크와 함께 PR 본문에 적는다.
- Claude는 PR을 만들면 판단을 본문에 적고, 필요하면 사용자에게 묻지 않고 바로 실행한다. 병합하기 전에는 그 뒤의 변경까지 보고 다시 판단하며,
  필요한 e2e가 통과하지 않았으면 병합하지 않고 알린다.

## 5. 코드 검사

`.github/workflows/ci.yml`이 develop·main으로 가는 PR에서 lint, 테스트, 빌드를 실행한다. 웹 전체 e2e는 `.github/workflows/e2e.yml`이 따로 맡는다.

| job | 확인하는 것 | develop PR에서 실행하는 경우 |
|---|---|---|
| `server` | 테스트(내장 PostgreSQL 포함), 빌드 | `server/` 변경 |
| `web` | 웹과 공통 패키지의 lint, 타입 검사, 테스트, 웹 빌드 | `web/`, `packages/`, 루트 설정 변경 |
| `mobile` | lint, 타입 검사, 테스트, 앱 번들 생성 | `mobile/`, `packages/`, 루트 설정 변경 |
| `api-types` | `pnpm gen:api` 결과가 커밋된 파일과 같은지 | `server/`, `packages/api-types/`, 루트 설정 변경 |
| `e2e` (`e2e.yml`) | 웹 전체 e2e | 실행하지 않음. 필요하면 직접 실행 |

- 전체 테스트, 전체 lint, 빌드는 PC에서 돌리지 않는다. PR을 올리면 e2e를 뺀 위 job이 자동으로 실행하므로 그 결과로 확인한다.
  같은 검사를 두 번 하게 되고, 여러 작업이 PC를 함께 쓰면 느려지기 때문이다.
- PC에서는 지금 고치는 부분의 테스트만 골라 돌린다. 구현 전에 실패를 확인하는 것(constitution 원칙 IV)도 이렇게 한다.
  PR 검사가 실패하면 실패한 테스트만 PC에서 다시 돌린다.
- 바뀐 파일로 job을 고르는 기준은 `scripts/changed-jobs.sh`에 있다. 목록에 없는 파일이 바뀌면 전부 실행하므로, 새 폴더를 만들면 여기에 추가한다.
  표에 없는 예외로, `scripts/`의 `.mjs`와 루트 ESLint 설정은 `web`이 확인하고, `ci.yml`과 이 스크립트를 바꾸면 전부 실행한다.
- `changes`는 실행할 job을 고르는 준비 job이다.
- develop → main PR에서는 다섯 job을 모두 실행한다.
- `e2e`를 직접 실행하려면 GitHub의 Actions → e2e → Run workflow에서 브랜치를 고른다. 명령으로는 `gh workflow run e2e.yml --ref <브랜치>`다.
  그 브랜치에 `e2e.yml`이 없으면 develop을 먼저 합친다. 직접 실행한 결과는 확인용이며, main PR의 필수 검사를 대신하지 않는다.
- `web/e2e/`에 테스트가 없으면 `e2e`는 "테스트 없음"을 표시하고 통과한다.
- 병합한 뒤에는 다시 실행하지 않는다. 보호 규칙이 develop 최신화를 요구해 병합 전에 같은 내용을 이미 검사했기 때문이다.
- 앱 화면의 실제 동작은 확인하지 않는다. Android 실기기로 확인한다(constitution "개발 환경 제약").

## 6. 걸렸을 때

| 상황 | 해결 방법 |
|---|---|
| 커밋 제목 형식 오류 | 메시지를 고쳐 다시 커밋한다. 이미 만든 마지막 커밋은 `git commit --amend`, 그보다 앞의 커밋은 `git rebase -i`로 고친다 |
| 비밀 정보 발견, push 전 | 값을 `.env`로 옮기고 커밋에서 뺀다. 이미 커밋했다면 그 커밋을 고쳐 기록에서도 없앤다 |
| 비밀 정보 발견, push 후 | **키를 먼저 폐기하고 새로 발급한다.** 공개 저장소라 커밋을 지워도 노출된 것으로 본다. 그다음 그 커밋을 고쳐야 PR 검사를 통과한다 |
| 비밀 정보가 아닌데 걸림 | 커밋 전이면 그 줄 끝에 `gitleaks:allow` 주석을 단다. 이미 커밋했다면 PR 검사가 옛 커밋도 보므로 그 커밋 자체를 고친다. 고칠 수 없는 커밋은 검사 결과의 Fingerprint를 `.gitleaksignore`에 적는다 |
| 브랜치 이름 오류 | `git branch -m <새 이름>`으로 바꾼 뒤 `git push -u origin HEAD`로 올린다. 이미 PR이 있으면 새 브랜치로 다시 만든다 |
| PR 제목·본문 오류 | GitHub에서 고치면 자동으로 다시 검사한다. 본문에 `<!--`나 줄 첫머리의 `## `를 예시로 쓰면 항목을 잘못 읽을 수 있다 |
| 마이그레이션 번호 오류 | develop을 합친 뒤 `pnpm migration:renumber`를 실행한다. 이 브랜치에서 새로 만든 파일만 develop의 마지막 번호 다음으로 바꾼다. 결과를 커밋한다 |
| 번호를 바꾼 뒤 개발 PC의 서버가 뜨지 않음 | 옛 번호가 개발 DB에 적용된 것이다. 저장소 루트에서 `docker compose down -v`와 `docker compose up -d`로 새로 만든다. **모든 워크트리가 함께 쓰는 개발 DB의 데이터가 모두 지워진다** |
| 병합된 마이그레이션을 고침 | 그 파일을 develop의 내용으로 되돌리고, 고칠 내용은 새 마이그레이션으로 만든다 |
| `api-types` 실패 | `pnpm gen:api`를 실행하고 바뀐 `packages/api-types/` 파일을 커밋한다 |
| `server` 실패 | 실행 화면 아래의 `server-test-report`를 받아 어느 테스트가 왜 실패했는지 본다 |
| 병합한 PR 되돌리기 | GitHub의 Revert 버튼은 브랜치 이름과 제목이 규칙에 맞지 않아 막힌다. `fix/<설명>` 브랜치에서 `git revert`한 뒤 PR을 만든다 |

`--no-verify`로 훅을 건너뛸 수 있지만 PR에서 같은 검사를 다시 받는다.

## 7. 진척도 보기

`scripts/progress.mjs`가 각 spec의 `tasks.md`에서 끝난 작업(`[X]`)을 센다. 따로 기록하는 값은 없다.

| 보는 곳 | 언제 |
|---|---|
| 터미널 | `pnpm progress`를 실행할 때 |
| Claude와의 대화 | Claude가 `tasks.md`의 체크 표시를 바꾼 커밋을 만들 때마다 |

- 진행 중인 spec만 Phase까지 펼치고, 끝났거나 시작하지 않은 spec은 진행률만 한 줄로 보인다.
- 지금 폴더에 있는 `tasks.md`를 세므로, 병합하지 않은 작업은 그 작업의 워크트리에서 실행해야 보인다.
- 작업 개수로 센 값이라 남은 시간의 비율과는 다를 수 있다.
- Claude는 위 커밋을 만든 뒤 스크립트를 실행해 출력을 문장으로 풀지 않고 코드 블록에 그대로 붙인다. 그 아래에 방금 끝난 단계와
  직접 보는 명령(`pnpm progress`)을 한 줄로 적는다.

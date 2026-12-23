#!/usr/bin/env bash
# gitleaks로 비밀 정보 검사
#   훅: check-secret.sh                       커밋하려고 stage한 내용
#   CI: check-secret.sh --range <시작>..<끝>  범위 안의 모든 커밋
set -uo pipefail

if ! command -v gitleaks >/dev/null 2>&1; then
  echo "✗ gitleaks가 설치되어 있지 않아 비밀 정보를 검사할 수 없음" >&2
  echo "    Windows: winget install Gitleaks.Gitleaks" >&2
  echo "    Mac:     brew install gitleaks" >&2
  echo "    설치한 뒤 터미널을 새로 열고 다시 시도" >&2
  exit 1
fi

# gitleaks는 단순한 비밀번호를 놓치므로 .env 파일은 이름으로 막는다. 값이 빈 .env.example만 허용한다.
env_files() { grep -E '(^|/)\.env(\.[^/]+)?$' | grep -vE '(^|/)\.env\.example$' | sort -u; }

# --redact: 공개된 CI 로그에 비밀 값이 그대로 남는 것 방지
if [[ "${1:-}" == "--range" ]]; then
  range="${2:?검사할 범위가 필요함}"
  # gitleaks는 범위가 잘못되어도 0개를 검사하고 통과하므로 먼저 확인
  git rev-list "$range" >/dev/null || exit 1
  found="$(git log --diff-merges=remerge --diff-filter=ACMR --name-only --format= "$range" | env_files)"
  # remerge: 기본값은 병합 커밋을 건너뛰므로 충돌을 풀며 넣은 내용도 검사
  gitleaks git --no-banner --redact --verbose --log-opts="--diff-merges=remerge $range" .
else
  found="$(git diff --cached --diff-filter=ACMR --name-only | env_files)"
  gitleaks git --no-banner --redact --verbose --staged .
fi
status=$?

if [[ -n "$found" ]]; then
  echo "✗ .env 파일은 커밋할 수 없음: ${found//$'\n'/, }" >&2
  status=1
fi

if (( status != 0 )); then
  echo "✗ 비밀 정보 검사 실패. 해결 방법: docs/git-checks.md" >&2
  exit 1
fi
echo "✓ 비밀 정보 없음"

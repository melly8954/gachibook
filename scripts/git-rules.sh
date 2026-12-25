#!/usr/bin/env bash
# 검사 스크립트가 함께 쓰는 규칙과 함수. 직접 실행하지 않고 source로 읽는다.
# 규칙의 원천은 docs/git-convention.md이며, 문서를 먼저 고친 뒤 여기를 맞춘다.

TYPES='feat|fix|refactor|test|docs|chore|build|ci'
SCOPES='api|web|mobile|spec|docs'
SUMMARY_MAX=50

errors=0

error() {
  errors=$((errors + 1))
  echo "✗ $*" >&2
  if [[ -n "${GITHUB_ACTIONS:-}" ]]; then echo "::error::$*"; fi
}

warn() {
  echo "! $* (경고)" >&2
  if [[ -n "${GITHUB_ACTIONS:-}" ]]; then echo "::warning::$*"; fi
}

pass() { echo "✓ $*"; }

# 로케일마다 한글 길이가 다르게 나오는 것을 피하려고 UTF-8 이어지는 바이트를 빼고 센다
count_chars() { printf '%s' "$1" | LC_ALL=C tr -d '\200-\277' | wc -c | tr -d ' '; }

# 커밋 제목과 PR 제목의 공통 형식 검사
check_title() {
  local label="$1" title="$2" summary length
  local before=$errors

  if ! [[ "$title" =~ ^($TYPES)(\(($SCOPES)\))?:\ ([^[:space:]].*)$ ]]; then
    error "$label 형식이 '<type>(<scope>): <요약>'이 아님: $title"
    echo "    type: ${TYPES//|/, }" >&2
    echo "    scope(생략 가능): ${SCOPES//|/, }" >&2
    echo "    예: feat(api): 예약 취소 추가" >&2
    return
  fi

  summary="${BASH_REMATCH[4]}"
  length="$(count_chars "$summary")"
  if (( length > SUMMARY_MAX )); then
    error "$label 요약이 ${SUMMARY_MAX}자를 넘음(${length}자): $title"
  fi
  if [[ "$summary" == *. ]]; then
    error "$label 끝에 마침표가 있음: $title"
  fi
  # '404 화면 추가' 같은 제목과 구분하려고 0으로 시작하는 번호만 확인
  if [[ "$summary" =~ ^0[0-9]{2}[[:space:]] ]]; then
    warn "$label의 spec 번호 앞에 'spec'이 없음. 예: spec $summary"
  fi
  if (( errors == before )); then pass "$label: $title"; fi
}

finish() {
  if (( errors > 0 )); then
    echo "규칙: docs/git-convention.md, 해결 방법: docs/git-checks.md" >&2
    exit 1
  fi
  exit 0
}

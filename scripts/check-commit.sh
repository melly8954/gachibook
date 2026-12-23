#!/usr/bin/env bash
# 커밋 메시지 형식 검사
#   훅: check-commit.sh <메시지 파일>
#   CI: check-commit.sh --range <시작>..<끝>
set -uo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/git-rules.sh"

check_message() {
  local subject second
  subject="$(sed -n 1p <<<"$1")"
  second="$(sed -n 2p <<<"$1")"

  # git이 만드는 제목과 rebase로 합쳐질 임시 커밋은 형식 대상이 아님
  if [[ "$subject" =~ ^(Merge\ (branch|remote-tracking\ branch|tag|commit)\ |Revert\ \"|Reapply\ \"|fixup!\ |squash!\ |amend!\ ) ]]; then
    pass "형식 검사 제외: $subject"
    return
  fi
  check_title "커밋 제목" "$subject"
  if [[ -n "$second" ]]; then
    error "제목과 본문 사이에 빈 줄이 없음: $subject"
  fi
}

if [[ "${1:-}" == "--range" ]]; then
  range="${2:?검사할 범위가 필요함}"
  commits="$(git rev-list --no-merges --reverse "$range")" || exit 1
  for commit in $commits; do
    check_message "$(git log -1 --format=%B "$commit")"
  done
else
  file="${1:?메시지 파일이 필요함}"
  # git commit -v의 diff와 안내 주석은 메시지가 아니다. 앞쪽 빈 줄은 git이 지운다.
  message="$(sed -e '/^# -* >8 -*$/,$d' -e '/^#/d' "$file" | sed '/[^[:space:]]/,$!d')"
  # 빈 메시지는 git이 직접 취소함
  [[ -z "$message" ]] && exit 0
  check_message "$message"
fi
finish

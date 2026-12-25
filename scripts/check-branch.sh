#!/usr/bin/env bash
# 브랜치 이름과 보호 브랜치 직접 push 검사
#   훅: check-branch.sh < <git이 넘기는 push 목록>
#   CI: check-branch.sh --name <브랜치>
set -uo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/git-rules.sh"

check_name() {
  # 로케일에 따라 [a-z]에 대문자가 섞이는 것 방지
  local LC_ALL=C
  if [[ "$1" =~ ^($TYPES)/(0[0-9]{2}-.+)$ ]]; then
    # fix/404-page 같은 이름을 막지 않도록 0으로 시작하는 번호만 확인
    error "브랜치 이름의 spec 번호 앞에 'spec-'이 없음: $1"
    echo "    예: ${BASH_REMATCH[1]}/spec-${BASH_REMATCH[2]}" >&2
  elif [[ "$1" =~ ^($TYPES)/[a-z0-9]+(-[a-z0-9]+)*$ ]]; then
    pass "브랜치 이름: $1"
  else
    error "브랜치 이름이 '<type>/<설명>'이 아님: $1"
    echo "    type: ${TYPES//|/, }" >&2
    echo "    설명: 영문 소문자, 숫자, 하이픈. 예: feat/spec-008-cancel" >&2
  fi
}

if [[ "${1:-}" == "--name" ]]; then
  check_name "${2:?브랜치 이름이 필요함}"
else
  while read -r _ local_sha remote_ref _; do
    [[ "$remote_ref" == refs/heads/* ]] || continue
    branch="${remote_ref#refs/heads/}"
    if [[ "$branch" == main || "$branch" == develop ]]; then
      error "$branch 브랜치에 직접 push할 수 없음. 작업 브랜치를 올리고 PR로 병합"
    elif ! [[ "$local_sha" =~ ^0+$ ]]; then
      # 해시가 0이면 원격 브랜치 삭제라 이름을 보지 않음
      check_name "$branch"
    fi
  done
fi
finish

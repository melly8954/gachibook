#!/usr/bin/env bash
# DB 마이그레이션 번호와 병합된 파일의 변경 검사. 규칙: docs/git-convention.md "마이그레이션 규칙"
#   CI: check-migration.sh --base <대상 브랜치의 커밋>
# 빈 DB로 도는 서버 테스트는 낮은 번호가 늦게 들어온 것과 병합된 파일을 고친 것을 잡지 못한다.
set -uo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/git-rules.sh"

DIR=server/src/main/resources/db/migration
FIX='develop을 합친 뒤 pnpm migration:renumber를 실행하고 커밋'

[[ "${1:-}" == "--base" ]] || { echo "사용법: check-migration.sh --base <커밋>" >&2; exit 1; }
base="${2:?비교할 커밋이 필요함}"
cd "$(git rev-parse --show-toplevel)" || exit 1

# git이 실패하면 빈 목록이 되어 통과하므로 결과를 먼저 받아 확인
fork="$(git merge-base "$base" HEAD)" || { error "비교할 커밋을 찾을 수 없음: $base"; finish; }
base_files="$(git -c core.quotepath=false ls-tree -r --name-only "$base" -- "$DIR")" || { error "마이그레이션 목록을 읽을 수 없음"; finish; }
changes="$(git -c core.quotepath=false diff --name-status --no-renames "$fork" HEAD -- "$DIR")" || { error "바뀐 파일을 읽을 수 없음"; finish; }

version_of() { [[ "${1##*/}" =~ ^V([1-9][0-9]*)__[A-Za-z0-9_]+\.sql$ ]] && echo "${BASH_REMATCH[1]}"; }

max=0
while IFS= read -r file; do
  version="$(version_of "$file")" || continue
  if (( version > max )); then max=$version; fi
done <<< "$base_files"

count=0
declare -A owner=()
while IFS=$'\t' read -r status file; do
  name="${file##*/}"
  # R__ 파일은 번호가 없고 내용이 바뀌면 Flyway가 다시 적용하므로 대상이 아님
  [[ -n "$file" && "$name" != R__* ]] || continue
  if [[ "$status" != A ]]; then
    error "병합된 마이그레이션을 고치거나 지우거나 이름을 바꿀 수 없음: $name"
    echo "    파일을 되돌리고, 고칠 내용은 새 마이그레이션으로 추가" >&2
  elif ! version="$(version_of "$file")"; then
    error "마이그레이션 이름이 'V<번호>__<영문 설명>.sql'이 아님: $name"
  elif (( version <= max )); then
    error "마이그레이션 번호가 대상 브랜치의 마지막 번호(V$max)보다 크지 않음: $name"
    echo "    $FIX" >&2
  elif [[ -n "${owner[$version]:-}" ]]; then
    error "마이그레이션 번호가 겹침: ${owner[$version]}, $name"
    echo "    한쪽 번호를 바꿈" >&2
  else
    owner[$version]="$name"
    count=$((count + 1))
  fi
done <<< "$changes"

# 새 번호는 대상 브랜치의 마지막 번호 다음부터 빈틈없이 이어져야 함
for (( next = max + 1; next <= max + count; next++ )); do
  if (( errors == 0 )) && [[ -z "${owner[$next]:-}" ]]; then
    error "마이그레이션 번호를 건너뜀: 대상 브랜치의 마지막 번호가 V$max인데 V$next 파일이 없음"
    echo "    $FIX" >&2
  fi
done

if (( errors == 0 )); then pass "마이그레이션: 새 파일 ${count}개, 대상 브랜치의 마지막 번호 V$max"; fi
finish

#!/usr/bin/env bash
# PR의 병합 방향, 제목, 본문 검사. GitHub Actions에서 실행한다.
#   환경 변수: PR_TITLE, PR_BODY, HEAD_REF, HEAD_REPO, BASE_REF, HEAD_SHA, GITHUB_REPOSITORY
# 본문 항목의 기준은 .github/pull_request_template.md이며, 필수 항목을 바꾸면 여기도 함께 고친다.
set -uo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/git-rules.sh"

: "${PR_TITLE:?}" "${HEAD_REF:?}" "${HEAD_REPO:?}" "${BASE_REF:?}" "${HEAD_SHA:?}" "${GITHUB_REPOSITORY:?}"
base="origin/$BASE_REF"
constitution='.specify/memory/constitution.md'

# 병합 방향
if [[ "$BASE_REF" == main ]]; then
  # 포크에도 develop이라는 브랜치가 있을 수 있어 저장소까지 확인
  if [[ "$HEAD_REF" == develop && "$HEAD_REPO" == "$GITHUB_REPOSITORY" ]]; then
    pass "병합 방향: develop → main"
  else
    error "main에는 이 저장소의 develop만 병합할 수 있음: $HEAD_REPO:$HEAD_REF → main"
  fi
  # squash하지 않는 릴리스 PR은 제목과 본문이 커밋이 되지 않아 검사하지 않음
  finish
fi
if [[ "$HEAD_REF" == main || "$HEAD_REF" == develop ]]; then
  error "develop에는 작업 브랜치만 병합할 수 있음: $HEAD_REF → $BASE_REF"
else
  pass "병합 방향: $HEAD_REF → $BASE_REF"
fi

check_title "PR 제목" "$PR_TITLE"

# 템플릿 안내문의 예시를 실제 내용으로 착각하지 않도록 HTML 주석을 뺀 본문
raw_body="$(printf '%s' "${PR_BODY:-}" | tr -d '\r')"
body="$(awk '
  {
    line = $0; out = ""
    while (length(line) > 0) {
      if (inside) {
        i = index(line, "-->")
        if (i == 0) break
        line = substr(line, i + 3); inside = 0
      } else {
        i = index(line, "<!--")
        if (i == 0) { out = out line; break }
        out = out substr(line, 1, i - 1); line = substr(line, i + 4); inside = 1
      }
    }
    print out
  }' <<<"$raw_body")"

if [[ "$raw_body" == *'<!--'* ]]; then
  warn "본문에 안내문(<!-- -->)이 남아 있음. 병합하면 develop 커밋에도 들어가므로 삭제"
fi

section() {
  awk -v heading="## $1" '
    { trimmed = $0; sub(/[ \t]+$/, "", trimmed) }
    trimmed == heading { found = 1; next }
    /^## / { found = 0 }
    found' <<<"$body"
}

has_heading() { grep -qE "^## $1[[:space:]]*$" <<<"$body"; }

e2e_line='^[[:space:]]*([-*] +)?e2e:'

for name in '변경 내용' '확인 내용' '관련 작업'; do
  if ! has_heading "$name"; then
    error "본문에 '## $name' 항목이 없음"
  # e2e 판단은 따로 검사하므로 그 줄만으로는 채운 것으로 보지 않음
  elif [[ -z "$(section "$name" | grep -vE "$e2e_line" | tr -d '[:space:]*-')" ]]; then
    error "본문의 '$name'이 비어 있음"
  else
    pass "본문: $name"
  fi
done

if grep -qE "$e2e_line"' *(필요|불필요) *(—|–|-) *[^[:space:]]' <<<"$(section '확인 내용')"; then
  pass "e2e 필요 여부 판단"
else
  error "'확인 내용'에 e2e 판단과 이유가 없음. 예: 'e2e: 불필요 — 문서만 수정'"
fi

related="$(section '관련 작업')"
spec_number=''
if [[ "$HEAD_REF" =~ ^[a-z]+/spec-([0-9]{3})- ]]; then spec_number="${BASH_REMATCH[1]}"; fi

if grep -qE 'Refs: +specs/[0-9]{3}-[a-z0-9-]+' <<<"$related"; then
  pass "관련 작업의 Refs"
elif grep -qE '^[[:space:]]*([-*] +)?없음' <<<"$related"; then
  if [[ -n "$spec_number" ]]; then
    warn "spec 번호($spec_number)가 있는 브랜치인데 관련 작업이 '없음'"
  fi
elif [[ -n "$(tr -d '[:space:]' <<<"$related")" ]]; then
  error "'관련 작업'에 'Refs: specs/<번호>-<이름>' 또는 '없음'이 필요함"
fi

if [[ -n "$spec_number" && "$HEAD_REF" != docs/* ]] &&
  ! grep -qE "^specs/$spec_number-[^/]+/tasks\.md$" <<<"$(git ls-tree -r --name-only "$base" -- specs/)"; then
  warn "$BASE_REF 브랜치에 specs/$spec_number-*/tasks.md가 없음. 구현 전에 spec 문서를 먼저 병합"
fi

if ! git diff --quiet "$base...$HEAD_SHA" -- "$constitution" &&
  grep -q 'Sync Impact Report' <<<"$(git show "$HEAD_SHA:$constitution" 2>/dev/null)"; then
  warn "constitution에 Sync Impact Report 주석이 남아 있음"
fi

finish

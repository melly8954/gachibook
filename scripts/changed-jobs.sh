#!/usr/bin/env bash
# 바뀐 파일로 ci.yml에서 실행할 job을 고른다. 설명: docs/git-checks.md
# 사용법: git diff --name-only --no-renames <기준> <대상> | bash scripts/changed-jobs.sh
# 출력: job마다 '<이름>=true|false' 한 줄
set -euo pipefail

server=false web=false mobile=false api_types=false

while IFS= read -r file || [ -n "$file" ]; do
  case "$file" in
    '') ;;
    server/*) server=true api_types=true ;;
    web/*) web=true ;;
    mobile/*) mobile=true ;;
    packages/api-types/*) web=true mobile=true api_types=true ;;
    packages/*) web=true mobile=true ;;
    scripts/gen-api.mjs) web=true api_types=true ;;
    # 공통 패키지와 scripts의 lint는 web job이 맡음
    scripts/*.mjs | eslint.config.mjs) web=true ;;
    package.json | pnpm-lock.yaml | pnpm-workspace.yaml | tsconfig.base.json)
      web=true mobile=true api_types=true ;;
    # CI 자체를 바꾸면 전체 실행
    scripts/changed-jobs.sh | .github/workflows/ci.yml)
      server=true web=true mobile=true api_types=true ;;
    # 코드 동작과 무관한 파일
    docs/* | specs/* | .claude/* | .specify/* | .githooks/* | .github/* | scripts/*.sh) ;;
    CLAUDE.md | README.md | .editorconfig | .gitignore | .env.example | compose.yaml) ;;
    # 목록에 없는 파일은 영향을 알 수 없어 전체 실행
    *) server=true web=true mobile=true api_types=true ;;
  esac
done

echo "server=$server"
echo "web=$web"
echo "mobile=$mobile"
echo "api_types=$api_types"

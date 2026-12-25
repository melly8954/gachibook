// 이 브랜치에서 새로 만든 마이그레이션을 develop의 마지막 번호 다음으로 바꾼다. 규칙: docs/git-convention.md
import { execFileSync } from 'node:child_process';
import { existsSync, readdirSync, renameSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('..', import.meta.url));
const dir = 'server/src/main/resources/db/migration';
const git = (...args) => execFileSync('git', args, { cwd: root, encoding: 'utf8' });

function parse(name) {
  const match = name.match(/^V([1-9]\d*)__(.+\.sql)$/);
  return match && { name, version: Number(match[1]), rest: match[2] };
}

// 옛 develop을 기준으로 번호를 정하면 다시 겹치므로 먼저 받아 옴
git('fetch', '--quiet', 'origin', 'develop');
const merged = git('ls-tree', '--name-only', 'origin/develop', `${dir}/`)
  .split('\n')
  .filter(Boolean)
  .map((path) => path.slice(dir.length + 1));
const last = Math.max(0, ...merged.map((name) => parse(name)?.version ?? 0));

// 커밋하지 않은 파일도 포함
const mine = readdirSync(`${root}/${dir}`)
  .filter((name) => !merged.includes(name))
  .map(parse)
  .filter(Boolean)
  .sort((a, b) => a.version - b.version || a.name.localeCompare(b.name));

const renames = mine
  .map((file, index) => ({ from: file.name, to: `V${last + 1 + index}__${file.rest}` }))
  .filter(({ from, to }) => from !== to);

console.log(`develop의 마지막 번호: V${last}`);
if (renames.length === 0) {
  console.log(mine.length === 0 ? '새로 만든 마이그레이션이 없음' : '바꿀 번호가 없음');
} else {
  // 설명이 같은 파일끼리 이름이 부딪치지 않게 임시 이름을 거침
  const sources = renames.map(({ from }) => from);
  const blocked = renames.find(({ to }) => existsSync(`${root}/${dir}/${to}`) && !sources.includes(to));
  if (blocked) throw new Error(`이미 있는 파일이라 바꿀 수 없음: ${blocked.to}`);
  for (const { from } of renames) renameSync(`${root}/${dir}/${from}`, `${root}/${dir}/${from}.tmp`);
  for (const { from, to } of renames) {
    renameSync(`${root}/${dir}/${from}.tmp`, `${root}/${dir}/${to}`);
    console.log(`${from} → ${to}`);
  }
  console.log('바꾸기 전 파일을 개발 DB에 적용했으면 그 DB를 새로 만들어야 서버가 뜬다. 데이터가 지워진다.');
}

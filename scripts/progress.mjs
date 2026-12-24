// spec별 진척도 보기. tasks.md의 체크 표시를 센다. 설명: docs/git-checks.md
import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const specsDir = fileURLToPath(new URL('../specs', import.meta.url));

function readPhases(file) {
  const phases = [];
  let phase = null;
  for (const line of readFileSync(file, 'utf8').split(/\r?\n/)) {
    const heading = line.match(/^## (.+)$/);
    if (heading) {
      const title = heading[1].match(/^Phase (\d+): (.+)$/);
      phase = title && { number: title[1], name: shortName(title[2]), total: 0, left: [] };
      if (phase) phases.push(phase);
      continue;
    }
    const task = line.match(/^- \[([ xX])\] (T\d+)/);
    if (!task) continue;
    // 세지 못한 작업이 있으면 진척도가 틀리므로 조용히 넘기지 않음
    if (!phase) throw new Error(`${file}: Phase 밖에 있는 작업 ${task[2]}`);
    phase.total += 1;
    if (task[1] === ' ') phase.left.push(task[2]);
  }
  return phases.filter((p) => p.total > 0);
}

// 'User Story 1 · 단위 A — 서버 권한 (Priority: P1) 🎯 MVP' → '단위 A — 서버 권한'
function shortName(title) {
  return title.replace(/\s*\(Priority:.*$/, '').replace(/^User Story \d+ · /, '');
}

function status(phase, isNext) {
  if (phase.left.length === 0) return '완료';
  if (phase.left.length === phase.total) return isNext ? '다음' : '';
  const shown = phase.left.slice(0, 5).join(', ');
  return `남음: ${shown}${phase.left.length > 5 ? ` 외 ${phase.left.length - 5}개` : ''}`;
}

const withoutTasks = [];
for (const spec of readdirSync(specsDir).sort()) {
  const file = `${specsDir}/${spec}/tasks.md`;
  if (!existsSync(file)) {
    withoutTasks.push(spec.slice(0, 3));
    continue;
  }
  const phases = readPhases(file);
  const total = phases.reduce((sum, p) => sum + p.total, 0);
  const done = total - phases.reduce((sum, p) => sum + p.left.length, 0);
  // 내림이라 하나라도 남으면 100%가 되지 않음
  const percent = total === 0 ? 0 : Math.floor((done / total) * 100);
  console.log(`${spec}: ${done}/${total} (${percent}%)${total > 0 && done === total ? ' 완료' : ''}`);

  // 끝났거나 시작하지 않은 spec은 한 줄로 두고 진행 중인 spec만 펼침
  if (done === 0 || done === total) continue;
  const next = phases.find((p) => p.left.length === p.total);
  for (const p of phases) {
    const count = `${p.total - p.left.length}/${p.total}`;
    const state = status(p, p === next);
    console.log(`  Phase ${p.number}  ${count.padStart(5)}  ${p.name}${state && `  [${state}]`}`);
  }
}
if (withoutTasks.length > 0) console.log(`tasks.md 없음: ${withoutTasks.join(', ')}`);

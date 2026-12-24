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

// 내림이라 하나라도 남으면 100%가 되지 않음
function gauge(done, total) {
  const percent = total === 0 ? 0 : Math.floor((done / total) * 100);
  const filled = Math.floor(percent / 10);
  const bar = '█'.repeat(filled) + '░'.repeat(10 - filled);
  return `${bar}  ${`${percent}%`.padStart(4)}  ${`${done}/${total}`.padStart(7)}`;
}

// 시작한 Phase에 남은 작업만 표시. 시작하지 않은 Phase는 전부 남은 것이라 적지 않음
function leftTasks(phase) {
  if (phase.left.length === 0 || phase.left.length === phase.total) return '';
  const shown = phase.left.slice(0, 5).join(', ');
  return `  [남음: ${shown}${phase.left.length > 5 ? ` 외 ${phase.left.length - 5}개` : ''}]`;
}

const specs = readdirSync(specsDir).sort();
const width = Math.max(...specs.map((spec) => spec.length));
const withoutTasks = [];
for (const spec of specs) {
  const file = `${specsDir}/${spec}/tasks.md`;
  if (!existsSync(file)) {
    withoutTasks.push(spec.slice(0, 3));
    continue;
  }
  const phases = readPhases(file);
  const total = phases.reduce((sum, p) => sum + p.total, 0);
  const done = total - phases.reduce((sum, p) => sum + p.left.length, 0);
  console.log(`${spec.padEnd(width)}  ${gauge(done, total)}`);

  // 끝났거나 시작하지 않은 spec은 한 줄로 두고 진행 중인 spec만 펼침
  if (done === 0 || done === total) continue;
  for (const p of phases) {
    const label = `  Phase ${p.number}`.padEnd(width);
    console.log(`${label}  ${gauge(p.total - p.left.length, p.total)}  ${p.name}${leftTasks(p)}`);
  }
}
if (withoutTasks.length > 0) console.log(`tasks.md 없음: ${withoutTasks.join(', ')}`);

// Claude가 PC에서 전체 테스트, 전체 lint, 빌드를 실행하는 것을 막는 PreToolUse 훅.
// 규칙의 원천은 docs/git-checks.md "코드 검사"다. 사람이 터미널에서 직접 실행하는 명령에는 걸리지 않는다.
import { readFileSync } from 'node:fs';

const REASON = [
  '전체 테스트, 전체 lint, 빌드는 PC에서 돌리지 않는다. PR을 올리면 GitHub 검사가 실행하므로 그 결과로 확인한다(docs/git-checks.md "코드 검사").',
  '지금 고치는 부분은 골라서 실행한다. 예: ./gradlew test --tests "*BookingServiceTest", pnpm --filter web test <파일>, pnpm --filter web exec eslint <파일>',
  '사용자가 이 실행을 직접 요청한 경우에만 명령 앞에 표시를 붙여 다시 실행한다. Bash는 PC_TEST_OK=1, PowerShell은 $env:PC_TEST_OK=1; 이다.',
  '작업 목록의 완료 조건이나 스스로의 판단은 사용자의 요청이 아니다. 요청이 없었다면 표시를 붙이지 말고 PR 검사로 넘긴다.',
].join('\n');

const ALLOW_MARK = /(^|[\s;&|(])(\$env:)?PC_TEST_OK\s*=\s*['"]?1\b/;

const GRADLE_FULL = new Set(['build', 'check', 'assemble', 'buildNeeded', 'buildDependents']);
const GRADLE_VALUE_FLAGS = new Set(['--tests', '-p', '--project-dir', '-x', '--exclude-task', '-b', '-c', '-g', '-I', '--console', '--max-workers']);
const PNPM_VALUE_FLAGS = new Set(['--filter', '-F', '--dir', '-C', '--prefix', '--workspace']);
const RUNNERS = new Set(['vitest', 'jest', 'eslint', 'next', 'expo', 'playwright']);
const RUNNER_VALUE_FLAGS = new Set([
  '--project', '--reporter', '--config', '-c', '--root', '--outputFile', '--max-warnings', '--maxWorkers',
  '--workers', '--platform', '--output-dir', '--format', '-f', '--testTimeout', '--pool', '--retries',
]);
// 값이나 뒤따르는 인자로 실행 범위를 좁히는 옵션
const NARROWING = /^(-t|-g|--grep|--testNamePattern|--testPathPatterns?|--findRelatedTests|--changed|--onlyChanged|-o|--last-failed|--lastFailed)(=|$)/;

/** 셸 명령을 단순 명령들로 나눈다. 따옴표 안의 글자는 명령으로 보지 않는다. */
function split(source) {
  // heredoc과 PowerShell here-string은 파일이나 메시지의 내용이다
  const text = source
    .replace(/\\\r?\n|`\r?\n/g, ' ')
    .replace(/<<-?\s*(['"]?)(\w+)\1([^\n]*)\n[\s\S]*?\n[ \t]*\2(?=\s|$)/g, ' $3\n')
    .replace(/@(['"])\r?\n[\s\S]*?\r?\n\1@/g, " '' ");
  const commands = [];
  let words = [];
  let word = null;
  const endWord = () => {
    if (word !== null) words.push(word);
    word = null;
  };
  const endCommand = () => {
    endWord();
    if (words.length > 0) commands.push(words);
    words = [];
  };
  for (let i = 0; i < text.length; i += 1) {
    const char = text[i];
    if (char === "'" || char === '"') {
      let end = i + 1;
      while (end < text.length && text[end] !== char) end += char === '"' && text[end] === '\\' ? 2 : 1;
      word = (word ?? '') + text.slice(i + 1, end);
      i = end;
    } else if (/[\n;|&(){}]/.test(char)) {
      // '2>&1'의 &는 명령 구분이 아님
      if (char === '&' && text[i - 1] === '>') word = (word ?? '') + char;
      else endCommand();
    } else if (/\s/.test(char)) {
      endWord();
    } else if (char === '#' && word === null) {
      while (i + 1 < text.length && text[i + 1] !== '\n') i += 1;
    } else {
      word = (word ?? '') + char;
    }
  }
  endCommand();
  return commands;
}

const baseName = (path) => path.split(/[\\/]/).pop().replace(/\.(bat|cmd|exe|ps1|js|mjs)$/i, '');

/** 옵션과 그 값, 출력 저장 위치를 뺀 인자 */
function positionals(args, valueFlags) {
  const rest = [];
  for (let i = 0; i < args.length; i += 1) {
    if (valueFlags.has(args[i]) || /^\d*>>?$/.test(args[i])) i += 1;
    else if (!args[i].startsWith('-') && !/^\d*>/.test(args[i])) rest.push(args[i]);
  }
  return rest;
}

function isFullGradle(args) {
  const tasks = positionals(args, GRADLE_VALUE_FLAGS).map((task) => task.split(':').pop());
  if (tasks.some((task) => GRADLE_FULL.has(task))) return true;
  if (!tasks.includes('test')) return false;
  const patterns = args.flatMap((arg, i) => {
    if (arg === '--tests') return [args[i + 1] ?? '*'];
    return arg.startsWith('--tests=') ? [arg.slice('--tests='.length)] : [];
  });
  return patterns.length === 0 || patterns.some((pattern) => /^[*.]*$/.test(pattern));
}

/** 실행할 파일이나 테스트를 고르지 않은 인자인지 */
function isUnscoped(args) {
  if (args.some((arg) => NARROWING.test(arg))) return false;
  return positionals(args, RUNNER_VALUE_FLAGS).every((arg) => /^(\.|\.\/|\*|\*\*|\*\*\/\*|src\/?)$/.test(arg));
}

function isFullRunner(name, args) {
  if (args.some((arg) => /^(--help|-h|--version|-v)$/.test(arg))) return false;
  if (name === 'next') return args[0] === 'build';
  if (name === 'expo') return args[0] === 'export';
  if (name === 'playwright') return args[0] === 'test' && isUnscoped(args.slice(1));
  if (name === 'vitest' && /^(related|list|init)$/.test(args[0] ?? '')) return false;
  const rest = name === 'vitest' && /^(run|watch|dev)$/.test(args[0] ?? '') ? args.slice(1) : args;
  return isUnscoped(rest);
}

function isFullPackageManager(args) {
  let i = 0;
  while (i < args.length && args[i].startsWith('-')) i += PNPM_VALUE_FLAGS.has(args[i]) ? 2 : 1;
  if (/^(run|run-script|exec|dlx|x)$/.test(args[i] ?? '')) i += 1;
  while (i < args.length && args[i].startsWith('-')) i += PNPM_VALUE_FLAGS.has(args[i]) ? 2 : 1;
  const script = args[i];
  const rest = args.slice(i + 1).filter((arg) => arg !== '--');
  if (script === undefined) return false;
  if (RUNNERS.has(script)) return isFullRunner(script, rest);
  if (script === 'build' || script === 'lint:packages') return true;
  // 뒤에 파일을 적어도 lint 스크립트의 '.'이 남아 전체를 검사함
  if (script === 'lint') return true;
  return /^(test|t|e2e)$/.test(script) && isUnscoped(rest);
}

function isFullRun(words) {
  let i = 0;
  while (i < words.length && (/^\w+=/.test(words[i]) || /^(time|nohup|command|exec|env|call|then|do|else|if|!)$/.test(words[i]))) i += 1;
  if (words[i] === 'timeout') {
    i += 1;
    while (i < words.length && (words[i].startsWith('-') || /^\d+[smh]?$/.test(words[i]))) i += 1;
  }
  if (words[i] === undefined) return false;
  const name = baseName(words[i]);
  const args = words.slice(i + 1);
  if (/^(bash|sh|cmd|powershell|pwsh)$/i.test(name)) {
    const at = args.findIndex((arg) => /^(-\w*c|\/c|-command)$/i.test(arg));
    return at >= 0 && split(args.slice(at + 1).join(' ')).some(isFullRun);
  }
  if (/^gradlew?$/.test(name)) return isFullGradle(args);
  if (/^(pnpm|npm|yarn|npx|corepack)$/.test(name)) return isFullPackageManager(name === 'corepack' ? args.slice(1) : args);
  return RUNNERS.has(name) && isFullRunner(name, args);
}

let command;
try {
  command = JSON.parse(readFileSync(0, 'utf8')).tool_input?.command;
} catch {
  // 입력을 읽지 못했다고 다른 명령까지 막지 않음
  process.exit(0);
}

if (typeof command === 'string' && !ALLOW_MARK.test(command) && split(command).some(isFullRun)) {
  console.log(
    JSON.stringify({
      hookSpecificOutput: { hookEventName: 'PreToolUse', permissionDecision: 'deny', permissionDecisionReason: REASON },
    }),
  );
}

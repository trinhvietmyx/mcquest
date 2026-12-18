import crypto from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { existsSync, readdirSync, readFileSync, statSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const defaultRoot = resolve(fileURLToPath(new URL('..', import.meta.url)));

function parseArgs(argv) {
  const opts = {
    root: defaultRoot,
    withPaper: false,
    skipGradle: false,
    strictFingerprint: false,
    expectedFingerprint: null,
    requireManual: false,
    json: false
  };
  for (let i = 0; i < argv.length; i++) {
    const arg = argv[i];
    if (arg === '--root' && argv[i + 1]) opts.root = resolve(argv[++i]);
    else if (arg === '--with-paper') opts.withPaper = true;
    else if (arg === '--skip-gradle') opts.skipGradle = true;
    else if (arg === '--strict-fingerprint') opts.strictFingerprint = true;
    else if (arg === '--expected-fingerprint' && argv[i + 1]) opts.expectedFingerprint = argv[++i];
    else if (arg === '--require-manual') opts.requireManual = true;
    else if (arg === '--json') opts.json = true;
  }
  return opts;
}

export function computeRepoFingerprint(rootDir) {
  const hash = crypto.createHash('sha256');
  const skipDirs = new Set(['.git', '.gradle', 'build', '.cache', 'tmp', 'node_modules', 'logs']);
  const includeExts = new Set(['.java', '.kt', '.kts', '.yml', '.yaml', '.sql', '.mjs', '.json', '.md']);

  function walk(current) {
    const entries = readdirSync(current, { withFileTypes: true }).sort((a, b) => a.name.localeCompare(b.name));
    for (const entry of entries) {
      if (skipDirs.has(entry.name)) continue;
      const fullPath = join(current, entry.name);
      const rel = fullPath.slice(rootDir.length + 1).replace(/\\/g, '/');
      if (entry.isDirectory()) {
        walk(fullPath);
      } else if (entry.isFile()) {
        // Exclude volatile PROGRESS/reports from input fingerprint
        if (rel === 'planning/PROGRESS.md' || rel.endsWith('.log')) continue;
        const dot = entry.name.lastIndexOf('.');
        const ext = dot >= 0 ? entry.name.slice(dot).toLowerCase() : '';
        if (!includeExts.has(ext) && entry.name !== 'gradlew' && entry.name !== 'gradlew.bat') continue;
        hash.update(rel);
        hash.update('\0');
        hash.update(readFileSync(fullPath));
        hash.update('\0');
      }
    }
  }
  walk(rootDir);
  return hash.digest('hex');
}

export function sha256File(filePath) {
  if (!existsSync(filePath)) return null;
  return crypto.createHash('sha256').update(readFileSync(filePath)).digest('hex');
}

function checkInternalLinks(rootDir, mdFiles, errors) {
  const linkRegex = /\[[^\]]+\]\(([^)#]+)(?:#[^)]*)?\)/g;
  for (const relPath of mdFiles) {
    const absPath = join(rootDir, relPath);
    if (!existsSync(absPath)) continue;
    const text = readFileSync(absPath, 'utf8');
    let match;
    while ((match = linkRegex.exec(text)) !== null) {
      const target = match[1].trim();
      if (!target || target.startsWith('http://') || target.startsWith('https://') || target.startsWith('file://')) {
        continue;
      }
      const resolved = resolve(dirname(absPath), target);
      if (!existsSync(resolved)) {
        // Allow parent VIBE-CODING-Pro.md only when verified relative to workspace
        errors.push(`Broken internal link in ${relPath}: (${target})`);
      }
    }
  }
}

export function validateTraceability(rootDir, opts = {}) {
  const errors = [];
  const warnings = [];

  const reqPath = join(rootDir, 'docs', 'REQUIREMENTS.md');
  const todoPath = join(rootDir, 'planning', 'TODO.md');
  const testingPath = join(rootDir, 'docs', 'TESTING.md');
  const structurePath = join(rootDir, 'docs', 'STRUCTURE.md');

  for (const p of [reqPath, todoPath, testingPath, structurePath]) {
    if (!existsSync(p)) {
      errors.push(`Missing required document: ${p}`);
    }
  }
  if (errors.length > 0) {
    return { errors, warnings, manualPending: [], summary: {} };
  }

  const reqText = readFileSync(reqPath, 'utf8');
  const todoText = readFileSync(todoPath, 'utf8');
  const testingText = readFileSync(testingPath, 'utf8');

  // Parse YC-* / PC-* definitions from REQUIREMENTS.md
  const reqMap = new Map();
  for (const line of reqText.split(/\r?\n/)) {
    const m = /^- \*\*((?:YC|PC)-\d+)\s*\((Bắt buộc|Tùy chọn)\)/.exec(line.trim());
    if (m) {
      const id = m[1];
      if (reqMap.has(id)) {
        errors.push(`Duplicate requirement ID in REQUIREMENTS.md: ${id}`);
      } else {
        reqMap.set(id, { id, mandatory: m[2] === 'Bắt buộc' });
      }
    }
  }

  // Parse tasks from TODO.md
  const taskMap = new Map();
  let currentTask = null;
  for (const rawLine of todoText.split(/\r?\n/)) {
    const line = rawLine.trim();
    const tm = /^- \[( |x)\] (T\d{2}-\d{2})\s*·/.exec(line);
    if (tm) {
      const id = tm[2];
      if (taskMap.has(id)) {
        errors.push(`Duplicate task ID in TODO.md: ${id}`);
      }
      currentTask = {
        id,
        checked: tm[1] === 'x',
        reqs: [],
        tests: [],
        status: ''
      };
      taskMap.set(id, currentTask);
      continue;
    }
    if (currentTask) {
      if (line.startsWith('## ')) {
        currentTask = null;
        continue;
      }
      if (line.startsWith('- Yêu cầu liên quan')) {
        const ids = line.match(/(?:YC|PC)-\d+/g) ?? [];
        currentTask.reqs.push(...ids);
      } else if (line.startsWith('- Kiểm tra')) {
        const kts = line.match(/KT-\d+/g) ?? [];
        currentTask.tests.push(...kts);
      } else if (line.startsWith('- Trạng thái')) {
        currentTask.status = line.replace(/^- Trạng thái\s*—\s*/, '').trim();
      }
    }
  }

  // Parse KT-* rows from TESTING.md
  const testMap = new Map();
  for (const rawLine of testingText.split(/\r?\n/)) {
    const line = rawLine.trim();
    if (!line.startsWith('| KT-')) continue;
    const cells = line.split('|').slice(1, -1).map((c) => c.trim());
    if (cells.length < 8) {
      errors.push(`Malformed test table row in TESTING.md: ${line}`);
      continue;
    }
    const [ktId, refCol, kind, , , , status, evidence] = cells;
    if (testMap.has(ktId)) {
      errors.push(`Duplicate test ID in TESTING.md: ${ktId}`);
    }
    const refReqs = refCol.match(/(?:YC|PC)-\d+/g) ?? [];
    const refTasks = refCol.match(/T\d{2}-\d{2}/g) ?? [];
    testMap.set(ktId, {
      id: ktId,
      refReqs,
      refTasks,
      kind,
      status,
      evidence
    });
  }

  // Check task references
  const coveredReqsByTask = new Set();
  for (const task of taskMap.values()) {
    for (const r of task.reqs) {
      if (!reqMap.has(r)) {
        errors.push(`Task ${task.id} references unknown requirement ID: ${r}`);
      } else {
        coveredReqsByTask.add(r);
      }
    }
    for (const kt of task.tests) {
      if (!testMap.has(kt)) {
        errors.push(`Task ${task.id} references unknown test ID: ${kt}`);
      }
    }
    if (task.checked) {
      if (task.status !== 'Đạt') {
        errors.push(`Checked task ${task.id} must have status 'Đạt' (found '${task.status}')`);
      }
      if (task.tests.length === 0) {
        errors.push(`Checked task ${task.id} has no linked KT-* test`);
      }
      for (const kt of task.tests) {
        const testRow = testMap.get(kt);
        if (testRow && testRow.status !== 'Đạt') {
          errors.push(`Checked task ${task.id} links to non-passing test ${kt} (${testRow.status})`);
        }
        if (testRow && (!testRow.evidence || testRow.evidence === 'Chưa có')) {
          errors.push(`Checked task ${task.id} links to test ${kt} without evidence`);
        }
      }
    }
  }

  // Check test references and evidence
  const coveredReqsByTest = new Set();
  const manualPending = [];
  for (const testRow of testMap.values()) {
    for (const r of testRow.refReqs) {
      if (!reqMap.has(r)) {
        errors.push(`Test ${testRow.id} references unknown requirement ID: ${r}`);
      } else {
        coveredReqsByTest.add(r);
      }
    }
    for (const t of testRow.refTasks) {
      if (!taskMap.has(t)) {
        errors.push(`Test ${testRow.id} references unknown task ID: ${t}`);
      }
    }
    if (testRow.status === 'Đạt' && (!testRow.evidence || testRow.evidence === 'Chưa có')) {
      errors.push(`Passing test ${testRow.id} is missing evidence`);
    }
    if (testRow.status === 'Thất bại') {
      errors.push(`Test ${testRow.id} failed`);
    }
    if (/Thủ công/i.test(testRow.kind) && testRow.status !== 'Đạt' && !/Không áp dụng/i.test(testRow.status)) {
      manualPending.push(testRow.id);
    }
  }

  // Check mandatory requirements coverage
  for (const req of reqMap.values()) {
    if (!req.mandatory) continue;
    if (!coveredReqsByTask.has(req.id)) {
      errors.push(`Mandatory requirement ${req.id} is not covered by any task in TODO.md`);
    }
    if (!coveredReqsByTest.has(req.id)) {
      errors.push(`Mandatory requirement ${req.id} is not covered by any test in TESTING.md`);
    }
  }

  if (opts.requireManual && manualPending.length > 0) {
    errors.push(`Pending manual verification item(s): ${manualPending.join(', ')}`);
  }

  checkInternalLinks(
    rootDir,
    ['docs/PROJECT.md', 'docs/REQUIREMENTS.md', 'docs/ARCHITECTURE.md', 'docs/STRUCTURE.md', 'docs/TESTING.md', 'planning/ROADMAP.md', 'planning/TODO.md', 'planning/PROGRESS.md'],
    errors
  );

  if (opts.strictFingerprint) {
    const currentFp = computeRepoFingerprint(rootDir);
    if (!opts.expectedFingerprint || opts.expectedFingerprint !== currentFp) {
      errors.push(`Stale evidence fingerprint: expected=${opts.expectedFingerprint ?? 'none'} actual=${currentFp}`);
    }
  }

  return {
    errors,
    warnings,
    manualPending,
    summary: {
      requirements: reqMap.size,
      tasks: taskMap.size,
      tests: testMap.size
    }
  };
}

export function runVerify(opts) {
  const result = validateTraceability(opts.root, opts);
  const fingerprint = computeRepoFingerprint(opts.root);
  let gradleExit = 0;
  let paperExit = 0;

  if (result.errors.length === 0 && !opts.skipGradle) {
    try {
      const gradlew = process.platform === 'win32' ? 'gradlew.bat' : './gradlew';
      const env = { ...process.env, GRADLE_USER_HOME: process.env.GRADLE_USER_HOME || 'D:\\DataApp\\DevCache\\Gradle' };
      execFileSync(gradlew, ['test', 'jar', 'paperTestJar', '--no-daemon'], {
        cwd: opts.root,
        env,
        stdio: opts.json ? 'pipe' : 'inherit',
        shell: process.platform === 'win32'
      });
    } catch (err) {
      gradleExit = err.status || 1;
      result.errors.push(`Gradle verification failed with exit code ${gradleExit}`);
    }
  }

  if (result.errors.length === 0 && opts.withPaper) {
    try {
      execFileSync('node', [join(opts.root, 'scripts', 'paper-smoke.mjs')], {
        cwd: opts.root,
        stdio: opts.json ? 'pipe' : 'inherit'
      });
    } catch (err) {
      paperExit = err.status || 1;
      result.errors.push(`Paper smoke test failed with exit code ${paperExit}`);
    }
  }

  const buildGradlePath = join(opts.root, 'build.gradle.kts');
  let projectVersion = '0.1.0';
  if (existsSync(buildGradlePath)) {
    const vm = /^\s*version\s*=\s*"([^"]+)"/m.exec(readFileSync(buildGradlePath, 'utf8'));
    if (vm) projectVersion = vm[1];
  }
  const jarPath = join(opts.root, 'build', 'libs', `EcoQuest-${projectVersion}.jar`);
  const jarSha256 = sha256File(jarPath);
  const ok = result.errors.length === 0;

  const report = {
    ok,
    timestamp: new Date().toISOString(),
    fingerprint,
    jarSha256,
    summary: result.summary,
    manualPending: result.manualPending,
    warnings: result.warnings,
    errors: result.errors
  };

  if (opts.json) {
    console.log(JSON.stringify(report, null, 2));
  } else {
    console.log(`=== EcoQuest Verification Gate ===`);
    console.log(`Status       : ${ok ? 'PASS' : 'FAIL'}`);
    console.log(`Fingerprint  : ${fingerprint}`);
    console.log(`JAR SHA-256  : ${jarSha256 ?? 'not built'}`);
    console.log(`Coverage     : ${result.summary.requirements ?? 0} reqs, ${result.summary.tasks ?? 0} tasks, ${result.summary.tests ?? 0} tests`);
    if (result.manualPending.length > 0) {
      console.log(`Manual wait  : ${result.manualPending.join(', ')}`);
    }
    for (const e of result.errors) {
      console.error(`[ERROR] ${e}`);
    }
  }
  return ok ? 0 : 1;
}

if (process.argv[1] && resolve(process.argv[1]) === resolve(fileURLToPath(import.meta.url))) {
  const code = runVerify(parseArgs(process.argv.slice(2)));
  process.exit(code);
}

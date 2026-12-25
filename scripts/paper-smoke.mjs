import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { once } from 'node:events';
import { cpSync, existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { join, resolve } from 'node:path';
import { createInterface } from 'node:readline';
import { DatabaseSync } from 'node:sqlite';
import { setTimeout as delay } from 'node:timers/promises';
import { fileURLToPath } from 'node:url';

const projectRoot = resolve(fileURLToPath(new URL('..', import.meta.url)));
const serverDir = resolve(process.env.MCQUEST_TEST_SERVER ?? join(projectRoot, '.cache', 'paper-smoke', 'paper-1.21.11-test'));
const clientDir = resolve(process.env.MCQUEST_CLIENT_DIR ?? join(projectRoot, '.cache', 'paper-smoke', 'minecraft-client'));
const tmpDir = resolve(process.env.MCQUEST_TMP ?? join(projectRoot, '.cache', 'paper-smoke', 'tmp'));
const smokeLogPath = resolve(process.env.MCQUEST_SMOKE_LOG ?? join(projectRoot, '.cache', 'paper-smoke', 'paper-smoke-latest.log'));

mkdirSync(tmpDir, { recursive: true });
assert(existsSync(join(serverDir, 'paper-1.21.11-132.jar')), `Missing Paper jar in ${serverDir}`);
assert(existsSync(join(clientDir, 'package.json')), `Missing mineflayer client in ${clientDir}`);

const serverProps = readFileSync(join(serverDir, 'server.properties'), 'utf8');
assert.match(serverProps, /^server-ip=127\.0\.0\.1\r?$/m, 'Loopback IP required for test server');
const port = Number(/^server-port=(\d+)\r?$/m.exec(serverProps)?.[1] ?? '25575');

const require = createRequire(join(clientDir, 'package.json'));
const mineflayer = require('mineflayer');

const buildGradle = readFileSync(join(projectRoot, 'build.gradle.kts'), 'utf8');
const projectVersion = /^\s*version\s*=\s*"([^"]+)"/m.exec(buildGradle)?.[1] ?? '0.2.0';
const ecoJar = join(projectRoot, 'build', 'libs', `MCQuest-${projectVersion}.jar`);
const probeJar = join(projectRoot, 'build', 'libs', `MCQuest-PaperProbe-${projectVersion}.jar`);
assert(existsSync(ecoJar), `Missing ${ecoJar}`);
assert(existsSync(probeJar), `Missing ${probeJar}`);

const pluginsDir = join(serverDir, 'plugins');
const ecoDataDir = join(pluginsDir, 'MCQuest');
const dbPath = join(ecoDataDir, 'mcquest.db');

const allRunLogs = [];

function startPaper() {
  const child = spawn('java', [
    '-Dfile.encoding=UTF-8',
    '-Dstdout.encoding=UTF-8',
    '-Dstderr.encoding=UTF-8',
    `-Djava.io.tmpdir=${tmpDir}`,
    '-Dterminal.jline=false',
    '-Dterminal.ansi=false',
    '-Xms512M',
    '-Xmx2G',
    '-jar',
    'paper-1.21.11-132.jar',
    '--nogui'
  ], { cwd: serverDir, stdio: ['pipe', 'pipe', 'pipe'], windowsHide: true });

  const lines = [];
  const rl = createInterface({ input: child.stdout });
  rl.on('line', (line) => {
    lines.push(line);
    allRunLogs.push(line);
    if (/MCQuest|PROBE_|Done \(|ERROR|Exception/.test(line)) {
      console.log(line);
    }
  });
  child.stderr.on('data', (chunk) => {
    const s = chunk.toString();
    allRunLogs.push(s);
    process.stderr.write(s);
  });

  const exited = once(child, 'exit');

  function send(cmd) {
    child.stdin.write(`${cmd}\n`);
  }

  function waitFor(regex, fromIndex = 0, timeoutMs = 15000) {
    const existing = lines.slice(fromIndex).find((l) => regex.test(l));
    if (existing) return Promise.resolve(existing);
    return new Promise((resolvePromise, rejectPromise) => {
      const timer = setTimeout(() => {
        cleanup();
        rejectPromise(new Error(`Timeout waiting for ${regex}\nTail:\n${lines.slice(-20).join('\n')}`));
      }, timeoutMs);
      const onLine = (line) => {
        if (regex.test(line)) {
          cleanup();
          resolvePromise(line);
        }
      };
      const onExit = () => {
        cleanup();
        rejectPromise(new Error(`Server exited early waiting for ${regex}\nTail:\n${lines.slice(-20).join('\n')}`));
      };
      function cleanup() {
        clearTimeout(timer);
        rl.off('line', onLine);
        child.off('exit', onExit);
      }
      rl.on('line', onLine);
      child.once('exit', onExit);
    });
  }

  async function stop() {
    if (child.exitCode !== null || child.signalCode !== null) return;
    send('stop');
    const timer = setTimeout(() => child.kill(), 20000);
    await exited.finally(() => clearTimeout(timer));
  }

  function assertCleanLogs() {
    const unexpected = lines.filter((l) => /\bERROR\]:|Unhandled exception|SQLException|ClassNotFoundException/i.test(l));
    assert.equal(unexpected.length, 0, `Unexpected Paper error lines:\n${unexpected.join('\n')}`);
  }

  return { child, lines, send, waitFor, stop, assertCleanLogs };
}

async function connectPlayer(name = 'EcoTester') {
  const bot = mineflayer.createBot({
    host: '127.0.0.1',
    port,
    username: name,
    version: '1.21.11',
    auth: 'offline',
    respawn: true
  });
  const messages = [];
  bot.on('messagestr', (msg) => {
    messages.push(msg);
    if (/MCQuest|Hoàn thành|Đã nhận|đối soát|Chuỗi ngày/.test(msg)) {
      console.log(`[client:${name}] ${msg}`);
    }
  });
  await once(bot, 'spawn', { signal: AbortSignal.timeout(25000) });
  return { bot, messages };
}

function extractNbtText(node) {
  if (node == null) return '';
  if (typeof node === 'string') return node;
  if (Array.isArray(node)) return node.map(extractNbtText).join('');
  if (typeof node === 'object') {
    if (node.type === 'string' && typeof node.value === 'string') return node.value;
    if (node.type === 'compound' && node.value) return extractNbtText(node.value);
    if (node.type === 'list' && node.value && Array.isArray(node.value.value)) {
      return node.value.value.map(extractNbtText).join('');
    }
    let out = '';
    if (node.text !== undefined) out += extractNbtText(node.text);
    if (node[''] !== undefined) out += extractNbtText(node['']);
    if (node.extra !== undefined) out += extractNbtText(node.extra);
    return out;
  }
  return '';
}

async function run() {
  // Clean old plugin jars (including legacy EcoQuest jars) to prevent loading stale versions side-by-side
  rmSync(ecoDataDir, { recursive: true, force: true });
  rmSync(join(pluginsDir, 'EcoQuest'), { recursive: true, force: true });
  rmSync(join(pluginsDir, 'EcoQuest-0.1.0.jar'), { force: true });
  rmSync(join(pluginsDir, 'EcoQuest-0.2.0.jar'), { force: true });
  rmSync(join(pluginsDir, 'EcoQuest-PaperProbe-0.1.0.jar'), { force: true });
  rmSync(join(pluginsDir, 'EcoQuest-PaperProbe-0.2.0.jar'), { force: true });
  rmSync(join(pluginsDir, 'MCQuest-0.1.0.jar'), { force: true });
  rmSync(join(pluginsDir, 'MCQuest-PaperProbe-0.1.0.jar'), { force: true });
  rmSync(join(pluginsDir, 'MCQuest-0.2.0.jar'), { force: true });
  rmSync(join(pluginsDir, 'MCQuest-PaperProbe-0.2.0.jar'), { force: true });
  rmSync(join(pluginsDir, 'MCQuest-0.3.0.jar'), { force: true });
  rmSync(join(pluginsDir, 'MCQuest-PaperProbe-0.3.0.jar'), { force: true });
  rmSync(join(pluginsDir, `MCQuest-${projectVersion}.jar`), { force: true });
  rmSync(join(pluginsDir, `MCQuest-PaperProbe-${projectVersion}.jar`), { force: true });
  mkdirSync(pluginsDir, { recursive: true });
  cpSync(ecoJar, join(pluginsDir, `MCQuest-${projectVersion}.jar`));
  cpSync(probeJar, join(pluginsDir, `MCQuest-PaperProbe-${projectVersion}.jar`));

  // ================= PHASE 1: Fresh E2E =================
  console.log(`--- Phase 1: Fresh Paper 1.21.11 E2E (v${projectVersion}) ---`);
  let srv = startPaper();
  let backupFilePath = null;
  try {
    await srv.waitFor(/Done \(/, 0, 120000);
    await srv.waitFor(new RegExp(`\\[MCQuest\\] MCQuest v${projectVersion.replace(/\./g, '\\.')} enabled`), 0, 5000);
    await srv.waitFor(new RegExp(`\\[MCQuest-PaperProbe\\] MCQuest-PaperProbe v${projectVersion.replace(/\./g, '\\.')} enabled`), 0, 5000);

    const { bot } = await connectPlayer('EcoTester');
    await delay(1500);

    let mark = srv.lines.length;
    srv.send('mcqprobe api');
    await srv.waitFor(/PROBE_API_OK.*handler=true/, mark, 8000);

    mark = srv.lines.length;
    srv.send('mcqprobe setup EcoTester');
    await srv.waitFor(/PROBE_SETUP_OK total=5 daily=3 weekly=2/, mark, 8000);

    mark = srv.lines.length;
    srv.send('mcqprobe events EcoTester');
    await srv.waitFor(/PROBE_EVENTS_OK tracked=true consumed=true spawnerTag=true craftTested=true/, mark, 10000);

    mark = srv.lines.length;
    srv.send('mcqprobe gui EcoTester');
    await srv.waitFor(/PROBE_GUI_OK size=54 views=4 filter=ACTIVE.*antiTheft=true/, mark, 8000);

    // Real client /quest open check (Visual QA via real Minecraft window packet)
    const windowPromise = once(bot, 'windowOpen', { signal: AbortSignal.timeout(8000) });
    bot.chat('/quest');
    const [window] = await windowPromise;
    assert(window.slots.length >= 54, `Expected >=54 GUI slots, got ${window.slots.length}`);
    const winTitle = extractNbtText(window.title);
    console.log(`[client:EcoTester] GUI title="${winTitle}" slots=${window.slots.length}`);
    assert(winTitle.includes('MCQuest') && winTitle.includes('Nhiệm Vụ Survival'),
      `Expected MCQuest & Nhiệm Vụ Survival in window title, got "${winTitle}"`);
    bot.closeWindow(window);
    await delay(300);

    mark = srv.lines.length;
    srv.send('mcqprobe doubleclaim EcoTester');
    await srv.waitFor(/PROBE_DOUBLECLAIM_OK.*deliveries=1/, mark, 10000);

    mark = srv.lines.length;
    srv.send('mcqprobe reroll EcoTester');
    await srv.waitFor(/PROBE_REROLL_OK/, mark, 8000);
    await delay(800);

    // Reload safety test: corrupt config -> reload fails safely -> restore config -> reload succeeds
    const cfgPath = join(ecoDataDir, 'config.yml');
    const validCfg = readFileSync(cfgPath, 'utf8');
    writeFileSync(cfgPath, validCfg.replace('Asia/Ho_Chi_Minh', 'Invalid/Timezone'), 'utf8');
    mark = srv.lines.length;
    srv.send('mcqadmin reload');
    await srv.waitFor(/Nạp lại cấu hình thất bại/, mark, 8000);

    writeFileSync(cfgPath, validCfg, 'utf8');
    mark = srv.lines.length;
    srv.send('mcqadmin reload');
    await srv.waitFor(/Đã nạp lại cấu hình MCQuest thành công \(14 nhiệm vụ\)/, mark, 8000);

    // Backup test
    mark = srv.lines.length;
    srv.send('mcqadmin backup');
    const backupLine = await srv.waitFor(/Đã sao lưu dữ liệu thành công tại: (.+\.db)/, mark, 10000);
    const m = /Đã sao lưu dữ liệu thành công tại: (.+\.db)/.exec(backupLine);
    assert(m && m[1], 'Backup path must be reported');
    backupFilePath = resolve(serverDir, m[1].trim());
    assert(existsSync(backupFilePath), `Backup file missing at ${backupFilePath}`);

    bot.quit();
    await delay(500);
    await srv.stop();
    srv.assertCleanLogs();
  } finally {
    await srv.stop();
  }

  // ================= SQLITE VERIFICATION & CRASH INJECTION =================
  console.log('--- Inspecting SQLite & injecting simulated crash CLAIMING ---');
  let crashToken = 'crash-token-001';
  {
    const db = new DatabaseSync(dbPath);
    const profile = db.prepare('SELECT player_name, total_completed FROM player_profiles WHERE player_name = ?').get('EcoTester');
    assert(profile && profile.total_completed >= 1, 'Profile must reflect at least 1 completed quest');

    const quests = db.prepare('SELECT id, quest_id, status FROM player_quests').all();
    assert.equal(quests.length, 5, 'Should have 5 quests in current cycles');
    assert(quests.some((q) => q.status === 'CLAIMED'), 'At least 1 quest must be CLAIMED');

    const ledger = db.prepare('SELECT status FROM reward_ledger').all();
    assert(ledger.some((l) => l.status === 'DELIVERED'), 'reward_ledger must contain DELIVERED record');

    const cycleState = db.prepare('SELECT rerolls_used FROM player_cycle_state WHERE rerolls_used > 0').all();
    assert(cycleState.length >= 1, 'rerolls_used must be recorded in player_cycle_state');

    const targetRow = quests.find((q) => q.status === 'ACTIVE');
    assert(targetRow, 'Need an ACTIVE row for crash simulation');
    const pUuid = db.prepare('SELECT player_uuid FROM player_profiles WHERE player_name = ?').get('EcoTester').player_uuid;
    const nowIso = new Date().toISOString();
    db.prepare(`UPDATE player_quests SET progress = target_amount, status = 'CLAIMING', claim_token = ? WHERE id = ?`)
      .run(crashToken, targetRow.id);
    db.prepare(`INSERT INTO reward_ledger(claim_token, player_uuid, player_name, quest_row_id, quest_id, cycle_key, money_amount, items_summary, commands_summary, status, error_message, created_at, updated_at)
                VALUES (?, ?, 'EcoTester', ?, ?, 'daily:test', 100.0, '', '', 'PENDING', 'Simulated crash', ?, ?)`)
      .run(crashToken, pUuid, targetRow.id, targetRow.quest_id, nowIso, nowIso);
    db.close();
  }

  // ================= PHASE 2: Crash Reconciliation =================
  console.log('--- Phase 2: Crash CLAIMING Reconciliation ---');
  srv = startPaper();
  try {
    await srv.waitFor(/Done \(/, 0, 120000);
    const { bot, messages } = await connectPlayer('EcoTester');
    await delay(1500);
    assert(messages.some((m) => m.includes('đối soát')), 'Login must warn player about pending reconciliation');

    let mark = srv.lines.length;
    srv.send('mcqadmin reconcile list');
    await srv.waitFor(new RegExp(crashToken), mark, 8000);

    mark = srv.lines.length;
    srv.send(`mcqadmin reconcile retry ${crashToken}`);
    await srv.waitFor(new RegExp(`Đã xử lý đối soát giao dịch ${crashToken} \\(retry\\)`), mark, 8000);

    bot.quit();
    await delay(500);
    await srv.stop();
    srv.assertCleanLogs();
  } finally {
    await srv.stop();
  }

  // ================= PHASE 3: Restore Backup & Verify Restart =================
  console.log('--- Phase 3: Restore from Backup & Restart ---');
  rmSync(`${dbPath}-wal`, { force: true });
  rmSync(`${dbPath}-shm`, { force: true });
  cpSync(backupFilePath, dbPath);

  srv = startPaper();
  try {
    await srv.waitFor(/Done \(/, 0, 120000);
    const { bot } = await connectPlayer('EcoTester');
    await delay(1200);
    let mark = srv.lines.length;
    srv.send('mcqadmin reconcile list');
    await srv.waitFor(/Không có giao dịch nhận thưởng nào bị kẹt/, mark, 8000);
    bot.quit();
    await delay(500);
    await srv.stop();
    srv.assertCleanLogs();
  } finally {
    await srv.stop();
  }

  writeFileSync(smokeLogPath, allRunLogs.join('\n'), 'utf8');
  console.log(`Paper E2E smoke PASSED! Log saved to ${smokeLogPath}`);
}

run().catch((err) => {
  console.error(err);
  try {
    writeFileSync(smokeLogPath, allRunLogs.join('\n'), 'utf8');
  } catch {
  }
  process.exit(1);
});

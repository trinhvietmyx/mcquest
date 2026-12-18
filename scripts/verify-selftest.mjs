import assert from 'node:assert/strict';
import { cpSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { computeRepoFingerprint, validateTraceability } from './verify.mjs';

const root = resolve(fileURLToPath(new URL('..', import.meta.url)));
const tempBase = mkdtempSync(join(tmpdir(), 'ecoquest-verify-selftest-'));

function createFixture(name) {
  const dir = join(tempBase, name);
  mkdirSync(join(dir, 'docs'), { recursive: true });
  mkdirSync(join(dir, 'planning'), { recursive: true });

  writeFileSync(join(dir, 'docs', 'PROJECT.md'), '# Project\n');
  writeFileSync(join(dir, 'docs', 'ARCHITECTURE.md'), '# Architecture\n');
  writeFileSync(join(dir, 'docs', 'STRUCTURE.md'), '# Structure\n');
  writeFileSync(join(dir, 'planning', 'ROADMAP.md'), '# Roadmap\n');
  writeFileSync(join(dir, 'planning', 'PROGRESS.md'), '# Progress\n');

  writeFileSync(join(dir, 'docs', 'REQUIREMENTS.md'), `- **YC-01 (Bắt buộc) — Test**\n`);
  writeFileSync(join(dir, 'planning', 'TODO.md'), `
- [x] T01-01 · Task
  - Yêu cầu liên quan — YC-01
  - Trạng thái — Đạt
  - Kiểm tra — KT-01
`);
  writeFileSync(join(dir, 'docs', 'TESTING.md'), `
| Mã thử | Yêu cầu / việc | Loại | Cách thử | Mong đợi | Thực tế | Trạng thái | Bằng chứng |
|---|---|---|---|---|---|---|---|
| KT-01 | YC-01 / T01-01 | Tự động | Run | Pass | Pass | Đạt | unit-test-pass |
`);
  return dir;
}

try {
  // 1. Fixture hợp lệ (Valid fixture)
  const f1 = createFixture('valid');
  const fp1 = computeRepoFingerprint(f1);
  const r1 = validateTraceability(f1, { strictFingerprint: true, expectedFingerprint: fp1, requireManual: true });
  assert.equal(r1.errors.length, 0, `Fixture 1 should pass, got: ${r1.errors.join('; ')}`);

  // 2. Test fail (KT marked Thất bại)
  const f2 = createFixture('test-fail');
  writeFileSync(join(f2, 'docs', 'TESTING.md'), `
| Mã thử | Yêu cầu / việc | Loại | Cách thử | Mong đợi | Thực tế | Trạng thái | Bằng chứng |
|---|---|---|---|---|---|---|---|
| KT-01 | YC-01 / T01-01 | Tự động | Run | Pass | Fail | Thất bại | fail-log |
`);
  const r2 = validateTraceability(f2);
  assert.ok(r2.errors.some((e) => e.includes('failed') || e.includes('non-passing')), 'Fixture 2 must catch failing test');

  // 3. Thiếu ID hoặc thiếu bằng chứng (Missing ID / missing evidence)
  const f3 = createFixture('missing-id-evidence');
  writeFileSync(join(f3, 'planning', 'TODO.md'), `
- [x] T01-01 · Task
  - Yêu cầu liên quan — YC-99
  - Trạng thái — Đạt
  - Kiểm tra — KT-01
`);
  writeFileSync(join(f3, 'docs', 'TESTING.md'), `
| Mã thử | Yêu cầu / việc | Loại | Cách thử | Mong đợi | Thực tế | Trạng thái | Bằng chứng |
|---|---|---|---|---|---|---|---|
| KT-01 | YC-01 / T01-01 | Tự động | Run | Pass | Pass | Đạt | Chưa có |
`);
  const r3 = validateTraceability(f3);
  assert.ok(r3.errors.some((e) => e.includes('unknown requirement ID: YC-99')), 'Fixture 3 must catch unknown ID');
  assert.ok(r3.errors.some((e) => e.includes('missing evidence') || e.includes('without evidence')), 'Fixture 3 must catch missing evidence');

  // 4. Sai định danh / stale fingerprint
  const f4 = createFixture('stale-fingerprint');
  const fp4 = computeRepoFingerprint(f4);
  writeFileSync(join(f4, 'docs', 'PROJECT.md'), '# Project modified after test\n');
  const r4 = validateTraceability(f4, { strictFingerprint: true, expectedFingerprint: fp4 });
  assert.ok(r4.errors.some((e) => e.includes('Stale evidence fingerprint')), 'Fixture 4 must catch stale fingerprint');

  // 5. Thiếu xác nhận thủ công (Pending manual check)
  const f5 = createFixture('manual-pending');
  writeFileSync(join(f5, 'docs', 'TESTING.md'), `
| Mã thử | Yêu cầu / việc | Loại | Cách thử | Mong đợi | Thực tế | Trạng thái | Bằng chứng |
|---|---|---|---|---|---|---|---|
| KT-01 | YC-01 / T01-01 | Tự động | Run | Pass | Pass | Đạt | unit-test-pass |
| KT-02 | YC-01 / T01-01 | Thủ công | Check GUI | OK | Chưa chạy | Chưa kiểm tra | Chưa có |
`);
  const r5 = validateTraceability(f5, { requireManual: true });
  assert.ok(r5.manualPending.includes('KT-02'), 'Fixture 5 must list pending manual test');
  assert.ok(r5.errors.some((e) => e.includes('Pending manual verification')), 'Fixture 5 must block gate when manual pending');

  console.log('verify-selftest: 5/5 fixtures PASSED');
} finally {
  rmSync(tempBase, { recursive: true, force: true });
}

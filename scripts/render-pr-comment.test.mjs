import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

import {
  BROWSER_CHECKER_URL,
  COMMENT_MARKER,
  JETBRAINS_PLUGIN_URL,
  MAX_TOP_RULES,
  escapeInlineCode,
  escapeMarkdown,
  parseReport,
  renderPrComment,
  resolvePullRequestNumber,
  upsertPrComment,
} from './render-pr-comment.mjs';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(__dirname, '..');

function assertCleanPublicFooterAndNoLeak(markdown) {
  assert.ok(markdown.startsWith(`${COMMENT_MARKER}\n`), 'must start with fixed idempotent HTML marker');
  assert.ok(markdown.includes(BROWSER_CHECKER_URL), 'must include zero-upload browser pre-checker URL');
  assert.ok(markdown.includes(JETBRAINS_PLUGIN_URL), 'must include JetBrains Marketplace plugin URL');
  assert.ok(markdown.includes('free static rules'), 'must state free static rules');
  // Zero pricing / RMB / private contact / domestic platform leakage
  assert.doesNotMatch(markdown, /¥|RMB|CNY|USD|\$\d|wechat|weixin|xianyu/i);
  assert.doesNotMatch(markdown, /\/(Users|home)\//);
  // Footer links sit on a single restrained bottom line
  const lines = markdown.trimEnd().split('\n');
  const footerLine = lines[lines.length - 1];
  assert.ok(footerLine.includes(BROWSER_CHECKER_URL) && footerLine.includes(JETBRAINS_PLUGIN_URL));
}

test('renders clean green comment for zero findings', () => {
  const zeroReport = {
    schema: 'sb4-scan/v1',
    tool: 'sb4-upgrade-scanner',
    toolVersion: '0.3.1',
    target: 'services/clean-app',
    profile: 'all',
    counts: { P0: 0, P1: 0, P2: 0, total: 0 },
    estimate: { personDaysMostLikely: 0 },
    findings: [],
  };

  const md = renderPrComment(zeroReport);
  assertCleanPublicFooterAndNoLeak(md);
  assert.match(md, /Clean \(0 findings\)/);
  assert.match(md, /\| \*\*P0 Blocker\*\* \| 0 \|/);
  assert.match(md, /\| \*\*P1 High\*\* \| 0 \|/);
  assert.match(md, /\| \*\*P2 Advisory\*\* \| 0 \|/);
  assert.match(md, /\| \*\*Total\*\* \| \*\*0\*\* \| No upgrade blockers detected \|/);
  assert.doesNotMatch(md, /#### Top Rules/);
});

test('renders advisory-only comment when only P2 findings exist', () => {
  const p2OnlyReport = {
    schema: 'sb4-scan/v1',
    toolVersion: '0.3.1',
    target: '.',
    profile: 'sb4',
    counts: { P0: 0, P1: 0, P2: 2, total: 2 },
    estimate: { personDaysMostLikely: 1.5 },
    findings: [
      {
        ruleId: 'SB4-037',
        ruleName: 'jpa-open-in-view',
        severity: 'P2',
        file: 'src/main/resources/application.yml',
        recipe: 'manual',
      },
      {
        ruleId: 'SB4-006',
        ruleName: 'actuator-package-split',
        severity: 'P2',
        file: 'src/main/java/Health.java',
        recipe: 'UpgradeSpringBoot_4_0',
      },
    ],
  };

  const md = renderPrComment(p2OnlyReport);
  assertCleanPublicFooterAndNoLeak(md);
  assert.match(md, /2 P2 Advisory Findings/);
  assert.match(md, /\| \*\*P0 Blocker\*\* \| 0 \|/);
  assert.match(md, /\| \*\*P1 High\*\* \| 0 \|/);
  assert.match(md, /\| \*\*P2 Advisory\*\* \| 2 \|/);
  assert.match(md, /\| P2 \| `SB4-006` \|/);
  assert.match(md, /\| P2 \| `SB4-037` \|/);
  assert.doesNotMatch(md, /additional rule/);
});

test('truncates to Top 8 rules ordered by severity then count and reports omitted rules', () => {
  const findings = [];
  // 10 distinct rules: 5 P0, 4 P1, 1 P2
  const spec = [
    { id: 'SB4-008', name: 'jackson2-imports', sev: 'P0', hits: 7 },
    { id: 'SB4-015', name: 'mock-bean-removed', sev: 'P0', hits: 5 },
    { id: 'SB4-019', name: 'security-and-chaining', sev: 'P0', hits: 6 },
    { id: 'SB4-003', name: 'starter-undertow-removed', sev: 'P0', hits: 1 },
    { id: 'SB4-021', name: 'security-noarg-configurer-chaining', sev: 'P0', hits: 4 },
    { id: 'SB4-027', name: 'boot4-moved-properties', sev: 'P1', hits: 9 },
    { id: 'SB4-028', name: 'vt-hikari-pool-size', sev: 'P1', hits: 3 },
    { id: 'SB4-036', name: 'transactional-remote-call', sev: 'P1', hits: 2 },
    { id: 'SB4-001', name: 'starter-web-mvc', sev: 'P1', hits: 1 },
    { id: 'SB4-037', name: 'jpa-open-in-view', sev: 'P2', hits: 4 },
  ];
  for (const r of spec) {
    for (let i = 0; i < r.hits; i += 1) {
      findings.push({
        ruleId: r.id,
        ruleName: r.name,
        severity: r.sev,
        file: `src/File${i}.java`,
        recipe: 'io.quietstack.sb4recipes.sb4-starters',
      });
    }
  }

  const md = renderPrComment({
    schema: 'sb4-scan/v1',
    toolVersion: '0.3.1',
    target: 'orders-service',
    profile: 'all',
    findings,
  });

  assertCleanPublicFooterAndNoLeak(md);
  assert.match(md, /23 P0 Blockers/);
  assert.match(md, new RegExp(`Top ${MAX_TOP_RULES} of 10`));
  assert.match(md, /\+2 additional rules triggered \(10 total\)/);

  // Verify exact top-8 rows (all 5 P0s sorted by count desc, then top 3 P1s)
  const ruleRows = md
    .split('\n')
    .filter((line) => /^\| (\*\*P0\*\*|P1|P2) \| `/.test(line));
  assert.equal(ruleRows.length, MAX_TOP_RULES);
  assert.match(ruleRows[0], /`SB4-008`/);
  assert.match(ruleRows[1], /`SB4-019`/);
  assert.match(ruleRows[2], /`SB4-015`/);
  assert.match(ruleRows[3], /`SB4-021`/);
  assert.match(ruleRows[4], /`SB4-003`/);
  assert.match(ruleRows[5], /`SB4-027`/);
  assert.match(ruleRows[6], /`SB4-028`/);
  assert.match(ruleRows[7], /`SB4-036`/);
  // 9th and 10th rules must be omitted
  assert.doesNotMatch(md, /`SB4-001`/);
  assert.doesNotMatch(md, /`SB4-037`/);
});

test('escapes Markdown and HTML injection payloads safely', () => {
  const maliciousReport = {
    schema: 'sb4-scan/v1',
    toolVersion: '0.3.1<script>alert(1)</script>',
    target: 'apps/bad|name`test\n[click](https://evil.example)',
    profile: 'all<img src=x onerror=alert(1)>',
    findings: [
      {
        ruleId: 'SB4-999`|<!--fake-->',
        ruleName: 'evil | [link](https://evil.example) <script>x</script>\nline2',
        severity: 'P0',
        file: 'src/App.java',
        recipe: 'bad`recipe|<img>',
      },
    ],
  };

  const md = renderPrComment(maliciousReport);
  assertCleanPublicFooterAndNoLeak(md);

  // Only the canonical marker at line 1 may contain an unescaped HTML comment
  const bodyAfterMarker = md.slice(COMMENT_MARKER.length);
  assert.doesNotMatch(bodyAfterMarker, /<script|<img|<!--|-->/i);

  // Escaping helpers neutralize table/link breakouts
  assert.equal(escapeMarkdown('a|b<c>\nd'), 'a\\|b&lt;c&gt; d');
  assert.equal(escapeInlineCode('a`b|c<d>\ne'), "a'b\\|c&lt;d&gt; e");

  // Every table row still has the expected column count (7 pipes for 6 columns)
  const topRuleRows = md
    .split('\n')
    .filter((line) => line.startsWith('| **P0** |'));
  assert.equal(topRuleRows.length, 1);
  const unescapedPipes = topRuleRows[0].replace(/\\\|/g, '').match(/\|/g) ?? [];
  assert.equal(unescapedPipes.length, 7);
});

test('parses real golden findings.json and SARIF 2.1.0 fixtures consistently', () => {
  const jsonPath = path.join(REPO_ROOT, 'samples/expected-output/findings.json');
  const sarifPath = path.join(REPO_ROOT, 'samples/expected-output/sb4-findings.sarif');

  const jsonParsed = parseReport(fs.readFileSync(jsonPath, 'utf8'));
  const sarifParsed = parseReport(fs.readFileSync(sarifPath, 'utf8'));

  assert.deepEqual(sarifParsed.counts, jsonParsed.counts);
  assert.equal(jsonParsed.counts.total, 94);
  assert.equal(jsonParsed.counts.P0, 37);
  assert.equal(jsonParsed.counts.P1, 47);
  assert.equal(jsonParsed.counts.P2, 10);

  const mdFromJson = renderPrComment(jsonParsed);
  const mdFromSarif = renderPrComment(sarifParsed, { target: 'samples/boot32-vulnerable' });
  assertCleanPublicFooterAndNoLeak(mdFromJson);
  assertCleanPublicFooterAndNoLeak(mdFromSarif);
  assert.match(mdFromJson, /37 P0 Blockers/);
  assert.match(mdFromSarif, /37 P0 Blockers/);
});

test('upsertPrComment creates a new comment when none exists and updates existing marker comment idempotently', async () => {
  const mockAuth = 'mock';
  const calls = [];
  const createFetch = async (url, init) => {
    calls.push({ url, method: init.method, body: init.body });
    if (init.method === 'GET') {
      return {
        ok: true,
        status: 200,
        json: async () => [{ id: 101, body: 'unrelated review comment' }],
      };
    }
    return {
      ok: true,
      status: 201,
      json: async () => ({ id: 202 }),
    };
  };

  const created = await upsertPrComment({
    repo: 'ViperThanks/sb4-upgrade-scanner',
    prNumber: 42,
    token: mockAuth,
    body: `${COMMENT_MARKER}\nfirst run`,
    fetchImpl: createFetch,
  });
  assert.deepEqual(created, { action: 'created', id: 202 });
  assert.equal(calls.length, 2);
  assert.equal(calls[1].method, 'POST');
  assert.match(calls[1].url, /\/issues\/42\/comments$/);

  const updateCalls = [];
  const updateFetch = async (url, init) => {
    updateCalls.push({ url, method: init.method, body: init.body });
    if (init.method === 'GET') {
      return {
        ok: true,
        status: 200,
        json: async () => [
          { id: 101, body: 'unrelated review comment' },
          { id: 202, body: `${COMMENT_MARKER}\nold run` },
        ],
      };
    }
    return {
      ok: true,
      status: 200,
      json: async () => ({ id: 202 }),
    };
  };

  const updated = await upsertPrComment({
    repo: 'ViperThanks/sb4-upgrade-scanner',
    prNumber: 42,
    token: mockAuth,
    body: `${COMMENT_MARKER}\nsecond run`,
    fetchImpl: updateFetch,
  });
  assert.deepEqual(updated, { action: 'updated', id: 202 });
  assert.equal(updateCalls.length, 2);
  assert.equal(updateCalls[1].method, 'PATCH');
  assert.match(updateCalls[1].url, /\/issues\/comments\/202$/);
});

test('resolvePullRequestNumber reads explicit PR, env, and event payload', () => {
  assert.equal(resolvePullRequestNumber({}, '17'), 17);
  assert.equal(resolvePullRequestNumber({ PR_NUMBER: '29' }), 29);

  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'sb4-pr-event-'));
  const eventPath = path.join(tmpDir, 'event.json');
  fs.writeFileSync(eventPath, JSON.stringify({ pull_request: { number: 88 } }), 'utf8');
  try {
    assert.equal(resolvePullRequestNumber({ GITHUB_EVENT_PATH: eventPath }), 88);
  } finally {
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
});

test('CLI writes rendered PR comment file from findings.json', () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'sb4-pr-cli-'));
  const outFile = path.join(tmpDir, 'pr-comment.md');
  try {
    execFileSync(
      process.execPath,
      [
        path.join(REPO_ROOT, 'scripts/render-pr-comment.mjs'),
        '--input',
        path.join(REPO_ROOT, 'samples/expected-output/findings.json'),
        '--output',
        outFile,
      ],
      { stdio: 'pipe' }
    );
    const rendered = fs.readFileSync(outFile, 'utf8');
    assertCleanPublicFooterAndNoLeak(rendered);
  } finally {
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
});

test('action.yml satisfies GitHub Actions Marketplace metadata limits and declares required I/O', () => {
  const raw = fs.readFileSync(path.join(REPO_ROOT, 'action.yml'), 'utf8');
  const nameMatch = raw.match(/^name:\s*['"]?(.+?)['"]?\s*$/m);
  assert.ok(nameMatch, 'action.yml must define name');
  assert.ok(nameMatch[1].length > 0 && nameMatch[1].length <= 100, 'name must be <= 100 chars');

  const descBlock = raw.match(/^description:\s*>-?\s*\n((?:[ \t]+.+\n)+)/m) || raw.match(/^description:\s*['"]?(.+?)['"]?\s*$/m);
  assert.ok(descBlock, 'action.yml must define description');
  const description = descBlock[1].replace(/\s+/g, ' ').trim();
  assert.ok(
    description.length <= 125,
    `Marketplace description must be <= 125 chars, got ${description.length}: ${description}`
  );
  assert.match(description, /Spring Boot 4/i);
  assert.match(description, /JDK 25/i);
  assert.match(description, /Virtual Threads/i);
  assert.match(description, /Jackson 3/i);
  assert.match(description, /OpenRewrite/i);

  assert.match(raw, /branding:\s*\n\s+icon:\s*'shield'\s*\n\s+color:\s*'green'/);
  assert.match(raw, /^\s{2}comment-on-pr:/m);
  for (const outKey of [
    'p0-count',
    'p1-count',
    'total-findings',
    'sarif-file',
    'report-json',
    'summary-markdown',
  ]) {
    assert.match(raw, new RegExp(`^\\s{2}${outKey}:`, 'm'), `missing output ${outKey}`);
  }
});

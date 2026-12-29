#!/usr/bin/env node
/**
 * Render and optionally upsert an idempotent GitHub Pull Request readiness
 * comment from sb4-upgrade-scanner JSON (findings.json) or SARIF 2.1.0 output.
 *
 * Zero external dependencies — uses only Node.js built-ins (Node 20+).
 */

import fs from 'node:fs';
import path from 'node:path';
import { pathToFileURL } from 'node:url';

export const COMMENT_MARKER = '<!-- sb4-upgrade-scanner:pr-comment -->';
export const MAX_TOP_RULES = 8;

const CANONICAL_REPO = 'ViperThanks/sb4-upgrade-scanner';
const [REPO_OWNER, REPO_NAME] = CANONICAL_REPO.split('/');
export const BROWSER_CHECKER_URL = `https://${REPO_OWNER.toLowerCase()}.github.io/${REPO_NAME}/`;
export const JETBRAINS_PLUGIN_URL = 'https://plugins.jetbrains.com/plugin/37534-sb4--loom-guard';

const SEVERITY_RANK = { P0: 0, P1: 1, P2: 2 };
const SARIF_LEVEL_TO_SEVERITY = { error: 'P0', warning: 'P1', note: 'P2' };

/**
 * Escape untrusted text for safe inclusion inside Markdown prose or table cells.
 */
export function escapeMarkdown(value) {
  return String(value ?? '')
    .replace(/\r\n|\r|\n/g, ' ')
    .replace(/\\/g, '\\\\')
    .replace(/\|/g, '\\|')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/\[/g, '\\[')
    .replace(/\]/g, '\\]')
    .replace(/`/g, '\\`')
    .replace(/\*/g, '\\*')
    .replace(/_/g, '\\_')
    .replace(/~/g, '\\~')
    .trim();
}

/**
 * Sanitize a token that will be rendered inside inline code backticks (`...`)
 * inside a Markdown table cell or metadata line.
 */
export function escapeInlineCode(value) {
  return String(value ?? '')
    .replace(/\r\n|\r|\n/g, ' ')
    .replace(/`/g, "'")
    .replace(/\|/g, '\\|')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .trim();
}

function normalizeSeverity(raw) {
  const upper = String(raw ?? '').toUpperCase();
  if (upper === 'P0' || upper === 'P1' || upper === 'P2') {
    return upper;
  }
  return 'P2';
}

function formatRecipe(recipe) {
  const raw = String(recipe ?? '').trim();
  if (!raw || raw === 'manual') {
    return 'manual';
  }
  return raw.replace(/^io\.quietstack\.sb4recipes\./, '');
}

function parseFindingsJson(doc, options = {}) {
  const rawFindings = Array.isArray(doc.findings) ? doc.findings : [];
  const findings = rawFindings.map((item) => ({
    ruleId: String(item?.ruleId ?? 'UNKNOWN'),
    ruleName: String(item?.ruleName ?? item?.ruleId ?? 'unknown'),
    severity: normalizeSeverity(item?.severity),
    file: String(item?.file ?? ''),
    recipe: formatRecipe(item?.recipe),
  }));

  const computed = { P0: 0, P1: 0, P2: 0 };
  for (const f of findings) {
    computed[f.severity] += 1;
  }

  const rawCounts = doc.counts && typeof doc.counts === 'object' ? doc.counts : null;
  const p0 = Number.isInteger(rawCounts?.P0) ? rawCounts.P0 : computed.P0;
  const p1 = Number.isInteger(rawCounts?.P1) ? rawCounts.P1 : computed.P1;
  const p2 = Number.isInteger(rawCounts?.P2) ? rawCounts.P2 : computed.P2;
  const total = Number.isInteger(rawCounts?.total) ? rawCounts.total : p0 + p1 + p2;

  const mostLikelyDays =
    typeof doc.estimate?.personDaysMostLikely === 'number' &&
    Number.isFinite(doc.estimate.personDaysMostLikely)
      ? doc.estimate.personDaysMostLikely
      : null;

  return {
    target: options.target || doc.target || '.',
    profile: options.profile || doc.profile || 'all',
    toolVersion: doc.toolVersion ? String(doc.toolVersion) : null,
    counts: { P0: p0, P1: p1, P2: p2, total },
    personDays: mostLikelyDays,
    findings,
  };
}

function parseSarif(doc, options = {}) {
  const run = Array.isArray(doc.runs) && doc.runs.length > 0 ? doc.runs[0] : {};
  const driver = run?.tool?.driver ?? {};
  const ruleNames = new Map();
  for (const rule of Array.isArray(driver.rules) ? driver.rules : []) {
    if (rule?.id) {
      ruleNames.set(String(rule.id), String(rule.name || rule.id));
    }
  }

  const results = Array.isArray(run.results) ? run.results : [];
  const findings = results.map((res) => {
    const ruleId = String(res?.ruleId ?? 'UNKNOWN');
    const level = String(res?.level ?? 'note').toLowerCase();
    const severity = SARIF_LEVEL_TO_SEVERITY[level] ?? 'P2';
    const uri =
      res?.locations?.[0]?.physicalLocation?.artifactLocation?.uri ?? '';
    return {
      ruleId,
      ruleName: ruleNames.get(ruleId) ?? ruleId,
      severity,
      file: String(uri),
      recipe: 'manual',
    };
  });

  const counts = { P0: 0, P1: 0, P2: 0, total: findings.length };
  for (const f of findings) {
    counts[f.severity] += 1;
  }

  return {
    target: options.target || '.',
    profile: options.profile || 'all',
    toolVersion: driver.version ? String(driver.version) : null,
    counts,
    personDays: null,
    findings,
  };
}

/**
 * Parse either sb4-scan/v1 JSON (findings.json) or SARIF 2.1.0 into a unified
 * report model.
 */
export function parseReport(input, options = {}) {
  const doc = typeof input === 'string' ? JSON.parse(input) : input;
  if (!doc || typeof doc !== 'object') {
    throw new Error('Report input must be a JSON object');
  }
  if (Array.isArray(doc.runs) && (doc.version === '2.1.0' || !doc.schema)) {
    return parseSarif(doc, options);
  }
  return parseFindingsJson(doc, options);
}

/**
 * Group findings by ruleId, keeping highest severity, hit count, and distinct
 * file count, sorted by severity (P0 -> P1 -> P2), hit count desc, ruleId asc.
 */
export function aggregateTopRules(findings, limit = MAX_TOP_RULES) {
  const byRule = new Map();
  for (const item of findings) {
    let entry = byRule.get(item.ruleId);
    if (!entry) {
      entry = {
        ruleId: item.ruleId,
        ruleName: item.ruleName,
        severity: item.severity,
        count: 0,
        files: new Set(),
        recipe: item.recipe || 'manual',
      };
      byRule.set(item.ruleId, entry);
    }
    entry.count += 1;
    if (SEVERITY_RANK[item.severity] < SEVERITY_RANK[entry.severity]) {
      entry.severity = item.severity;
    }
    if (item.file) {
      entry.files.add(item.file);
    }
    if (entry.recipe === 'manual' && item.recipe && item.recipe !== 'manual') {
      entry.recipe = item.recipe;
    }
  }

  const allRules = Array.from(byRule.values())
    .map((entry) => ({
      ruleId: entry.ruleId,
      ruleName: entry.ruleName,
      severity: entry.severity,
      count: entry.count,
      fileCount: entry.files.size,
      recipe: entry.recipe,
    }))
    .sort((a, b) => {
      const sevDiff = SEVERITY_RANK[a.severity] - SEVERITY_RANK[b.severity];
      if (sevDiff !== 0) return sevDiff;
      if (b.count !== a.count) return b.count - a.count;
      return a.ruleId.localeCompare(b.ruleId);
    });

  return {
    topRules: allRules.slice(0, limit),
    totalTriggeredRules: allRules.length,
    omittedRules: Math.max(0, allRules.length - limit),
  };
}

/**
 * Render the concise Markdown PR diagnostic comment.
 */
export function renderPrComment(reportInput, options = {}) {
  const report =
    reportInput && reportInput.counts && Array.isArray(reportInput.findings)
      ? {
          ...reportInput,
          target: options.target || reportInput.target || '.',
          profile: options.profile || reportInput.profile || 'all',
        }
      : parseReport(reportInput, options);

  const { P0: p0, P1: p1, P2: p2, total } = report.counts;
  const distinctFiles = new Set(
    report.findings.map((f) => f.file).filter(Boolean)
  ).size;

  let headingStatus;
  if (total === 0) {
    headingStatus = 'Clean (0 findings)';
  } else if (p0 > 0) {
    headingStatus = `${p0} P0 Blocker${p0 === 1 ? '' : 's'}`;
  } else if (p1 > 0) {
    headingStatus = `${p1} P1 High Finding${p1 === 1 ? '' : 's'}`;
  } else {
    headingStatus = `${p2} P2 Advisory Finding${p2 === 1 ? '' : 's'}`;
  }

  const metaParts = [
    `Target: \`${escapeInlineCode(report.target)}\``,
    `Profile: \`${escapeInlineCode(report.profile)}\``,
  ];
  if (report.toolVersion) {
    metaParts.push(`Scanner: \`${escapeInlineCode(report.toolVersion)}\``);
  }
  if (total > 0 && report.personDays !== null && report.personDays > 0) {
    metaParts.push(`Est. effort: ${report.personDays} person-days`);
  }

  const totalImpact =
    total === 0
      ? 'No upgrade blockers detected'
      : distinctFiles > 0
        ? `Across ${distinctFiles} file${distinctFiles === 1 ? '' : 's'}`
        : 'Readiness findings detected';

  const lines = [
    COMMENT_MARKER,
    `### Spring Boot 4 & JDK 25 Readiness — ${headingStatus}`,
    '',
    metaParts.join(' · '),
    '',
    '| Severity | Count | Impact |',
    '| --- | ---: | --- |',
    `| **P0 Blocker** | ${p0} | Compile failure or context cannot start |`,
    `| **P1 High** | ${p1} | Compiles, but runtime behavior changes |`,
    `| **P2 Advisory** | ${p2} | Maintenance risk or deprecated API |`,
    `| **Total** | **${total}** | ${totalImpact} |`,
  ];

  if (total === 0) {
    lines.push(
      '',
      'All scanned Spring Boot 4, JDK 25, Jackson 3, and Virtual Threads readiness checks passed with zero findings.'
    );
  } else {
    const { topRules, totalTriggeredRules, omittedRules } = aggregateTopRules(
      report.findings,
      options.maxRules ?? MAX_TOP_RULES
    );

    if (topRules.length > 0) {
      lines.push(
        '',
        `#### Top Rules${totalTriggeredRules > topRules.length ? ` (Top ${topRules.length} of ${totalTriggeredRules})` : ''}`,
        '',
        '| Severity | Rule ID | Rule | Hits | Files | Automation |',
        '| --- | --- | --- | ---: | ---: | --- |'
      );

      for (const rule of topRules) {
        const sevLabel = rule.severity === 'P0' ? '**P0**' : rule.severity;
        const ruleIdCell = `\`${escapeInlineCode(rule.ruleId)}\``;
        const ruleNameCell = escapeMarkdown(rule.ruleName);
        const recipeCell =
          rule.recipe === 'manual'
            ? 'manual'
            : `\`${escapeInlineCode(rule.recipe)}\``;
        lines.push(
          `| ${sevLabel} | ${ruleIdCell} | ${ruleNameCell} | ${rule.count} | ${rule.fileCount} | ${recipeCell} |`
        );
      }

      if (omittedRules > 0) {
        lines.push(
          '',
          `_+${omittedRules} additional rule${omittedRules === 1 ? '' : 's'} triggered (${totalTriggeredRules} total). Open the workflow Job Summary or GitHub Code Scanning (SARIF) for the full report._`
        );
      }
    }
  }

  lines.push(
    '',
    '---',
    `Local tools (free static rules, zero upload): [Browser Pre-Checker](${BROWSER_CHECKER_URL}) · [SB4 & Loom Guard for IntelliJ IDEA](${JETBRAINS_PLUGIN_URL})`
  );

  return `${lines.join('\n')}\n`;
}

/**
 * Extract the pull request number from GitHub Actions event payload or env.
 */
export function resolvePullRequestNumber(env = process.env, explicitPr = null) {
  if (explicitPr !== null && explicitPr !== undefined && String(explicitPr).trim() !== '') {
    const parsed = Number.parseInt(String(explicitPr), 10);
    return Number.isInteger(parsed) && parsed > 0 ? parsed : null;
  }
  if (env.PR_NUMBER) {
    const parsed = Number.parseInt(String(env.PR_NUMBER), 10);
    if (Number.isInteger(parsed) && parsed > 0) return parsed;
  }
  if (env.GITHUB_EVENT_PATH && fs.existsSync(env.GITHUB_EVENT_PATH)) {
    const event = JSON.parse(fs.readFileSync(env.GITHUB_EVENT_PATH, 'utf8'));
    const num = event?.pull_request?.number ?? event?.issue?.number ?? event?.number;
    if (Number.isInteger(num) && num > 0) return num;
  }
  return null;
}

/**
 * Find an existing comment containing `marker` and PATCH it, or POST a new one.
 */
export async function upsertPrComment({
  repo,
  prNumber,
  token,
  body,
  marker = COMMENT_MARKER,
  apiBase = 'https://api.github.com',
  fetchImpl = globalThis.fetch,
}) {
  if (!repo || !repo.includes('/')) {
    throw new Error('repo must be in owner/name format');
  }
  if (!Number.isInteger(prNumber) || prNumber <= 0) {
    throw new Error('prNumber must be a positive integer');
  }
  if (!token) {
    throw new Error('GitHub token is required to post PR comments');
  }

  const headers = {
    Accept: 'application/vnd.github+json',
    Authorization: `Bearer ${token}`,
    'X-GitHub-Api-Version': '2022-11-28',
    'User-Agent': 'sb4-upgrade-scanner-action',
  };

  let existingId = null;
  const maxPages = 10;
  for (let page = 1; page <= maxPages; page += 1) {
    const listUrl = `${apiBase}/repos/${repo}/issues/${prNumber}/comments?per_page=100&page=${page}`;
    const res = await fetchImpl(listUrl, { method: 'GET', headers });
    if (!res.ok) {
      const err = new Error(`Failed to list PR comments: HTTP ${res.status}`);
      err.status = res.status;
      throw err;
    }
    const comments = await res.json();
    if (!Array.isArray(comments) || comments.length === 0) {
      break;
    }
    const match = comments.find(
      (c) => typeof c?.body === 'string' && c.body.includes(marker)
    );
    if (match && match.id) {
      existingId = match.id;
      break;
    }
    if (comments.length < 100) {
      break;
    }
  }

  if (existingId !== null) {
    const updateUrl = `${apiBase}/repos/${repo}/issues/comments/${existingId}`;
    const res = await fetchImpl(updateUrl, {
      method: 'PATCH',
      headers: { ...headers, 'Content-Type': 'application/json' },
      body: JSON.stringify({ body }),
    });
    if (!res.ok) {
      const err = new Error(`Failed to update PR comment: HTTP ${res.status}`);
      err.status = res.status;
      throw err;
    }
    const updated = await res.json();
    return { action: 'updated', id: updated?.id ?? existingId };
  }

  const createUrl = `${apiBase}/repos/${repo}/issues/${prNumber}/comments`;
  const res = await fetchImpl(createUrl, {
    method: 'POST',
    headers: { ...headers, 'Content-Type': 'application/json' },
    body: JSON.stringify({ body }),
  });
  if (!res.ok) {
    const err = new Error(`Failed to create PR comment: HTTP ${res.status}`);
    err.status = res.status;
    throw err;
  }
  const created = await res.json();
  return { action: 'created', id: created?.id ?? null };
}

function parseCliArgs(argv) {
  const args = {
    input: null,
    output: null,
    target: null,
    profile: null,
    pr: null,
    post: false,
  };
  for (let i = 0; i < argv.length; i += 1) {
    const flag = argv[i];
    if (flag === '--input' && i + 1 < argv.length) {
      args.input = argv[++i];
    } else if (flag === '--output' && i + 1 < argv.length) {
      args.output = argv[++i];
    } else if (flag === '--target' && i + 1 < argv.length) {
      args.target = argv[++i];
    } else if (flag === '--profile' && i + 1 < argv.length) {
      args.profile = argv[++i];
    } else if (flag === '--pr' && i + 1 < argv.length) {
      args.pr = argv[++i];
    } else if (flag === '--post') {
      args.post = true;
    }
  }
  return args;
}

async function main() {
  const args = parseCliArgs(process.argv.slice(2));
  if (!args.input) {
    console.error('Usage: render-pr-comment.mjs --input <findings.json|sarif> [--output <file>] [--target <path>] [--profile <profile>] [--post]');
    process.exit(1);
  }

  const raw = fs.readFileSync(path.resolve(args.input), 'utf8');
  const markdown = renderPrComment(raw, {
    target: args.target || undefined,
    profile: args.profile || undefined,
  });

  if (args.output) {
    fs.mkdirSync(path.dirname(path.resolve(args.output)), { recursive: true });
    fs.writeFileSync(path.resolve(args.output), markdown, 'utf8');
  } else if (!args.post) {
    process.stdout.write(markdown);
  }

  if (args.post) {
    const repo = process.env.GITHUB_REPOSITORY;
    const token = process.env.GITHUB_TOKEN;
    const prNumber = resolvePullRequestNumber(process.env, args.pr);
    const apiBase = process.env.GITHUB_API_URL || 'https://api.github.com';

    if (!prNumber) {
      console.log('sb4-upgrade-scanner: no pull request context detected; skipping PR comment.');
      return;
    }
    if (!repo || !token) {
      console.log('::warning::sb4-upgrade-scanner: GITHUB_REPOSITORY or GITHUB_TOKEN missing; skipping PR comment.');
      return;
    }

    try {
      const result = await upsertPrComment({
        repo,
        prNumber,
        token,
        body: markdown,
        apiBase,
      });
      console.log(`sb4-upgrade-scanner: PR #${prNumber} comment ${result.action} (id=${result.id}).`);
    } catch (err) {
      if (err?.status === 401 || err?.status === 403) {
        console.log(
          `::warning::sb4-upgrade-scanner: could not post PR comment (HTTP ${err.status}). Grant pull-requests: write permission (note: fork PRs have read-only tokens).`
        );
        return;
      }
      throw err;
    }
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(path.resolve(process.argv[1])).href) {
  main().catch((err) => {
    console.error(`sb4-upgrade-scanner: ${err.message}`);
    process.exit(1);
  });
}

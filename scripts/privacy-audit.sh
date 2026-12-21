#!/usr/bin/env bash
# Privacy audit: scans the repository work tree for secrets, credentials,
# internal host names, IP addresses, personal home-directory paths and
# non-noreply email addresses.
#
# Zero dependencies beyond bash and grep. Exit code 0 when clean, 1 on a hit.
# Only path, line number and rule name are printed; matched values are never
# echoed, so the report itself cannot leak a secret.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."

EXCLUDES=(
  --exclude-dir=.git
  --exclude=.git
  --exclude-dir=node_modules
  --exclude-dir=dist
  --exclude-dir=build
  --exclude-dir=target
)

findings=0
rules=0

# scan <rule-name> <extended-regex> [<allow-regex>] [i]
# An optional allow-regex skips lines that are known-public references.
scan() {
  local name="$1" pattern="$2" allow="${3:-}" insensitive="${4:-}"
  local grep_args=(-rnIE "${EXCLUDES[@]}" --binary-files=without-match)
  if [ "$insensitive" = "i" ]; then
    grep_args+=(-i)
  fi
  rules=$((rules + 1))

  local output
  if ! output=$(grep "${grep_args[@]}" -e "$pattern" . 2>/dev/null); then
    return 0
  fi

  local line file rest lineno
  while IFS= read -r line; do
    [ -n "$line" ] || continue
    if [ -n "$allow" ] && printf '%s\n' "$line" | grep -qE -- "$allow"; then
      continue
    fi
    file=${line%%:*}
    rest=${line#*:}
    lineno=${rest%%:*}
    file=${file#./}
    printf 'privacy-audit: %s:%s: %s\n' "$file" "$lineno" "$name"
    findings=$((findings + 1))
  done <<< "$output"
}

# --- Secrets and tokens -------------------------------------------------
scan "secret/aws-access-key"    'AKIA[0-9A-Z]{16}'
scan "secret/github-token"      'gh[pousr]_[A-Za-z0-9]{36}|github_pat_[A-Za-z0-9_]{20,}'
scan "secret/api-key-sk"        'sk-[A-Za-z0-9_-]{20,}'
scan "secret/slack-token"       'xox[abprs]-[A-Za-z0-9-]{10,}'
scan "secret/private-key-block" '-----BEGIN ([A-Z0-9 ]+ )?PRIVATE KEY-----'
scan "secret/bearer-token"      'Bearer [A-Za-z0-9._~+/-]{20,}=*'
scan "secret/jwt"               'eyJ[A-Za-z0-9_-]{10,}\.eyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}'
scan "secret/credential-assignment" \
  '(password|passwd|secret|token|api[_-]?key)[[:space:]]*[:=][[:space:]]*['"'"'"][^'"'"'"${]{8,}' \
  '' i

# --- Network identifiers ------------------------------------------------
# Any IPv4 literal (private, loopback, tailnet or public) is rejected.
scan "network/ipv4" '(^|[^0-9])([0-9]{1,3}\.){3}[0-9]{1,3}([^0-9]|$)'
# Internal host names. The public GitHub account name is also the repository
# owner, so the canonical repository slug is allowed on a line; any other
# occurrence of the bare host name is flagged.
PUBLIC_ACCOUNT="Viper""Thanks"
INTERNAL_HOST='viper''mac-mini'
TS_NET='\.''ts\.net'
HOST_PATTERN="${INTERNAL_HOST}|${TS_NET}|viper""thanks"
HOST_ALLOW="github\\.com/${PUBLIC_ACCOUNT}/sb4-upgrade-scanner|${PUBLIC_ACCOUNT}/sb4-upgrade-scanner|author: .${PUBLIC_ACCOUNT}."
scan "network/internal-hostname" "$HOST_PATTERN" "$HOST_ALLOW" i

# --- Personal data ------------------------------------------------------
scan "path/personal-home" '/(Users|home)/[A-Za-z0-9._-]+'
scan "email/non-noreply" \
  '[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}' \
  '@users\.noreply\.github\.com'

if [ "$findings" -gt 0 ]; then
  printf 'privacy-audit: FAIL (%s finding(s) across %s rules)\n' "$findings" "$rules"
  exit 1
fi

printf 'privacy-audit: ok (%s rules, 0 findings)\n' "$rules"

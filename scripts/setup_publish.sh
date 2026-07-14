#!/usr/bin/env bash
# Set the Modrinth / CurseForge project ids in the publish workflow, then flip
# .github/active to `true` so the CI workflows (build, publish, version-guard)
# start running. Run this once the projects actually exist. Safe to re-run:
#   ./tools.sh setup_publish
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"
cd_repo_root

require perl

WORKFLOW=".github/workflows/publish.yml"
[ -f "$WORKFLOW" ] || {
	fail "$WORKFLOW not found."
	exit 1
}

# current value of an `env:` key, quotes stripped, for use as the prompt default
cur() { grep -E "^[[:space:]]*$1:" "$WORKFLOW" | head -1 | sed -E "s/^[^:]*:[[:space:]]*//; s/^'//; s/'\$//"; }

step "Publishing ids"
log "Find them on your Modrinth / CurseForge project pages (leave blank to unset)."
MODRINTH="$(ask 'Modrinth project id' "$(cur MODRINTH_ID)")"
CURSEFORGE="$(ask 'CurseForge project id' "$(cur CURSEFORGE_ID)")"

# MODRINTH_ID unquoted, CURSEFORGE_ID single-quoted, matching the template's style
M="$MODRINTH" perl -i -pe 's/^(\s*MODRINTH_ID:).*/"$1 ".$ENV{M}/e' "$WORKFLOW"
C="'$CURSEFORGE'" perl -i -pe 's/^(\s*CURSEFORGE_ID:).*/"$1 ".$ENV{C}/e' "$WORKFLOW"

success "updated $WORKFLOW  (MODRINTH_ID=${MODRINTH:-<empty>}, CURSEFORGE_ID=${CURSEFORGE:-<empty>})"

step "Activate CI"
# .github/active gates every workflow; flipping the bare boolean line to `true`
# is what turns build/publish/version-guard on for this repo.
ACTIVE=".github/active"
if [ -f "$ACTIVE" ]; then
	perl -i -pe 's/^\s*(true|false)\s*$/true/' "$ACTIVE"
	success "CI enabled ($ACTIVE = true) - build, publish and version-guard now run."
else
	warn "$ACTIVE not found - create it containing 'true' to enable the workflows."
fi

printf '%s\n' "Remember the repo Actions secrets: MODRINTH_TOKEN + CURSEFORGE_TOKEN."

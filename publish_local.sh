#!/usr/bin/env bash
# Run after changing mod version, because Gradle expects the published library
# to already exist when configuring :example. Using '--configure-on-demand'
# avoids configuring :example until after the library has been published.
#
# Usage:
#   ./fix.sh
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/scripts/lib.sh"
cd_repo_root

step "Publishing Blueprint UI to Maven Local (core + processor) ..."
run ./gradlew :core:publishToMavenLocal :processor:publishToMavenLocal --configure-on-demand

success "Blueprint UI published to Maven Local."

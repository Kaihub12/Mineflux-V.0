#!/usr/bin/env bash
set -euo pipefail
MINEFLUX_ASCENSION_MODE=journey bash "$(dirname "$0")/test_ascension_lease_server.sh"

#!/usr/bin/env bash

# Lightweight Maven wrapper script for this project.
# It simply delegates to the locally installed `mvn` binary.

set -euo pipefail

if command -v mvn >/dev/null 2>&1; then
  mvn "$@"
else
  echo "Apache Maven is required to run this project. Please install Maven and ensure it is on your PATH." >&2
  exit 1
fi


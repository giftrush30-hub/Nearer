#!/usr/bin/env bash
set -euo pipefail

# Keep legacy product identity and its former website out of shipped Android code.
scan_paths=(
  "app/src/main"
  "app/src/test"
  "app/build.gradle.kts"
)

if grep -RniE 'GiftRush|giftrush|giftrushglobal|giftrush30-hub' "${scan_paths[@]}" | grep -v 'nearer.giftrush.online.session.v1'; then
  echo "Legacy product branding or destination found in Android app sources."
  exit 1
fi

required_config=(
  "nearerApiBaseUrl"
  "nearerUpdateDownloadHost"
  "nearerReleasesUrl"
)
for key in "${required_config[@]}"; do
  if ! grep -q "$key" app/build.gradle.kts; then
    echo "Missing required NeaRer endpoint configuration: $key"
    exit 1
  fi
done

echo "NeaRer branding guard passed."

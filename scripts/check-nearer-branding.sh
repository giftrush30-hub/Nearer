#!/usr/bin/env bash
set -euo pipefail

# Prevent legacy product branding from reappearing in shipped Android sources.
# The one excluded Keystore alias is intentionally retained only to decrypt
# existing encrypted sessions; it is never displayed to members.
scan_paths=(
  "app/src/main"
  "app/src/test"
)

if grep -RniE --exclude='NeaRerOnlineSessionStore.kt' 'GiftRush|giftrush|giftrushglobal|giftrush30-hub' "${scan_paths[@]}"; then
  echo "Legacy product branding or member-facing destination found in Android app sources."
  exit 1
fi

# The explicitly approved NeaRer GitHub Releases URL is configured in Gradle.
# Continue rejecting the former GiftRush public host there.
if grep -niE 'GiftRush|giftrushglobal' app/build.gradle.kts; then
  echo "Legacy GiftRush branding or public host found in Android build configuration."
  exit 1
fi

required_config=(
  "nearerApiBaseUrl"
  "nearerUpdateDownloadHost"
  "nearerReleasesUrl"
  "nearerVoiceBucketName"
)
for key in "${required_config[@]}"; do
  if ! grep -q "$key" app/build.gradle.kts; then
    echo "Missing required NeaRer endpoint configuration: $key"
    exit 1
  fi
done

if grep -E '^(nearerUpdateDownloadHost|nearerReleasesUrl)=.*(giftrush|github.com)' gradle.properties; then
  echo "Public NeaRer destinations must not use the legacy host or repository URL."
  exit 1
fi

echo "NeaRer branding guard passed."

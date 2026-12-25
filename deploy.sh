#!/usr/bin/env bash
set -euo pipefail

ARTIFACT_NAME="scam-shield-debug-apk"
DOWNLOAD_DIR=".apk_download"

if ! command -v gh >/dev/null 2>&1; then
  echo "Error: GitHub CLI (gh) is not installed."
  exit 1
fi

if ! command -v adb >/dev/null 2>&1; then
  echo "Error: adb is not installed."
  exit 1
fi

BRANCH=$(git rev-parse --abbrev-ref HEAD)
echo "Checking latest workflow run on branch: $BRANCH"

RUN_ID=$(gh run list --branch "$BRANCH" --limit 1 --json databaseId --jq '.[0].databaseId')
if [ -z "$RUN_ID" ]; then
  echo "Error: No workflow run found for branch $BRANCH."
  exit 1
fi

echo "Waiting for GitHub Actions run $RUN_ID..."
gh run watch "$RUN_ID" --exit-status

rm -rf "$DOWNLOAD_DIR"
mkdir -p "$DOWNLOAD_DIR"

echo "Downloading APK artifact..."
gh run download "$RUN_ID" --name "$ARTIFACT_NAME" --dir "$DOWNLOAD_DIR"

APK_PATH=$(find "$DOWNLOAD_DIR" -name "*.apk" | head -n 1)
if [ -z "$APK_PATH" ]; then
  echo "Error: No APK found in downloaded artifact."
  exit 1
fi

echo "Installing $APK_PATH via adb..."
adb install -r "$APK_PATH"
echo "Done!"

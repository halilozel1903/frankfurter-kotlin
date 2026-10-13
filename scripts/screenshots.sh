#!/usr/bin/env bash
# Captures README screenshots of the Wear OS sample on a running Wear OS emulator (large round).
#
# Every screenshot shows LIVE data: the sample opens one screen from the `scene` extra and loads today's rates from
# api.frankfurter.dev with no cache, exactly like a normal launch. There are no recorded responses to fall back on.
# Each scene logs SCENE_READY once its live data is on screen; SCENE_FAILED (offline, an HTTP error) or a timeout
# fails the run, so CI goes red instead of committing an error screen. Every capture must also be the resumed
# activity, show the scene's text and pass the blank image check.
set -euo pipefail
source "$(dirname "$0")/screenshot-lib.sh"

# Text each scene shows once loaded; none of it appears on the loading or error screens.
expected_text() {
  case "$1" in
    converter) echo "1 EUR = " ;;
    rates) echo "1 EUR buys" ;;
    chart) echo "30 days" ;;
    picker) echo "Convert to" ;;
  esac
}

install_sample
for scene in converter rates chart picker; do
  fresh_launch --es scene "$scene"
  wait_for_scene "$scene"
  capture "wear-$scene" "$(expected_text "$scene")"
done

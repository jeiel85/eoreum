#!/bin/bash
# Draws the screens without a device: tools/preview.sh <folder for the pictures> ["Name Name"]
# (the previews are in app/src/debug/.../ui/Previews.kt; needs the Android CLI, `android`)
set -e
cd "$(dirname "$0")/.."
out="${1:?where to put the pictures}"; mkdir -p "$out"
P=com.jeiel85.eoreum.ui.PreviewsKt
android preview render --output "$(cygpath -w "$out" 2>/dev/null || echo "$out")" \
  $(for name in ${2:-First Going Second Later Paused Counting Over Rules Wide Small Mark Menu MenuGoing HowTo HowTo2 HowTo3 HowTo4 HowTo5 HowToWide Setting SettingSale SettingOwned Credit MenuWide MenuSmall MenuLarge}; do echo "--fqn $P.$name"; done) :app

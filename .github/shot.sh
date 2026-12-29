#!/bin/bash
./gradlew runClient --args="--width 1280 --height 720" > run.log 2>&1 &
for i in $(seq 1 360); do
  if grep -q RAZE_GUI_OPEN run.log; then sleep 5; cp run/screenshots/*.png shot.png; break; fi
  sleep 1
done
pkill -f KnotClient || true

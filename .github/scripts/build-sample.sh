#!/usr/bin/env bash
# Builds one backend add-on and a sample app; error lines become annotations.
r="$1"
run() { "$@" >build.log 2>&1 || { echo "::error::$({ grep -E '^e: |error:|ERROR:|Error:' build.log; sed -n '/What went wrong/,/\* Try/p' build.log; } | head -16 | cut -c1-220 | tr '\n' '~')"; exit 1; }; }
run ./gradlew --no-parallel ":server-$r:assembleRelease" :cli:installDist -PserverAbis=x86_64
run cli/build/install/cli/bin/cli --template "server-$r"/build/outputs/apk/release/*.apk \
  --runtime "$r" --local-dir "samples/$r" --name Smoke --package com.webapp.smoke --out smoke.apk \
  --admin-password smoke-test-pass --env-file .github/scripts/smoke.env

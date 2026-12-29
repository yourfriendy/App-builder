#!/usr/bin/env bash
# Downloads a static PHP CLI (static-php-cli "common" build, includes SQLite) as server-php/src/main/jniLibs/<abi>/libphp.so
set -euo pipefail
abi="${1:?usage: fetch-php.sh arm64-v8a|x86_64}"
case "$abi" in arm64-v8a) arch=aarch64 ;; x86_64) arch=x86_64 ;; *) echo "unsupported ABI $abi" >&2; exit 1 ;; esac
base="https://dl.static-php.dev/static-php-cli/common"
listing="$(curl -fsSL --retry 3 "$base/?format=json")"
name="$(printf '%s' "$listing" | python3 -c "
import sys, json, re
items = json.load(sys.stdin)
names = [str(i.get('name', i.get('path', ''))).split('/')[-1] for i in items]
best = sorted((tuple(map(int, m.groups())), n) for n in names for m in [re.fullmatch(r'php-(8)\.(3)\.(\d+)-cli-linux-$arch\.tar\.gz', n)] if m)
print(best[-1][1])
")"
echo "Using $name"
dir="$(cd "$(dirname "$0")" && pwd)/src/main/jniLibs/$abi"
mkdir -p "$dir"
curl -fsSL --retry 3 "$base/$name" | tar -xzf - -C "$dir" php
mv "$dir/php" "$dir/libphp.so"
ls -la "$dir/libphp.so"

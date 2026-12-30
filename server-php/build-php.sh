#!/usr/bin/env bash
# Compiles PHP (CLI, with SQLite) using the Android NDK into src/main/jniLibs/<abi>/libphp.so.
# A bionic build is needed: prebuilt static Linux binaries are killed by Android's syscall filter.
set -euo pipefail
abi="${1:?usage: build-php.sh arm64-v8a|x86_64}"
case "$abi" in arm64-v8a) triple=aarch64-linux-android ;; x86_64) triple=x86_64-linux-android ;; *) exit 2 ;; esac
PHP=8.3.15
SQLITE=sqlite-autoconf-3450300
here="$(cd "$(dirname "$0")" && pwd)"
out="$here/src/main/jniLibs/$abi/libphp.so"
[ -f "$out" ] && { echo "cached $out"; exit 0; }
ndk="${ANDROID_NDK_LATEST_HOME:-${ANDROID_NDK_ROOT:?NDK not found}}"
tc="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
export CC="$tc/${triple}26-clang" CXX="$tc/${triple}26-clang++" AR="$tc/llvm-ar" RANLIB="$tc/llvm-ranlib" STRIP="$tc/llvm-strip"
work="$(mktemp -d)"; prefix="$work/prefix"; cd "$work"

curl -fsSL --retry 3 "https://www.sqlite.org/2024/$SQLITE.tar.gz" | tar xz
(cd $SQLITE && CFLAGS="-O2 -fPIC" ./configure --host="$triple" --prefix="$prefix" --disable-shared --enable-static >/dev/null && make -j4 >/dev/null && make install >/dev/null)

curl -fsSL --retry 3 "https://www.php.net/distributions/php-$PHP.tar.gz" | tar xz
cd "php-$PHP"
# bionic lacks the resolver functions PHP's configure assumes
export ac_cv_func_res_nsearch=no ac_cv_func_res_search=no ac_cv_func_dns_search=no php_cv_func_res_nsearch=no
export SQLITE_CFLAGS="-I$prefix/include" SQLITE_LIBS="-L$prefix/lib -lsqlite3 -lm -ldl"
./configure --host="$triple" --disable-all --enable-cli --disable-cgi --disable-phpdbg --without-pear \
  --enable-pdo --with-pdo-sqlite --with-sqlite3 --enable-session --enable-filter --enable-ctype --enable-tokenizer >configure.log
# Android has no resolver API: build without dns_get_record() and friends (gethostbyname still works)
sed -i -E 's@^#define (HAVE_(RES_[A-Z_]+|DNS_[A-Z_]+|FULL_DNS_FUNCS|DN_[A-Z_]+)) .*@/* #undef \1 */@' main/php_config.h
# bionic has no getdtablesize()
grep -rl 'getdtablesize()' main ext/standard | xargs -r sed -i 's/getdtablesize()/((int) sysconf(_SC_OPEN_MAX))/g'
make -k -j"$(nproc)" cli >make.log
mkdir -p "$(dirname "$out")"
cp sapi/cli/php "$out"
"$STRIP" "$out"
ls -la "$out"

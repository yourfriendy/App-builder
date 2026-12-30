#!/usr/bin/env bash
server-php/build-php.sh "$1" >php.log 2>&1 || { echo "::error::$(grep -E '^[^ ].*(error:)|fatal error' php.log | head -8 | cut -c1-200 | tr '\n' '~')$(tail -3 php.log | cut -c1-200 | tr '\n' '~')"; exit 1; }

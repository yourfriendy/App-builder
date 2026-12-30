#!/usr/bin/env bash
server-php/build-php.sh "$1" >php.log 2>&1 || { echo "::error::$(grep -iE 'error:|error |\*\*\*|not found|undefined' php.log | head -14 | cut -c1-200 | tr '\n' '~')$(tail -3 php.log | cut -c1-200 | tr '\n' '~')"; exit 1; }

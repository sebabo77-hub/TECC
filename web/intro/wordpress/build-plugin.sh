#!/usr/bin/env bash
#
# Składa gotową do wgrania wtyczkę WordPressa: wordpress/asc-intro.zip
# (Panel WP → Wtyczki → Dodaj nową → Wyślij wtyczkę na serwer)

set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(dirname "$HERE")"
STAGE="$(mktemp -d)"
trap 'rm -rf "$STAGE"' EXIT

mkdir -p "$STAGE/asc-intro"
cp "$HERE/asc-intro/asc-intro.php" "$STAGE/asc-intro/"
cp "$ROOT/asc-intro.js" "$ROOT/asc-intro.css" "$STAGE/asc-intro/"
cp -r "$ROOT/assets" "$STAGE/asc-intro/assets"

rm -f "$HERE/asc-intro.zip"
( cd "$STAGE" && zip -qr "$HERE/asc-intro.zip" asc-intro )

echo "Gotowe: $HERE/asc-intro.zip"
unzip -l "$HERE/asc-intro.zip"

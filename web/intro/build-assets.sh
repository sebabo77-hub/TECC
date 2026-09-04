#!/usr/bin/env bash
#
# Przygotowanie plików wideo do animacji powitalnej.
#
#   ./build-assets.sh /sciezka/do/oryginalu.mp4
#
# Z pliku źródłowego powstają trzy pliki w katalogu assets/:
#   intro.mp4        — wersja główna (ekrany desktop i telefony hi-res)
#   intro-640.mp4    — wersja lekka (wolne łącza, wąskie ekrany)
#   intro-poster.jpg — pierwsza klatka, wyświetlana zanim wideo ruszy
#
# Wymaga ffmpeg (https://ffmpeg.org). Sprawdzone na ffmpeg 7.0.

set -euo pipefail

SRC="${1:?Podaj ścieżkę do pliku źródłowego, np. ./build-assets.sh oryginal.mp4}"
OUT="$(cd "$(dirname "$0")" && pwd)/assets"
mkdir -p "$OUT"

# Oryginał z Kling AI ma 1056x1888 i znak wodny w prawym dolnym rogu.
# Kadrowanie ucina dolne 106 px razem ze znakiem — napis „ADVANCED SHOOTING
# CENTER" zostaje w całości. Dla innego materiału źródłowego zmień lub usuń CROP.
CROP="crop=1056:1782:0:0"

echo "→ intro.mp4"
ffmpeg -v error -y -i "$SRC" -vf "$CROP" \
  -c:v libx264 -profile:v main -pix_fmt yuv420p -crf 24 -preset slow \
  -movflags +faststart -c:a aac -b:a 96k -ac 2 "$OUT/intro.mp4"

echo "→ intro-640.mp4"
ffmpeg -v error -y -i "$SRC" -vf "$CROP,scale=640:-2" \
  -c:v libx264 -profile:v main -pix_fmt yuv420p -crf 26 -preset slow \
  -movflags +faststart -c:a aac -b:a 80k -ac 2 "$OUT/intro-640.mp4"

echo "→ intro-poster.jpg"
ffmpeg -v error -y -i "$SRC" -vf "$CROP,select=eq(n\,0),scale=528:-2" \
  -frames:v 1 -q:v 6 "$OUT/intro-poster.jpg"

ls -lh "$OUT"

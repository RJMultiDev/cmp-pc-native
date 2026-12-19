#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
version=m150-a3f509bf52
file="Skia-$version-linux-Release-x64.zip"
sha=03623be99d095b1426956b496cc291e397e96e189006aa131471d868c7c797de
out="$PWD/build/linux"
mkdir -p "$out"
archive="${1:-$out/$file}"
verify() { [[ -f "$1" ]] && [[ "$(sha256sum <"$1" | cut -d' ' -f1)" == "$sha" ]]; }
if ! verify "$archive"; then
    if [[ $# -gt 0 ]]; then echo "Missing archive or SHA-256 mismatch: $archive" >&2; exit 1; fi
    tmp=$(mktemp "$out/skia.XXXXXXXX")
    trap 'rm -f "$tmp"' EXIT
    curl -fL --retry 3 "https://github.com/JetBrains/skia/releases/download/$version/$file" -o "$tmp"
    verify "$tmp" || { echo "Skia SHA-256 mismatch" >&2; exit 1; }
    mv "$tmp" "$archive"
fi
unzip -qo "$archive" -d "$out/skia"
cmake -S linux -B "$out" -DSKIA_ROOT="$out/skia" -DCMAKE_CXX_COMPILER=clang++ -DCMAKE_BUILD_TYPE=Release
cmake --build "$out" --parallel "${CMAKE_BUILD_PARALLEL_LEVEL:-3}"

#!/usr/bin/env bash
# Verilen "yükleyici sürüm" satırlarını sırayla test jar'ı olarak derler; sonuçları build/logs/results-build.txt'e yazar.
cd "$(dirname "$0")/.."; R=build/logs/results-build.txt
while read -r l v; do [ -n "$v" ] && { dev/build-target.sh "$v" "$l" autotest >> $R; dev/build-target.sh "$v" "$l" >> build/logs/results-release.txt; }; done
echo "BİTTİ" >> $R

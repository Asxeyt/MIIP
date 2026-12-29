#!/usr/bin/env bash
# Bütün yayın jar'larını derler ve dist/ içine koyar. Önce native/build.sh çalışmış olmalı.
# Tek hedef için: dev/build-target.sh 1.20.1 forge
set -euo pipefail
cd "$(dirname "$0")"; ROOT=$PWD
test -f core/src/main/resources/miip/native/miip-win-x64.dll || { echo "Önce native/build.sh"; exit 1; }
export JAVA_HOME=${MIIP_GRADLE_JAVA:-$HOME/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home} GRADLE_USER_HOME="$ROOT/.toolchain/gradle-home"
if [ "${1:-}" != --collect ]; then
  (cd versions/forge-1.12.2 && "$ROOT/.toolchain/gradle-9.9.4/bin/gradle" --console=plain -q build)
  python3 -c "
import json
for v, t in json.load(open('versions/modern/matrix.json')).items():
    for l in ('fabric', 'forge', 'neoforge'):
        if t[l]: print(v, l)" | while read -r v l; do dev/build-target.sh "$v" "$l" < /dev/null; done
fi
V=$(cat VERSION); rm -rf dist; mkdir dist
find versions -path "*/libs/MIIP-*-$V.jar" ! -path "*autotest*" -exec cp {} dist/ \;
ls dist | wc -l

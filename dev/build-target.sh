#!/usr/bin/env bash
# Tek hedef derler. Kullanım: dev/build-target.sh 1.20.1 forge [autotest]
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
export JAVA_HOME=${MIIP_GRADLE_JAVA:-$HOME/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home} GRADLE_USER_HOME="$ROOT/.toolchain/gradle-home"
L="$ROOT/build/logs"; mkdir -p "$L"; LOG="$L/$2-$1${3:+-$3}.log"
if [ "$2 $1" = "forge 1.20.3" ]; then
  # Forge, bootstrap-dev 2.0.0'ı hiç yayınlamamış. Yalnızca derleme sınıf yolunda gerekir; 2.1.0'ı yerine koy.
  B=net/minecraftforge/bootstrap-dev; D="$ROOT/.toolchain/m2/$B/2.0.0"; mkdir -p "$D"
  [ -s "$D/bootstrap-dev-2.0.0.jar" ] || curl -fsSL -o "$D/bootstrap-dev-2.0.0.jar" "https://maven.minecraftforge.net/$B/2.1.0/bootstrap-dev-2.1.0.jar"
  echo '<project><modelVersion>4.0.0</modelVersion><groupId>net.minecraftforge</groupId><artifactId>bootstrap-dev</artifactId><version>2.0.0</version></project>' > "$D/bootstrap-dev-2.0.0.pom"
fi
cd "$ROOT/versions/modern"
if "$ROOT/.toolchain/gradle-9.9.4/bin/gradle" --console=plain build -Pmc=$1 -Ploader=$2 ${3:+-Pautotest} > "$LOG" 2>&1
then echo "OK   $2 $1"; else echo "FAIL $2 $1"; grep -aE "error:|warning: .*(target|mapping)|went wrong|^> .*[^:]$|symbol:" "$LOG" | sed "s#.*/miip/mc/##" | awk '!x[$0]++' | grep -vE "Run with|Get more|Task :|Configure|Compilation failed|Check your" | head -${ERR:-14} | cut -c1-220; fi

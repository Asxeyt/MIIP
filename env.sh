# Yerel derleme araçları (sisteme kurulmaz). Kullanım: source env.sh
MIIP_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
export RUSTUP_HOME="$MIIP_ROOT/.toolchain/rustup" CARGO_HOME="$MIIP_ROOT/.toolchain/cargo"
export PATH="$CARGO_HOME/bin:$MIIP_ROOT/.toolchain/zig:$PATH"

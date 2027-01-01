#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/vn/familytv/remote/{CommandParser,CommandExecutor,AdbLocal,ChannelVisualVerifier}.java tests/{ParserTest,ExecutorTest,AdbProtocolTest}.java
for t in ParserTest ExecutorTest AdbProtocolTest; do java -cp "$out" "vn.familytv.remote.$t"; done

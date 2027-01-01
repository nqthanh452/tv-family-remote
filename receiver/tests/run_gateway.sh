#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${JSON_JAR:?Set JSON_JAR to org.json json-20240303.jar for desktop-only test}"
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -cp "$JSON_JAR" -d "$out" app/src/main/java/vn/familytv/remote/Gateway.java tests/GatewayTest.java
java -cp "$out:$JSON_JAR" vn.familytv.remote.GatewayTest

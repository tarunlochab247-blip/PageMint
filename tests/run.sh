#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -d "$out" app/src/main/java/in/pagemint/scan/JpegPdf.java tests/PdfChecks.java
java -Djava.awt.headless=true -cp "$out" in.pagemint.scan.PdfChecks "$@"

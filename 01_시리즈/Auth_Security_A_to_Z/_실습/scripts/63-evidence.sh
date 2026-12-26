#!/usr/bin/env bash
# 배포 하나에 남길 근거를 만들어요. 진짜 배포는 하지 않고, 비밀값은 켤 때마다 지어내요.
set -e
cd "$(dirname "$0")/.."; export LC_ALL=C.UTF-8
[ -f java/target/run.path ] || mvn -q -B -ntp -f java/pom.xml process-classes
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
"${PY:-python3}" scripts/63_evidence.py "$tmp"

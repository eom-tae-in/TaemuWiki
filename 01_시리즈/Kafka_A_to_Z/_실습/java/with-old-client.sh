#!/usr/bin/env bash
# 이 책의 자바 코드를 Kafka 3.8.1의 라이브러리로 컴파일해서, 그 버전에 없는 이름을 모아요. 실행하지는 않아요.
#   ./setup.sh upgrade && ./java/with-old-client.sh
cd "$(dirname "$0")/.." || exit 2
OLD=$PWD/.runtime/kafka_2.13-3.8.1/libs; [ -d "$OLD" ] || { echo "먼저 ./setup.sh upgrade 를 해요"; exit 2; }
OUT=$(mktemp -d /tmp/kf-old.XXXXXX); trap 'rm -rf "$OUT"' EXIT
REST=$(tr ':' '\n' < java/build/run.path | grep '\.jar$' | grep -v '/org.apache.kafka/' | tr '\n' ':')   # Kafka를 뺀 나머지
FILES=$(find java/src/main/java -name '*.java')
javac -proc:none -nowarn -encoding UTF-8 -Xmaxerrs 1000 -d "$OUT" -cp "$OLD/*:$REST" $FILES > "$OUT/log" 2>&1
python3 -I - "$OUT/log" "$(wc -w <<< "$FILES")" <<'PY'
import re, sys
from collections import defaultdict
where, now = defaultdict(set), None
for line in open(sys.argv[1], encoding='utf-8'):
    if m := re.search(r'java/src/main/java/(\S+)\.java:\d+: error: (.*)', line):
        now = m[1]; why = m[2]
        if m := re.search(r'package (\w+) does not exist', why): where[m[1]].add(now)
        if 'ByteBufferAccessor' in why: where['ByteBufferAccessor'].add(now)
    elif now and (m := re.search(r'symbol:\s+(?:class|variable|method)\s+(\S+)', line)): where[m[1]].add(now)
names = {'GROUP': 'ConfigResource.Type.GROUP'}
files = set().union(*where.values()) if where else set()
print(f'자바 파일 {sys.argv[2]}개 가운데 3.8.1로 컴파일되지 않는 것 {len(files)}개')
for name, used in sorted(where.items(), key=lambda x: (-len(x[1]), x[0])): print(f'  {names.get(name, name):<26}{", ".join(sorted(used))}')
PY

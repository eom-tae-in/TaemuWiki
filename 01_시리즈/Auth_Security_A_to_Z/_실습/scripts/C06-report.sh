#!/usr/bin/env bash
# C06: 기준 코드의 시험 가운데 대여 시험만 돌리고, 원출력 대신 이름과 결과만 담은 보고서를 만들어요.
set -e
cd "$(dirname "$0")/.."; export LC_ALL=C.UTF-8
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT; cp -r lab10/. "$tmp"
( cd "$tmp" && mvn -q -B -ntp test -Dtest=RentalTest > raw.txt 2>&1 ) || true
"${PY:-python3}" - "$tmp" <<'PY'
import pathlib, re, sys, xml.etree.ElementTree as ET
root = pathlib.Path(sys.argv[1]); n = bad = 0
for f in sorted((root / 'target/surefire-reports').glob('TEST-*.xml')):
    for t in ET.parse(f).getroot().iter('testcase'):
        kind = next((c.tag for c in t if c.tag in ('failure', 'error', 'skipped')), None); n += 1; bad += kind in ('failure', 'error')
        why = next((c.get('type') for c in t if c.tag == kind), '') if kind else ''      # 오류의 종류만. 메시지와 화면 출력은 싣지 않아요
        print({None: '통과', 'skipped': '건너뜀'}.get(kind, '실패'), t.get('classname').split('.')[-1], t.get('name'), why or '')
print(f'시험 {n}개, 실패 {bad}개')
raw = '\n'.join(p.read_text(errors='replace') for p in [root / 'raw.txt', *(root / 'target/surefire-reports').glob('*')])
print('원출력에 토큰 모양의 글자가 있나:', '있음' if re.search(r'eyJ[\w-]+\.[\w-]+\.', raw) else '없음', '/ 이 보고서에는 넣지 않았어요')
PY

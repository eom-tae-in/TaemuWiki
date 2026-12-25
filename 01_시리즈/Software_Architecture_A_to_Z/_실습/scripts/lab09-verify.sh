# 지시서 9.3절: 기준 코드를 새 폴더에 복사해 처음부터 빌드하고 시험해요
cd "$(dirname "$0")/../lab09" || exit 2
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT; cp -r pom.xml src "$work"; cd "$work" || exit 2
mvn -B -ntp clean verify > log.txt 2>&1; code=$?
grep -E '^\[(INFO|ERROR|WARNING)\] (Tests run:|BUILD)' log.txt | sed -E 's/, Time elapsed: [0-9.]+ s//; s/^\[[A-Z]+\] //'
python3 - <<'PY'
import glob, xml.etree.ElementTree as ET
for f in sorted(glob.glob('target/surefire-reports/TEST-*.xml')):
    for c in ET.parse(f).iter('testcase'):
        bad = any(c.find(t) is not None for t in ('failure', 'error', 'skipped'))
        print(' ', '실패' if bad else '통과', c.get('classname').split('.')[-1] + '.' + c.get('name'))
PY
exit $code

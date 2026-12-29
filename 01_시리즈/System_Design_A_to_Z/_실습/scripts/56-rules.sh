# 업무 규칙 일곱 가지를 V1으로 시험해요. 진짜 PostgreSQL만 있으면 돼요. 먼저 ./box up pg
. ./capstone.sh; cap_db; cd capstone; ./gradlew -q test --rerun --tests modutta.RulesTest > /dev/null 2>&1; echo "시험의 종료 코드 $?"
python3 - <<'P'
import xml.etree.ElementTree as X
t = X.parse("build/test-results/test/TEST-modutta.RulesTest.xml").getroot()
for c in sorted(t.findall("testcase"), key=lambda c: c.get("name")):
    print("  통과  " if c.find("failure") is None and c.find("error") is None else "  실패  ", c.get("name").replace("()", ""))
P

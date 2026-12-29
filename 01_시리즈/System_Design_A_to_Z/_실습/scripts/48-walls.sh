# 모듈 경계 검사를 돌리고, 시험이 남긴 말만 꺼내 봐요. DB는 필요 없어요
cd capstone; ./gradlew -q test --rerun --tests modutta.ModulesTest --tests modutta.BrokenWallsTest > /dev/null 2>&1; echo "시험의 종료 코드 $?"
python3 - <<'P'
import re, xml.etree.ElementTree as X
for f, title in (("modutta.ModulesTest", "[통합 프로젝트]"), ("modutta.BrokenWallsTest", "[일부러 어긴 앱]")):
    t = X.parse(f"build/test-results/test/TEST-{f}.xml").getroot(); print(title)
    for c in t.findall("testcase"): print("  통과  " if c.find("failure") is None else "  실패  ", c.get("name").replace("()", ""))
    said = [l.strip() for l in re.sub(r"->\s+Slice", "-> Slice", t.findtext("system-out")).splitlines() if "INFO" not in l]
    if "Broken" in f: said = list(dict.fromkeys(l for l in said if l.startswith(("- Cycle", "- Module"))))      # 같은 말이 여러 번 나와서 한 번씩만
    print("\n".join("    " + l.replace(" depends on", "\n      depends on") for l in said if l))
P

"""24장: 배포 전 자동 관문이에요. 저장해 둔 기준과 비교하고, 실패하면 종료 코드 1을 내요.

python3 -m evals.ci            기준과 비교
python3 -m evals.ci --update   지금 결과를 새 기준으로 저장 (바뀐 줄을 사람이 검토하고 커밋해요)
"""
import json
import sys
from pathlib import Path

from evals.run_eval import agent, run_suite
from garam import models
from garam.release import gate

BASELINE = Path(__file__).with_name("baseline.json")


def score(system=None):
    rows = run_suite(system or agent(models.happy_model), ("data", "fault"))
    return {c["id"]: {"ok": not wrong, "security": c.get("security", False)}
            for c, _, wrong in rows}


def main(argv):
    new = score()
    if "--update" in argv:
        BASELINE.write_text(json.dumps(new, indent=1) + "\n", "utf-8")
        print(f"기준을 새로 저장했어요: {len(new)}건")
        return 0
    result = gate(json.loads(BASELINE.read_text("utf-8")), new)
    print(f"사례 {len(new)}건:", "통과" if result["pass"] else "막음")
    for reason in result["reasons"]:
        print("  " + reason)
    return 0 if result["pass"] else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))

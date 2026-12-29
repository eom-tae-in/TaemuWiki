"""모델 없이 답하는 기준선이에요. 정해진 표현만 읽을 수 있어요."""
import json
import re

from .answer import Answer, compose
from .tools import ToolCall

_COUNT = {"한": 1, "두": 2, "세": 3, "네": 4, "다섯": 5}


def parse(text):
    """질문에서 숫자 조건을 뽑아요. 하나라도 못 찾으면 None이에요."""
    walk = re.search(r"(\d+)\s*m", text)
    bikes = re.search(r"(\d+|한|두|세|네|다섯)\s*대(?!여)", text)
    fee = re.search(r"(\d+)\s*분권으로\s*(\d+)\s*분", text)
    if "가람역 2번 출구" not in text or not (walk and bikes and fee):
        return None
    n = bikes.group(1)
    return {
        "station": {"origin": "GARAM_EXIT_2", "max_walk_m": int(walk.group(1)),
                    "min_bikes": _COUNT.get(n) or int(n)},
        "fee": {"pass_minutes": int(fee.group(1)), "ride_minutes": int(fee.group(2))},
    }


def run_baseline(question, ctx, executor, log):
    """고정된 순서로 도구 두 개를 실행해요. 모델 호출은 0번이에요."""
    log.emit("request_received", user_text=question)
    return answer_by_code(question, ctx, executor, log)


def answer_by_code(question, ctx, executor, log):
    """모델이 끊긴 워크플로도 여기로 와요(25장). 못 읽으면 None이에요."""
    if "예약" in question:
        answer = Answer(unsupported="reservation")
    else:
        asked = parse(question)
        if asked is None:
            log.emit("parse_failed")
            return None
        plan = [("c1", "find_station", asked["station"]),
                ("c2", "quote_overage_fee", asked["fee"])]
        answer = compose([executor.execute(ctx, ToolCall(i, name, json.dumps(args), "code"))
                          for i, name, args in plan])
    log.emit("answer_checked", outcome=answer.outcome, evidence=answer.evidence,
             extra_fee_per_person_krw=answer.fee.get("extra_fee_per_person_krw"))
    return answer

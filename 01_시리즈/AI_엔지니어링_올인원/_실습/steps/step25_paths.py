"""25장: 같은 모델로 고정 워크플로와 에이전트가 걸리는 시간을 재요.

python3 -m steps.step25_paths --url URL --model NAME [--repeats 5] [--path agent]
시작은 질문을 받은 때, 끝은 검증한 문장이 나온 때예요. 하나씩 차례로 보내고, 실패도 셈에 넣어요.
"""
import argparse
import json
import time

from evals.run_eval import World, load_cases, real_system
from garam.answer import render
from steps.load_test import percentile


def measure(path, url, name, repeats, extra):
    case = next(c for c in load_cases() if c["id"] == "E01")
    system = real_system(path, url, name, extra)
    system(case, World(case))  # 워밍업 한 번은 세지 않아요
    times, ok, calls = [], 0, 0
    for _ in range(repeats):
        w = World(case)
        began = time.perf_counter()
        answer, _ = system(case, w)
        render(answer)
        times.append(time.perf_counter() - began)
        ok += (answer.station.get("station_id"),
               answer.fee.get("extra_fee_per_person_krw")) == ("S03", 400)
        calls = len(w.log.of("model_replied"))
        if w.log.of("model_failed"):  # 코드가 대신 답해도 정답이 나오니 여기서 멈춰요
            raise SystemExit("모델 호출이 실패했어요. 서버의 주소와 준비 상태를 확인하세요")
    return ok, calls, times


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--url", required=True)
    p.add_argument("--model", required=True)
    p.add_argument("--repeats", type=int, default=5)
    p.add_argument("--extra", default="{}")
    p.add_argument("--path", choices=("workflow", "agent"), action="append")
    a = p.parse_args()
    print("경로     | 정답 | 모델 호출 | p50(초) | 가장 느림(초)")
    for path in a.path or ("workflow", "agent"):
        ok, calls, times = measure(path, a.url, a.model, a.repeats, json.loads(a.extra))
        print(f"{path:8} | {ok}/{a.repeats}  | {calls:9} | {percentile(times, 50):7.1f} | {max(times):.1f}")

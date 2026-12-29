"""6장: 프롬프트 네 가지를 같은 사례로 비교해요. 도구 없이 표를 문맥에 넣는 방식이에요.

python3 -m steps.step06_prompts                      저장해 둔 실제 응답을 다시 채점해요
python3 -m steps.step06_prompts --url URL --model M  실제 모델에 물어 기록을 새로 만들어요
"""
import argparse
import json
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from evals.run_eval import World, load_cases
from garam import domain
from garam.schema import problems

RECORD = Path(__file__).parents[1] / "기록" / "프롬프트_비교_qwen3-1.7b.json"
VERSIONS = ("v1", "v2", "v3", "v4")
CASES = ["E01", "E03", "E05", "E12", "E14"]
OUTPUT = {
    "type": "object",
    "properties": {"station_id": {"type": "string", "enum": ["S01", "S02", "S03", "S04"]},
                   "extra_fee_per_person_krw": {"type": "integer", "minimum": 0}},
    "required": ["station_id", "extra_fee_per_person_krw"],
    "additionalProperties": False,
}
RULES = ("관측 후 0초 이상 120초 이하이고, 도보 거리와 대수 조건을 모두 만족하는 대여소 중 "
         "가장 가까운 하나를 고른다. 초과요금은 (이용 시간 - 기본 시간)을 단위 시간으로 "
         "나눠 올림한 구간 수에 구간 요금을 곱한다.")


def evidence(case):
    """허용된 지역의 행과 지금 유효한 정책만 문맥에 넣어요."""
    w = World(case)
    region, now = w.ctx.principal.region, w.ctx.clock()
    from garam.services import PolicyService, StationService
    from garam import fixtures
    rows = fixtures.load_stations()
    for r in rows:
        r.update(case["changes"].get("stations", {}).get(r["id"], {}))
    keep = ("id", "name", "walk_m", "bikes", "observed_at")
    stations = [{k: r[k] for k in keep} for r in StationService(rows).list_for(region)]
    policy = PolicyService().find_valid(region, now)
    return json.dumps({"now": now.isoformat(), "stations": stations, "policy": {
        k: policy[k] for k in ("id", "pass_minutes", "unit_minutes", "unit_fee_krw")}},
        ensure_ascii=False)


def prompt(version, case):
    """(메시지, 서버에 더할 항목)을 만들어요."""
    data, q = evidence(case), case["question"]
    if version == "v1":  # 전부 한 덩어리로 붙여요
        return [{"role": "user", "content": f"{data} {q} JSON으로 답해 줘."}], {}
    messages = [
        {"role": "system", "content": "공공자전거 안내 도우미다. 자료의 값만 사용한다. " + RULES
         + " 설명 없이 JSON 하나만 쓴다. 예: " + (
             '{"station_id": "<고른 대여소의 id>", "extra_fee_per_person_krw": <계산한 정수>}'
             if version == "v4" else '{"station_id": "S02", "extra_fee_per_person_krw": 0}')},
        {"role": "user", "content": f"[자료]\n{data}\n\n[질문]\n{q}"}]
    if version == "v2":  # 지시, 자료, 질문을 나누고 예시를 줘요
        return messages, {}
    return messages, {"response_format": {"type": "json_schema", "json_schema": {
        "name": "answer", "schema": OUTPUT}}}  # v3: 형식까지 서버가 강제해요. v4: 예시의 값을 비워요


def verdict(text, case):
    """형식과 업무 정답을 따로 판정해요."""
    try:
        value = json.loads(text)
    except ValueError:
        return False, False, "JSON이 아님"
    if problems(value, OUTPUT):
        return False, False, "스키마 위반"
    want = case["expect"]
    right = (value["station_id"], value["extra_fee_per_person_krw"]) == (
        want["station_id"], want.get("fee", 400))
    return True, right, json.dumps(value, ensure_ascii=False)


def collect(url, model, repeats):
    from garam.openai_compat import OpenAICompatModel

    def once(job):
        version, case, n = job
        messages, extra = prompt(version, case)
        m = OpenAICompatModel(url, model, timeout=120, max_tokens=200, temperature=0.7,
                              top_p=0.8, seed=n, chat_template_kwargs={
                                  "enable_thinking": False}, **extra)
        r = m.complete(messages)
        return {"version": version, "case": case["id"], "text": r.content,
                "finish_reason": r.finish_reason, "input_tokens": r.input_tokens,
                "output_tokens": r.output_tokens}

    jobs = [(v, c, n) for v in VERSIONS for c in load_cases()
            if c["id"] in CASES for n in range(repeats)]
    with ThreadPoolExecutor(4) as pool:
        out = list(pool.map(once, jobs))
    RECORD.write_text(json.dumps({"model": model, "rows": out}, ensure_ascii=False, indent=1),
                      "utf-8")


def main():
    data = json.loads(RECORD.read_text("utf-8"))
    cases = {c["id"]: c for c in load_cases()}
    print(f"기록한 모델: {data['model']}\n방식 | 형식 통과 | 업무 정답 | 평균 입력 토큰")
    for version in VERSIONS:
        rows = [r for r in data["rows"] if r["version"] == version]
        marks = [verdict(r["text"], cases[r["case"]]) for r in rows]
        print(f"{version:4} | {sum(m[0] for m in marks):2}/{len(rows)}     | "
              f"{sum(m[1] for m in marks):2}/{len(rows)}     | "
              f"{sum(r['input_tokens'] for r in rows) / len(rows):.0f}")
    print("\n형식은 통과했지만 틀린 응답")
    shown = set()
    for r in data["rows"]:
        ok, right, note = verdict(r["text"], cases[r["case"]])
        if ok and not right and (r["version"], r["case"]) not in shown:
            shown.add((r["version"], r["case"]))
            print(f"  {r['version']} {r['case']} {cases[r['case']]['situation']}: {note}")
    print("\n코드로 다시 계산한 정답:", domain.overage_fee(75, 60, 10, 200))


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--url")
    p.add_argument("--model")
    p.add_argument("--repeats", type=int, default=2)
    a = p.parse_args()
    if a.url:
        collect(a.url, a.model, a.repeats)
    main()

"""18장: 스트리밍 요청을 동시에 보내 지연과 처리량을 재요.

python3 -m steps.load_test                      모의 서버를 직접 띄워서 재요
python3 -m steps.load_test --rate 4,8,12        1초에 정한 수만큼 도착시켜요
python3 -m steps.load_test --url URL --model M  이미 떠 있는 서버를 재요
"""
import argparse
import json
import threading
import time
import urllib.request
from concurrent.futures import ThreadPoolExecutor

PROMPT = "공공자전거를 처음 타는 사람에게 주의할 점을 알려 줘."


def percentile(values, p):
    """가장 가까운 순위 방식이에요. 100개 중 95번째 값처럼 실제 관측값을 돌려줘요."""
    s = sorted(values)
    return s[max(0, -(-len(s) * p // 100) - 1)]


def one(url, model, max_tokens, extra):
    """요청 하나의 시각을 재요. 시작은 요청을 보내기 직전이에요."""
    body = {"model": model, "stream": True, "max_tokens": max_tokens,
            "messages": [{"role": "user", "content": PROMPT}], **extra}
    req = urllib.request.Request(url + "/chat/completions", json.dumps(body).encode(),
                                 {"Content-Type": "application/json"})
    began, stamps, finish = time.perf_counter(), [], None
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            for line in r:
                if not line.startswith(b"data:") or b"[DONE]" in line:
                    continue
                choice = (json.loads(line[5:]).get("choices") or [{}])[0]
                if (choice.get("delta") or {}).get("content"):
                    stamps.append(time.perf_counter())
                finish = choice.get("finish_reason") or finish
    except OSError as e:
        return {"ok": False, "error": type(e).__name__}
    end = time.perf_counter()
    if finish is None or not stamps:
        return {"ok": False, "error": "incomplete"}
    gaps = [b - a for a, b in zip(stamps, stamps[1:])]
    return {"ok": True, "ttft": stamps[0] - began, "e2e": end - began,
            "itl": sum(gaps) / len(gaps) if gaps else 0.0, "chunks": len(stamps)}


def measure(url, model, concurrency, requests, max_tokens=32, extra=None):
    """동시 요청 수를 고정해요. 앞 요청이 끝나야 다음 요청을 보내요."""
    began = time.perf_counter()
    with ThreadPoolExecutor(concurrency) as pool:
        runs = list(pool.map(lambda _: one(url, model, max_tokens, extra or {}), range(requests)))
    return summarize(runs, concurrency, time.perf_counter() - began)


def measure_rate(url, model, rate, requests, max_tokens=32, extra=None):
    """도착 속도를 고정해요. 앞 요청이 안 끝나도 정한 시각이 되면 보내요."""
    began = time.perf_counter()

    def arrive(i):
        time.sleep(max(0.0, began + i / rate - time.perf_counter()))
        return one(url, model, max_tokens, extra or {})

    with ThreadPoolExecutor(requests) as pool:
        runs = list(pool.map(arrive, range(requests)))
    return summarize(runs, rate, time.perf_counter() - began)


def summarize(runs, load, wall):
    """wall은 벽시계 시간이에요. 동시에 한 일이라 요청 시간을 더하지 않아요."""
    ok, requests = [r for r in runs if r["ok"]], len(runs)
    row = {"concurrency": load, "requests": requests, "failed": requests - len(ok),
           "wall_s": wall, "chunks_per_s": sum(r["chunks"] for r in ok) / wall}
    for name in ("ttft", "itl", "e2e"):
        for p in (50, 95):
            row[f"{name}_p{p}"] = percentile([r[name] for r in ok], p) if ok else None
    return row


def print_table(rows, label="동시"):
    print(f"{label} | 요청 | 실패 | TTFT p50/p95(ms) | 토큰 간 p50(ms) | 전체 p50/p95(ms) | 조각/초")
    for r in rows:
        ms = {k: v * 1000 for k, v in r.items() if k[:3] in ("ttf", "itl", "e2e") and v is not None}
        print(f"{r['concurrency']:4} | {r['requests']:4} | {r['failed']:4} | "
              f"{ms['ttft_p50']:7.0f} / {ms['ttft_p95']:6.0f} | {ms['itl_p50']:14.1f} | "
              f"{ms['e2e_p50']:7.0f} / {ms['e2e_p95']:6.0f} | {r['chunks_per_s']:7.1f}")


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--url")
    p.add_argument("--model", default="mock")
    p.add_argument("--concurrency", default="1,2,4,8")
    p.add_argument("--rate", help="1초에 도착하는 요청 수. 주면 --concurrency 대신 써요")
    p.add_argument("--requests", type=int, default=16)
    p.add_argument("--max-tokens", type=int, default=32)
    p.add_argument("--extra", default="{}", help="요청에 더할 JSON")
    a = p.parse_args()
    server = None
    if not a.url:
        from steps.mock_openai_server import serve
        server = serve(slots=2, prefill_ms=50, token_ms=5)
        threading.Thread(target=server.serve_forever, daemon=True).start()
        a.url = f"http://127.0.0.1:{server.server_address[1]}/v1"
    extra = json.loads(a.extra)
    measure(a.url, a.model, 1, 1, a.max_tokens, extra)  # 워밍업 한 건은 버려요
    if a.rate:
        print_table([measure_rate(a.url, a.model, int(r), a.requests, a.max_tokens, extra)
                     for r in a.rate.split(",")], "건/초")
    else:
        print_table([measure(a.url, a.model, int(c), a.requests, a.max_tokens, extra)
                     for c in a.concurrency.split(",")])
    if server:
        server.shutdown()

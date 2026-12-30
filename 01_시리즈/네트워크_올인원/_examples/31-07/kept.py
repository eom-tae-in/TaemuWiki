"""kept    마지막 ride부터 Jaeger에 남은 빌리기 추적의 수, 1초 넘은 것, 오류로 끝난 것, 구간의 수"""
import collections, datetime, json, time, urllib.error, urllib.parse, urllib.request
time.sleep(17)                      # 앱이 모아 보내고(5초) 수집기가 고를 때(8초)까지 기다려요
clock = lambda t: datetime.datetime.fromtimestamp(t, datetime.UTC).strftime("%Y-%m-%dT%H:%M:%SZ")
form = {"query.service_name": "rental", "query.operation_name": "http post /rentals/{id}", "query.search_depth": 5000,
        "query.start_time_min": clock(int(open("/tmp/began").read())), "query.start_time_max": clock(time.time() + 60)}
traces = collections.defaultdict(list)
try:
    for part in json.load(urllib.request.urlopen("http://jaeger:16686/api/v3/traces?" + urllib.parse.urlencode(form)))["result"]["resourceSpans"]:
        for scope in part["scopeSpans"]:
            for s in scope["spans"]: traces[s["traceId"]].append(((int(s["endTimeUnixNano"]) - int(s["startTimeUnixNano"])) / 1e9, s.get("status", {}).get("code")))
except urllib.error.HTTPError: pass                  # 남은 것이 없으면 404로 답해요
slow = sum(max(took for took, _ in t) > 1 for t in traces.values()); bad = sum(any(code == 2 for _, code in t) for t in traces.values())
print(f"남은 추적 {len(traces):,}개, 1초 넘은 것 {slow}개, 오류 {bad}개, 구간 {sum(map(len, traces.values())):,}개")

"""표준 입력으로 받은 세 곳의 로그를 추적 번호로 이어요.
번호 없이: 빌리기마다 시간을 네 조각으로 나눠 P50과 P95를 적어요.  번호와 함께: 그 요청의 일을 시각 차례로 적어요"""
import collections, datetime, json, sys

front, begin, took, said = {}, collections.defaultdict(dict), collections.defaultdict(dict), collections.defaultdict(list)
for line in sys.stdin:
    who, _, text = line.partition(" ")
    try: row = json.loads(text)
    except ValueError: continue
    if who == "front": front[row["trace"]] = row
    elif "access" in row and "-" in row["access"][3:]:
        trace = row["access"].split("-")[1]; begin[trace][who] = row["begin"] / 1000; took[trace][who] = row["took"]
    elif row.get("traceId"): said[row["traceId"]].append((datetime.datetime.fromisoformat(row["@timestamp"]).timestamp(), who, row["message"]))

num = lambda text: 0.0 if text in ("", "-") else sum(float(x) for x in text.replace(":", ",").split(",") if x.strip() != "-") * 1000

if len(sys.argv) > 1:
    trace = sys.argv[1]; f = front[trace]; end = float(f["time"]); start = end - num(f["total"]) / 1000
    rows = [(start, "앞문", "첫 바이트를 받음"), (end, "앞문", f"답을 다 보냄 ({f['status']})")] + said[trace]
    rows += [(begin[trace][w], w, "톰캣이 읽기 시작") for w in begin[trace]] + [(begin[trace][w] + took[trace][w] / 1000, w, "톰캣이 끝냄") for w in begin[trace]]
    last = start
    for t, who, what in sorted(rows): print(f"{(t - start) * 1000:7.0f}ms  +{(t - last) * 1000:5.0f}  {who:7} {what}"); last = t
    sys.exit()

rides = [(t, f) for t, f in front.items() if f["path"].startswith("/rentals")]
parts = collections.OrderedDict((k, []) for k in ("전체", "손님에게서 받기", "앱에 연결하기", "앱의 문 앞에서 기다림", "대여 앱", "그 가운데 결제"))
for t, f in rides:
    if "rental" not in took[t]: continue
    total, conn, app = num(f["total"]), num(f["connect"]), num(f["app"])
    mine = took[t]["rental"]
    for k, v in zip(parts, (total, total - app, conn, max(0, app - conn - mine), mine, took[t].get("pay", 0))): parts[k].append(v)
print(f"빌리기 {len(rides)}건, 대여 앱에 기록이 없는 것 {sum('rental' not in took[t] for t, _ in rides)}건, 결제 앱에 기록이 없는 것 {sum('pay' not in took[t] for t, _ in rides)}건")
for k, v in parts.items():
    v.sort()
    if v: print(f"  {k:<13}\tP50 {v[len(v) // 2]:6.0f}ms   P95 {v[int(len(v) * .95)]:6.0f}ms")

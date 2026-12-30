"""하루 기록을 네 가지 규칙으로 훑어 알림이 몇 개 나고, 그 가운데 진짜가 몇 개인지 봐요.  find.py day.log"""
import collections, json, sys

rows = [json.loads(x) for x in open(sys.argv[1])]
def sec(r): h, m, s = map(int, r["t"].split(":")); return h * 3600 + m * 60 + s


def by_ip():                                                         # 한 주소가 10분에 10번 넘게 틀림
    seen, told = collections.defaultdict(list), set()
    for r in rows:
        if r["do"] == "login" and not r["ok"]:
            q = seen[r["ip"]] = [t for t in seen[r["ip"]] if t > sec(r) - 600] + [sec(r)]
            if len(q) >= 10 and r["ip"] not in told: told.add(r["ip"]); yield r


def known(r): return r["device"].startswith(("phone-", "pc-"))       # 전에 쓰던 기기인가
def new_device(): return (r for r in rows if r["do"] == "login" and r["ok"] and not known(r))


def fail_then_new():                                                 # 여러 번 틀린 계정이 30분 안에 처음 보는 기기로 성공
    bad = collections.defaultdict(list)
    for r in rows:
        if r["do"] != "login": continue
        if not r["ok"]: bad[r["who"]].append(sec(r))
        elif not known(r) and sum(t > sec(r) - 1800 for t in bad[r["who"]]) >= 5: yield r


def too_many():                                                      # 한 계정이 5분에 주문을 40개 넘게 봄 (평소에는 가장 많아도 스무 개 남짓)
    seen, told = collections.defaultdict(list), set()
    for r in rows:
        if r["do"] == "order":
            q = seen[r["who"]] = [t for t in seen[r["who"]] if t > sec(r) - 300] + [sec(r)]
            if len(q) > 40 and r["who"] not in told: told.add(r["who"]); yield r


print(f"기록 {len(rows)}줄")
for name, rule in (("한 주소의 실패 10번", by_ip), ("처음 보는 기기", new_device), ("여러 번 실패한 뒤 처음 보는 기기", fail_then_new), ("평소보다 훨씬 많이 봄", too_many)):
    got = list(rule()); real = [r for r in got if r["device"] == "unknown"]
    print(f"{name}: 알림 {len(got)}개, 진짜 {len(real)}개" + (f", 처음 안 때 {real[0]['t']}" if real else ""))

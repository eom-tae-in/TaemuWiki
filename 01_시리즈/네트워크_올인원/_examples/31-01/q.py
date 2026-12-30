"""q.py '프로메테우스 질의' [줄에 보일 이름표 …]    지금 값을 줄마다 적어요"""
import json, sys, urllib.parse, urllib.request
r = json.load(urllib.request.urlopen("http://prom:9090/api/v1/query?" + urllib.parse.urlencode({"query": sys.argv[1]})))["data"]["result"]
for x in sorted(r, key=lambda x: str(x["metric"])):
    names = sys.argv[2:] or [k for k in x["metric"] if k not in ("__name__", "job", "instance")]
    print(f'{float(x["value"][1]):10.4g}', " ".join(x["metric"].get(k, "") for k in names))
if not r: print("(값이 없어요)")

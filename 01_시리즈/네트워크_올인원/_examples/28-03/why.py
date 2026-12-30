"""WAF의 기록에서 요청마다 맞은 규칙과 점수를 모아요.  why.py"""
import collections, re, urllib.parse as u

hits = collections.OrderedDict()
for line in open("/tmp/waf/error.log", encoding="utf-8", errors="replace"):
    if "ModSecurity" not in line: continue
    uid, rule = re.search(r'\[unique_id "([^"]+)"', line), re.search(r'\[id "(\d+)"', line)
    if uid and rule: hits.setdefault(uid[1], []).append((rule[1], line))
for uid, rules in hits.items():
    ask = re.search(r'request: "(\S+ \S+)', rules[-1][1]); score = re.search(r"Total Score: (\d+)", rules[-1][1])
    print(u.unquote_plus(ask[1])[:44] if ask else "?", " 규칙", " ".join(r for r, _ in rules if r < "949"), " 점수", score[1] if score else "-")

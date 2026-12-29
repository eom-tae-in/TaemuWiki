# 앱의 눈으로 대여 API를 불러 봐요. 먼저 ./box up pg
. ./capstone.sh; trap cap_down EXIT; cap_build; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A; app_up $A $L
show() { python3 -c '
import json,sys,textwrap
raw=sys.stdin.read().replace("\r",""); head,_,body=raw.partition("\n\n"); lines=head.split("\n")
print("  →", lines[0].split(" ",1)[1].strip(), "".join("   "+l for l in lines[1:] if l.split(":")[0] in ("Location","Retry-After","WWW-Authenticate","Cache-Control")))
if body.strip():
    d=json.loads(body); [d.pop(k,None) for k in ("state_since","checked_at","instance")]
    if "type" in d: d["type"]="…/"+d["type"].split("/")[-1]
    print(textwrap.fill(json.dumps(d,ensure_ascii=False), 74, initial_indent="     ", subsequent_indent="      ", break_on_hyphens=False, break_long_words=False))'; }
ask() { printf "%s" "$1, 키 ${2:-없음}, $3"; curl -si -X POST "http://127.0.0.1:$A/v1/ride-intents" -H "Authorization: Bearer $1" ${2:+-H "Idempotency-Key: $2"} -H 'Content-Type: application/json' -d "{\"bike_id\":\"$3\"}" | show; }
see() { printf "%s" "$1, $2 조회"; curl -si "http://127.0.0.1:$A/v1/ride-intents/$2" -H "Authorization: Bearer $1" | show; }
curl -s -X POST -d 'confirm=off' "http://127.0.0.1:$L/mode"          # 장치가 확인을 아직 안 보내요
echo "[처음 누름]";            ask lab-a-u1 K1 B17
echo "[아직 확인 전]";          see lab-a-u1 R1
echo "[같은 키로 다시]";        ask lab-a-u1 K1 B17
echo "[같은 키, 다른 자전거]";   ask lab-a-u1 K1 B18
echo "[남이 확보한 자전거]";     ask lab-a-u2 K2 B17
echo "[없는 자전거]";           ask lab-a-u1 K3 B99
echo "[키 없음]";              ask lab-a-u1 "" B18
echo "[남의 대여를 조회]";       see lab-a-u2 R1
echo "[신분증 없음]";           see nobody R1
curl -s "http://127.0.0.1:$L/lock?command=C1&bike=B17&gen=8&result=UNLOCKED" > /dev/null
echo "[장치가 확인한 뒤]";       see lab-a-u1 R1

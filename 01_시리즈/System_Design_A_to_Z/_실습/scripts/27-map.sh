# 통합 프로젝트의 지도(V2)를 켜고, 원본과 Redis를 차례로 끊어 봐요. 먼저 ./box up pg redis
. ./capstone.sh; trap cap_down EXIT; cap_build; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A
export MAP=true REDIS_PORT MAP_PG_URL="${PG_URL%%\?*}"; docker exec "$REDIS_BOX" redis-cli flushall > /dev/null
app_up $A $L --modutta.map.fresh-for=3s                                  # 실험이라 30초 대신 3초만 새것으로 봐요
show() { python3 -c '
import json,sys
raw=sys.stdin.read().replace("\r",""); head,_,body=raw.partition("\n\n"); d=json.loads(body); code=head.split(" ")[1]
if "items" in d: print("  →", code, " ".join([k + ":true " for k in ("stale", "partial") if d[k]] + [""]) + ", ".join("%s %dm %d대" % (i["station_id"], i["distance_m"], i["bikes"]) for i in d["items"]) or "대여소 없음")
else: print("  →", code, (d.get("title") or "대여 %s 접수" % d.get("ride_id")).split(". ")[0])'; }
near() { printf "%s" "$1"; curl -si "http://127.0.0.1:$A/v1/stations/nearby?lon=${3:-127.0}&lat=${4:-37.5}&radius=${5:-500}" -H "Authorization: Bearer $2" | show; }
rent() { printf "%s" "$1"; curl -si -X POST "http://127.0.0.1:$A/v1/ride-intents" -H "Authorization: Bearer $2" -H "Idempotency-Key: $3" -H 'Content-Type: application/json' -d "{\"bike_id\":\"$4\"}" | show; }
near "A의 U1, 500m          " lab-a-u1; near "B의 U1, 같은 자리      " lab-b-u1
reads() { curl -s "http://127.0.0.1:$A/actuator/metrics/map.source.reads" | python3 -c 'import json,sys; print(int(json.load(sys.stdin)["measurements"][0]["value"]))'; }
sleep 3.2; n=$(reads); seq 200 | xargs -P 8 -I{} curl -s -o /dev/null "http://127.0.0.1:$A/v1/stations/nearby?lon=127.0&lat=37.5" -H "Authorization: Bearer lab-a-u1"
echo "같은 자리를 200번         → 네 칸씩 800칸을 봤고, 원본에 물은 것은 $(($(reads) - n))번"
near "경도와 위도를 바꿔서     " lab-a-u1 37.5 127.0
echo; echo "[지도가 본 뒤에 누가 먼저 잡으면]"
rent "U2가 B17을 확보         " lab-a-u2 M1 B17; near "U1의 지도(3초 안)       " lab-a-u1; rent "U1이 B17을 누름         " lab-a-u1 M2 B17
keep=$(for y in 3749 3750; do for x in 12699 12700; do k=map:v1:A:$x:$y; echo "$k $(docker exec "$REDIS_BOX" redis-cli hget $k at) $(docker exec "$REDIS_BOX" redis-cli --raw hget $k body)"; done; done)
sleep 3.2; near "U1의 지도(3초 뒤)       " lab-a-u1
docker exec "$REDIS_BOX" redis-cli flushall > /dev/null
echo "$keep" | while read -r k at body; do docker exec "$REDIS_BOX" redis-cli hset "$k" at "$at" body "$body" > /dev/null < /dev/null; done
echo "열쇠를 다 잃고 옛 칸이 오면  Redis의 S1은 $(docker exec "$REDIS_BOX" redis-cli --raw hget map:v1:A:12700:3750 body | grep -o '"S1"[^}]*"bikes":[0-9]' | sed 's/.*://')대"
near "그 뒤 U1의 지도         " lab-a-u1
echo; echo "[지도 계정이 원본을 못 읽게 되면]"; near "먼 동네, 정말 비었을 때  " lab-a-u1 127.055 37.555 300
cap_sql "REVOKE SELECT ON stations, bikes FROM map_reader"; sleep 3.2
near "본 적 있는 동네         " lab-a-u1; near "본 적 없는 동네         " lab-a-u1 127.075 37.575 300; near "반만 본 적 있는 동네     " lab-a-u1 127.0 37.509 300
rent "그래도 대여는            " lab-a-u1 M3 B18
cap_sql "GRANT SELECT ON stations, bikes TO map_reader"; near "되살리면               " lab-a-u1
echo; echo "[Redis가 꺼지면]"; docker kill "$REDIS_BOX" > /dev/null; near "지도는                 " lab-a-u1; rent "대여는                 " lab-a-u1 M4 B19

# 62장: 반납 전에 뜬 DB 사본으로 되살아났어요. 장치와 앞문은 그 뒤를 기억해요. 그냥 열면 무슨 일이 생기나
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/kcap-lab.sh"; use_kcap
ask() { curl -s --noproxy '*' -m 8 -X "$1" "$DOOR$2" -H 'Host: api.moduta.example' -H 'Content-Type: application/json' ${3:+-H "Idempotency-Key: $3"} ${4:+-d "$4"}; }
id_of() { sed -n 's/.*"id":"\([^"]*\)".*/\1/p'; }; sql() { "$C" sql "$1"; }; dev() { kubectl get --raw "/api/v1/namespaces/moduta/services/device:8080/proxy$1"; }
riding() { until_ok 100 "[ \"\$($C sql \"select status from rides where id='$1'\")\" = RIDING ]"; }
rent() { ask POST /api/rides "$1" "{\"userId\":\"$2\",\"region\":\"A\",\"bikeId\":\"$3\"}" | id_of; }
back_() { ask POST /api/returns '' "{\"eventId\":\"$1\",\"region\":\"A\",\"rideId\":\"$2\",\"spot\":\"S1\"}" > /dev/null; until_ok 100 "[ \"\$($C sql \"select status from return_events where id='$1'\")\" = DONE ]"; }
see() { printf '%s\t%s\t%s\t%s\t%s\n' "$1" "$(sql "select status from bikes where id='L401'")" "$(sql "select status from bikes where id='L402'")" "$(sql "select balance from wallets where user_id='V401'")점" "$(sql "select count(*) from ledger where user_id='V401'")건"; }
{ printf '때\tL401\tL402\tV401\t원장\n'
  one=$(rent old-$$-1 V401 L401); riding "$one"; see "V401이 L401을 빌림"
  k exec db-0 -- pg_dump -U moduta -Fc moduta > "$TMP/old.dump"
  back_ OE-$$-1 "$one"; two=$(rent old-$$-2 V402 L402); riding "$two"; see "사본을 뜬 뒤 반납하고, V402가 L402를 빌림"; echo "$one $two" > "$TMP/ids"
  kubectl -n argocd patch application moduta --type merge -p '{"spec":{"syncPolicy":{"automated":null}}}' > /dev/null      # 되살리는 동안 Argo CD가 다시 켜지 않게
  k scale deploy api worker --replicas=0 > /dev/null; until_ok 200 "[ \$(kubectl -n moduta get pod -l db=yes --no-headers 2>/dev/null | grep -vc Completed) = 0 ]"
  k exec -i db-0 -- pg_restore -U moduta -d moduta --clean --if-exists < "$TMP/old.dump"; see "사본으로 되살림"; } | table
read -r one two < "$TMP/ids"
head_ "열기 전에 장치의 기록과 맞대요"
#region compare
dev /device/opened > "$TMP/opened.json"           # 장치: 자전거마다 몇 번 열렸나
sql "select region || ':' || bike_id, count(*) from rides
     group by 1" > "$TMP/rides.txt"               # 되살린 DB: 대여가 몇 건인가
$PY - "$TMP" > "$TMP/gap" <<'EOF'
import json, pathlib, sys
at = pathlib.Path(sys.argv[1])
said = json.loads((at / 'opened.json').read_text())
have = dict(l.split() for l in (at / 'rides.txt').read_text().splitlines())
for bike, n in sorted(said.items()):              # 장치는 열었는데 DB는 모르는 것
    if int(n) > int(have.get(bike, 0)): print(bike, n, have.get(bike, 0))
EOF
#endregion compare
while read -r b n h; do say "$b: 장치는 $n번 열림, DB의 대여는 $h건 → 누가 타고 있을 수 있어요"; done < "$TMP/gap"
#region hold
while read -r bike _; do               # 사람이 볼 때까지 안 빌려줘요
  sql "update bikes set status = 'HELD' where status = 'AVAILABLE'
         and region = '${bike%:*}' and id = '${bike#*:}'"
done < "$TMP/gap" > /dev/null
#endregion hold
kubectl -n argocd patch application moduta --type merge -p '{"spec":{"syncPolicy":{"automated":{"prune":true,"selfHeal":true}}}}' > /dev/null; k scale deploy api --replicas=2 > /dev/null      # 0개로 줄인 앱은 HPA가 깨우지 않아요. 사람이 켜요
until_ok 300 "curl -sf --noproxy '*' -H 'Host: api.moduta.example' $DOOR/api/bikes/B17"; until_ok 200 "[ \$(kubectl -n moduta get pod -l app=worker --no-headers | grep -c Running) -ge 1 ]"
head_ "다시 연 뒤"
back_ OE-$$-1 "$one"; back_ OE-$$-9 "$one"
{ printf '한 일\t답이나 남은 것\n'; printf '다른 사람이 L402를 빌리려 함\t%s\n' "$(ask POST /api/rides old-$$-3 '{"userId":"V403","region":"A","bikeId":"L402"}')"
  ask POST /api/returns '' "{\"eventId\":\"OE-$$-2\",\"region\":\"A\",\"rideId\":\"$two\",\"spot\":\"S1\"}" > /dev/null; until_ok 60 "$C sql \"select 1 from return_events where id='OE-$$-2' and status='HELD'\" | grep -q 1"; printf 'V402가 L402를 반납함\t%s: 모르는 대여라 사람이 봐요\n' "$(sql "select status from return_events where id='OE-$$-2'")"
  printf '사라진 반납(OE-1)이 다시 옴, 번호만 다른 것도 옴\t%s, V401 %s점\n' "$(sql "select count(*) || '번 지급' from ledger where user_id='V401'")" "$(sql "select balance from wallets where user_id='V401'")"
  bad=0; while IFS='|' read -r n q; do [ -n "$q" ] && [ "$(sql "$q")" != 0 ] && { bad=$((bad+1)); echo "$n" >> "$TMP/bad"; }; done < <(grep -v '^--' capstone/reconcile.sql); printf '장부 맞추기 여섯\t어긋난 것 %s개%s\n' $bad "$([ -s "$TMP/bad" ] && echo ": $(paste -sd, "$TMP/bad")")"; } | table

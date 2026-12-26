# 63장: 운영 안내서의 "첫 확인"을 적힌 그대로 돌려요. 정상일 때 한 번, 그 고장을 진짜로 넣고 한 번
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/kcap-lab.sh"; use_kcap; export LAB DEPLOY_REPO=$D
[ -s "$LAB/../IF_운영_안내서.md" ] || { echo "_실습의 바로 위에 IF_운영_안내서.md가 있어야 해요. 책 폴더를 통째로 받아요"; exit 1; }
$PY - "$LAB/../IF_운영_안내서.md" "$TMP" <<'EOF'
import pathlib, re, sys
for name, body in re.findall(r'```bash\n# 첫 확인: (.*?)\n(.*?)```', pathlib.Path(sys.argv[1]).read_text(), re.S): pathlib.Path(sys.argv[2], 'check-' + name.replace(' ', '_')).write_text(body)
EOF
said() { bash "$TMP/check-$1" 2>&1 | grep -v '^No resources found' | sed -E 's/^(worker|api)-[0-9a-z]+-[a-z0-9]+ */\1 /; s#^[0-9hms]+ +pod/([a-z]+)-[0-9a-z-]+#\1#; s/probe failed: HTTP probe failed with statuscode:/…/; s/^ +//; s/ +/ /g' | paste -sd'|' | sed 's/|/ | /g'; }
calm() { until_ok 200 '[ "$(kubectl -n moduta get pod -l app=api --no-headers | grep -c 1/1)" = 2 ] && [ "$(kubectl -n moduta get pod -l app=api --no-headers | wc -l)" = 2 ]'; }      # 옛 Pod가 다 나갈 때까지
auto() { kubectl -n argocd patch application moduta --type merge -p "{\"spec\":{\"syncPolicy\":{\"automated\":$1}}}" > /dev/null; }      # 넣은 고장을 Argo CD가 바로 고치지 않게 잠깐 꺼요
[ "$("$C" sql "select count(*) from ledger where region = 'A'")" != 0 ] || $PY "$LAB/capstone/accept.py" k8s lost reward > /dev/null 2>&1      # 장부에 지급이 한 줄은 있어야 해요
calm; k rollout status deploy/worker --timeout=120s > /dev/null; sleep 5; k delete events --all > /dev/null; until_ok 260 "bash $TMP/check-문의_기록 | grep -q 없음"      # 앞 실험의 기록이 1분 창에서 나갈 때까지
{ printf '첫 확인\t정상일 때의 답\n'; for c in 이미지 준비 대상 문의_기록 DB_연결 같은가 자리 장부; do printf '%s\t%s\n' "${c//_/ }" "$(said $c)"; done; } | table
say; { printf '넣은 고장\t같은 명령의 답\n'; auto null
#region break
k set image deploy/worker app=if-registry:5000/moduta:none > /dev/null            # 없는 이미지
#endregion break
until_ok 100 "bash $TMP/check-이미지 | grep -q Pull"; printf '없는 이미지\t%s\n' "$(said 이미지)"; k rollout undo deploy/worker > /dev/null
k patch deploy api --type json -p '[{"op":"replace","path":"/spec/template/spec/containers/0/readinessProbe/httpGet/path","value":"/nope"}]' > /dev/null
until_ok 200 "bash $TMP/check-준비 | grep -q 404"; printf '틀린 준비 검사\t%s\n' "$(said 준비)"; k rollout undo deploy/api > /dev/null; calm; old=$(said 문의_기록)
k patch svc api -p '{"spec":{"selector":{"app":"apl"}}}' > /dev/null; sleep 2; for _ in 1 2 3; do "$C" say > /dev/null; done
until_ok 30 "[ \"\$(bash $TMP/check-문의_기록 | sed 's/^ *//' | paste -sd'|' | sed 's/|/ | /g')\" != '$old' ]"      # 앞문은 기록을 10초쯤 모아서 써요
printf 'Service 이름표 오타\t%s\n' "$(said 대상)"; printf '  (같은 때 문의 기록)\t%s\n' "$(said 문의_기록)"; printf '  (같은 때 저장소와)\t%s\n' "$(said 같은가)"; k patch svc api -p '{"spec":{"selector":{"app":"api"}}}' > /dev/null
k set resources deploy/worker --requests=cpu=50 --limits=cpu=50 > /dev/null; until_ok 100 "bash $TMP/check-자리 | grep -q Insufficient"; printf '너무 큰 요청량\t%s\n' "$(said 자리)"; k rollout undo deploy/worker > /dev/null
calm; k exec db-0 -- psql -U moduta -qc "begin; lock table bikes; select pg_sleep(14); commit" > /dev/null 2>&1 & sleep 1
for i in $(seq 60); do curl -s -o /dev/null --noproxy '*' -m 6 -H 'Host: api.moduta.example' "$DOOR/api/bikes/B17" & done; sleep 1.2; printf '표를 잠근 트랜잭션\t%s\n' "$(said DB_연결)"; wait
one=$(k exec db-0 -- psql -U moduta -qAtc "update ledger set region = 'B' where id = (select max(l.id) from ledger l where l.region = 'A') returning id" | head -1); printf '원장의 지역을 바꿈\t%s\n' "$(said 장부)"; k exec db-0 -- psql -U moduta -qc "update ledger set region = 'A' where id = ${one:-0}" > /dev/null
auto '{"prune":true,"selfHeal":true}'; } | table

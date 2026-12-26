# 통합 프로젝트의 울타리(deploy/base/fence.yaml)를 지킬 프로그램까지 얹고 봐요. 남은 막히고, 우리 일은 그대로 되나
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/kcap-lab.sh"; use_kcap; out=other-$$; kubectl create ns $out > /dev/null; undo "kubectl delete ns $out --wait=false"; (cd "$LAB" && CLUSTER=lab ./cluster load busybox:1.37 cloudnativelabs/kube-router:v2.12.1)
kubectl -n $out run stranger --image=busybox:1.37 -- sleep 3600 > /dev/null; k run plain --image=busybox:1.37 --labels=app=plain -- sleep 3600 > /dev/null; undo "kubectl -n moduta delete pod plain --now"
kubectl -n $out wait pod/stranger --for=condition=Ready --timeout=60s > /dev/null; k wait pod/plain --for=condition=Ready --timeout=60s > /dev/null
try() { kubectl -n "$1" exec "$2" -- nc -z -w 2 "$3.moduta.svc.cluster.local" "$4" > /dev/null 2>&1 && echo 가요 || echo 막힘; }
rent() { local b=$1 r; curl -s -o /dev/null --noproxy '*' -m 6 -X POST "$DOOR/api/rides" -H 'Host: api.moduta.example' -H 'Content-Type: application/json' -H "Idempotency-Key: F-$b" -d "{\"userId\":\"V9\",\"region\":\"A\",\"bikeId\":\"$b\"}"
  until_ok 60 "[ \"\$($C sql \"select status from rides where idem_key='F-$b'\")\" = RIDING ]" > /dev/null; "$C" sql "select status from rides where idem_key='F-$b'"; }
ai() { curl -s --noproxy '*' -m 8 -o /dev/null -w '%{http_code}' -X POST "$DOOR/api/photos/check?region=B" -H 'Host: api.moduta.example'; }
auto() { kubectl -n argocd patch application moduta --type merge -p "{\"spec\":{\"syncPolicy\":{\"automated\":$1}}}"; }
clear_() { auto null; k delete netpol --all; sleep 5; kubectl delete -f "$LAB/k8s/guard.yaml" --wait; auto '{"prune":true,"selfHeal":true}'; }      # 규칙을 먼저 걷고 문지기를 내려요. 거꾸로 하면 막는 규칙이 노드에 남아요
look() { printf '%s\n' "$(try $out stranger db 5432)" "$(try $out stranger api 80)" "$(try moduta plain device 8080)" "$(curl -s -m 6 --noproxy '*' -H 'Host: api.moduta.example' "$DOOR/api/bikes/B17")" "$(rent $1)" "$(ai)"; }
look L498 > "$TMP/a"; undo clear_; kubectl apply -f "$LAB/k8s/guard.yaml" > /dev/null; kubectl -n kube-system rollout status ds/guard --timeout=90s > /dev/null; sleep 5; look L499 > "$TMP/b"
printf '%s\n' "이웃 이름공간 → DB" "이웃 이름공간 → API" "이름표 없는 Pod → 자물쇠" "이용자의 지도" "대여, 일꾼이 자물쇠까지" "사진 확인, AI까지" > "$TMP/n"
{ printf '누가, 어디로\t규칙만 적음\t지킬 이가 있음\n'; paste "$TMP/n" "$TMP/a" "$TMP/b"; } | table
head_ "울타리 안에서 배포"; "$C" set RECEIPT_TIME=1ms; "$C" push "값 하나를 바꿔 봄" > /dev/null; say "배포: $(phase), 후보 점검: $(check_said candidate | tail -1)"

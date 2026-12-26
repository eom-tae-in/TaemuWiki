# 44장: 새 버전이 끝내 준비되지 않으면. 배포는 멈추지만 저절로 돌아가지는 않아요
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=stuck-$$; new_ns $ns; image labapp > /dev/null; "$LAB/cluster" load lab/labapp:dev
app() { cat <<EOF
apiVersion: apps/v1
kind: Deployment
metadata: { name: ride }
spec:
  replicas: 4
  progressDeadlineSeconds: 30      # 30초 동안 한 걸음도 못 나아가면 실패로 적어요. 기본값은 600
  strategy: { rollingUpdate: { maxSurge: 1, maxUnavailable: 0 } }
  selector: { matchLabels: { app: ride } }
  template:
    metadata: { labels: { app: ride } }
    spec:
      containers:
        - name: app
          image: lab/labapp:dev
          env: [ { name: RELEASE_ID, value: $1 } ]
          readinessProbe: { httpGet: { path: $2, port: 8080 }, periodSeconds: 1 }
EOF
}
app r1 /readyz | k apply -f - > /dev/null; k rollout status deploy/ride --timeout=120s > /dev/null; app r2 /ready-typo | k apply -f - > /dev/null
now() { k get rs -l app=ride -o json | $PY -c "
import json, sys; R = sorted(json.load(sys.stdin)['items'], key=lambda r: int(r['metadata']['annotations']['deployment.kubernetes.io/revision']))
v = lambda r: r['spec']['template']['spec']['containers'][0]['env'][0]['value']
print(', '.join(f\"{v(r)} {r['status'].get('readyReplicas', 0)}/{r['spec']['replicas']}\" for r in sorted(R, key=v)))"; }
why() { k get deploy ride -o jsonpath='{.status.conditions[?(@.type=="Progressing")].reason}'; }
sleep 10; { printf '때\t준비/원하는 수\t배포의 상태\n'; printf '10초 뒤\t%s\t%s\n' "$(now)" "$(why)"
  until_ok 200 '[ "$(kubectl get deploy ride -o jsonpath="{.status.conditions[?(@.type==\"Progressing\")].reason}")" = ProgressDeadlineExceeded ]'; printf '30초가 지나\t%s\t%s\n' "$(now)" "$(why)"
  sleep 30; printf '30초를 더 두면\t%s\t%s\n' "$(now)" "$(why)"; k rollout undo deploy/ride > "$TMP/undo"; k rollout status deploy/ride --timeout=60s > /dev/null; sleep 2; printf 'rollout undo 뒤\t%s\t%s\n' "$(now)" "$(why)"; } | table
say; app r2 /ready-typo | k apply -f - > /dev/null; say '$ kubectl rollout status deploy/ride --timeout=60s; echo $?'
k rollout status deploy/ride --timeout=60s > "$TMP/s" 2>&1; c=$?; tail -1 "$TMP/s"; say $c

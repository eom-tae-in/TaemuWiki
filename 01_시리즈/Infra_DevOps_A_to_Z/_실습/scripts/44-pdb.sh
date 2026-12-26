# 44장: PDB는 무엇을 막고 무엇을 안 막나. 4개 중 4개를 지키라고 적어 두고 네 가지 방법으로 빼 봐요
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=pdb-$$; new_ns $ns; image labapp > /dev/null; "$LAB/cluster" load lab/labapp:dev
cat > "$TMP/app.yaml" <<'EOF'
apiVersion: apps/v1
kind: Deployment
metadata: { name: ride }
spec:
  replicas: 4
  strategy: { rollingUpdate: { maxSurge: 0, maxUnavailable: 1 } }
  selector: { matchLabels: { app: ride } }
  template:
    metadata: { labels: { app: ride } }
    spec:
      containers:
        - name: app
          image: lab/labapp:dev
          readinessProbe: { httpGet: { path: /readyz, port: 8080 }, periodSeconds: 1 }
---
#region pdb
apiVersion: policy/v1
kind: PodDisruptionBudget
metadata: { name: ride }
spec:
  minAvailable: 4                  # 일부러 너무 빡빡하게. 4개 중 하나도 못 빼요
  selector: { matchLabels: { app: ride } }
#endregion pdb
EOF
k apply -f "$TMP/app.yaml" > /dev/null; k rollout status deploy/ride --timeout=120s > /dev/null; until_ok 60 '[ "$(kubectl get pdb ride -o jsonpath={.status.currentHealthy})" = 4 ]'
full() { until_ok 200 '[ "$(kubectl get deploy ride -o jsonpath={.status.availableReplicas})" = 4 ]'; sleep 1; }
one() { k get pod -l app=ride --field-selector=status.phase=Running -o jsonpath='{.items[0].metadata.name}'; }
low() { rm -f "$TMP/stop"; $PY "$LAB/scripts/inside/podwatch.py" app=ride "$TMP/stop" > "$TMP/n" & local w=$!; sleep 1; "$@" > "$TMP/out" 2>&1; sleep 2; touch "$TMP/stop"; wait $w; cut -d' ' -f3 "$TMP/n"; }
evict() { local p; p=$(one); printf '{"apiVersion":"policy/v1","kind":"Eviction","metadata":{"name":"%s","namespace":"%s"}}' $p $ns | k create --raw "/api/v1/namespaces/$ns/pods/$p/eviction" -f -; }
{ printf '빼는 방법\t결과\t받는 수 최소\n'
  n=$(low evict); printf '내보내기 API (노드 비우기)\t%s\t%s개\n' "$(grep -oE 'violate the pod.*budget' "$TMP/out" || head -c 60 "$TMP/out")" $n; full
  n=$(low k delete pod "$(one)" --wait=false); printf 'kubectl delete pod\t지워짐\t%s개\n' $n; full
  roll() { k rollout restart deploy/ride; k rollout status deploy/ride --timeout=120s; }
  n=$(low roll); printf '배포 (maxUnavailable 1)\t그대로 진행됨\t%s개\n' $n; full
  n=$(low k scale deploy/ride --replicas=2); printf 'kubectl scale 2\t줄어듦\t%s개\n' $n; } | table
say; say "PDB가 말하는 지금: $(k get pdb ride -o jsonpath='지킬 수 {.status.desiredHealthy}, 지금 {.status.currentHealthy}, 더 뺄 수 있는 수 {.status.disruptionsAllowed}')"

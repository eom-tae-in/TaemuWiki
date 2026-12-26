# 57장: 비우기 전에 drain이 거절하는 것, 새 버전에서 사라진 API, 아직 쓰고 있는 옛 API
. "$(dirname "$0")/../common.sh"; use_cluster lab; "$LAB/cluster" load busybox:1.37; ns=before-$$; new_ns $ns
k run alone --image=busybox:1.37 --overrides='{"spec":{"nodeName":"if-lab-worker"}}' -- sleep 600 > /dev/null
cat <<EOF | k apply -f - > /dev/null
apiVersion: apps/v1
kind: Deployment
metadata: { name: scratch }
spec: { selector: { matchLabels: { app: scratch } }, template: { metadata: { labels: { app: scratch } }, spec: { nodeName: if-lab-worker, containers: [ { name: c, image: "busybox:1.37", command: [ sleep, "600" ], volumeMounts: [ { name: v, mountPath: /v } ] } ], volumes: [ { name: v, emptyDir: {} } ] } } }
EOF
k wait pod --all --for=condition=Ready --timeout=60s > /dev/null
say "[아무 말도 안 붙이고 비우면. 진짜로 비우지는 않아요]"; k drain if-lab-worker --dry-run=server 2>&1 | grep -oE 'cannot delete [^:]*' | sed 's/ (use.*//; s/cannot delete cannot/cannot/' | sort -u | sed 's/^/  /'
cat > "$TMP/old.yaml" <<'EOF'
#region old
apiVersion: policy/v1beta1          # 1.25에서 사라진 이름
kind: PodDisruptionBudget
metadata: { name: ride }
spec: { maxUnavailable: 1, selector: { matchLabels: { app: ride } } }
#endregion old
EOF
head_ "예전에 쓰던 YAML을 지금의 클러스터(1.35)에"; k apply -f "$TMP/old.yaml" 2>&1 | grep -oE 'no matches for kind.*' | head -1 | sed 's/^/  /'
sed 's/v1beta1/v1/' "$TMP/old.yaml" | k apply -f - 2>&1 | sed 's/^/  이름만 v1로 고치면: /'
k get endpoints > /dev/null 2> "$TMP/warn"; k get componentstatuses > /dev/null 2>> "$TMP/warn"; head_ "아직 되지만 떠날 준비를 하라는 API"; sort -u "$TMP/warn" | grep -i warning | sed 's/Warning: /  /'
head_ "누가 옛 API를 부르는지 API 서버가 세고 있어요"; k get --raw /metrics | $PY -c 'import re,sys
for l in sys.stdin:
    if l.startswith("apiserver_requested_deprecated_apis{"): d=dict(re.findall(r"(\w+)=\"([^\"]*)\"", l)); print("  "+d["version"], d["resource"], "사라질 판:", d["removed_release"] or "아직 안 정함")'

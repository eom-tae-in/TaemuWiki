# 33장: HPA가 숫자를 못 받는 것과 숫자가 0인 것은 달라요 (F03)
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_metrics; ns=metric-$$; new_ns $ns
mk() { k create deploy $1 --image=busybox:1.37 -- sleep 3600 > /dev/null; [ -z "$2" ] || k set resources deploy $1 --requests="$2" > /dev/null; k autoscale deploy $1 --min=1 --max=5 --cpu=65% > /dev/null 2>&1 || k autoscale deploy $1 --min=1 --max=5 --cpu-percent=65 > /dev/null; }
mk idle cpu=250m; mk no-request ""; k autoscale deploy nobody --min=1 --max=5 --cpu=65% > /dev/null 2>&1 || true
k apply -f - > /dev/null <<'EOF'
{ apiVersion: autoscaling/v2, kind: HorizontalPodAutoscaler, metadata: { name: wrong-name }, spec: { scaleTargetRef: { apiVersion: apps/v1, kind: Deployment, name: nobody }, minReplicas: 1, maxReplicas: 5, metrics: [ { type: Resource, resource: { name: cpu, target: { type: Utilization, averageUtilization: 65 } } } ] } }
EOF
until_ok 300 "kubectl get hpa idle --no-headers | grep -q '[0-9]%/65%'"; sleep 15
why() { k get hpa $1 -o json | $PY -c "
import json, re, sys
C = json.load(sys.stdin)['status'].get('conditions', []); c = next((c for c in C if c['status'] == 'False' and c['type'] in ('AbleToScale', 'ScalingActive')), None)
m = c['message'] if c else ''; m = re.search(r'missing request for cpu|\"nobody\" not found|no metrics returned|unable to get metrics|unable to fetch metrics', m); print((m.group(0) if m else c['message'][:60]) if c else '재고 있어요')"; }
row() { printf '%s\t%s\t%s\t%s\n' "$1" "$(k get hpa $2 --no-headers | grep -oE '(<unknown>|[0-9]+%)/65%')" "$(k get hpa $2 -o jsonpath='{.status.currentReplicas}')" "$(why $2)"; }
api=v1beta1.metrics.k8s.io; k get apiservice $api -o json | $PY -c "import json,sys; d=json.load(sys.stdin); print(json.dumps({'apiVersion': d['apiVersion'], 'kind': d['kind'], 'metadata': {'name': d['metadata']['name'], 'labels': d['metadata'].get('labels', {})}, 'spec': d['spec']}))" > "$TMP/api.json"
undo "kubectl apply -f $TMP/api.json"      # 끝나면 되돌려요
{ printf '무엇이\tTARGETS\tPod\t상태가 하는 말\n'; row "쉬는 앱 (요청 250m)" idle; row "요청을 안 적음" no-request; row "이름이 틀림" wrong-name
  k delete apiservice $api > /dev/null      # metrics-server를 안 깐 것과 같아요
  until_ok 300 "kubectl get hpa idle -o jsonpath='{.status.conditions[?(@.type==\"ScalingActive\")].status}' | grep -q False"; row "metrics-server가 없음" idle; } | table

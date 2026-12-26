# 35장: AI 노드를 나누는 방법. 라벨, taint, toleration을 하나씩 더하면 Pod가 어디로 가나 (F05)
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=taint-$$; new_ns $ns; ai=if-$CLUSTER-worker2; web=if-$CLUSTER-worker
undo "kubectl label node $ai workload-"; undo "kubectl label node $web workload-"; undo "kubectl taint node $ai workload-"
#region mark
k label node $ai workload=ai > /dev/null; k label node $web workload=platform > /dev/null
k taint node $ai workload=ai:NoSchedule > /dev/null
#endregion mark
app() { { cat <<EOF
apiVersion: apps/v1
kind: Deployment
metadata: { name: $1 }
spec:
  replicas: 6
  selector: { matchLabels: { app: $1 } }
  template:
    metadata: { labels: { app: $1 } }
    spec:
      terminationGracePeriodSeconds: 0
$2
      containers: [ { name: app, image: busybox:1.37, command: [ sleep, "3600" ], resources: { requests: { cpu: 10m } } } ]
EOF
} | k apply -f - > /dev/null; }
on() { k get pod -l app=$1 -o jsonpath='{range .items[*]}{.spec.nodeName}{"\n"}{end}' | grep -cx "$2"; }
#region ways
tol='      tolerations: [ { key: workload, value: ai, effect: NoSchedule } ]'      # 들어가도 돼요
sel='      nodeSelector: { workload: ai }'                                         # 여기로만 가요
app platform ""
app ai-tolerate "$tol"
app ai-select "$sel"
app ai-both "$tol
$sel"
#endregion ways
sleep 8
row() { printf '%s\t%s\t%s\t%s\n' "$1" "$(on $2 $ai)" "$(on $2 $web)" "$(k get pod -l app=$2 --no-headers | grep -c Pending)"; }
{ printf 'Pod에 적은 것 (6개씩)\tAI 노드\t플랫폼 노드\tPending\n'; row "아무것도 안 적은 플랫폼 앱" platform; row "AI 앱: toleration만" ai-tolerate; row "AI 앱: nodeSelector만" ai-select; row "AI 앱: 둘 다" ai-both; } | table

# 34장: 자리가 없는 Pod가 진짜로 켜지기까지. 새 노드를 하나 붙이고 걸음마다 시각을 재요 (F04)
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=join-$$; new_ns $ns; image labapp > /dev/null; new=if-$CLUSTER-extra
undo "docker rm -f -v $new"; undo "kubectl delete node $new --wait=false"
k apply -f - > /dev/null <<'EOF'
apiVersion: apps/v1
kind: Deployment
metadata: { name: ride }
spec:
  replicas: 2
  selector: { matchLabels: { app: ride } }
  template:
    metadata: { labels: { app: ride } }
    spec:
      nodeSelector: { lab/group: extra }        # 이 라벨이 붙은 노드에만. 아직 하나도 없어요
      containers:
        - name: app
          image: lab/labapp:dev
          resources: { requests: { cpu: 250m, memory: 320Mi } }
          readinessProbe: { httpGet: { path: /readyz, port: 8080 }, periodSeconds: 1 }
EOF
t0=$(date +%s%N); at() { awk "BEGIN{printf \"%.0f초\", ($(date +%s%N) - $t0) / 1e9}"; }
until_ok 60 "kubectl get events --field-selector reason=FailedScheduling --no-headers | grep -q ride"
{ printf '지난 시간\t일어난 일\n'; printf '%s\tPending: %s\n' "$(at)" "$(k get events --field-selector reason=FailedScheduling -o jsonpath='{.items[0].message}' | grep -oE "[0-9]+ node\(s\) didn't match[^,.]*" | head -1)"
  sleep 5; printf '%s\t새 노드를 켜기 시작 (여기서는 컨테이너, 클라우드에서는 가상 머신)\n' "$(at)"
  "$LAB/cluster" node $new lab/group=extra > /dev/null || exit 1; printf '%s\t노드가 클러스터에 들어옴 (NotReady)\n' "$(at)"
  k wait node/$new --for=condition=Ready --timeout=120s > /dev/null; printf '%s\t노드가 Ready (네트워크 부품까지 켜짐)\n' "$(at)"
  until_ok 100 '[ "$(kubectl get pod -l app=ride -o jsonpath="{.items[*].spec.nodeName}" | wc -w)" = 2 ]'; printf '%s\tPod에 자리가 정해짐\n' "$(at)"
  docker save lab/labapp:dev | docker exec -i $new ctr -n k8s.io images import --snapshotter=overlayfs - > /dev/null 2>&1; k delete pod -l app=ride --wait=false > /dev/null; printf '%s\t이미지를 노드에 넣음\n' "$(at)"
  k rollout status deploy/ride --timeout=120s > /dev/null; printf '%s\t앱 둘이 모두 준비됨\n' "$(at)"; } | table

# 25장: 컨테이너가 다시 켜질 때와 Pod가 새로 생길 때 무엇이 남나. 지워지지 않는 자원도 만들어 봐요
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=keep-$$; new_ns $ns
k apply -f - > /dev/null <<'EOF'
apiVersion: apps/v1
kind: Deployment
metadata: { name: ride }
spec:
  selector: { matchLabels: { app: ride } }
  template:
    metadata: { labels: { app: ride } }
    spec:
      volumes: [ { name: tmp, emptyDir: {} } ]
      containers:
        - name: app
          image: busybox:1.37
          command: [sh, -c, 'trap "exit 0" TERM; echo started $(hostname); while :; do sleep 1 & wait; done']
          volumeMounts: [ { name: tmp, mountPath: /cache } ]
EOF
k rollout status deploy/ride > /dev/null; pod() { k get pod -l app=ride --field-selector=status.phase=Running -o jsonpath="{.items[0]$1}"; }
look() { printf '%s\t%s\t%s\t%s\t%s\n' "$1" "$(pod .metadata.name | sed 's/.*-/…/')" "$(pod .status.podIP)" "$(k exec $(pod .metadata.name) -- cat /written 2> /dev/null || echo 사라짐)" "$(k exec $(pod .metadata.name) -- cat /cache/written 2> /dev/null || echo 사라짐)"; }
{ printf '때\tPod의 이름\tIP\t컨테이너 안에 쓴 파일\temptyDir에 쓴 파일\n'
#region keeps
  k exec $(pod .metadata.name) -- sh -c 'echo 있음 > /written; echo 있음 > /cache/written'
  look "처음"
  k exec $(pod .metadata.name) -- sh -c 'kill 1' 2> /dev/null; sleep 5; look "컨테이너가 다시 켜진 뒤"
  k delete pod $(pod .metadata.name) > /dev/null; sleep 4;                look "Pod가 새로 생긴 뒤"
#endregion keeps
} | table
head_ "지웠는데 안 지워지는 것"
#region stuck
k create configmap held > /dev/null
k patch configmap held --type=merge \
  -p '{"metadata":{"finalizers":["lab.example/wait"]}}' > /dev/null
k delete configmap held --timeout=4s 2>&1 | tail -1
#endregion stuck
say "남아 있나: $(k get cm held -o jsonpath='{.metadata.name}, 지우기 시작한 때 {.metadata.deletionTimestamp}, 기다리는 일 {.metadata.finalizers[0]}')"
k patch configmap held --type=merge -p '{"metadata":{"finalizers":null}}' > /dev/null; sleep 1; say "기다리는 일을 없앤 뒤: $(k get cm held --no-headers 2> /dev/null | wc -l)개"

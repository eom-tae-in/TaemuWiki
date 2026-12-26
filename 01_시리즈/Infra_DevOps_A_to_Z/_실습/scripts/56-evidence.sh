# 56장: 앱이 고장 났을 때 손을 대면 무엇이 사라지나. 네 가지로 다뤄 보고, 남은 증거를 세요
. "$(dirname "$0")/../common.sh"; use_cluster lab; "$LAB/cluster" load busybox:1.37; ns=proof-$$; new_ns $ns
app() { cat <<EOF | k apply -f - > /dev/null
apiVersion: apps/v1
kind: Deployment
metadata: { name: $1 }
spec:
  selector: { matchLabels: { app: $1 } }
  template:
    metadata: { labels: { app: $1 } }
    spec:
      terminationGracePeriodSeconds: 1
      containers:
        - name: app
          image: busybox:1.37
          command: [ sh, -c, '[ -e /keep/dump ] && exec sleep 3600; echo "왜 그랬는지 여기 적혀 있어요"; echo dump | tee /tmp/dump > /keep/dump; sleep $2; exit 3' ]
          volumeMounts: [ { name: keep, mountPath: /keep } ]
      volumes: [ { name: keep, emptyDir: {} } ]
---
apiVersion: v1
kind: Service
metadata: { name: $1 }
spec: { selector: { app: $1 }, ports: [ { port: 80 } ] }
EOF
}
app fell 1; for a in killed undone moved; do app $a 3600; done
for a in fell killed undone moved; do k wait pod -l app=$a --for=condition=Ready --timeout=60s > /dev/null; done
declare -A P; for a in fell killed undone moved; do P[$a]=$(k get pod -l app=$a -o jsonpath='{.items[0].metadata.name}'); done
until_ok 100 "[ \"\$(kubectl get pod ${P[fell]} -o jsonpath='{.status.containerStatuses[0].restartCount}')\" -ge 1 ]"
k delete pod ${P[killed]} > /dev/null
k set env deploy/undone CHANGED=1 > /dev/null; k rollout status deploy/undone --timeout=60s > /dev/null
#region quarantine
# 이름표만 바꿔 줄에서 빼요. 새 Pod가 대신 켜져요
k label pod ${P[moved]} app=moved-hold --overwrite > /dev/null
#endregion quarantine
until_ok 100 "[ \$(kubectl get pod --no-headers | grep -c Terminating) = 0 ]"; k rollout status deploy/moved --timeout=60s > /dev/null
has() { [ -n "$1" ] && echo "있음" || echo "없음"; }; out() { "$@" 2>/dev/null; }
row() { local p=${P[$1]}
  printf '%s\t%s\t%s\t%s\t%s\t%s\n' "$2" "$(has "$(out k logs $p; out k logs $p --previous)")" "$(out k get pod $p -o jsonpath='{.status.containerStatuses[0].lastState.terminated.exitCode}' | grep . || { [ -n "$(out k get pod $p -o name)" ] && echo "아직 삶" || echo "없음"; })" \
    "$(has "$(out k exec $p -- cat /tmp/dump)")" "$(has "$(out k exec $p -- cat /keep/dump)")" "$(k get events --field-selector involvedObject.name=$p --no-headers 2>/dev/null | wc -l | awk '{ print ($1 > 0) ? "있음" : "없음" }')"; }
{ printf '한 일\t로그\t종료 코드\t/tmp의 파일\temptyDir의 파일\t이벤트\n'; row fell "저절로 다시 켜짐"; row killed "kubectl delete pod"; row undone "새 버전으로 바꿈 (되돌리기 포함)"; row moved "이름표만 바꿔 줄에서 뺌"; } | table
say; say "줄에서 뺀 뒤 이용자를 받는 Pod: $(k get endpointslice -l kubernetes.io/service-name=moved -o jsonpath='{range .items[*].endpoints[*]}{.targetRef.name}{"\n"}{end}' | grep -vc "${P[moved]}")개 (새로 켜진 것), 고장 난 Pod는 받지 않아요"

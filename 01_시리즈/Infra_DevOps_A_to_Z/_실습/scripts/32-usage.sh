# 32장: 진짜 앱이 쓰는 양을 재서 요청과 한도를 정해요. 도는 채로 한도도 바꿔 봐요
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_metrics; ns=usage-$$; new_ns $ns; image labapp > /dev/null; "$LAB/cluster" load lab/labapp:dev python:3.12-alpine
k apply -f - > /dev/null <<'EOF'
apiVersion: v1
kind: Pod
metadata: { name: ride }
spec:
  containers:
    - name: app
      image: lab/labapp:dev
      resources: { requests: { cpu: 250m, memory: 320Mi }, limits: { cpu: 250m, memory: 512Mi } }
      readinessProbe: { httpGet: { path: /readyz, port: 8080 }, periodSeconds: 1 }
EOF
k run client --image=python:3.12-alpine -- sleep 3600 > /dev/null; k wait pod/ride pod/client --for=condition=Ready --timeout=90s > /dev/null; ip=$(k get pod ride -o jsonpath='{.status.podIP}')
k cp scripts/inside/steady.py client:/steady.py > /dev/null
top_() { k top pod ride --no-headers | awk '{print $2"\t"$3}'; }
{ printf '때\tCPU\t메모리\n'; until_ok 200 "kubectl top pod ride"; sleep 30; printf '쉬는 중\t%s\n' "$(top_)"
  k exec client -- python /steady.py "http://$ip:8080/work?ms=20" 100 45 > "$TMP/load"; printf '1초에 100번 받는 중\t%s\n' "$(top_)"; } | table
burn() { k exec client -- wget -qO- "http://$ip:8080/burn?ms=500" | grep -oE '시간 [0-9]+ms' | tr -dc 0-9; }
head_ "CPU 0.5초짜리 일"
for i in 1 2 3; do burn > /dev/null; done; say "한도 250m: $(burn)ms"
#region resize
k patch pod ride --subresource resize \
  -p '{"spec":{"containers":[{"name":"app","resources":{"limits":{"cpu":"1"}}}]}}' > /dev/null
#endregion resize
sleep 5; say "도는 채로 한도를 1로: $(burn)ms, 다시 켜진 횟수 $(k get pod ride -o jsonpath='{.status.containerStatuses[0].restartCount}')"
say "종류(QoS): $(k get pod ride -o jsonpath='{.status.qosClass}')"

# 60장: 같은 JAR를 systemd, Compose, 쿠버네티스에 켜고 같은 일 셋을 겪게 해요. 앱이 죽음, 버전을 바꿈, 컴퓨터가 꺼짐
. "$(dirname "$0")/../common.sh"; J=$(jar); image ride > /dev/null; docker image inspect lab/linux:24.04 > /dev/null 2>&1 || docker build -q -t lab/linux:24.04 "$LAB/images/linux" > /dev/null
N=st-$$; cat > "$TMP/ask.py" <<'EOF'
import http.client, os, sys, time      # 0.1초마다 새로 이어 물어요. 처음 실패부터 마지막 실패까지와 그 사이 실패한 몫을 적어요
host, port, sec = sys.argv[1], int(sys.argv[2]), float(sys.argv[3]); seen = []; end = time.time() + sec
while time.time() < end:
    t = time.time()
    try: c = http.client.HTTPConnection(host, port, timeout=1); c.request('GET', '/api/bikes/B17'); ok = c.getresponse().status == 200
    except Exception: ok = False
    seen.append((t, ok)); time.sleep(0.1)
bad = [t for t, ok in seen if not ok]
if not bad: print('없음')
elif not seen[-1][1]: print('안 돌아옴')
else: mid = [ok for t, ok in seen if bad[0] <= t <= bad[-1]]; r = mid.count(False) / len(mid); gap = bad[-1] - bad[0] + 0.1; print(f'{gap:.1f}초' if gap < 1 else f'{gap:.0f}초' + (f' 동안 {r:.0%}' if r < .9 else ''))
EOF
kill9() { docker run --rm --pid=host --privileged busybox:1.37 kill -9 "$1"; }                       # 도커가 도는 컴퓨터에서 그 프로세스를
out() { local host=$1 port=$2 sec=$3; shift 3; $PY "$TMP/ask.py" "$host" "$port" "$sec" > "$TMP/hit" & local p=$!; sleep 1; "$@" > /dev/null 2>&1; wait $p; cat "$TMP/hit"; }
rows() { printf '%s\t%s\t%s\t%s\t%s\n' "$@"; }
# 1. systemd. 서버 하나를 흉내 낸 컨테이너예요
docker run -d --name $N-box --privileged --cgroupns=private --tmpfs /run --tmpfs /tmp -p 127.0.0.1::8080 -v "$J:/opt/ride.jar:ro" lab/linux:24.04 > /dev/null; undo "docker rm -fv $N-box"; until_ok 60 "docker exec $N-box systemctl is-system-running | grep -E 'running|degraded'"
docker exec -i $N-box sh -c 'cat > /etc/systemd/system/ride.service' <<'EOF'
#region unit
[Service]
Environment=RELEASE_ID=r1 MAP_ENABLED=true
ExecStart=/usr/bin/java -jar /opt/ride.jar
Restart=always
#endregion unit
EOF
docker exec $N-box systemctl start ride; P1=$(docker port $N-box 8080 | cut -d: -f2); until_ok 100 "curl -sf http://127.0.0.1:$P1/api/bikes/B17"
a1=$(out 127.0.0.1 $P1 15 docker exec $N-box pkill -9 java)
b1=$(out 127.0.0.1 $P1 15 docker exec $N-box sh -c 'sed -i s/RELEASE_ID=r1/RELEASE_ID=r3/ /etc/systemd/system/ride.service; systemctl daemon-reload; systemctl restart ride')
c1=$(out 127.0.0.1 $P1 60 docker kill $N-box)
# 2. Compose. 앱 둘과 앞문
mkdir "$TMP/c"; cat > "$TMP/c/compose.yaml" <<'EOF'
#region compose
services:
  r1: { image: "lab/ride-api:build-001", restart: unless-stopped, environment: { RELEASE_ID: r1, MAP_ENABLED: "true" } }
  r3: { image: "lab/ride-api:build-001", restart: unless-stopped, environment: { RELEASE_ID: r3, MAP_ENABLED: "true" } }
  edge:
    image: nginx:1.26.3
    restart: unless-stopped
    ports: [ "127.0.0.1::80" ]
    volumes: [ "./now.conf:/etc/nginx/conf.d/default.conf" ]
#endregion compose
EOF
conf() { printf 'upstream app { server %s:8080 max_fails=0; }\nserver { listen 80; location / { proxy_pass http://app; } }\n' $1; }; conf r1 > "$TMP/c/now.conf"; dc() { docker compose -p $N -f "$TMP/c/compose.yaml" "$@"; }
dc up -d r1 r3 > /dev/null 2>&1; undo "docker compose -p $N -f $TMP/c/compose.yaml down -v"; sleep 6; dc up -d edge > /dev/null 2>&1; P2=$(dc port edge 80 | cut -d: -f2); until_ok 100 "curl -sf http://127.0.0.1:$P2/api/bikes/B17"
a2=$(out 127.0.0.1 $P2 15 kill9 "$(docker inspect -f '{{.State.Pid}}' $N-r1-1)")
switch() { conf r3 | dc exec -T edge sh -c 'cat > /etc/nginx/conf.d/default.conf'; dc exec -T edge nginx -s reload; }; b2=$(out 127.0.0.1 $P2 10 switch)
c2=$(out 127.0.0.1 $P2 60 docker kill $N-r1-1 $N-r3-1 $N-edge-1)
# 3. 쿠버네티스. 노드 둘에 하나씩
use_cluster lab; ns=$N; new_ns $ns; W=if-lab-worker; k create configmap ask --from-file="$TMP/ask.py" > /dev/null
k apply -f - > /dev/null <<'EOF'
#region k8s
apiVersion: apps/v1
kind: Deployment
metadata: { name: ride }
spec:
  replicas: 2
  strategy: { rollingUpdate: { maxSurge: 1, maxUnavailable: 0 } }
  selector: { matchLabels: { app: ride } }
  template:
    metadata: { labels: { app: ride } }
    spec:
      topologySpreadConstraints:
        - { maxSkew: 1, topologyKey: kubernetes.io/hostname, whenUnsatisfiable: DoNotSchedule, labelSelector: { matchLabels: { app: ride } },
            nodeTaintsPolicy: Honor, matchLabelKeys: [ pod-template-hash ] }      # 못 가는 관리 노드는 세지 않고, 새 버전끼리만 세요
      containers:
        - name: app
          image: lab/ride-api:build-001
          env: [ { name: RELEASE_ID, value: r1 }, { name: MAP_ENABLED, value: "true" } ]
          readinessProbe: { httpGet: { path: /readyz, port: 8080 }, periodSeconds: 1 }
          lifecycle: { preStop: { sleep: { seconds: 5 } } }
---
apiVersion: v1
kind: Service
metadata: { name: ride }
spec: { type: NodePort, selector: { app: ride }, ports: [ { port: 80, targetPort: 8080 } ] }
#endregion k8s
EOF
k rollout status deploy/ride --timeout=120s > /dev/null 2>&1; H=$(node_ip control-plane); P3=$(k get svc ride -o jsonpath='{.spec.ports[0].nodePort}'); until_ok 60 "curl -sf http://$H:$P3/api/bikes/B17"
pod_kill() { local p n id; read -r p n <<< "$(k get pod -l app=ride -o jsonpath='{.items[0].metadata.name} {.items[0].spec.nodeName}')"; id=$(docker exec "$n" crictl ps -q --label io.kubernetes.pod.name="$p"); docker exec "$n" sh -c "kill -9 \$(crictl inspect --output go-template --template '{{.info.pid}}' $id)"; }
a3=$(out $H $P3 15 pod_kill); until_ok 100 "[ \$(kubectl -n $ns get pod --no-headers | grep -c 1/1) = 2 ]"
b3=$(out $H $P3 40 k set env deploy/ride RELEASE_ID=r3); k rollout status deploy/ride --timeout=120s > /dev/null 2>&1; until_ok 100 "[ \$(kubectl -n $ns get pod --no-headers | wc -l) = 2 ]"
undo "docker unpause ${W}2"; c3=$(out $H $P3 100 docker pause ${W}2); docker unpause ${W}2 > /dev/null; k wait node/${W}2 --for=condition=Ready --timeout=120s > /dev/null
lines() { sed -n "/^#region $1\$/,/^#endregion $1\$/p" "$0" | grep -vc '^#'; }; mem() { docker stats --no-stream --format '{{.MemUsage}}' "$1" | cut -d/ -f1 | sed 's/iB//; s/ //'; }
{ rows '겪은 일' 'systemd, 서버 하나' 'Compose, 서버 하나' '쿠버네티스, 노드 둘' '' | sed 's/\t$//'
  rows '앱이 죽음 (kill -9)' "$a1" "$a2" "$a3" '' | sed 's/\t$//'; rows '버전을 바꿈' "$b1" "$b2" "$b3" '' | sed 's/\t$//'; rows '컴퓨터가 꺼짐' "$c1" "$c2" "$c3" '' | sed 's/\t$//'
  rows '적은 설정' "$(lines unit)줄" "$(lines compose)줄 + 앞문" "$(lines k8s)줄" '' | sed 's/\t$//'; } | table
say; say "쿠버네티스의 관리 노드 하나가 쓰는 메모리: $(mem if-lab-control-plane). 우리 앱은 여기에 하나도 없어요"

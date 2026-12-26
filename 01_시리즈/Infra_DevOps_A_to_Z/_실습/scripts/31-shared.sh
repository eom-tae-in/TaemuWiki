# 31장: 함께 쓰는 DB를 어느 검사에 넣느냐에 따라, DB가 멈춘 90초가 앱에 무엇을 하나
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=shared-$$; new_ns $ns; image moduta > /dev/null; "$LAB/cluster" load lab/moduta:dev postgres:17 python:3.12-alpine
k create secret generic db --from-literal=password="$(openssl rand -hex 12)" > /dev/null
k apply -f - > /dev/null <<'EOF'
{ apiVersion: v1, kind: Service, metadata: { name: db }, spec: { selector: { app: db }, ports: [ { port: 5432 } ] } }
---
apiVersion: v1
kind: Pod
metadata: { name: db, labels: { app: db } }
spec:
  containers:
    - name: postgres
      image: postgres:17
      env: [ { name: POSTGRES_USER, value: moduta }, { name: POSTGRES_PASSWORD, valueFrom: { secretKeyRef: { name: db, key: password } } } ]
      readinessProbe: { exec: { command: [ pg_isready, -U, moduta, -h, 127.0.0.1 ] }, periodSeconds: 1 }
EOF
k wait pod/db --for=condition=Ready --timeout=60s > /dev/null
app() { cat <<EOF
      containers:
        - name: app
          image: lab/moduta:dev
          env:
            - { name: APP_ROLE, value: $1 }
            - { name: DB_URL, value: "jdbc:postgresql://db:5432/moduta" }
            - { name: DB_PASSWORD, valueFrom: { secretKeyRef: { name: db, key: password } } }
            - { name: DB_USER, value: moduta }
            - { name: DB_POOL, value: "4" }
            - { name: FLYWAY_LOCATIONS, value: "classpath:db/migration,classpath:db/lab" }
EOF
}
{ printf 'apiVersion: batch/v1\nkind: Job\nmetadata: { name: migrate }\nspec:\n  template:\n    spec:\n      restartPolicy: Never\n'; app migrate; } | k apply -f - > /dev/null; k wait job/migrate --for=condition=Complete --timeout=90s > /dev/null
#region shared
live_db='          livenessProbe:  { httpGet: { path: /actuator/health, port: 9090 }, periodSeconds: 5, timeoutSeconds: 3 }
          readinessProbe: { httpGet: { path: /actuator/health/readiness, port: 9090 }, periodSeconds: 2 }'
ready_db='          livenessProbe:  { httpGet: { path: /actuator/health/liveness, port: 9090 }, periodSeconds: 5 }
          readinessProbe: { httpGet: { path: /actuator/health, port: 9090 }, periodSeconds: 2, timeoutSeconds: 3 }'
alone='          livenessProbe:  { httpGet: { path: /actuator/health/liveness, port: 9090 }, periodSeconds: 5 }
          readinessProbe: { httpGet: { path: /actuator/health/readiness, port: 9090 }, periodSeconds: 2 }'
#endregion shared
start='          startupProbe:   { httpGet: { path: /actuator/health/liveness, port: 9090 }, periodSeconds: 2, failureThreshold: 60 }'
for v in live-db ready-db alone; do var=${v/-/_}
  { printf 'apiVersion: apps/v1\nkind: Deployment\nmetadata: { name: %s }\nspec:\n  replicas: 2\n  selector: { matchLabels: { app: %s } }\n  template:\n    metadata: { labels: { app: %s } }\n    spec:\n' $v $v $v; app api; echo "${!var}"; echo "$start"; } | k apply -f - > /dev/null; k expose deploy $v --port=80 --target-port=8080 > /dev/null; done
k run client --image=python:3.12-alpine -- sleep 3600 > /dev/null; for v in live-db ready-db alone; do k rollout status deploy/$v --timeout=180s > /dev/null; done; k wait pod/client --for=condition=Ready > /dev/null
cat > "$TMP/watch.py" <<'P'
import json, sys, threading, time, urllib.error, urllib.request
def ask(v, kind):                       # 점수는 DB를 읽고, 사진 검사는 DB를 안 써요
    q = urllib.request.Request(f'http://{v}/api/users/U1/points') if kind == 'db' else urllib.request.Request(f'http://{v}/api/photos/check', data=b'', method='POST')
    try: return str(urllib.request.urlopen(q, timeout=6).status)
    except urllib.error.HTTPError as e: return f'앱이 {e.code}로 답함'
    except Exception: return '연결 안 됨'
V = ['live-db', 'ready-db', 'alone']; K = ('db', 'photo'); seen = {f'{v}/{k}': [] for v in V for k in K}; stop = time.time() + float(sys.argv[1])
def loop(v, k):
    while time.time() < stop: a = ask(v, k); seen[f'{v}/{k}'].append((time.time(), a)); time.sleep(0.3)
T = [threading.Thread(target=loop, args=(v, k)) for v in V for k in K]; [t.start() for t in T]; [t.join() for t in T]; print(json.dumps(seen, ensure_ascii=False))
P
k cp "$TMP/watch.py" client:/watch.py > /dev/null
sleep 10; k exec client -- python /watch.py 130 > "$TMP/seen" & sleep 3; down=$(date +%s.%N)
k patch svc db --type=json -p '[{"op":"replace","path":"/spec/selector/app","value":"nobody"}]' > /dev/null; k exec db -- psql -U moduta -c "select pg_terminate_backend(pid) from pg_stat_activity where pid <> pg_backend_pid() and usename='moduta'" > /dev/null
sleep 90; for v in live-db ready-db alone; do echo "$v $(k get pod -l app=$v -o jsonpath='{range .items[*]}{.status.containerStatuses[0].restartCount}{"\n"}{end}' | awk '{s+=$1} END {print s}')"; done > "$TMP/restarts"
k patch svc db --type=json -p '[{"op":"replace","path":"/spec/selector/app","value":"db"}]' > /dev/null; up=$(date +%s.%N); wait
$PY - "$TMP" $down $up <<'P' | table
import collections, json, sys
T, down, up = sys.argv[1], float(sys.argv[2]), float(sys.argv[3]); seen = json.load(open(T + '/seen')); R = dict(l.split() for l in open(T + '/restarts'))
print('DB를 넣은 검사\t90초 동안 다시 켜짐\t점수 보기 (DB가 필요)\t사진 검사 (DB가 필요 없음)')
for v, n in (('live-db', '생존 검사'), ('ready-db', '준비 검사'), ('alone', '어디에도 안 넣음')):
    during = lambda k: [a for t, a in seen[f'{v}/{k}'] if down + 20 < t < up]
    c = collections.Counter(during('db')); p = during('photo'); good = sum(a in ('200', '202') for a in p)
    print(n, R[v] + '번', c.most_common(1)[0][0], f'{100 * good / len(p):.0f}% 됨', sep='\t')
back = {v: next((t - up for t, a in seen[f'{v}/db'] if t > up and a == '200'), -1) for v in ('live-db', 'ready-db', 'alone')}
print(f'\nDB가 돌아온 뒤 첫 성공까지: ' + ', '.join(f'{b:.0f}초' for b in back.values()), file=open(T + '/back', 'w'))
P
cat "$TMP/back"

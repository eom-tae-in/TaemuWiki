# 모두타 앱과 Postgres를 실험용 네임스페이스에 켜는 짧은 함수들: mod_db [DB의 CPU 한도] [최대 연결], mod_deploy 이름 역할 replicas "환경 변수 줄들" ["자원"]
mod_db() { image moduta > /dev/null; "$LAB/cluster" load lab/moduta:dev postgres:17; k create secret generic db --from-literal=password="$(openssl rand -hex 12)" > /dev/null
  k apply -f - > /dev/null <<EOF
{ apiVersion: v1, kind: Service, metadata: { name: db }, spec: { selector: { app: db }, ports: [ { port: 5432 } ] } }
---
apiVersion: v1
kind: Pod
metadata: { name: db, labels: { app: db } }
spec:
  containers:
    - name: postgres
      image: postgres:17
      args: [ -c, max_connections=${2:-200} ]
      env: [ { name: POSTGRES_USER, value: moduta }, { name: POSTGRES_PASSWORD, valueFrom: { secretKeyRef: { name: db, key: password } } } ]
      resources: { requests: { cpu: 100m }, limits: { cpu: "${1:-2}" } }
      readinessProbe: { exec: { command: [ pg_isready, -U, moduta, -h, 127.0.0.1 ] }, periodSeconds: 1, timeoutSeconds: 5 }
EOF
  k wait pod/db --for=condition=Ready --timeout=90s > /dev/null
  { printf 'apiVersion: batch/v1\nkind: Job\nmetadata: { name: migrate }\nspec:\n  template:\n    spec:\n      restartPolicy: Never\n'; mod_box migrate '            - { name: DB_POOL, value: "2" }' '{}'; } | k apply -f - > /dev/null; k wait job/migrate --for=condition=Complete --timeout=90s > /dev/null; }
mod_box() { cat <<EOF
      containers:
        - name: app
          image: lab/moduta:dev
          resources: $3
          env:
            - { name: APP_ROLE, value: $1 }
            - { name: DB_URL, value: "jdbc:postgresql://db:5432/moduta" }
            - { name: DB_USER, value: moduta }
            - { name: DB_PASSWORD, valueFrom: { secretKeyRef: { name: db, key: password } } }
            - { name: FLYWAY_LOCATIONS, value: "classpath:db/migration,classpath:db/lab" }
$2
EOF
}
mod_probes() { cat <<'EOF'
          startupProbe:   { httpGet: { path: /actuator/health/liveness, port: 9090 }, periodSeconds: 1, failureThreshold: 90 }
          readinessProbe: { httpGet: { path: /actuator/health/readiness, port: 9090 }, periodSeconds: 2 }
EOF
}
mod_deploy() { { printf 'apiVersion: apps/v1\nkind: Deployment\nmetadata: { name: %s, labels: { app: %s } }\nspec:\n  replicas: %s\n  strategy: { rollingUpdate: { maxSurge: 1, maxUnavailable: 0 } }\n  selector: { matchLabels: { app: %s } }\n  template:\n    metadata: { labels: { app: %s } }\n    spec:\n%s\n' "$1" "$1" "$3" "$1" "$1" "${6:-      terminationGracePeriodSeconds: 30}"; mod_box "$2" "$4" "${5:-{\}}"; mod_probes; [ -z "${7:-}" ] || echo "$7"; } | k apply -f - > /dev/null; }
sql() { k exec db -- psql -U moduta -Atc "$1"; }

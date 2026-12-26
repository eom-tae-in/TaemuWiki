# 30장: Postgres를 StatefulSet과 PVC로. Pod를 지우고, 두 개로 늘리고, 통째로 지워 봐요
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=pg-$$; new_ns $ns; "$LAB/cluster" load postgres:17
k create secret generic db --from-literal=password="$(openssl rand -hex 12)" > /dev/null
cat > "$TMP/db.yaml" <<'EOF'
#region db
apiVersion: v1
kind: Service
metadata: { name: db }
spec: { clusterIP: None, selector: { app: db }, ports: [ { port: 5432 } ] }
---
apiVersion: apps/v1
kind: StatefulSet
metadata: { name: db }
spec:
  serviceName: db
  replicas: 1
  selector: { matchLabels: { app: db } }
  template:
    metadata: { labels: { app: db } }
    spec:
      containers:
        - name: postgres
          image: postgres:17
          env:
            - { name: PGDATA, value: /data/pg }
            - { name: POSTGRES_PASSWORD, valueFrom: { secretKeyRef: { name: db, key: password } } }
          readinessProbe: { exec: { command: [ pg_isready, -U, postgres, -h, 127.0.0.1 ] }, periodSeconds: 2 }
          volumeMounts: [ { name: data, mountPath: /data } ]
  volumeClaimTemplates:
    - metadata: { name: data }
      spec:
        accessModes: [ ReadWriteOnce ]
        resources: { requests: { storage: 200Mi } }
#endregion db
EOF
q() { k exec "$1" -- psql -U postgres -Atc "$2" 2>&1 | grep -m1 -E 'ERROR|^[0-9]'; }; up() { k rollout status sts/db --timeout=120s > /dev/null; }
k apply -f "$TMP/db.yaml" > /dev/null; up; q db-0 "create table wallet as select 'U1' who, 1200 points" > /dev/null
see() { q "$1" "select points from wallet" | sed 's/.*does not exist.*/표가 없음/'; }
{ printf '한 일\tdb-0\tdb-1\tPVC\n'; row() { printf '%s\t%s\t%s\t%s\n' "$1" "$2" "$3" "$(k get pvc --no-headers 2>/dev/null | awk '{print $1}' | paste -sd' ' | grep . || echo 없음)"; }
  row "처음" "$(see db-0)" -
  k delete pod db-0 > /dev/null; up; row "Pod를 지움" "$(see db-0)" -
  k scale sts db --replicas=2 > /dev/null; up; row "replicas를 2로" "$(see db-0)" "$(see db-1)"
  k delete sts db > /dev/null; k wait pod -l app=db --for=delete --timeout=60s > /dev/null 2>&1; row "StatefulSet을 지움" - -
  k apply -f "$TMP/db.yaml" > /dev/null; up; row "다시 만듦" "$(see db-0)" -
} | table

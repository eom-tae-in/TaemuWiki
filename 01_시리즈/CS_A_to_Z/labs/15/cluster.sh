#!/usr/bin/env bash
# ./cluster.sh up    노드 하나짜리 Kubernetes(k3s)와 PostgreSQL을 Docker 안에 띄우고 앱 이미지를 넣어요
# ./cluster.sh down  이 실습이 만든 컨테이너, 네트워크, 볼륨을 모두 지워요
set -euo pipefail
cd "$(dirname "$0")"
down() { docker rm -f k15 k15-pg >/dev/null 2>&1 || true; docker volume rm k15-data >/dev/null 2>&1 || true; docker network rm k15 >/dev/null 2>&1 || true; }
if [ "${1:-}" = down ]; then down; exit; fi
down
JARS=${JARS:-lib}                                             # HikariCP, PostgreSQL 드라이버, slf4j-api, slf4j-nop
ctx=$(mktemp -d); mkdir "$ctx/lib"; cp "$JARS"/{HikariCP-7.1.0,postgresql-42.7.15,slf4j-api-2.0.20,slf4j-nop-2.0.20}.jar "$ctx/lib/"
cp Rental.java Dockerfile "$ctx/"; docker build -q -t cs-rental:1 "$ctx" >/dev/null; rm -r "$ctx"

docker network create k15 >/dev/null
docker run -d --name k15-pg --network k15 -e POSTGRES_PASSWORD=lab -e POSTGRES_DB=lab postgres:18 >/dev/null     # 연결 한도는 기본값 100
docker run -d --name k15 --hostname k15 --privileged --network k15 -p 127.0.0.1:30080:30080 -v k15-data:/var/lib/rancher/k3s \
  -v "$PWD/kubelet.yaml:/etc/kubelet.yaml:ro" ${EXTRA_RUN:-} rancher/k3s:v1.37.4-k3s1 server --node-name k15 \
  --disable traefik --disable local-storage --kubelet-arg=config=/etc/kubelet.yaml >/dev/null
until docker exec k15 kubectl get nodes 2>/dev/null | grep -q ' Ready'; do sleep 1; done
docker save cs-rental:1 ${EXTRA_IMAGES:-} | docker exec -i k15 ctr -n k8s.io images import - >/dev/null 2>&1
until docker exec k15-pg psql -U postgres -d lab -qc "create table if not exists region_total (tenant_id text primary key, held bigint); insert into region_total values ('A', 0) on conflict do nothing; create role app login password 'lab'; grant select, update on region_total to app" 2>/dev/null; do sleep 1; done
DB=$(docker inspect -f '{{(index .NetworkSettings.Networks "k15").IPAddress}}' k15-pg)
docker exec k15 kubectl create secret generic db --from-literal=password=lab >/dev/null
docker exec k15 kubectl create configmap db --from-literal=url="jdbc:postgresql://$DB:5432/lab" >/dev/null
docker exec -i k15 kubectl apply -f - < app.yaml
docker exec k15 kubectl rollout status deployment/rental --timeout=60s

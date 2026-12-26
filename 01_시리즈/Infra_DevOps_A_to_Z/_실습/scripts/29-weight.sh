# 29장: 무게로 나누면 정말 그만큼 가나. 한쪽이 없는 Service면 그 몫은 어떻게 되나
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_gateway; ns=weight-$$; new_ns $ns; . "$LAB/scripts/inside/door.sh"
image labapp > /dev/null; "$LAB/cluster" load lab/labapp:dev
for r in r1 r2; do k create deploy ride-$r --image=lab/labapp:dev --port=8080 > /dev/null; k set env deploy/ride-$r RELEASE_ID=$r > /dev/null; k expose deploy ride-$r --port=80 --target-port=8080 > /dev/null; done
k create service clusterip ride-api --tcp=80:8080 > /dev/null; for r in r1 r2; do k rollout status deploy/ride-$r --timeout=120s > /dev/null; done
part gateway | k apply -f - > /dev/null
cat > "$TMP/route.yaml" <<'EOF'
#region weight
apiVersion: gateway.networking.k8s.io/v1
kind: HTTPRoute
metadata: { name: ride }
spec:
  parentRefs: [ { name: door } ]
  hostnames: [ api.moduta.example ]
  rules:
    - backendRefs:
        - { name: ride-r1, port: 80, weight: 90 }
        - { name: ride-r2, port: 80, weight: 10 }
#endregion weight
EOF
k apply -f "$TMP/route.yaml" > /dev/null; until_ok 300 'at 80 "" /who | grep -q "^200"'
count() { local p=$(door_port $ns door 80); seq 2000 | xargs -P 16 -n 50 sh -c 'for i; do r=$(curl --noproxy "*" -s -w " %{http_code}" -H "Host: api.moduta.example" '"http://$(node_ip):$p/who"'); echo "$r"; done' _ | awk '{n[$1=="r1"||$1=="r2" ? $1 : $NF]++} END {printf "%d\t%d\t%d\n", n["r1"], n["r2"], n["500"]}'; }
row() { printf '%s\t%s\n' "$1" "$(count)"; }
{ printf '무게\tr1\tr2\t500\n'; row "r1 90, r2 10"
  sed -i 's/weight: 90/weight: 50/; s/weight: 10/weight: 50/' "$TMP/route.yaml"; k apply -f "$TMP/route.yaml" > /dev/null; sleep 5; row "r1 50, r2 50"
  sed 's/name: ride-r2/name: ride-r3/; s/ r1, port: 80, weight: 50/ r1, port: 80, weight: 90/' "$TMP/route.yaml" > "$TMP/bad.yaml"; k apply -f "$TMP/bad.yaml" > /dev/null; sleep 5; row "r1 50, 없는 r3 50"
} | table

# 45장: 무게로 나누면 한 사람이 두 버전을 오가요. 쿠키로 붙여 두고, 우리 직원은 먼저 보내요
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_gateway; ns=sticky-$$; new_ns $ns; . "$LAB/scripts/inside/door.sh"; image labapp > /dev/null; "$LAB/cluster" load lab/labapp:dev
for r in r1 r2; do two ride-$r $r; done
for r in r1 r2; do k rollout status deploy/ride-$r --timeout=120s > /dev/null; done; part gateway | k apply -f - > /dev/null
cat > "$TMP/plain.yaml" <<'EOF'
apiVersion: gateway.networking.k8s.io/v1
kind: HTTPRoute
metadata: { name: ride }
spec:
  parentRefs: [ { name: door } ]
  hostnames: [ api.moduta.example ]
  rules:
    - backendRefs: [ { name: ride-r1, port: 80, weight: 50 }, { name: ride-r2, port: 80, weight: 50 } ]
EOF
cat > "$TMP/cookie.yaml" <<'EOF'
apiVersion: gateway.networking.k8s.io/v1
kind: HTTPRoute
metadata: { name: ride }
spec:
  parentRefs: [ { name: door } ]
  hostnames: [ api.moduta.example ]
#region cookie
  rules:
    - matches:                                   # 1. 이미 정해진 사람과 직원은 r2로
        - headers: [ { name: cookie, type: RegularExpression, value: ".*ver=r2.*" } ]
        - headers: [ { name: x-staff, value: "yes" } ]
      backendRefs: [ { name: ride-r2, port: 80 } ]
    - matches:
        - headers: [ { name: cookie, type: RegularExpression, value: ".*ver=r1.*" } ]
      backendRefs: [ { name: ride-r1, port: 80 } ]
    - backendRefs:                               # 2. 처음 온 사람만 무게로 나누고, 쿠키를 줘요
        - name: ride-r1
          port: 80
          weight: 50
          filters:
            - type: ResponseHeaderModifier
              responseHeaderModifier: { set: [ { name: set-cookie, value: "ver=r1; Path=/" } ] }
        - name: ride-r2
          port: 80
          weight: 50
          filters:
            - type: ResponseHeaderModifier
              responseHeaderModifier: { set: [ { name: set-cookie, value: "ver=r2; Path=/" } ] }
#endregion cookie
EOF
k apply -f "$TMP/plain.yaml" > /dev/null; until_ok 300 'at 80 "" /who | grep -q "^200"'; U="http://$(node_ip):$(door_port $ns door 80)/who"
ride() { local jar=$TMP/jar.$1 s=; rm -f "$jar"; for _ in 1 2 3 4 5 6 7 8; do s="$s $(curl --noproxy '*' -s -b "$jar" -c "$jar" -H 'Host: api.moduta.example' "${@:2}" "$U" | cut -d' ' -f1)"; done; echo $s; }
{ printf '나누는 방법\t사람\t잇달아 여덟 번 부르면\n'
  for u in 민지 준호 서연; do printf '무게만\t%s\t%s\n' $u "$(ride $u)"; done
  k apply -f "$TMP/cookie.yaml" > /dev/null; sleep 5
  for u in 민지 준호 서연; do printf '무게 + 쿠키\t%s\t%s\n' $u "$(ride $u)"; done; printf '무게 + 쿠키\t직원\t%s\n' "$(ride staff -H 'x-staff: yes')"; } | table
k get httproute ride -o jsonpath='{range .status.parents[0].conditions[*]}{.type}={.status} {end}{"\n"}' > "$TMP/c"; grep -q 'Accepted=True' "$TMP/c" || cat "$TMP/c"

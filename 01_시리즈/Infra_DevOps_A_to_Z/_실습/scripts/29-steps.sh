# 29장: 밖에서 닿을 때까지 하나씩 만들어요. 만든 것마다 상태가 뭐라고 하고, 부르면 무엇이 오나
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_gateway; ns=door-$$; new_ns $ns; . "$LAB/scripts/inside/door.sh"
ride_up 1; undo "kubectl delete gatewayclass empty"
k apply -f - > /dev/null <<'EOF'
#region ingress
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata: { name: ride }
spec:
  rules:
    - host: api.moduta.example
      http:
        paths:
          - { path: /api/, pathType: Prefix, backend: { service: { name: ride-api, port: { number: 80 } } } }
#endregion ingress
EOF
raw() { curl --noproxy '*' -s -m 3 -o /dev/null -w '%{http_code}' -H 'Host: api.moduta.example' "http://$(node_ip):80/api/bikes/B17" || true; }
row() { printf '%s\t%s\t%s\n' "$1" "$2" "$3"; }
{ printf '만든 것\t상태가 하는 말\t밖에서 부르면\n'
  sleep 8; a=$(k get ingress ride -o jsonpath='{.status.loadBalancer.ingress}'); c=$(raw); row "Ingress (맡을 컨트롤러 없음)" "ADDRESS ${a:-비어 있음}" "$([ "$c" = 000 ] && echo '연결 거절' || echo "$c")"
  part route | k apply -f - > /dev/null; sleep 5; row "HTTPRoute만" "Accepted $(cond httproute ride Accepted)" "$(at 80)"
  part gateway | sed 's/lab$/empty/' | k apply -f - > /dev/null
  k apply -f - > /dev/null <<'EOF'
{ apiVersion: gateway.networking.k8s.io/v1, kind: GatewayClass, metadata: { name: empty }, spec: { controllerName: example.com/nobody } }
EOF
  sleep 5; row "Gateway (맡을 컨트롤러 없음)" "Programmed $(cond gateway door Programmed)" "$(at 80)"
  k delete gateway door > /dev/null; part gateway | k apply -f - > /dev/null; until_ok 300 'at 80 | grep -q 200'
  row "맡을 컨트롤러가 있는 Gateway" "Programmed $(cond gateway door Programmed), Route Accepted $(cond httproute ride Accepted)" "$(at 80 | cut -d' ' -f1-3)"
} | table
head_ "Gateway 하나를 만들자 생긴 것"
k -n envoy-gateway-system get deploy,svc -l gateway.envoyproxy.io/owning-gateway-namespace=$ns --no-headers | awk '{print "  "$1, ($1 ~ /^service/ ? $2" "$5 : $2)}' | sed -E "s/-$ns/-내방/"

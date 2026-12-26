# 29장: 문에서 TLS를 풀어요. 인증서가 없을 때, 넣었을 때, 바꿨을 때
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_gateway; ns=cert-$$; new_ns $ns; . "$LAB/scripts/inside/door.sh"
ride_up 1
make() { openssl req -x509 -newkey rsa:2048 -nodes -days "$2" -subj "/CN=$1" -addext "subjectAltName=DNS:api.moduta.example" -keyout "$TMP/$1.key" -out "$TMP/$1.crt" 2> /dev/null; }
make first 30; make second 90
part route | k apply -f - > /dev/null
k apply -f - > /dev/null <<'EOF'
#region tls
apiVersion: gateway.networking.k8s.io/v1
kind: Gateway
metadata: { name: door }
spec:
  gatewayClassName: lab
  listeners:
    - name: secure
      protocol: HTTPS
      port: 443
      hostname: "*.moduta.example"
      tls:
        mode: Terminate                             # 여기서 풀고 안쪽은 평문으로
        certificateRefs: [ { name: door-cert } ]    # TLS 형식의 Secret
#endregion tls
EOF
state() { k get gateway door -o jsonpath='{range .status.listeners[0].conditions[?(@.type=="ResolvedRefs")]}{.status} {.reason}{end}'; }
call() { local p=$(door_port $ns door 443); [ -n "$p" ] || { echo "문이 없음"; return; }; curl --noproxy '*' -s -m 5 --cacert "$TMP/$1.crt" --resolve "api.moduta.example:$p:$(node_ip)" -o "$TMP/b" -w '%{http_code}' "https://api.moduta.example:$p/api/bikes/B17" > "$TMP/code" 2>/dev/null && cat "$TMP/code" || case $? in 60) echo "인증서를 못 믿음";; 7|35|56) echo "연결 안 됨";; *) echo "실패";; esac; }
served() { local p=$(door_port $ns door 443); echo | openssl s_client -connect "$(node_ip):$p" -servername api.moduta.example 2>/dev/null | openssl x509 -noout -subject 2>/dev/null | sed 's/subject=CN *= */CN /'; }
row() { printf '%s\t%s\t%s\t%s\n' "$1" "$(state)" "$(served | grep . || echo '없음')" "$2"; }
{ printf '한 일\t리스너의 ResolvedRefs\t보여 준 인증서\t첫 인증서를 믿는 손님\n'
  sleep 15; row "Secret이 없음" "$(call first)"
  k create secret tls door-cert --cert="$TMP/first.crt" --key="$TMP/first.key" > /dev/null; until_ok 300 'call first | grep -q 200'; row "첫 인증서를 넣음" "$(call first)"
  envoy() { k -n envoy-gateway-system get pod -l gateway.envoyproxy.io/owning-gateway-namespace=$ns -o jsonpath='{.items[0].metadata.name} {.items[0].status.containerStatuses[0].restartCount}'; }; was=$(envoy)
  k create secret tls door-cert --cert="$TMP/second.crt" --key="$TMP/second.key" --dry-run=client -o yaml | k apply -f - > /dev/null 2>&1; t0=$(date +%s%N); until_ok 300 'served | grep -q second'; t=$(( ($(date +%s%N) - t0) / 1000000 ))
  row "새 인증서로 바꿈" "$(call first)"; echo "$t" > "$TMP/t"; [ "$was" = "$(envoy)" ] && echo 같은 > "$TMP/same" || echo 다른 > "$TMP/same"
} | table
say; say "Secret을 바꾸고 $(awk '{printf "%.1f", $1/1000}' "$TMP/t")초 뒤부터 새 인증서를 보여 줬어요. 문(Envoy)은 $(cat "$TMP/same") Pod 그대로예요"

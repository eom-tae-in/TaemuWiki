#!/bin/bash
# 작은 인터넷에 서비스를 켜요: DNS(dns), 로드밸런서(lb의 nginx), 대여 서비스(app의 파이썬)
mkdir -p /run/town; cd /run/town; echo "5 0" > /run/sea
on() { local n=$1; shift; ip netns exec "$n" "$@"; }
(on sea python3 /town/sea.py > sea.log 2>&1 &)
# 인증서: 뿌리(root) → 중간(mid) → api.example.com. 뿌리는 이 상자의 모든 컴퓨터가 믿어요
q() { openssl "$@" 2>/dev/null; }; new() { q ecparam -name prime256v1 -genkey -noout -out $1.key; q req -new -key $1.key -subj "$2" -out $1.csr; }
new root "/CN=Town Root CA"; q x509 -req -in root.csr -signkey root.key -days 3650 -out root.crt -extfile <(echo "basicConstraints=critical,CA:TRUE")
new mid "/CN=Town Issuing CA"; q x509 -req -in mid.csr -CA root.crt -CAkey root.key -CAcreateserial -days 1825 -out mid.crt -extfile <(echo "basicConstraints=critical,CA:TRUE,pathlen:0")
new api "/CN=api.example.com"; q x509 -req -in api.csr -CA mid.crt -CAkey mid.key -CAcreateserial -days 90 -out api.crt -extfile <(echo "subjectAltName=DNS:api.example.com")
cat api.crt mid.crt > chain.crt; cp root.crt /usr/local/share/ca-certificates/town.crt; update-ca-certificates > /dev/null 2>&1
cat > nginx.conf <<'N'
pid /run/town/nginx.pid; error_log /run/town/nginx.err; events {}
http {
  access_log /run/town/access.log; proxy_http_version 1.1;
  upstream app { server 10.0.10.87:8080; keepalive 8; }
  server { listen 80; return 301 https://$host$request_uri; }
  server { listen 443 ssl http2; server_name api.example.com;
    ssl_certificate /run/town/chain.crt; ssl_certificate_key /run/town/api.key;
    location / { proxy_pass http://app; proxy_set_header Connection ""; proxy_set_header Host $host; proxy_set_header X-Forwarded-For $remote_addr; proxy_read_timeout 5s; } }
}
N
on dns dnsmasq --conf-file=/town/dns.conf --log-facility=/run/town/dns.log
(on app python3 /town/app.py > app.log 2>&1 &)
on lb nginx -c /run/town/nginx.conf
until on laptop curl -sf -m 2 -o /dev/null https://api.example.com/bikes/123; do sleep 0.2; done

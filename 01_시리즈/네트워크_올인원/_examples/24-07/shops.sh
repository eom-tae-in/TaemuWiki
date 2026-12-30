#!/bin/bash
# 상자의 lb에 한 곳씩 틀린 HTTPS 서버를 여러 포트로 켜요. more.sh의 shops가 컨테이너 안에서 불러 써요.
cd /run/town; q() { openssl "$@" 2>/dev/null; }
key() { q ecparam -name prime256v1 -genkey -noout -out $1.key; q req -new -key $1.key -subj "$2" -out $1.csr; }
leaf() { key $1 "/CN=$2"; shift; q x509 -req -in $n.csr -CA mid.crt -CAkey mid.key -CAcreateserial -extfile <(echo "subjectAltName=DNS:$1") -out $n.crt "${@:2}"; cat $n.crt mid.crt > $n.pem; }
n=shop;  leaf shop shop.example.com -days 90                            # 이름이 달라요
n=soon;  leaf soon api.example.com -days 10                             # 열흘 남았어요
key self /CN=api.example.com; q x509 -req -in self.csr -signkey self.key -days 90 -extfile <(echo "subjectAltName=DNS:api.example.com") -out self.pem   # 스스로 서명
# 끝난 인증서: 3.0의 x509에는 날짜를 적는 자리가 없어서 ca 명령으로 만들어요
key old /CN=api.example.com; : > index.txt; echo 1000 > serial
q ca -batch -config <(printf '%s\n' '[ca]' 'default_ca=c' '[c]' 'database=/run/town/index.txt' 'serial=/run/town/serial' 'new_certs_dir=/run/town' 'default_md=sha256' 'policy=p' '[p]' 'commonName=supplied') \
  -cert mid.crt -keyfile mid.key -startdate 20260901000000Z -enddate 20261201000000Z -extfile <(echo "subjectAltName=DNS:api.example.com") -in old.csr -out old.crt -notext
cat old.crt mid.crt > old.pem; cp api.crt lone.pem; cp api.key lone.key  # lone: 중간 인증서를 빠뜨려요
{ echo 'pid /run/town/shops.pid; error_log /run/town/shops.err; events {} http { access_log off;'
  for s in 8441:old 8442:lone 8443:shop 8444:self 8445:soon; do f=${s#*:}
    echo "server { listen ${s%:*} ssl; ssl_certificate $f.pem; ssl_certificate_key $f.key; return 200 '$f\n'; }"; done
  # 9443: 이름마다 다른 인증서. 이름이 없으면 shop
  echo "server { listen 9443 ssl default_server; server_name shop.example.com; ssl_certificate shop.pem; ssl_certificate_key shop.key; return 200 'shop\n'; }"
  echo "server { listen 9443 ssl; server_name api.example.com; ssl_certificate chain.crt; ssl_certificate_key api.key; return 200 'api\n'; } }"; } > shops.conf
ip netns exec lb nginx -c /run/town/shops.conf

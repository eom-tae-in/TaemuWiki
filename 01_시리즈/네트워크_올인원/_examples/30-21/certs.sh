#!/bin/bash
# 연습용 인증서를 /run/tls에 만들어요: 뿌리(root) → 중간(mid) → 결제사. 진짜 서비스에는 쓰지 않아요
mkdir -p /run/tls; cd /run/tls
q() { openssl "$@" 2>/dev/null; }
key() { q genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out $1.key; q req -new -key $1.key -subj "$2" -out $1.csr; }
key root "/CN=Lab Root"; q x509 -req -in root.csr -signkey root.key -days 3650 -out root.crt -extfile <(echo "basicConstraints=critical,CA:TRUE")
key mid "/CN=Lab Middle"; q x509 -req -in mid.csr -CA root.crt -CAkey root.key -CAcreateserial -days 1825 -out mid.crt -extfile <(echo "basicConstraints=critical,CA:TRUE")
cat > ca.conf <<'C'
[ca]
default_ca=c
[c]
database=/run/tls/index
new_certs_dir=/run/tls
rand_serial=yes
default_md=sha256
policy=p
unique_subject=no
[p]
commonName=supplied
C
touch index
# leaf 이름 주소이름 끝나는때     끝나는 때는 date가 읽는 글이에요. 예) leaf pay pay.example.com '+20 sec'
cat > leaf.sh <<'L'
#!/bin/bash
cd /run/tls; [ -f $1.key ] || openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out $1.key 2>/dev/null
openssl req -new -key $1.key -subj "/CN=$2" -out $1.csr 2>/dev/null
openssl ca -batch -notext -config ca.conf -cert mid.crt -keyfile mid.key -in $1.csr -out $1.one -startdate $(date -u -d '-100 day' +%y%m%d%H%M%SZ) \
  -enddate $(date -u -d "$3" +%y%m%d%H%M%SZ) -extfile <(echo "subjectAltName=DNS:$2") 2>/dev/null
cat $1.one mid.crt > $1.crt
L
chmod +x leaf.sh; ./leaf.sh pay pay.example.com '+90 day'; ./leaf.sh other shop.example.com '+90 day'; ./leaf.sh old pay.example.com '-1 day'; ./leaf.sh app order-service '+90 day'
q req -x509 -newkey rsa:2048 -nodes -keyout own.key -out own.crt -days 90 -subj /CN=pay.example.com -addext subjectAltName=DNS:pay.example.com
keytool -importcert -noprompt -alias lab -file root.crt -keystore trust.p12 -storepass changeit > /dev/null 2>&1

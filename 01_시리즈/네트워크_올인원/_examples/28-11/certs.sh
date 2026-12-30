# 인증서 네 가지와 회사 CA를 만들고 결제사 넷을 켜요. 진짜, 스스로 서명한 가짜, 같은 CA의 다른 서비스, 기한이 끝난 것
mkdir -p /run/tls28; cd /run/tls28; ec="-newkey ec -pkeyopt ec_paramgen_curve:prime256v1 -nodes"
if [ ! -f ca.crt ]; then
  openssl req -x509 $ec -days 30 -subj "/CN=Company CA" -keyout ca.key -out ca.crt 2>/dev/null
  openssl req -x509 $ec -days 30 -subj "/CN=pay.example.net" -addext "subjectAltName=DNS:pay.example.net" -keyout self.key -out self.crt 2>/dev/null
  for x in "real pay.example.net" "other stock.example.net" "late pay.example.net"; do set -- $x
    openssl req $ec -subj "/CN=$2" -keyout $1.key -out $1.csr 2>/dev/null; echo "subjectAltName=DNS:$2" > $1.ext
    [ $1 = late ] && when="-days -1" || when="-days 30"
    openssl x509 -req -in $1.csr -CA ca.crt -CAkey ca.key -CAcreateserial $when -extfile $1.ext -out $1.crt 2>err.$1
  done
fi
pkill -f 28-11/fake.py; sleep 0.2; ip netns exec pay setsid python3 -B /ex/28-11/fake.py >/run/tls28/log 2>&1 &
ip netns exec fw nft insert rule inet guard forward ip saddr 10.0.10.87 ip daddr 192.0.2.80 tcp dport 4431-4434 accept      # 실습용 문 넷
sleep 0.6

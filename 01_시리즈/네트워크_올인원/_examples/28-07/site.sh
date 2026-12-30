# 가게의 인증서를 만들고 web의 443을 열어요.  site.sh plain|tls     인증서는 처음 한 번만 만들어요
mkdir -p /run/pki; cd /run/pki
if [ ! -f ca.crt ]; then
  openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 -nodes -days 30 -subj "/CN=Practice CA" -keyout ca.key -out ca.crt 2>/dev/null
  sign() { openssl req -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 -nodes -subj "/CN=$1" -keyout $2.key -out $2.csr 2>/dev/null
    printf "subjectAltName=DNS:$1" > $2.ext; openssl x509 -req -in $2.csr -CA ca.crt -CAkey ca.key -CAcreateserial -days 7 -extfile $2.ext -out $2.crt 2>/dev/null; }
  sign api.example.com shop; sign other.example.net other
  openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 -nodes -days 30 -subj "/CN=api.example.com" -addext "subjectAltName=DNS:api.example.com" -keyout self.key -out self.crt 2>/dev/null
fi
pkill -f 'serve.py web'; pkill -f '28-04/shop.py'; sleep 0.3
[ "$1" = tls ] && set -- /run/pki/shop.crt /run/pki/shop.key || set --
setsid ip netns exec web python3 /ex/28-04/shop.py "$@" >/run/shop.log 2>&1 &
sleep 0.5

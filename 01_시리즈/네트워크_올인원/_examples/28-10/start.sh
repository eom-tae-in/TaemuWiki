# 앞문과 관리 서비스를 켜요.  start.sh place|each trust|check
mkdir -p /run/zt; cd /run/zt; cp /ex/28-10/rules.json rules.json
if [ ! -f ca.crt ]; then
  openssl rand 32 > login.key; openssl rand 32 > inner.key
  openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 -nodes -days 30 -subj "/CN=Company CA" -keyout ca.key -out ca.crt 2>/dev/null
  for n in gate laptop-mina laptop-boss; do
    openssl req -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 -nodes -subj "/CN=$n" -keyout $n.key -out $n.csr 2>/dev/null; printf "subjectAltName=DNS:api.example.com" > $n.ext
    openssl x509 -req -in $n.csr -CA ca.crt -CAkey ca.key -CAcreateserial -days 7 -extfile $n.ext -out $n.crt 2>/dev/null
  done
fi
pkill -f 'serve.py web'; pkill -f 'serve.py app'; pkill -f 28-10/gate.py; pkill -f 28-10/admin.py; sleep 0.3
setsid ip netns exec web python3 -B /ex/28-10/gate.py $1 >/run/zt/gate.err 2>&1 & setsid ip netns exec app python3 -B /ex/28-10/admin.py $2 >/run/zt/admin.err 2>&1 &
sleep 0.7

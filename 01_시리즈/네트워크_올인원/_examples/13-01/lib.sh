# TLS 실습에서 함께 쓰는 짧은 이름들.  . ../13-01/lib.sh
DC="docker compose"
API=api.example.com
MID=172.28.69.30
VIA="--http1.1 --connect-to ::$MID:"          # 주소는 그대로 두고 길 가운데의 프로그램에 연결해요
pc()    { $DC exec -T pc "$@"; }              # 내 컴퓨터(pc)에서 실행
seen()  { $DC logs --no-log-prefix mid; }     # 길 가운데에서 본 것
# certs 이름: pki.sh의 방법으로 13-01/certs에 인증서를 만들어요. Mac의 openssl은 달라서 컨테이너 것을 써요
certs() { docker run --rm -u "$(id -u):$(id -g)" -v "$PWD/../13-01:/w" -w /w nginx:1.29 bash -c ". ./pki.sh; $*"; }

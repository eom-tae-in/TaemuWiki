# 인가 서버 실습에서 더 쓰는 짧은 이름들.  cd _examples/14-01 && . ../15-06/lib.sh
. ./lib.sh
cu() { $DC exec -T browser curl -s --cacert /certs/root.crt "$@"; }          # 실습망 안에서 https로 불러요
ready() { for u in "$@"; do until cu -f -o /dev/null https://$u; do sleep 1; done; done; }   # 앱이 켜질 때까지 기다려요
# robot sales.read   사람 없이, 프로그램의 이름과 비밀로 토큰을 받아요
robot() { cu https://auth.example.com/oauth2/token -u night:night-secret -d grant_type=client_credentials -d scope=$1; }
token() { sed -E 's/.*"access_token":"([^"]*).*/\1/'; }                       # 답에서 접근 토큰만 꺼내요
body() { cut -d. -f2 | tr '_-' '/+' | base64 -d 2>/dev/null; echo; }          # 토큰의 내용만 풀어요

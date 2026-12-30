# . ../13-04/try.sh   (13-01의 lib.sh 다음에)
DC="docker compose -f compose.yaml -f ../13-04/chain.yaml"
# try 이름 포트 [도메인]: 그 포트의 인증서로 연결해 보고 curl이 한 말을 봐요
try() { echo "$1: $(pc curl -sS --connect-to "::172.28.69.20:$2" "https://${3:-$API}/" 2>&1 | head -1)"; }

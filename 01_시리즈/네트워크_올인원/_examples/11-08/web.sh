# . ../11-08/web.sh 로 읽어요 (_examples/11-02에서)
DC="docker compose -f compose.yaml -f slow.yaml -f ../11-08/web.yaml"
java25() {
  docker run --rm --network dnslab_dns --dns 172.28.62.53 \
    -v "$PWD/../11-08:/w:ro" eclipse-temurin:25-jdk java "$@"
}
# addresses app 5 172.28.62.71 172.28.62.72: 이름 하나에 A를 여러 줄 달아요
addresses() {
  name=$1 ttl=$2; shift 2
  lines="update delete $name.example.com. A"
  for ip in "$@"; do lines="$lines
update add $name.example.com. $ttl A $ip"; done
  update "$lines"
}
# guard 2 3: web1을 2초마다 확인해서 3번 이어서 실패하면 app을 web2로 바꿔요
guard() {
  bad=0
  while [ $bad -lt "$2" ]; do
    sleep "$1"
    if pc curl -s -m 1 -o /dev/null http://172.28.62.71/; then bad=0; else bad=$((bad + 1)); fi
  done
  addresses app 5 172.28.62.72; echo "확인 담당: app을 web2로 바꿨어요"
}

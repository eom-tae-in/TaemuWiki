# . ../11-11/fault.sh 로 읽어요 (_examples/11-02에서)
DC="docker compose -f compose.yaml -f slow.yaml -f ../11-11/fault.yaml"
# ask "nameserver 172.28.62.53" nope.example.com: 그 DNS 설정으로 자바에서 이름을 찾아요
ask() {
  printf '%s\n' "$1" > ../11-11/resolv.conf; shift
  docker run --rm --network dnslab_dns -v "$PWD/../11-11:/w:ro" \
    -v "$PWD/../11-11/resolv.conf:/etc/resolv.conf:ro" \
    eclipse-temurin:25-jdk java "/w/${RUN:-Ask}.java" "$@"
}
# ten a: 처음 묻는 이름 10개(a1, a2 …)를 리졸버에 물어 걸린 시간을 봐요
ten() {
  for i in 1 2 3 4 5 6 7 8 9 10; do
    pc dig "$1$i.example.com" | awk '/Query time/ { printf "%s ", $4 }'
  done; echo ms
}
# astray: dev.example.com을 그 구역을 모르는 서버(172.28.62.40)에 맡겨요
astray() {
  update "update add dev.example.com. 300 NS ns1.dev.example.com.
update add ns1.dev.example.com. 300 A 172.28.62.40"
}

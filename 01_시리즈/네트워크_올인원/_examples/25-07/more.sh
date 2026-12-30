# 25-07에서 더 쓰는 짧은 이름들.  cd _examples/25-07 && . ./more.sh && desktop
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../25-01/lib.sh"
# desktop    Docker Desktop의 모양을 흉내 내요. 상자가 "가상 머신", 네트워크 공간 mac이 "맥"이에요. 둘을 잇는 길(주소)은 없고 relay.py만 이어 줘요
#            진짜 Docker Desktop의 프로그램이 아니에요. 구조가 같을 때 무엇이 보이는지만 확인해요
desktop() { up; server ip netns add mac; mac ip link set lo up
  server ip addr add 192.168.65.254/32 dev lo
  run web -p 8080:8080 --add-host host.docker.internal:192.168.65.254
  relay mac tcp:127.0.0.1:8080 unix:/tmp/in.sock; relay vm unix:/tmp/in.sock tcp:127.0.0.1:8080
  relay vm tcp:192.168.65.254:9000 unix:/tmp/out.sock; relay mac unix:/tmp/out.sock tcp:127.0.0.1:9000
  docker exec -d net2501 ip netns exec mac env HOST=127.0.0.1 PORT=9000 python3 /ex/25-01/shop/app.py; sleep 1; }
mac() { docker exec -i net2501 ip netns exec mac "$@"; }          # mac curl ...    "맥"의 터미널에서 돌려요
relay() { if [ "$1" = mac ]; then docker exec -d net2501 ip netns exec mac python3 /ex/25-07/relay.py "$2" "$3"; else docker exec -d net2501 python3 /ex/25-07/relay.py "$2" "$3"; fi; }

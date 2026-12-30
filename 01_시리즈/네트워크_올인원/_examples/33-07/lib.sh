# 33-07 실습. 잃는 길에서 WebSocket과 WebTransport를 견줘요.  cd _examples/33-07 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch
E7="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
up() { docker image inspect netlab-v:1 > /dev/null 2>&1 || docker build -q -t netlab-v:1 "$E7/../27-01" > /dev/null
  docker image inspect netlab-browser:1 > /dev/null 2>&1 || docker build -q -t netlab-browser:1 "$E7/../14-01" > /dev/null; down
  docker run --rm -v "$E7/server:/src:ro" -v net3307:/srv -e CGO_ENABLED=0 "${GO_IMAGE:-golang:1.27}" sh -c 'cp -r /src /tmp/s && cd /tmp/s && go build -buildvcs=false -o /srv/bike . 2> /srv/err || cat /srv/err'
  docker run -d --init --name net3307 --hostname guest --network none --add-host bike.example.com:10.0.7.2 --cap-add NET_ADMIN --cap-add SYS_ADMIN --security-opt apparmor=unconfined \
    --security-opt seccomp=unconfined -v "$E7/..:/ex:ro" -v net3307:/srv netlab-v:1 bash /ex/33-07/world.sh > /dev/null
  docker exec net3307 bash -c 'for i in $(seq 60); do curl -sk -m 1 -o /dev/null https://bike.example.com/hello && exit 0; sleep 0.2; done; exit 1' && echo "손님, 길, 서버가 켜졌어요"; }
down() { docker rm -f net3307 > /dev/null 2>&1; docker volume rm net3307 > /dev/null 2>&1; }
# road delay=50 loss=2      손님과 서버 사이의 길. 한쪽 지연(ms)과 잃는 비율(%)
road() { docker exec net3307 sh -c "echo '$*' > /run/road"; sleep 0.3; }
# watch ws 500 [모두]       크롬이 위치 500개를 받아요. ws, stream, data
watch() { docker run --rm --init --shm-size 1g --network container:net3307 -v "$E7:/ex:ro" -v net3307:/srv:ro -v "$E7/../14-01/see.mjs:/lab/see.mjs:ro" netlab-browser:1 node /ex/watch.mjs "$@"; }
# hello first|both|alt|only    JDK 26의 HttpClient가 /hello를 세 번 불러요
hello() { docker run --rm --network container:net3307 -v "$E7:/ex:ro" -v net3307:/srv:ro eclipse-temurin:26-jdk java /ex/Hello.java "$@"; }
# udp off / udp on          길 가운데의 방화벽이 UDP 443을 말없이 버려요
udp() { docker exec net3307 sh -c 'nft delete table inet wall 2>/dev/null; true'; [ "$1" = on ] || docker exec net3307 nft 'add table inet wall; add chain inet wall out { type filter hook output priority 0; }; add rule inet wall out udp dport 443 drop'; }

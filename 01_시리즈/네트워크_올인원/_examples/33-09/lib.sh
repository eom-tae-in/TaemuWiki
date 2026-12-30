# 33-09 실습. 숫자 뭉치를 모두 더해 나눠 갖기, 길 겹침 계산, 소프트웨어 RDMA.  cd _examples/33-09 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch
E9="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
box9() { docker exec net3309 "$@"; }
up() { docker image inspect netlab-v:1 > /dev/null 2>&1 || docker build -q -t netlab-v:1 "$E9/../27-01" > /dev/null; down
  docker run -d --init --name net3309 --network none --privileged -v "$E9:/ex:ro" netlab-v:1 sleep 86400 > /dev/null; box9 bash -c '. /ex/room.sh 8; for i in 0 1 2 3 4 5 6 7; do rate $i 100; done' && echo "컴퓨터 8대가 100Mbps로 이어졌어요"; }
down() { docker rm -f net3309 net3309r > /dev/null 2>&1; }
# link 3 50           3번 컴퓨터의 선을 50Mbps로
link() { box9 bash -c "$(sed -n '/^rate()/p' "$E9/room.sh"); rate $1 $2"; echo "$1번의 선: ${2}Mbps"; }
# share ring 4 10     4대가 10MB씩 들고 고리로(ring) 또는 0번에 모아서(star) 더해요
share() { box9 bash -c 'for i in $(seq 0 $(($2 - 1))); do ip netns exec g$i python3 /ex/ring.py $1 $i $2 $3 & done; wait' _ "$1" "$2" "$3" | sort -n | awk -v w="$1" -v n="$2" '{ if ($2 > m) m = $2; if ($3 != "맞음") bad = 1 } END { printf "%s %d대: %.2f초, 합계 %s\n", w, n, m, bad ? "틀림" : "맞음" }'; }
# spread             길 겹침을 만 번 흉내 내요
spread() { docker run --rm -v "$E9:/ex:ro" netlab-v:1 python3 /ex/spread.py; }
# card '명령'          소프트웨어 RDMA 카드 둘이 있는 리눅스에서 돌려요. 커널에 rdma_rxe가 있어야 해요
# 도커의 커널에 없으면 VM_RUN에 그런 리눅스에서 명령을 돌리는 방법을 넣어요
card() { if [ -n "${VM_RUN:-}" ]; then $VM_RUN bash -c ". /ex/33-09/pair.sh; $1" < /dev/null; return; fi
  docker image inspect netlab-rdma:1 > /dev/null 2>&1 || docker build -q -t netlab-rdma:1 "$E9" > /dev/null
  docker inspect net3309r > /dev/null 2>&1 || docker run -d --init --name net3309r --network none --privileged -v /lib/modules:/lib/modules:ro -v "$E9/..:/ex:ro" netlab-rdma:1 sleep 86400 > /dev/null
  docker exec net3309r bash -c 'modprobe rdma_rxe 2> /dev/null; rdma link add t0 type rxe netdev lo 2> /dev/null && rdma link del t0' || { echo "이 리눅스 커널에는 rdma_rxe가 없어요. share와 spread만 할 수 있어요"; return 1; }
  docker exec net3309r bash -c ". /ex/33-09/pair.sh; $1"; }

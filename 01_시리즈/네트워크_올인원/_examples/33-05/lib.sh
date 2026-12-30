# 33-05 실습. 두 클라우드를 잇고, 이은 선과 한쪽을 끊어 봐요.  cd _examples/33-05 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch
E5="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"; AWS=198.51.100.20; GCP=192.0.2.20
up() { docker image inspect netlab-v:1 > /dev/null 2>&1 || docker build -q -t netlab-v:1 "$E5/../27-01" > /dev/null
  down; docker run -d --init --name net3305 --network none --cap-add NET_ADMIN --cap-add SYS_ADMIN --security-opt apparmor=unconfined --security-opt seccomp=unconfined \
    -v "$E5/..:/ex:ro" netlab-v:1 python3 /ex/33-05/clouds.py > /dev/null
  box bash -c 'for i in $(seq 60); do ip netns exec user curl -s -m 1 -o /dev/null http://192.0.2.20/orders && break; sleep 0.2; done'; sleep 1.5; echo "두 클라우드가 켜졌어요"; }
box() { docker exec -i net3305 "$@"; }
on() { box ip netns exec "$@"; }
down() { docker rm -f net3305 > /dev/null 2>&1; }
# buy split 5 [aws,gcp]   5초 동안 1초에 40번 주문. 문은 적은 차례로 두드려요
buy() { on user python3 /ex/33-05/buy.py "$2" "$1" "${3:-aws}"; }
later() { (sleep "$1"; "${@:2}" > /dev/null 2>&1) & }
line() { box ip -n aws link set to-gcp "$1"; [ "$1" = down ] || box ip -n aws route replace $GCP/32 dev to-gcp src $AWS; }          # line down   두 클라우드 사이의 선만 끊어요
aws_is() { box ip -n user link set to-aws "$1"; line "$1"; [ "$1" = down ] || box ip -n user route replace $AWS/32 dev to-aws src 203.0.113.10; }    # aws_is down   aws를 통째로 멈춘 것과 같아요
bytes() { on "$1" cat "/sys/class/net/to-$2/statistics/tx_bytes"; }
# toll split   주문 200번 동안 두 클라우드 사이를 지나간 바이트를 방향마다 재요
toll() { local a g a2 g2; a=$(bytes aws gcp); g=$(bytes gcp aws); buy "$1" 5; a2=$(bytes aws gcp); g2=$(bytes gcp aws); echo "       주문 하나에  aws에서 나감 $(((a2-a)/200))바이트  gcp에서 나감 $(((g2-g)/200))바이트"; }
db() { on gcp curl -s "http://$GCP/own?db=$([ "$1" = own ] && echo 1 || echo 0)" > /dev/null; }      # db own / db far   gcp의 앱이 제 DB를 쓸지, aws의 DB를 쓸지
count() { echo "aws의 주문 $(on aws curl -s http://$AWS/orders)개, gcp의 사본 $(on gcp curl -s http://$GCP/orders)개"; }
# rent aws 7 mina   그 클라우드의 앱에 자전거 한 대를 빌려 달라고 해요
rent() { local at; [ "$1" = aws ] && at=$AWS || at=$GCP; echo "$1: $(on user curl -s "http://$at/rent?bike=$2&who=$3")"; }

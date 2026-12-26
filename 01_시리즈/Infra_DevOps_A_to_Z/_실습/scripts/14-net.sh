# 14장: 컨테이너끼리 부르는 이름과 포트, 호스트에 여는 포트 (C03)
. "$(dirname "$0")/../common.sh"; I=$(image ride); N=if-14-$$; docker network create $N > /dev/null; undo "docker network rm $N"; undo "docker rm -fv $N-ride $N-self $N-old"
P1=$(free_port); P2=$(free_port)
#region run
docker run -d --name $N-ride --network $N --network-alias ride \
           -p 127.0.0.1:$P1:8080 $I > /dev/null
docker run -d --name $N-self --network $N --network-alias self \
           -p 127.0.0.1:$P2:8080 $I --server.address=127.0.0.1 > /dev/null
docker run -d --name $N-old $I > /dev/null     # 이름을 안 준 기본 네트워크
#endregion run
until_ok 90 "curl -sf 127.0.0.1:$P1/readyz"; until_ok 60 "docker logs $N-self 2>&1 | grep -q 'Started RideApp'"
from() { docker run --rm --network $1 busybox:1.37 wget -q -T 2 -O - "$2" 2>&1 | sed -E 's/^wget: //; s/.*(Connection refused).*/\1/' | head -1; }
self() { docker exec $N-ride curl -s -m 2 -w '%{errormsg}' "$1" 2>&1 | head -1; }
{ printf '어디서\t부른 주소\t결과\n'
printf '%s\t%s\t%s\n' "옆 컨테이너" "ride:8080" "$(from $N http://ride:8080/api/bikes/B17)" "옆 컨테이너" "ride:(호스트 포트)" "$(from $N http://ride:$P1/api/bikes/B17)" "옆 컨테이너" "localhost:8080" "$(from $N http://localhost:8080/api/bikes/B17)" \
 "호스트" "localhost:(호스트 포트)" "$(curl -s 127.0.0.1:$P1/api/bikes/B17)" "호스트" "ride:8080" "$(curl -s -m 2 -w '%{errormsg}' http://ride:8080/ 2>&1 | sed 's/ (.*//')" "기본 네트워크의 컨테이너" "ride:8080" "$(from bridge http://ride:8080/)"
printf '%s\t%s\t%s\n' "옆 컨테이너" "self:8080 (127.0.0.1에 연 앱)" "$(from $N http://self:8080/api/bikes/B17)" "호스트" "localhost:(self의 포트)" "$(curl -s -m 2 -w '%{errormsg}' 127.0.0.1:$P2/ 2>&1)"; } | table
say; say "[컨테이너 안의 이름 서버와 주소]"; docker exec $N-ride sh -c 'grep nameserver /etc/resolv.conf; hostname -i' | sed 's/^/  /'
say "  docker port: $(docker port $N-ride | sed "s/$P1/18080/")"
#region move
P3=$(free_port)              # 포트는 켤 때 정해요. 바꾸려면 새로 만들어요
docker rm -fv $N-ride > /dev/null
docker run -d --name $N-ride --network $N --network-alias ride \
           -p 127.0.0.1:$P3:8080 $I > /dev/null
#endregion move
until_ok 90 "curl -sf 127.0.0.1:$P3/readyz"
say; say "[호스트 포트만 18080에서 18081로]"; say "  새 포트: $(curl -s 127.0.0.1:$P3/api/bikes/B17)"; say "  옛 포트: $(curl -s -m 2 -w '%{errormsg}' 127.0.0.1:$P1/ 2>&1 | sed -E 's/port [0-9]+/port 18080/; s/after [0-9]+ ms/after 0 ms/')"; say "  옆 컨테이너가 부르는 주소는 그대로 ride:8080: $(from $N http://ride:8080/api/bikes/B17)"

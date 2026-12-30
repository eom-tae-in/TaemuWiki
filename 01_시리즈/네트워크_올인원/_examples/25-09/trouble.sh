#!/bin/bash
# 신고마다의 고장. 답이 적혀 있어요: 먼저 풀어 본 뒤에 읽으세요(answer가 하나씩 보여 줘요)
d=$1; [ "$d" = 아무거나 ] && d=$(shuf -n 1 -e 배포뒤 밖에서거절 밖에서멈춤 정산만 끊김 모두멈춤 안켜짐 정산설정)
docker rm -fv web side > /dev/null 2>&1; docker network rm app old > /dev/null 2>&1; iptables -F DOCKER-USER
docker network create app > /dev/null; docker network create old > /dev/null
web() { docker run -d --name web --hostname web "$@" shop:1 > /dev/null; }
side() { docker run -d --name side --hostname side --network app -e BIKE_URL="${1:-http://web:8080/bikes/123}" shop:1 > /dev/null; }
case $d in
배포뒤)     echo "신고: 새로 배포한 뒤로 아무도 못 들어와요."
    web --network app -p 8080:8080 -e HOST=127.0.0.1; side ;;
밖에서거절) echo "신고: 서버에서는 되는데 제 자리에서는 바로 실패해요."
    web --network app -p 127.0.0.1:8080:8080; side ;;
밖에서멈춤) echo "신고: 서버에서는 되는데 제 자리에서는 한참 기다리다 실패해요."
    web --network app -p 8080:8080; side; iptables -I DOCKER-USER -i eth0 -p tcp --dport 8080 -j DROP ;;
정산만)     echo "신고: 손님은 잘 쓰는데 정산 서비스(side)만 대여 서비스를 못 불러요."
    web --network old -p 8080:8080; side ;;
끊김)       echo "신고: 컨테이너끼리는 되는데 서버에서 부르면 끊겨요."
    web --network app -p 8080:80; side ;;
모두멈춤)   echo "신고: 접속은 되는데 답이 안 와요. 상태는 Up이에요."
    web --network app -p 8080:8080; side; sleep 1; kill -STOP "$(docker inspect -f '{{.State.Pid}}' web)" ;;
안켜짐)     echo "신고: 켰는데 안 열려요."
    web --network app -p 8080:8080 -e HOST=web2 --restart always; side; sleep 5 ;;
정산설정)   echo "신고: 정산 서비스의 화면에 오류가 떠요."
    web --network app -p 8080:8080; side http://localhost:18080/bikes/123 ;;
esac
sleep 1
declare -A a=(
  [배포뒤]="앱이 127.0.0.1만 열어요. 같은 방에서만 돼요. server docker exec web netstat -ltn"
  [밖에서거절]="포트를 서버의 127.0.0.1에만 게시했어요. server docker port web"
  [밖에서멈춤]="DOCKER-USER의 규칙이 바깥에서 온 8080을 말없이 버려요. server iptables -L DOCKER-USER -v -n"
  [정산만]="web은 old에, side는 app에 있어요. 서로 이름도 길도 없어요. ips web side"
  [끊김]="게시한 포트의 짝이 80이에요. 앱은 8080을 열어요. server docker port web"
  [모두멈춤]="앱이 멈춰 있어요. 연결은 커널이 받아 주지만 읽는 사람이 없어요. server docker exec side nc -zv web 8080 은 성공해요"
  [안켜짐]="여는 주소에 모르는 이름(web2)이 적혀 켜지자마자 꺼져요. server docker logs --tail 1 web"
  [정산설정]="대여 서비스는 멀쩡해요. 정산 서비스의 BIKE_URL이 자기 자신을 가리켜요. server docker exec side printenv BIKE_URL"
)
echo "${a[$d]}" > /tmp/answer

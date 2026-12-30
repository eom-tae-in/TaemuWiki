# 22-04 실습에서 더 쓰는 짧은 이름들. 22-01/lib.sh를 먼저 읽어요
watch() { me bash /ex/22-04/watch.sh "$1"; }                     # watch 60   60초 동안 0.5초마다 대여를 불러요
# consul_on   point 상자에 Consul을 켜고, 53번 포트로 DNS에도 답하게 해요
consul_on() { docker run -d --name net2201-consul --network container:net2201-point-1 hashicorp/consul:1.22 \
    agent -dev -client=0.0.0.0 -dns-port=53 -recursor=127.0.0.11 >/dev/null
  until me curl -sf http://point:8500/v1/status/leader 2>/dev/null | grep -q :; do sleep 0.3; done
  local h; for h in me rental; do on $h sh -c 'echo "nameserver 172.28.86.50" > /etc/resolv.conf'; done; }
# reg bike1 172.28.86.30   Consul에 자전거 한 대를 등록하고, 2초마다 /health로 살았는지 보게 해요
reg() { me curl -s -X PUT http://point:8500/v1/agent/service/register -d "{\"ID\":\"$1\",\"Name\":\"bike\",
  \"Address\":\"$2\",\"Port\":8080,\"Check\":{\"HTTP\":\"http://$2:8080/health\",\"Interval\":\"2s\",\"Timeout\":\"1s\"}}"; }
names() { me getent ahostsv4 bike.service.consul | awk '/STREAM/{print $1}' | sort; }   # 이름에 지금 걸린 주소들
# 아래 셋은 실습을 1분 안에 보려고 시간을 줄인 설정이에요. 운영의 기본값은 본문 표에 있어요
server_fast="--eureka.server.enable-self-preservation=false --eureka.server.eviction-interval-timer-in-ms=2000 --eureka.server.response-cache-update-interval-ms=1000"
beat_fast="--eureka.instance.lease-renewal-interval-in-seconds=3 --eureka.instance.lease-expiration-duration-in-seconds=6"
read_fast="--spring.application.name=rental --eureka.client.registry-fetch-interval-seconds=2 --spring.cloud.loadbalancer.cache.ttl=1s"
# shops [대여에 더할 설정]   자전거 두 대(bike, pay 상자)와 대여를 함께 켜고, 대여가 두 대를 다 알 때까지 기다려요
shops() { ( app bike 22-04/shop --me=1호기 $beat_fast & app pay 22-04/shop --me=2호기 $beat_fast & app rental 22-04/shop $read_fast "$@" & wait )
  until get rental/book | grep -q '30.*40'; do sleep 0.5; done; sleep 2; }

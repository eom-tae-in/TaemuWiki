# PART 27 실습에서 함께 쓰는 짧은 이름들.  cd _examples/27-01 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
# 진짜 AWS에는 아무것도 보내지 않아요. 상자의 네트워크는 바깥과 끊겨 있고(--network none), 계정도 요금도 없어요
BOX27="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
# up            빈 계정 하나를 켜요.   shop   그 안에 우리 서비스의 VPC를 만들어요(shop.py)
up() { docker image inspect netlab-v:1 >/dev/null 2>&1 || docker build -q -t netlab-v:1 "$BOX27" >/dev/null
  docker rm -f net27 >/dev/null 2>&1
  docker run -d --init --name net27 --hostname cloud --network none --cap-add NET_ADMIN --cap-add SYS_ADMIN \
    --security-opt apparmor=unconfined --security-opt seccomp=unconfined --device /dev/net/tun -v "$BOX27/..:/ex:ro" netlab-v:1 python3 /ex/27-01/cloud.py >/dev/null
  for i in $(seq 60); do docker exec net27 curl -s -o /dev/null 127.0.0.1:5000/_cloud/why 2>/dev/null && return; sleep 0.3; done; echo "안 켜졌어요. docker logs net27을 봐요"; return 1; }
shop()  { docker exec -i net27 python3 /ex/27-01/shop.py; for i in $(seq 30); do on guest curl -s -m 1 -o /dev/null 198.51.100.21 && break; sleep 0.3; done; clear_logs; }
team()  { docker exec -i net27 python3 /ex/27-01/team.py "$@"; }            # team stats 10.1.0.0/16   다른 팀의 VPC와 서버 하나
down()  { docker rm -f net27 >/dev/null 2>&1; }
aws()   { docker exec -i net27 aws "$@"; }                               # 진짜와 같은 AWS 명령. 상자 안의 흉내 서버가 받아요
on()    { local h=$1; shift; docker exec -i net27 ip netns exec "$h" "$@"; }   # on app-a curl …   그 컴퓨터에서 명령을 돌려요
cloud() { docker exec net27 curl -s "127.0.0.1:5000/_cloud/$1"; }
of()    { cloud "ids?name=$1"; }                                         # of app-sg          이름으로 아이디를 찾아요
asks()  { on "$1" curl -s "$2/[1-21]" -o /dev/null -w '%{time_total}\n' | awk 'NR>1 {s+=$1} END {printf "20번 %.0fms\n", s*1000}'; }   # asks app-a db:3306   연결 하나로 20번 물어요(연결을 맺는 첫 번은 빼요)
flows() { cloud "flows?who=$1"; }                                        # flows db           그 ENI의 흐름 로그
why()   { cloud why; }                                                   # why                막힌 패킷과 막은 자리
clear_logs() { cloud clear; }                                            # 로그와 막힌 기록을 비워요
az()    { cloud "az?letter=$1&state=$2"; }                               # az a down          AZ 하나를 통째로 멈춰요.  az a up
far()   { cloud "far?name=$1&ms=$2"; }                                  # far db 30          그 컴퓨터까지의 왕복을 30ms 늘려요
ena()   { cloud "ena?who=$1"; }                                          # ena app-a          DNS로 너무 자주 물어서 버려진 수
speed() { cloud "speed?name=$1&flow=$2&total=$3"; }                      # speed db 5 12      보내는 속도의 한도. 연결 하나에 5MB, 모두 더해 12MB
app()   { cloud "app?name=$1&state=$2"; }                                # app app-a down      컴퓨터는 두고 앱만 꺼요.  app app-a up
sick()  { cloud "sick?name=$1&code=$2"; }                                # sick app-a 500      그 앱의 /health가 500으로 답해요.  sick app-a 200
alb_log() { cloud "alb_log?name=$1"; }                                   # alb_log shop-alb    ALB의 접근 기록
waf_log() { cloud "waf_log?name=$1"; }                                   # waf_log shop-alb    WAF가 남긴 기록
health() { aws elbv2 describe-target-health --target-group-arn "$1" --output text --query 'TargetHealthDescriptions[].[Target.Id,TargetHealth.State,TargetHealth.Reason]'; }   # health $TG   대상마다 상태와 이유
dx()    { cloud "dx?state=$1"; }                                         # dx up               회사와 AWS 사이에 전용선을 꽂아요.  dx down
tunnel() { cloud "tunnel?no=$1&state=$2"; }                             # tunnel 1 down       VPN 터널 하나를 인터넷에서 끊어요
tagged() { echo "--tag-specifications ResourceType=$1,Tags=[{Key=Name,Value=$2}]"; }   # $(tagged subnet pub-a)   만들면서 이름을 붙이는 긴 옵션

# 32-12의 실습에서만 쓰는 이름들.  cd _examples/32-12 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../32-01/lib.sh"
two()   { dc up -d --scale "$1=2" --no-recreate "$1"; sleep 12; ready; }                 # two station      대여소 앱을 두 대로
again() { export "$@"; dc up -d gateway; ready; }                                        # again READ=1s    게이트웨이의 설정을 바꿔 다시 켜요
# 둘째 대여소 앱이 말을 안 하게 해요.  mute sleep 잠듦   mute drop 아무 답도 안 감   mute reset 바로 거절   mute off 되돌리기
mute()  { local rule="docker run --rm --network container:net32-station-2 --cap-add NET_ADMIN netlab-d:1 iptables"
          case "$1" in sleep) docker pause net32-station-2 > /dev/null;; drop) $rule -I INPUT -p tcp --dport 8080 -j DROP;; reset) $rule -I INPUT -p tcp --dport 8080 -j REJECT --reject-with tcp-reset;;
          off) docker unpause net32-station-2 > /dev/null 2>&1; $rule -F;; esac; }
watch() { me python3 /ex/32-12/watch.py "$@"; }                                          # watch 100 10 25  1초에 100번 보고 10번 빌리기를 25초
later() { ( sleep "$1"; shift; "$@" ) & }                                                # later 5 mute sleep   5초 뒤에
lag()   { dc exec -T kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --group "$1" 2> /dev/null | awk '$6 ~ /^[0-9]+$/ { n += $6; who[$7]++ } END { print n + 0, length(who) "대" }'; }      # lag mileage   안 읽은 수와 나눠 맡은 앱의 수

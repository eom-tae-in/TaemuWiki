#!/bin/sh
# 이 라우터가 내보내는 것을 모두 조용히 버려요. 링크는 켜진 채라서 이웃은 고장을 바로 알 수 없어요.
# 쓰는 법: sh /conf/silent.sh on|off
for i in $(ls /sys/class/net | grep eth); do
  tc qdisc del dev "$i" root 2>/dev/null
  [ "$1" = on ] && tc qdisc add dev "$i" root bfifo limit 1        # 1바이트까지만 줄을 설 수 있으니 모두 버려져요
done
exit 0

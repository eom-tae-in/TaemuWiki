#!/bin/sh
# 보내는 컴퓨터의 eth0을 10Mbit/s로 좁히고, DSCP가 EF(46)인 패킷을 먼저 내보내요.
# 쓰는 법: sh qos.sh fifo   한 줄로 세우기(우선순위 없음)
#          sh qos.sh prio   두 줄로 나누고 EF를 먼저
#          sh qos.sh off    처음 상태로
DEV=eth0
tc qdisc del dev $DEV root 2>/dev/null
case "$1" in
  fifo)
    tc qdisc add dev $DEV root handle 1: htb default 20
    tc class add dev $DEV parent 1: classid 1:20 htb rate 10mbit
    tc qdisc add dev $DEV parent 1:20 bfifo limit 125000 ;;          # 최대 125KB가 줄을 서요
  prio)
    tc qdisc add dev $DEV root handle 1: htb default 20
    tc class add dev $DEV parent 1: classid 1:1 htb rate 10mbit
    tc class add dev $DEV parent 1:1 classid 1:10 htb rate 2mbit ceil 10mbit prio 0   # EF
    tc class add dev $DEV parent 1:1 classid 1:20 htb rate 8mbit ceil 10mbit prio 1   # 나머지
    tc qdisc add dev $DEV parent 1:20 bfifo limit 125000
    # TOS 바이트의 앞 6비트가 DSCP예요. 46을 두 칸 밀면 0xb8이고, 뒤 두 비트(ECN)는 보지 않아요
    tc filter add dev $DEV parent 1: protocol ip prio 1 u32 match ip tos 0xb8 0xfc flowid 1:10 ;;
  off) ;;
  *) echo "쓰는 법: sh qos.sh fifo|prio|off"; exit 1 ;;
esac
tc -s class show dev $DEV | grep class || echo "설정 없음"

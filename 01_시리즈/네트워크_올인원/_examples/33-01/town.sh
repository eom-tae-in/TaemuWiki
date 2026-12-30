# 스위치 셋(s1 서울, s2 부산, s3 대전), 컴퓨터 둘(seoul, busan), 제어기(brain). 스위치끼리는 10Mbps예요
set -e
for n in seoul busan s1 s2 s3 brain; do ip netns add $n; ip -n $n link set lo up; done
wire() { ip link add "$2" netns "$1" type veth peer name "$4" netns "$3"; ip -n "$1" link set "$2" up; ip -n "$3" link set "$4" up; }
addr() { ip -n "$1" addr add "$3" dev "$2"; }
wire seoul eth0 s1 to-seoul; addr seoul eth0 10.1.0.10/24; addr s1 to-seoul 10.1.0.1/24; ip -n seoul route add default via 10.1.0.1
wire busan eth0 s2 to-busan; addr busan eth0 10.2.0.10/24; addr busan eth0 10.2.0.20/24; addr s2 to-busan 10.2.0.1/24; ip -n busan route add default via 10.2.0.1
i=0; for p in "s1 s2 12" "s1 s3 13" "s3 s2 32"; do set -- $p; wire $1 to-$2 $2 to-$1; addr $1 to-$2 10.0.$3.1/24; addr $2 to-$1 10.0.$3.2/24
  for e in "$1 to-$2" "$2 to-$1"; do ip netns exec ${e% *} tc qdisc add dev ${e#* } root tbf rate 10mbit burst 16k latency 40ms; done; done
ip -n brain link add br0 type bridge; ip -n brain link set br0 up; addr brain br0 10.9.0.1/24            # 관리용 망. 손님의 데이터는 여기로 안 다녀요
for s in 1 2 3; do ip link add mgmt netns s$s type veth peer name m$s netns brain; ip -n brain link set m$s master br0 up; ip -n s$s link set mgmt up; addr s$s mgmt 10.9.0.1$s/24
  ip netns exec s$s python3 /w/switch.py > /dev/null 2>&1 & done
sleep 0.5; echo "스위치 셋과 컴퓨터 둘이 켜졌어요"

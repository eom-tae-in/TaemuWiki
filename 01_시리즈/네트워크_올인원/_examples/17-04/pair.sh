# 상자 안에 컴퓨터 두 대(net a와 net b)를 만들고 선 하나로 이어요. 보내는 a는 합치지 않고 1,448바이트씩 보내요
ip netns add a; ip netns add b
ip link add wire0 netns a type veth peer name wire1 netns b
ip -n a addr add 10.0.10.1/24 dev wire0; ip -n b addr add 10.0.10.2/24 dev wire1
for n in a b; do ip -n $n link set lo up; done; ip -n a link set wire0 up; ip -n b link set wire1 up
ip netns exec a ethtool -K wire0 tso off gso off gro off

# 받는 앱이 느릴 때 UDP가 어디서 버려지는지 봐요. 앱은 1초를 쉬었다가 읽어요
cat > /tmp/slow.py <<'P'
import socket, time
s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM); s.bind(("10.0.10.2", 9001)); time.sleep(1.5); s.settimeout(0.5); n = 0
try:
    while s.recv(2000): n += 1
except TimeoutError: print(f"앱이 읽은 것      {n:6d}개")
P
cat > /tmp/fast.py <<'P'
import socket
s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
for _ in range(20000): s.sendto(b"x" * 1000, ("10.0.10.2", 9001))
print("보낸 것           20000개")
P
ip netns exec b python3 /tmp/slow.py & sleep 0.5; ip netns exec a python3 /tmp/fast.py; sleep 0.3
ip netns exec b ss -uanm 'sport = :9001' | tail -1 | tr -s ' ' | cut -c1-140; wait
ip netns exec b env NSTAT_HISTORY=/dev/null nstat -asz UdpInDatagrams UdpRcvbufErrors | tail -2
echo "카드에서 버린 것  $(ip -n b -s link show wire1 | awk '/RX:/{getline; print $4}')개"

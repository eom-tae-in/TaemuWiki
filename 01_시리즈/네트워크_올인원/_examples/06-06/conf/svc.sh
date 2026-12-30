ip link add svc0 type bridge && ip addr add 198.51.100.10/24 dev svc0 && ip link set svc0 up     # 서비스 주소를 가진 가상 인터페이스
(while :; do echo "서비스 AS 64499" | nc -l -N 80; done) > /dev/null 2>&1 &

ip link add svc0 type bridge && ip addr add 203.0.113.10/24 dev svc0 && ip link set svc0 up
(while :; do echo "다른 곳 AS 64500" | nc -l -N 80; done) > /dev/null 2>&1 &

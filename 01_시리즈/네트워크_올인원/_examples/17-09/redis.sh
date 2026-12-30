# 같은 Redis에 TCP와 파일로 된 문으로 각각 물어봐요.  bash redis.sh
docker rm -f udsredis >/dev/null 2>&1
docker run -d --name udsredis redis:8.4 redis-server --unixsocket /tmp/redis.sock --unixsocketperm 770 --save '' >/dev/null; sleep 1
for i in 1 2 3; do for door in "-h 127.0.0.1" "-s /tmp/redis.sock"; do
  printf '%-20s' "$door"; docker exec udsredis redis-benchmark $door -c 1 -n 50000 -t get -q | tr '\r' '\n' | grep -a 'requests per'; done; done
docker rm -f udsredis >/dev/null

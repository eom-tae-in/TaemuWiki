# 주문 서비스의 Redis 열쇠를 훔쳤을 때 읽히는 것. 모두가 함께 쓰는 열쇠와 서비스마다의 열쇠를 견줘요
docker rm -f lab-redis >/dev/null 2>&1; docker run -d --rm --name lab-redis redis:8.4 redis-server --requirepass shared-key >/dev/null
r() { docker exec -e REDISCLI_AUTH="$2" lab-redis redis-cli --user "$1" "${@:3}" 2>/dev/null; }
until r default shared-key ping | grep -q PONG; do sleep 0.2; done
r default shared-key mset session:mina s order:1001 o stock:bike 7 >/dev/null
r default shared-key acl setuser orders on ">orders-key" "~order:*" +@read +@write >/dev/null
for who in "default shared-key 함께_쓰는_열쇠" "orders orders-key 주문만의_열쇠"; do set -- $who; echo "$3: $(for k in session:mina order:1001 stock:bike; do r $1 $2 get $k | grep -q NOPERM && printf '%s 막힘, ' $k || printf '%s 읽힘, ' $k; done | sed 's/, $//')"; done
docker rm -f lab-redis >/dev/null

# 첫날의 부하를 1배, 3배, 10배로 부어요. 지도를 원본에서만 읽는 V1과, Redis에 두는 V2를 견줘요. 먼저 ./box up pg redis
. ./capstone.sh; trap cap_down EXIT; cap_build
try() { # try 이름 캐시를쓰나
  cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A; docker exec "$REDIS_BOX" redis-cli flushall > /dev/null
  MAP=true MAP_CACHE=$2 REDIS_PORT=$REDIS_PORT MAP_PG_URL="${PG_URL%%\?*}" app_up $A $L
  cap_sql "INSERT INTO stations SELECT 'A', 'F' || n, '대여소 ' || n, 127 + (n * 37 % 1000) / 10000.0, 37.5 + (n * 113 % 1000) / 10000.0 FROM generate_series(1, 300) n;
    INSERT INTO bikes(tenant_id, bike_id, station_id) SELECT 'A', 'F' || n, 'F' || (n % 300 + 1) FROM generate_series(0, 6000) n; ANALYZE stations, bikes"
  echo "[$1]"; RUN_BUILT=1 ./run ch56.FirstDay "http://127.0.0.1:$A" 8 0 1 3 10 2>&1 | grep -v Picked; cap_down; }
try "V1  지도도 원본에서"  false
try "V2  지도는 Redis에 30초"  true

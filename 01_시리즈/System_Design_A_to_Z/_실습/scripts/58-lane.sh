# 지역마다 줄을 나눈 뒤, 한 지역에만 몰리면 초당 몇 건까지 열 수 있을까요? 먼저 ./box up pg. 30초쯤 걸려요
. ./capstone.sh; trap cap_down EXIT; cap_build
try() { # try 이름 나눌까요
  cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A; LANES=$2 app_up $A $L
  cap_sql "INSERT INTO bikes(tenant_id, bike_id, station_id) SELECT 'A', 'E' || n, 'S1' FROM generate_series(1, 40000) n; ANALYZE bikes"
  echo "[$1]"; RUN_BUILT=1 ./run ch46.Steps "http://127.0.0.1:$A" "$PG_URL" 4 1 60 90 120 240 2>&1 | grep -v Picked; cap_down; }
try "모두 한 줄. A지역에만 60건부터"  false
try "지역마다 한 줄. A지역에만 60건부터"  true

# 대여 요청을 30건부터 두 배씩 늘려요. HTTP와 자물쇠 중 무엇이 먼저 밀릴까요? 먼저 ./box up pg. 1분쯤 걸려요
. ./capstone.sh; trap cap_down EXIT; cap_build
try() { # try 이름 처음설정 단계…
  cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A; LANES=false app_up $A $L $2    # 명령을 한 줄로 보내던 때의 모습. 지역마다 줄을 나눈 뒤는 58-lane
  cap_sql "INSERT INTO bikes(tenant_id, bike_id, station_id) SELECT 'A', 'E' || n, 'S1' FROM generate_series(1, 40000) n; ANALYZE bikes"
  echo "[$1]"; RUN_BUILT=1 ./run ch46.Steps "http://127.0.0.1:$A" "$PG_URL" "${@:3}" 2>&1 | grep -v Picked; cap_down; }
try "켜자마자 초당 30건씩 여섯 번"  ""  2 1 30 30 30 30 30 30
try "명령을 0.2초마다 스무 개씩 보냄"  ""  4 1 30 60 120 240
try "쉬지 않고 스무 개씩 보냄"  "--modutta.device.send-every=1ms"  4 1 60 120 240 480 960

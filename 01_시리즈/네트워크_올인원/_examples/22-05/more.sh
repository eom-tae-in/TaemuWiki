# 22-05 실습에서 더 쓰는 짧은 이름들. 22-01/lib.sh를 먼저 읽어요
web_on() { $DC up -d web 2>&1 | grep -i error; true; }           # 상자 하나(web)를 더 켜요
parts() { ( start bike 22-05/Parts.java bike & start pay 22-05/Parts.java pay & start point 22-05/Parts.java point & wait ); }
size() { me curl -s -o /dev/null -w "$1  %{http_code}  %{size_download}바이트  %{time_total}초\n" "http://$1:8080/${2:-7}"; }
# busy web 20    정산표 내려받기를 20개 함께 시켜요(뒤에서 돌아요)
busy() { ( on me sh -c 'i=0; while [ $i -lt $2 ]; do curl -s -o /dev/null http://$1:8080/export & i=$((i+1)); done; wait' - "$@" & ); sleep 0.7; }

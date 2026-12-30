# 28-10에서 더 쓰는 짧은 이름.  . _examples/28-01/lib.sh; . _examples/28-10/more.sh
gate()  { docker exec net28 sh /ex/28-10/start.sh "$1" "${2:-check}"; }                                    # gate each         앞문을 켜요 (place, once, each)
token() { docker exec net28 python3 -B /ex/28-10/login.py "$1"; }                                          # t=$(token mina)   로그인한 표를 받아요
visit() { local from=$1 device=$2 where=$3; set -- -s -m 3 --cacert /run/zt/ca.crt -w '%{http_code}\n' -H "Authorization: Bearer $4"   # visit office laptop-mina /orders "$t"    device가 none이면 인증서 없이 가요
  [ "$device" = none ] || set -- "$@" --cert "/run/zt/$device.crt" --key "/run/zt/$device.key"; on "$from" curl "$@" "https://api.example.com:443$where" | paste -sd ' ' -; }
block() { docker exec net28 sed -i "s/\"$1\": \"ok\"/\"$1\": \"lost\"/" /run/zt/rules.json; }              # block laptop-mina 기기를 잃어버렸다고 적어요
gatelog() { docker exec net28 tail -"${1:-5}" /run/zt/gate.log; }                                           # gatelog 5
stay()  { ( on office python3 -B /ex/28-10/stay.py "$1" laptop-mina & sleep 2.2; block laptop-mina; wait ); }  # stay "$t"         연결 하나로 1초마다 부르는 사이에 기기를 막아요
sidedoor() { on web curl -s -m 2 -w '%{http_code}\n' http://10.0.10.87:8080/refund | paste -sd ' ' -; }           # sidedoor          앞문을 거치지 않고 관리 서비스를 바로 불러요
cost()  { on office python3 -B /ex/28-10/cost.py "$1" laptop-mina; }                                       # cost "$t"         한 번에 걸리는 시간

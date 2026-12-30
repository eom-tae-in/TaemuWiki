# 28-09에서 더 쓰는 짧은 이름.  . _examples/28-01/lib.sh; . _examples/28-09/more.sh
photo() { docker exec net28 sh /ex/28-09/start.sh photo; }                                                 # photo             이름 서버와 바깥의 사진 서버를 켜요
fetch() { on app python3 /ex/28-09/fetch.py "$1"; }                                                        # fetch pinned      손님이 적은 주소 다섯 개를 app이 가져와요 (none, text, name, pinned)
shop()  { docker exec net28 sh /ex/28-09/start.sh shop "$1"; }                                             # shop both         로그인 한도를 바꿔 가게를 켜요 (none, ip, account, both, known)
wrong() { on stranger sh -c 'for i in $(seq 100 129); do ip addr add 203.0.113.$i/24 dev eth0 2>/dev/null; done'; on stranger python3 /ex/28-09/wrong.py "$1"; echo "비밀번호를 견준 횟수: $(on office curl -s -X POST http://api.example.com:443/count)/60"; }   # wrong spread      틀린 로그인 60번을 세 모양 가운데 하나로 넣어요
as()    { local who=$1 where=$2; shift 2; on "$who" curl -s -o /tmp/said -w '%{http_code} ' -b "$jar" -X POST "$@" "http://api.example.com:443$where"; docker exec net28 cat /tmp/said; }   # as guest /me     그 컴퓨터에서 $jar의 쿠키로 불러요
login() { local all; all=$(on guest curl -s -i -b "$jar" -d "user=mina&password=right-9" http://api.example.com:443/login | tr -d '\r'); echo "mina의 로그인: $(echo "$all" | head -1 | cut -c10-)"; new=$(echo "$all" | sed -n 's/^Set-Cookie: \([^;]*\).*/\1/p' | paste -sd ';' -); [ -z "$new" ] || jar=$new; }   # login   mina가 로그인하고 받은 쿠키를 $jar에 넣어요
front() { docker exec net28 sh /ex/28-09/start.sh front; }                                                 # front             web에 nginx를 세워요

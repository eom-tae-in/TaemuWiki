# 컨테이너 안에서 관리자(root)로 돌아요. 이용자 ride는 앱을, mina는 구경하는 사람이에요
umask 022; short() { sed -E 's/ {3,}/  /g' | cut -c1-100; }
sh_() { echo "$ $*"; bash -c "$*" 2>&1 | short; }
as()  { local u=$1; shift; echo "$u\$ $*"; runuser -u "$u" -- bash -c "$*" 2>&1 | short; }
groupadd ops; useradd -m -G ops ride; useradd -m mina; mkdir -p /srv/ride; chown ride:ops /srv/ride; chmod 750 /srv/ride
cd /srv/ride; runuser -u ride -- env -i PATH=/usr/bin:/bin RELEASE_ID=r2 MAP_ENABLED=false DB_PASSWORD=not-a-real-one bash -c 'exec java -Xmx128m -jar /opt/ride/ride-api.jar > /srv/ride/app.log 2>&1' &
for i in $(seq 200); do curl -fs localhost:8080/readyz > /dev/null && break; sleep 0.2; done
echo "[주소만 아는 프로그램 찾아가기]"
sh_ "ss -ltnp 'sport = :8080'"
P=$(ss -ltnp 'sport = :8080' | grep -o 'pid=[0-9]*' | cut -d= -f2)
sh_ "ps -o pid,ppid,user,etime,cmd -p $P"
sh_ "readlink /proc/$P/cwd /proc/$P/exe /proc/$P/fd/1"
sh_ "tr '\0' '\n' < /proc/$P/environ | grep -E '^(RELEASE_ID|MAP_ENABLED)='"
sh_ "tr '\0' '\n' < /proc/$P/environ | cut -d= -f1 | sort | tr '\n' ' '; echo"
echo; echo "[다른 이용자가 같은 것을 보면]"
as mina "ss -ltnp 'sport = :8080' | tail -1"
as mina "cat /proc/$P/environ"
as mina "cat /srv/ride/app.log"
echo; echo "[켜진 뒤에 바꾼 환경 변수]"
sh_ "export MAP_ENABLED=true; curl -s localhost:8080/api/bikes/B17"
echo; echo; echo "[두 갈래의 출력]"
sh_ "ls /opt/ride /nowhere > out.txt; echo '--- out.txt'; cat out.txt"
sh_ "ls /opt/ride /nowhere > out.txt 2>&1; echo '--- out.txt'; cat out.txt"
echo; echo "[종료 코드]"
code() { bash -c "$1" > /dev/null 2>&1; printf '%-46s %s\n' "$1" "$?"; }
printf '#!/bin/bash\necho hi\n' > /srv/ride/run.sh; chmod 644 /srv/ride/run.sh
code 'true'; code 'ls /nowhere'; code '/srv/ride/run.sh'; code 'jaba -version'
code 'sleep 30 & kill -TERM $!; wait $!'; code 'sleep 30 & kill -KILL $!; wait $!'
code 'false | cat'; code 'set -o pipefail; false | cat'
echo; echo "[권한 세 칸]"
sh_ "ls -ld /srv/ride; ls -l /srv/ride/app.log"
as mina "ls /srv/ride"
sh_ "usermod -aG ops mina; id -nG mina"
as mina "tail -1 /srv/ride/app.log | grep -o 'Completed.*'"
as mina "echo x >> /srv/ride/app.log"

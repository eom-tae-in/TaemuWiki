# 32-11의 실습에서만 쓰는 이름들.  cd _examples/32-11 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../32-01/lib.sh"
# small           작은 저녁을 만들어요. 대여 앱은 스레드 10개, 지자체는 답에 0.2초. 앱 하나가 1초에 45건쯤 받아요
small() { export THREADS=10; dc up -d rental; knob 'name=city&ms=180'; ready; load 10 5 100 > /dev/null; }
limit() { export LIMIT="$1" LIFE="${2:-0}"; dc up -d gateway; ready; load 10 3 100 > /dev/null; }        # limit 20      게이트웨이가 대여에 함께 보내는 수를 20으로.  limit 20 5000  연결을 5초만 쓰게
used()  { docker exec "net32-$1-1" sh -c 'cat /sys/fs/cgroup/cpu.stat 2> /dev/null || echo "usage_usec $(($(cat /sys/fs/cgroup/cpuacct/cpuacct.usage) / 1000))"' | sed -n 's/^usage_usec //p'; }
rents() { dc exec -T db mariadb -ubike -ppractice bike -N -e "SELECT count(*) FROM rentals"; }
# rush 100 30    1초에 100명씩 30초 빌려요. 대여 앱이 쓴 CPU(100%가 CPU 하나)와, 밀린 일이 다 끝난 뒤 DB에 남은 대여의 수도 적어요
rush()  { local u n a b; sql "UPDATE bikes SET state = 'READY'"; n=$(rents); u=$(used rental); me python3 /ex/32-11/rush.py "$@"; echo "대여 앱의 CPU $((($(used rental) - u) / 10000 / $2))%"
          a=0; b=$(rents); while [ "$a" != "$b" ]; do sleep 2; a=$b; b=$(rents); done; echo "DB에 빌려진 수 $((b - n))"; }
links() { local i; for i in 1 2 3; do echo "대여 앱 $i: 연결 $(docker exec net32-rental-$i sh -c "cat /proc/net/tcp* 2> /dev/null | grep -c ':1F90 [0-9A-F:]* 01 '")개"; done; }        # 대여 앱마다 게이트웨이가 맺어 둔 연결
grow()  { ( sleep "$2"; dc up -d --scale rental="$1" --no-recreate rental ) & }           # grow 3 10      10초 뒤에 대여 앱을 3개로

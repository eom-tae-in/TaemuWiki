# systemd가 첫 프로세스인 컨테이너 안에서 돌아요
export SYSTEMD_COLORS=0 SYSTEMD_PAGER=; U=ride
ready() { for i in $(seq 100); do curl -fs localhost:8080/readyz > /dev/null && return; sleep 0.2; done; }
prop() { systemctl show "$1" -p "$2" --value; }
useradd -m ride; mkdir -p /srv/ride; chown ride /srv/ride; cp /inside/ride.service /etc/systemd/system/; systemctl daemon-reload
echo "[맡기고 켜기]"; systemctl enable --now ride 2> /dev/null; ready
echo "상태 $(prop ride ActiveState), 주 프로세스 $(prop ride MainPID), 부모 $(ps -o ppid= -p "$(prop ride MainPID)" | tr -d ' ')번($(ps -o comm= -p 1))"
echo; echo "[죽이는 방법에 따라 되살리나]"; printf '한 일\t끝난 이유\t되살림\t다시 답할 때까지\n' > /run/t
one() { local b=$(prop ride NRestarts) p=$(prop ride MainPID) t0=$(date +%s%N); eval "$2"; sleep 0.3
  local r=$(journalctl -u ride -o cat --since "-3s" | grep -E 'Main process exited|Deactivated successfully' | tail -1 | sed -E 's/ride.service: //; s/Main process exited, //'); sleep 1.5
  if [ "$(prop ride ActiveState)" = inactive ]; then printf '%s\t%s\t안 해요\t-\n' "$1" "$r" >> /run/t; systemctl start ride; ready
  else ready; printf '%s\t%s\t해요(%s → %s)\t%s초\n' "$1" "$r" "$b" "$(prop ride NRestarts)" "$(( ($(date +%s%N) - t0) / 1000000000 ))" >> /run/t; fi; }
one "kill -KILL (갑자기 죽음)" 'kill -KILL $p'; one "kill -TERM (정상 종료 신호)" 'kill -TERM $p'; one "systemctl stop" 'systemctl stop ride'
cat /run/t
echo; echo "[계속 실패하면 멈추기]"
systemd-run -q --unit=broken -p Restart=on-failure -p RestartSec=0.2 -p StartLimitIntervalSec=30 -p StartLimitBurst=5 /bin/sh -c 'echo "DB_URL이 없어요" >&2; exit 78'; sleep 4
echo "상태 $(prop broken ActiveState), 이유 $(prop broken Result), 되살린 횟수 $(prop broken NRestarts)"
journalctl -u broken -o cat | grep -v -e Scheduled -e Started -e Failed | tail -3
echo; echo "[메모리 한도 100MB]"
systemd-run -q --unit=hog -p MemoryMax=100M -p MemorySwapMax=0 /usr/bin/python3 /inside/hog.py; sleep 3
journalctl -u hog -o cat | grep -e MB -e exited -e Failed | tail -3
echo "호스트의 남은 메모리는 $(free -m | awk '/Mem/{print int($7/1024)}')GB. 모자란 것은 컴퓨터가 아니라 이 서비스의 몫이에요"
echo; echo "[열 수 있는 파일 수 한도 40]"
systemd-run -q --wait --pipe -p LimitNOFILE=40 /usr/bin/python3 -c '
import socket
s = []
try:
    while True: s.append(socket.socket())
except OSError as e: print("소켓", len(s), "개까지 열고:", e.strerror)' 2>&1
echo; echo "[디스크가 가득 차면]"
dd if=/dev/zero of=/var/small/old.log bs=1M count=10 2>&1 | grep -o 'No space.*'
df -h /var/small | awk 'NR==2{print "쓴 비율", $5}'
( echo '{"ride":"R1"}' > /var/small/R1.json ) 2>&1 | grep -o 'No space.*'; echo "R1.json의 크기: $(stat -c %s /var/small/R1.json) 바이트"
python3 -c '
import time
f = open("/var/small/old.log"); time.sleep(4)' & sleep 0.5; rm /var/small/old.log
echo "큰 로그를 rm으로 지운 직후 쓴 비율 $(df -h /var/small | awk 'NR==2{print $5}'), 아직 연 프로세스 $(ls -l /proc/[0-9]*/fd 2>/dev/null | grep -c 'old.log (deleted)')개"; wait
echo "그 프로세스가 끝난 뒤 쓴 비율 $(df -h /var/small | awk 'NR==2{print $5}')"

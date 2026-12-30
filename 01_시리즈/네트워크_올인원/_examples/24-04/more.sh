# 24-04 실습에서 쓰는 이름들.  cd _examples/24-01 && . ./lib.sh && . ../24-04/more.sh && up
bg() { local h=$1; shift; docker exec -d net2401 ip netns exec "$h" "$@"; }                    # bg app 명령   그 컴퓨터에서 뒤로 돌려요
server() { bg app python3 /ex/24-04/queue.py server "$@"; sleep 0.5; }                         # server 9001 lazy|deaf|normal
client() { bg lb python3 /ex/24-04/queue.py client "$@"; sleep 0.5; }                          # client 9001 바이트 [수] [초]
clean() { town pkill -f queue.py; sleep 0.3; }

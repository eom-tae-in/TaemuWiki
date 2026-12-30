# 29-08 실습에서 쓰는 이름들.  cd _examples/24-01 && . ./lib.sh && . ../29-08/more.sh && up && open9
open9()  { docker exec -d net2401 ip netns exec lb python3 /ex/29-08/burst.py serve; sleep 1; }          # 가게의 9000번 문을 열어요
burst()  { on laptop python3 /ex/29-08/burst.py "$@"; }                                                  # burst 100 50 15 [keep]   1초에 100번, 50ms씩, 15초
few()    { on laptop bash -c "ulimit -n $1; shift; python3 /ex/29-08/burst.py \$*" _ "$@"; }             # few 128 100 50 5          FD를 128개로 줄이고 burst
with_phone() { docker exec net2401 ip netns exec phone python3 /ex/29-08/burst.py "$@" > /tmp/phone.txt & burst "$@"; wait; echo "휴대전화:"; cat /tmp/phone.txt; }   # 휴대전화도 함께 불러요
ports()  { on laptop sysctl -qw net.ipv4.ip_local_port_range="$1 $2"; }                                  # ports 30000 30999         손님이 쓸 포트를 좁혀요
nat()    { on router nft flush chain ip nat out; on router nft add rule ip nat out oifname wan meta l4proto tcp masquerade to ":$1-$2"; }   # nat 20000 20499    공유기가 쓸 포트를 좁혀요
wide()   { ports 32768 60999; on router nft flush chain ip nat out; on router nft add rule ip nat out oifname wan masquerade; }             # 모두 되돌려요
left()   { echo "손님의 TIME_WAIT $(on laptop ss -Htan state time-wait | wc -l)개, 공유기의 표 $(on router conntrack -C)개"; }

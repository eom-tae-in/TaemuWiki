# 200MB를 받는 동안 회선의 패킷 수와, 커널이 합쳐서 TCP에 올린 덩이 수를 견줘요.   merge.sh on|off
b() { ip netns exec b "$@"; }
count() { ip -n a -s link show wire0 | awk '/TX:/{getline; printf "%s ", $2}'; b env NSTAT_HISTORY=/dev/null nstat -asz TcpInSegs | awk '/TcpInSegs/{print $2}'; }
b ethtool -K wire1 gro "$1"; read s1 r1 < <(count)
b nc -l -p 9000 > /dev/null & sleep 0.3; ip netns exec a sh -c 'head -c 200000000 /dev/zero | nc -N 10.0.10.2 9000'; wait
read s2 r2 < <(count); s=$((s2-s1)); r=$((r2-r1))
echo "합치기 $1: 회선의 패킷 ${s}개, TCP에 올라간 덩이 ${r}개, 한 덩이에 $((200000000/r))바이트"

# 호스트 역할의 상자에서 값을 바꾸고, 그 안에서 새 네트워크 공간을 만들어 봐요
show() { echo "$1: somaxconn $(cat /proc/sys/net/core/somaxconn), 포트 $(tr '\t' '-' < /proc/sys/net/ipv4/ip_local_port_range)"; }
export -f show; show "바꾼 곳"; unshare -n bash -c 'show "새로 만든 곳"'

# 카페의 공유기(inet)가 가게로 가는 연결을 자기에게 돌려요. 클라이언트가 알아채는지 보려는 것이에요.  middle.sh self|other|off
pkill -f 28-07/middle.py; ip netns exec inet nft delete table ip cafe 2>/dev/null; [ "$1" = off ] && exit; : > /run/middle.log
setsid ip netns exec inet python3 /ex/28-07/middle.py /run/pki/$1.crt /run/pki/$1.key >/dev/null 2>&1 &
ip netns exec inet nft -f /ex/28-07/cafe.nft; sleep 0.5

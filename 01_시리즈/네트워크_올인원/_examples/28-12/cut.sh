# app을 떼어 놓는 규칙을 넣어요.  cut.sh behind|front     behind는 "이어진 연결은 통과" 뒤에, front는 맨 앞에
fw() { ip netns exec fw nft "$@"; }
if [ "$1" = front ]; then fw insert rule inet guard forward ip saddr 10.0.10.87 drop
else n=$(fw -a list chain inet guard forward | sed -n 's/.*established.*# handle //p' | head -1); fw add rule inet guard forward handle "$n" ip saddr 10.0.10.87 drop; fi

# 서버가 IPv6로 온 연결 요청에 아무 답도 하지 않게 해요. 오류도 안 보내서 손님은 기다리기만 해요
ip netns exec web ip -6 route replace blackhole 2001:db8:1:1::10/128 metric 1
echo "IPv6의 답을 막았어요"

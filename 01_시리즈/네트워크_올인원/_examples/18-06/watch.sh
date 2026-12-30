# 손님을 보내면서 1초 뒤의 줄을 봐요.  상자 안에서 bash watch.sh 경로 손님수 참는시간
java /ex/18-06/Crowd.java "$@" > /tmp/crowd.txt & sleep ${AT:-2.2}
curl -s -m 1 localhost:9000; echo "커널의 줄: $(ss -ltnH 'sport = :8080' | awk '{print $2" / "$3}'), 아직 손을 못 잡은 손님: $(ss -tnH state syn-sent 'dport = :8080' | wc -l)"
wait; cat /tmp/crowd.txt

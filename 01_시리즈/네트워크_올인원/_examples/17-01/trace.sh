# Hello.java가 손님 한 명을 받는 동안 커널에 부탁한 것 가운데 소켓에 관한 것만 봐요
strace -f -o /tmp/s.txt -e trace=network,read,write java /ex/17-01/Hello.java & until curl -s http://127.0.0.1:8080/; do sleep 0.5; done; wait
grep -B2 -A99 'bind(.*htons(8080)' /tmp/s.txt | grep -E 'socket|bind|listen|accept|HTTP' | cut -c7-86
echo "시스템 콜 $(wc -l < /tmp/s.txt)줄 가운데 소켓에 관한 것은 위의 여섯 줄"

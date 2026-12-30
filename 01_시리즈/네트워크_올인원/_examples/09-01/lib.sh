# 실습 명령을 짧게 해 주는 함수예요. `. ./lib.sh` 로 불러와요
A="docker compose exec -T a"; B="docker compose exec -T b"
# 캡처를 a와 b의 이름으로 짧게 보여 줘요
short() { sed -E 's/^ 0*0:0*0://; s/IP 10\.99\.0\.10/a/; s/> 10\.99\.0\.80/> b/; s/IP 10\.99\.0\.80/b/; s/> 10\.99\.0\.10/> a/; s/\[nop,nop,TS val [0-9]+ ecr [0-9]+,?/[/; s/, options \[\]//; s/: HTTP.*//'; }
# a에서 백그라운드로 캡처해요. 사용: cap <초> <필터>    볼 때: show
cap() { docker compose exec -d a sh -c "timeout $1 tcpdump -lni tun0 -ttttt '$2' > /tmp/cap.txt 2>/dev/null"; sleep 0.5; }
show() { $A cat /tmp/cap.txt | short; }

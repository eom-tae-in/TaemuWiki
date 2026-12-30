# 요청 하나를 어느 스레드가 무슨 시스템 콜로 처리하는지 봐요.  상자 안에서 bash trace.sh
P=$(pgrep -x java); cd /tmp
jstack $P | sed -nE 's/^"http-nio-8080-([^"]*)" #[0-9]+ \[([0-9]+)\].*/\2 \1/p' > names
timeout 3 strace -f -p $P -o s.txt -e trace=accept,epoll_ctl,epoll_wait,read,write 2>/dev/null & sleep 1
curl -s -o /dev/null localhost:8080/bikes/123; wait
awk 'NR==FNR{n[$1]=$2;next} ($1 in n){$1=sprintf("%-8s",n[$1]); print}' names s.txt | grep -A12 'accept resumed' | grep -vE 'unfinished|"\\1|\[\]' | cut -c1-100

# 27-17 오간 바이트를 길마다 세어 값을 매겨요.   . _examples/27-01/lib.sh; . _examples/27-17/more.sh
bill()  { flows | docker exec -i net27 python3 /ex/27-17/bill.py; }                         # bill                         지금까지의 흐름 로그에 서울의 값을 곱해요
get1()  { clear_logs; on "$1" curl -s -o /dev/null "$2/mb/1"; bill; }                       # get1 app-a db-2:3306         1MB를 받아 와요
put1()  { clear_logs; on "$1" sh -c "head -c 1000000 /dev/urandom | curl -s -o /dev/null --data-binary @- $2"; bill; }   # put1 app-a pay.example.net    1MB를 보내요
logs()  { docker exec -i net27 python3 /ex/27-17/logs.py; }                                 # logs                         접근 기록 1MB쯤
ship()  { clear_logs; on app-a curl -s -o /dev/null --data-binary @- pay.example.net; bill; }   # logs | ship              받은 것을 바깥 서비스로 보내요

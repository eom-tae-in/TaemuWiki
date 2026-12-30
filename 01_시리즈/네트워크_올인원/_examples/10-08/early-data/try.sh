# 한 번 연결해 표를 받고, 다시 연결하면서 요청을 0-RTT로 보내요. 사용: sh try.sh GET /bikes/123
ask() { printf '%s %s HTTP/1.1\r\nHost: lab\r\nContent-Length: 0\r\nConnection: close\r\n\r\n' "$1" "$2"; }
ask GET / | openssl s_client -connect localhost:443 -tls1_3 -ign_eof -sess_out /tmp/s > /dev/null 2>&1
ask "$1" "$2" > /tmp/early
openssl s_client -connect localhost:443 -tls1_3 -ign_eof -sess_in /tmp/s -early_data /tmp/early < /dev/null 2>&1 |
  grep -a "^HTTP\|Early data\|자전거\|주문"

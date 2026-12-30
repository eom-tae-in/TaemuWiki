# 요청의 머리글을 빈 줄까지 읽고, 내 이름을 답하는 가장 작은 웹 서버
while read -r line && [ "$line" != "$(printf '\r')" ]; do :; done
printf 'HTTP/1.1 200 OK\r\nContent-Length: %d\r\nConnection: close\r\n\r\n%s\n' $((${#HOSTNAME} + 1)) "$HOSTNAME"

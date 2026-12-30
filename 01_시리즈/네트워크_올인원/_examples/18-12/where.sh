# 실패하는 요청 열 가지가 어디까지 갔는지 봐요. 상자 안에서 bash where.sh
ask() {   # ask 이름 "요청 글자"
  local a; a=$(printf "$2" | timeout 3 nc -q 1 localhost 8080 | tr -d '\r')
  printf '%s  %-11s  %s\n' "$(head -1 <<<"$a" | cut -d' ' -f2)" "$(sed -n 's/^X-Reached: //p' <<<"$a")" "$1"
}
E='Host: a\r\nConnection: close\r\n'; J='Content-Type: application/json\r\n'
ask '주소에 { 글자'       "GET /bikes/{1} HTTP/1.1\r\n$E\r\n"
ask 'Host 헤더 없음'      "GET /bikes/1 HTTP/1.1\r\nConnection: close\r\n\r\n"
ask '헤더가 9,000바이트'  "GET /bikes/1 HTTP/1.1\r\n${E}X-Big: $(head -c 9000 /dev/zero | tr '\0' x)\r\n\r\n"
ask '필터가 막음'         "GET /bikes/1 HTTP/1.1\r\n${E}X-Key: bad\r\n\r\n"
ask '없는 주소'           "GET /nope HTTP/1.1\r\n$E\r\n"
ask '안 만든 메서드'      "DELETE /bikes/1 HTTP/1.1\r\n$E\r\n"
ask '모르는 본문 형식'    "POST /bikes HTTP/1.1\r\n${E}Content-Type: text/plain\r\nContent-Length: 2\r\n\r\nhi"
ask '숫자 자리에 abc'     "GET /bikes/abc HTTP/1.1\r\n$E\r\n"
ask '깨진 JSON'           "POST /bikes HTTP/1.1\r\n${E}${J}Content-Length: 5\r\n\r\n{\"id\""
ask 'Controller의 예외'   "GET /bikes/500 HTTP/1.1\r\n$E\r\n"

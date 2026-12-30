# . ../12-09/keep.sh   (12-01/lib.sh 다음에)
DC="docker compose -f compose.yaml -f ../12-09/keep.yaml"
# wire 초 '요청 틀' 넣을 값들: 직접 쓴 요청을 연결 하나로 보내고, 답이 온 시각을 앞에 붙여요
wire() { local t=$1; shift; { printf "$@"; sleep "$t"; } | pc timeout "$t" nc api.example.com 80 | stamp; }
stamp() { python3 -uc 'import sys, time
t = time.time()
for l in sys.stdin: print(f"{time.time() - t:.1f}초  {l}", end="")'; }
# count 명령: 명령을 실행하는 동안 오간 TCP 조각을 세요
count() { pc sh -c "tcpdump -i any -nn -q 'tcp port 80' > /tmp/c 2>/dev/null & p=\$!; sleep 1; $* >/dev/null; sleep 1; kill \$p; wait; wc -l < /tmp/c"; }
# reuse: 자바의 HttpClient로 해 봐요
reuse() { docker run --rm --network weblab_web -v "$PWD/../12-09:/src:ro" eclipse-temurin:25-jdk java /src/Reuse.java; }
# idle: 요청 하나를 보낸 뒤 가만히 있다가, 서버가 연결을 닫으면 끝나요
idle() { pc bash -c 'exec 3<>/dev/tcp/api.example.com/80; printf "GET /hi HTTP/1.1\r\nHost: a\r\n\r\n" >&3; cat <&3 > /dev/null'; }

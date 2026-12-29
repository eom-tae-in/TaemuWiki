# play.sh가 알려 주는 명령을 위에서부터 하나씩 쳐 보고, Ctrl+C로 끝내요. 스스로 다 켜고 꺼요
log=.runtime/play.log; : > "$log"; python3 -c 'import os, signal, sys; signal.signal(signal.SIGINT, signal.SIG_DFL); os.setsid(); os.execv("./play.sh", ["./play.sh", sys.argv[1]])' "${1:-3}" > "$log" 2>&1 & P=$!
for _ in $(seq 120); do grep -q 'Ctrl+C' "$log" && break; kill -0 $P || break; sleep 0.5; done; grep "켜졌어요" "$log" | cut -d. -f1
step() { grep "^  $1" "$log" | sed "s/^  $1 *//; s/   *(.*//"; }
try() { printf '%s\n' "[$1]"; eval "$(step "$1")" 2> /dev/null | grep -v -i '^\(date\|content-\|transfer\|connection\|keep-alive\|vary\|x-\|cache-control\|pragma\|expires\)' | tr -d '\r' | grep -v '^$' | cut -c1-80; echo; }
try "지도 보기"; try "빌리기"; sleep 1; try "어떻게 됐나"; try "반납하기"; try "자물쇠 잠그기"; sleep 2; try "어떻게 됐나"
kill -INT -- -$P; wait $P; tail -1 "$log"; echo "남은 컨테이너 $(docker ps -q --filter label=sd-lab=play | wc -l)개"

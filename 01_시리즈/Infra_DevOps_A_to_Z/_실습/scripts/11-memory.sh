# 11장: -Xmx는 힙만 정해요. 프로세스가 진짜 쓰는 메모리와 컨테이너 한도 (A06)
. "$(dirname "$0")/../common.sh"; J=$LAB/apps/labapp/target/labapp.jar; I=eclipse-temurin:21-jdk; cd "$TMP"
run() { local n=if-mem-$1-$$; docker run -d --name $n --network host -v "$J:/app.jar:ro" -m "$2" --memory-swap "$2" $I java $3 -jar /app.jar --server.port=$4 --server.address=127.0.0.1 > /dev/null || exit 1; undo "docker rm -fv $n"; echo $n; }
A=$(free_port); B=$(free_port); C=$(free_port); a=if-mem-a-$$; b=if-mem-b-$$; c=if-mem-c-$$
undo "docker rm -fv $a $b $c"
( say "[한도 512MB인 컨테이너에서 자바가 고르는 최대 힙]"
  for o in "" "-XX:MaxRAMPercentage=75" "-Xmx256m"; do printf '%s\t%s\n' "${o:-아무것도 안 적음}" "$(docker run --rm -m 512m $I java $o -XX:+PrintFlagsFinal -version 2>/dev/null | awk '$2=="MaxHeapSize"{print $4/1048576 "MB"}')"; done | table | sed 's/^/  /'
  for m in 512m 2g; do say "  한도 $m, CPU $(nproc)개에서 고른 수집기: $(docker run --rm -m $m $I java -XX:+PrintFlagsFinal -version 2>/dev/null | awk '/ Use(Serial|G1|Parallel)GC /&&$4=="true"{print $2}')"; done ) > 1.txt &
run a 512m "-Xmx256m -XX:NativeMemoryTracking=summary" $A > /dev/null; run b 512m "-Xmx256m" $B > /dev/null; run c 512m "-Xmx1g" $C > /dev/null
for p in $A $B $C; do until_ok 120 "curl -sf 127.0.0.1:$p/who" || exit 1; done
#region nmt
$PY - $A <<'P'
import sys, urllib.request as u, concurrent.futures as f
with f.ThreadPoolExecutor(40) as x: list(x.map(lambda i: u.urlopen(f'http://127.0.0.1:{sys.argv[1]}/work?ms=50').read(), range(400)))
P
docker exec $a jcmd 1 VM.native_memory summary scale=MB > nmt.txt
rss=$(docker exec $a awk '/VmRSS/{print int($2/1024)}' /proc/1/status)
#endregion nmt
wait; cat 1.txt
say; say "[-Xmx256m인 앱이 잡은 메모리]"; $PY - $rss <<'P'
import re, sys
t = open('nmt.txt').read(); got = {m[0].strip(): int(m[1]) for m in re.findall(r'-\s+([A-Za-z ]+) \(reserved=\d+MB, committed=(\d+)MB', t)}
name = {'Java Heap': '힙', 'Metaspace': '메타스페이스(클래스 정보)', 'Class': '클래스', 'Thread': '스레드 스택', 'Code': '기계어로 바꾼 코드', 'GC': '쓰레기 수집기', 'Symbol': '심벌', 'Shared class space': '공유 클래스'}
rest = sum(v for k, v in got.items() if k not in name)
for k, n in name.items(): print(f'  {n}: {got.get(k, 0)}MB')
total = int(re.search(r'Total: reserved=\d+MB, committed=(\d+)MB', t)[1])
print(f'  나머지: {rest}MB'); print(f'  JVM이 확보한 합계 {total}MB, 운영체제가 보는 실제 메모리(RSS) {sys.argv[1]}MB')
P
#region oom
say; say "[힙을 600MB까지 채워 봐요. 둘 다 컨테이너 한도는 512MB]"
fill() { for i in 1 2 3 4 5 6; do curl -s -m 20 -o /dev/null -w '%{http_code} ' -X POST "127.0.0.1:$1/hold?mb=100"; done; }
fill $B > b.txt & fill $C > c.txt & wait; sleep 1
st() { docker inspect -f '실행 중={{.State.Running}}, 종료 코드={{.State.ExitCode}}, OOMKilled={{.State.OOMKilled}}' "$1"; }
say "  -Xmx256m: 응답 $(cat b.txt)"; say "    컨테이너: $(st $b)"; say "    앱 로그:  $(docker logs $b 2>&1 | grep -m1 -oE 'java.lang.OutOfMemoryError: .*')"
say "  -Xmx1g:   응답 $(cat c.txt)"; say "    컨테이너: $(st $c)"; say "    앱 로그:  OutOfMemoryError $(docker logs $c 2>&1 | grep -c OutOfMemoryError)건"
#endregion oom
say "  한도를 넘긴 뒤 다시 켠 횟수: $(docker inspect -f '{{.RestartCount}}' $c) (재시작 정책 $(docker inspect -f '{{.HostConfig.RestartPolicy.Name}}' $c))"

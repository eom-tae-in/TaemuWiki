# 12장: 한도는 커널이 지켜요. 같은 일을 CPU 한도만 바꿔서
. "$(dirname "$0")/../common.sh"; I=$(image labapp)
for c in a b c; do undo "docker rm -fv if-12c-$c-$$"; done
one() { local n=if-12c-$1-$$ p t0=$(date +%s%N) up; docker run -d --name $n $2 -p 127.0.0.1::8080 $I > /dev/null; p=$(docker port $n 8080 | cut -d: -f2); until curl -sf 127.0.0.1:$p/who > /dev/null; do sleep 0.3; done; up=$(( ($(date +%s%N) - t0) / 1000000000 ))
  for i in 1 2 3; do curl -s "127.0.0.1:$p/burn?ms=300" > /dev/null; done
  local r=$(curl -s "127.0.0.1:$p/burn?ms=300") f=$(docker exec $n sh -c 'ls /sys/fs/cgroup/cpu.stat /sys/fs/cgroup/cpu*/cpu.stat 2>/dev/null | head -1')
  printf '%s\t%s\t%s초\t%s\t%s\n' "$3" "$(docker exec $n sh -c 'nproc')" "$up" "$(grep -oE '[0-9]+ms$' <<< "$r")" "$(docker exec $n awk '/nr_throttled/{print $2}' $f)" > "$TMP/$1.row"; }
one a "" "한도 없음" & one b "--cpus 1" "--cpus 1" & one c "--cpus 0.25" "--cpus 0.25" & wait
{ printf '한도\tnproc\t켜질 때까지\tCPU 0.3초짜리 일\t멈춰 세운 횟수\n'; cat "$TMP"/?.row; } | table
say; for c in "" "--cpus 1" "--cpus 0.25"; do say "  자바가 아는 CPU 수, ${c:-한도 없음}: $(docker run --rm $c --entrypoint java $I -XX:+PrintFlagsFinal -version 2>/dev/null | awk '/ ActiveProcessorCount/{print $4}' | sed 's/-1/자동/') → $(echo 'System.out.println(Runtime.getRuntime().availableProcessors())' | docker run --rm -i $c eclipse-temurin:21-jdk jshell -s - 2>/dev/null | tail -1)개"; done

# 12장: 첫 프로세스가 신호를 받아야 해요. ENTRYPOINT를 적는 두 방법과 종료 (C06)
. "$(dirname "$0")/../common.sh"; I=$(image labapp); cd "$TMP"
#region forms
cat > exec.df <<D
FROM $I
ENTRYPOINT ["java","-jar","/app/labapp.jar"]
D
cat > shell.df <<D
FROM $I
ENTRYPOINT java -jar /app/labapp.jar; echo "끝"
D
#endregion forms
docker build -q -t lab/if-12:exec - < exec.df > /dev/null; docker build -q -t lab/if-12:shell - < shell.df > /dev/null; undo "docker rmi lab/if-12:exec lab/if-12:shell"
one() { local n=if-12p-$1-$$ t c p s; docker run -d --name $n -p 127.0.0.1::8080 lab/if-12:$1 > /dev/null; p=$(docker port $n 8080 | cut -d: -f2)
  until curl -sf 127.0.0.1:$p/who > /dev/null; do sleep 0.2; done
  docker top $n -o pid,comm | awk 'NR>1{print $2}' | paste -sd' ' > $1.top; docker exec $n cat /proc/1/comm > $1.one
  curl -s -o /dev/null -w '%{http_code}' "127.0.0.1:$p/work?ms=2000" > $1.req & c=$!; sleep 0.5; t=$(date +%s%N); docker stop -t 6 $n > /dev/null & s=$!
  sleep 0.8; curl -s -m 1 -o /dev/null -w '%{http_code}' 127.0.0.1:$p/who > $1.new; wait $s; t=$(( ($(date +%s%N) - t) / 100000000 )); wait $c
  printf '%s\t%s\t%s\t%s\t%s\t%s\n' "$2" "$(cat $1.one)" "$(sed 's/^000$/끊김/' $1.req)" "$(sed 's/^000$/거절/' $1.new)" "$(docker inspect -f '{{.State.ExitCode}}' $n)" "${t%?}.${t: -1}초" > $1.row; docker rm -fv $n > /dev/null; }
one exec '["java", …] (배열)' & one shell 'java … ; echo (글자)' & wait
{ printf 'ENTRYPOINT\tPID 1\t하던 요청(2초)\t그동안 새 요청\t종료 코드\tdocker stop에 걸린 시간\n'; cat exec.row shell.row; } | table
say; say "[글자로 적으면 안에 둘이 돌아요] $(cat shell.top)"
say; say '[명령을 하나만 글자로 적으면 PID 1은 이미지의 sh가 정해요]'
for b in 21-jre 21-jre-alpine; do n=if-12s-$b-$$; docker run -d --name $n --entrypoint /bin/sh eclipse-temurin:$b -c 'sleep $OPT 20' > /dev/null; sleep 0.5
  say "  eclipse-temurin:$b  $(docker exec $n cat /proc/1/comm)"; docker rm -fv $n > /dev/null; done

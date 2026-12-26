# 12장: 이미지는 읽기만 하는 층의 묶음, 컨테이너는 그 위에서 도는 프로세스 (C02)
. "$(dirname "$0")/../common.sh"; I=$(image ride); a=if-12-a-$$; b=if-12-b-$$; undo "docker rm -fv $a $b"
say "[이미지에 담긴 층]"; docker history --no-trunc --format '{{.Size}}\t{{.CreatedBy}}' $I | awk -F'\t' '{s=$2; sub(/^\/bin\/sh -c (#\(nop\) *)?/,"",s); sub(/^RUN /,"",s); print $1 "\t" substr(s,1,58)}' | head -9 | sed 's/ *# buildkit.*//' | table | sed 's/^/  /'
say; say "[호스트의 JAR와 이미지 안의 JAR]"; say "  $(sha256sum "$(jar)" | cut -c1-16)  호스트"; say "  $(docker run --rm --entrypoint sha256sum $I /app/ride-api.jar | cut -c1-16)  이미지 안"
#region two
docker run -d --name $a -e RELEASE_ID=r1 $I > /dev/null
docker run -d --name $b -e RELEASE_ID=r2 -e MAP_ENABLED=false $I > /dev/null
docker exec $a sh -c 'echo 메모 > /tmp/note'        # a에만 파일을 만들어요
#endregion two
until_ok 60 "docker logs $a 2>&1 | grep -q 'Started RideApp'"; until_ok 60 "docker logs $b 2>&1 | grep -q 'Started RideApp'"
say; say "[이미지 하나, 컨테이너 둘]"
for c in $a $b; do say "  $([ $c = $a ] && echo a || echo b): 이미지 $(docker inspect -f '{{.Image}}' $c | cut -c8-19), /tmp/note $(docker exec $c sh -c 'cat /tmp/note 2>/dev/null || echo 없음')"; done
say; say "[a가 이미지와 달라진 파일]"; docker diff $a | grep -v hsperf | sed 's/^/  /' | head -5
#region ps
P=$(docker inspect -f '{{.State.Pid}}' $a)
say; say "[같은 프로세스, 번호 두 개]"; say "  컨테이너 안에서: $(docker exec $a sh -c 'echo PID 1 = $(tr "\0" " " < /proc/1/cmdline | cut -c1-48)')"
say "  호스트에서:      PID $P = $(tr '\0' ' ' < /proc/$P/cmdline | cut -c1-48)"
say "  /proc/$P/status의 NSpid: $(awk '/NSpid/{print $2, $3}' /proc/$P/status)"
#endregion ps
say; say "[무엇이 나뉘어 있나]"; me=$(readlink /proc/self/ns/net)
{ printf '이름공간\t호스트\ta\tb\n'; Q=$(docker inspect -f '{{.State.Pid}}' $b); for n in pid net mnt uts ipc user; do printf '%s\t%s\t%s\t%s\n' $n $(for p in self $P $Q; do readlink /proc/$p/ns/$n | grep -oE '[0-9]+' | tail -c 5; done); done; } | table | sed 's/^/  /'
say "  커널: 호스트 $(uname -r), a $(docker exec $a uname -r)"

# 14장: 어디에 쓴 파일이 언제 사라지나. 쓰기 층, tmpfs, 볼륨, 호스트 폴더 (C04, C05)
. "$(dirname "$0")/../common.sh"; I=$(image ride); N=if-14f-$$; docker volume create $N > /dev/null; undo "docker volume rm $N"; undo "docker rm -fv $N"; mkdir -p "$TMP/host"; chmod 777 "$TMP/host"
#region run
make() { docker run -d --name $N --entrypoint sleep --user 0 --tmpfs /memory \
           -v $N:/volume -v "$TMP/host:/host" $I infinity > /dev/null; }
make; for d in /app /memory /volume /host; do docker exec $N sh -c "echo 있음 > $d/note"; done
#endregion run
look() { for d in /app /memory /volume /host; do docker exec $N sh -c "cat $d/note 2>/dev/null || echo 사라짐"; done | paste -sd'\t'; }
{ printf '한 일\t쓰기 층\ttmpfs\t볼륨\t호스트 폴더\n'; printf '쓴 직후\t%s\n' "$(look)"
docker restart -t 0 $N > /dev/null; printf '컨테이너 재시작\t%s\n' "$(look)"
docker rm -fv $N > /dev/null; make; printf '지우고 다시 만듦\t%s\n' "$(look)"
docker rm -fv $N > /dev/null; docker volume rm $N > /dev/null; docker volume create $N > /dev/null; make; printf '볼륨까지 지움\t%s\n' "$(look)"; } | table
#region ro
w() { docker run --rm --entrypoint sh "${@:2}" $I -c "echo x > $1/f && echo 써짐" 2>&1 | grep -oE '써짐|Read-only file system|Permission denied' | head -1; }
#endregion ro
V=$N-own; docker volume create $V > /dev/null; undo "docker volume rm $V"; docker run --rm -v $V:/data busybox:1.37 sh -c 'echo 1 > /data/seed'
say; { printf '어디에 쓰나\t그냥\t--read-only\t--read-only와 tmpfs /tmp\n'
for d in /app /tmp /data; do printf '%s\t%s\t%s\t%s\n' "$d" "$(w $d -v $V:/data)" "$(w $d --read-only -v $V:/data)" "$(w $d --read-only --tmpfs /tmp:mode=1777 -v $V:/data)"; done; } | table
say; say "[안에서 누구로 도나]"; say "  $(docker run --rm --entrypoint id $I 2> /dev/null)"; say "  /data의 주인: $(docker run --rm -v $V:/data --entrypoint stat $I -c '%u:%g %A' /data)"

#!/usr/bin/env bash
# 컨테이너가 가상 머신이 아니라 "가려진 프로세스"라는 것을 Linux 도구로 확인해요. 끝나면 실습용 컨테이너를 지워요.
set -uo pipefail
IMG=eclipse-temurin:25-jdk; N=ns15
trap 'docker rm -f $N ${N}-mem >/dev/null 2>&1' EXIT; docker rm -f $N ${N}-mem >/dev/null 2>&1
docker run -d --name $N --memory 256m --cpus 1.5 --user 10001 $IMG sleep 300 >/dev/null; sleep 1
echo "[안에서 본 프로세스] 자기가 1번"
docker exec $N ps -o pid,user,comm | sed 's/^/  /'
echo "[밖(호스트)에서 본 같은 프로세스]"
P=$(docker inspect -f '{{.State.Pid}}' $N)
ps -o pid,uid,comm -p "$P" 2>/dev/null | sed 's/^/  /' || echo "  이 컴퓨터에서는 호스트의 프로세스를 볼 수 없어요 (Docker Desktop은 숨은 VM 안에 있어요)"
echo "[커널은 하나] 안 $(docker exec $N uname -r) / 밖 $(uname -r)"
echo "[따로 가진 이름 공간] 번호가 다르면 다른 세상"
for n in pid net mnt uts; do echo "  $n: 안 $(docker exec $N readlink /proc/self/ns/$n)  밖 $(readlink /proc/self/ns/$n)"; done
echo "[JVM이 본 자원] 제한: 메모리 256MB, CPU 1.5개"
docker exec $N java -XshowSettings:system -version 2>&1 | grep -E "Effective CPU|Memory Limit|CPU Quota" | sed 's/^/  /'
echo "[메모리 제한을 넘기면]"
docker run --name ${N}-mem --memory 64m --memory-swap 64m postgres:18 bash -c 'x=$(head -c 200m /dev/zero | tr "\0" "a"); echo 살아남음' ; echo "  종료 코드 $(docker inspect -f '{{.State.ExitCode}}, OOMKilled={{.State.OOMKilled}}' ${N}-mem)"
echo "[이미지의 층]"
docker history --format '{{.Size}}\t{{.CreatedBy}}' $IMG | awk -F'\t' '$1!="0B"{print "  "$1"  "substr($2,1,70)}'

#!/bin/sh
# 16-14 7절: 256 MiB 컨테이너에서 자바 OOM과 커널 OOM Kill 비교. 도커가 필요해요.
#   sh oomkill.sh
IMAGE=eclipse-temurin:25-jdk
cd "$(dirname "$0")" && mkdir -p out dumps && javac -d out OomKill.java || exit 1

run() {   # run <제목> <힙 비율> <힙에 잡을 MiB>
    rm -f dumps/*; echo "--- $1"
    docker run --name oomlab -m 256m --memory-swap 256m -v "$PWD/out:/app:ro" -v "$PWD/dumps:/dumps" $IMAGE \
        java -XX:MaxRAMPercentage=$2 -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/dumps \
             -XX:+ExitOnOutOfMemoryError -cp /app OomKill $3
    docker inspect -f '종료 코드 {{.State.ExitCode}}, OOMKilled={{.State.OOMKilled}}' oomlab
    echo "덤프 파일: $(ls dumps | wc -l)개"
    docker rm oomlab > /dev/null
}
run "힙 50%, 힙에 200 MiB 필요 → 자바가 먼저 포기" 50 200
run "힙 90%, 힙 180 + 다이렉트 80 MiB → 커널이 죽임" 90 180
run "힙 50%, 힙 100 + 다이렉트 80 MiB → 다 들어감" 50 100
rm -rf dumps

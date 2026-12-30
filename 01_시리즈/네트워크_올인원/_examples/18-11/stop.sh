# docker stop이 보낸 신호를 누가 받는지 봐요.  bash stop.sh "exec java" 또는 bash stop.sh java
cd "$(dirname "$0")"; docker rm -f bye >/dev/null 2>&1
docker run -d --name bye -v "$PWD/../18-04/shop/target:/w:ro" netlab-c:1 sh -c "$1 -jar /w/app.jar; echo 끝" >/dev/null
until docker exec bye curl -s -o /dev/null localhost:8080/who; do sleep 0.3; done
docker exec bye ps -o pid,args | sed -n '2,3p' | grep -v ' ps '
from=$(date +%s%3N); docker stop bye >/dev/null
echo "$(($(date +%s%3N) - from))ms, 종료 코드 $(docker inspect -f '{{.State.ExitCode}}' bye)"; docker rm bye >/dev/null

# 20-07에서 더 쓰는 짧은 이름들.  20-01/lib.sh 다음에 . ../20-07/more.sh
# spring [--설정=값]   web1의 8081번에 스프링 앱을 (다시) 켜요
spring() { docker rm -f p-spring >/dev/null 2>&1
  docker run -d --name p-spring --network container:net2001-web1-1 -v "$EX:/ex:ro" netlab-c:1 \
    java -jar /ex/20-07/whoami/target/app.jar --server.port=8081 "$@" >/dev/null
  for _ in $(seq 60); do mina curl -s -m 1 -o /dev/null www.example.com:8081/who && return; sleep 0.3; done
  docker logs p-spring | tail; }
# seen   web2의 7001번(PROXY 줄을 기다림)과 7002번(모름)에 nginx를 켜요
seen() { docker rm -f p-seen >/dev/null 2>&1
  docker run -d --name p-seen --network container:net2001-web2-1 \
    -v "$EX/20-07/seen.conf:/etc/nginx/nginx.conf:ro" nginx:1.30 >/dev/null; sleep 1; }
# first 91   문의 91번으로 요청을 보내고, web2가 받은 맨 앞의 바이트를 보여 줘요
first() { on web2 python3 /ex/20-07/first.py & sleep 0.7; mina curl -s -m 3 -o /dev/null "api.example.com:$1/hi"; wait $!; }

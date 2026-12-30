# 20-09에서 더 쓰는 짧은 이름들.  20-01/lib.sh 다음에 . ../20-09/more.sh
nginx9()  { front 20-09/nginx.conf; }
haproxy9() { haproxy 20-09/haproxy.cfg; }
httpd9()  { at_gate httpd -v "$EX/20-09/httpd.conf:/usr/local/apache2/conf/httpd.conf:ro" -v "$EX/20-09/${1:-none.conf}:/tmp/wide.conf:ro" httpd:2.4; }
envoy9()  { at_gate envoy --user root -v "$EX/20-09/${1:-envoy.yaml}:/etc/envoy/envoy.yaml:ro" envoyproxy/envoy:v1.40.2; }
# shape nginx   그 프록시의 프로세스와 스레드 수, 쓰는 메모리
shape() { docker top "p-$1" -eLo pid,comm | awk 'NR>1 {t++; p[$1]=1} END {n=0; for (k in p) n++; printf "프로세스 %d개, 스레드 %d개, ", n, t}'
  docker exec "p-$1" sh -c 'cat /sys/fs/cgroup/memory.stat 2>/dev/null || cat /sys/fs/cgroup/memory/memory.stat' |
    awk '($1=="anon" || $1=="total_rss") {printf "메모리 %.0fMB\n", $2/1e6; exit}'; }
# live   서버 목록을 파일에서 읽는 Envoy를 켜요.  servers 12   목록을 172.28.79.12로 바꿔요
live()    { at_gate envoy --user root --entrypoint sh envoyproxy/envoy:v1.40.2 -c \
  'mkdir /live && cp /ex/20-09/live/servers.yaml /live/ && exec envoy -c /ex/20-09/live/envoy.yaml --log-level warn'; }
servers() { docker exec p-envoy sh -c "sed 's/79.11/79.$1/' /ex/20-09/live/servers.yaml > /live/new && mv /live/new /live/servers.yaml"; }
# backs   web1, web2, web3의 8090번에 1초 걸리는 서버를 켜요
backs() { for w in web1 web2 web3; do $DC exec -T -d $w java /ex/20-09/Back.java 8090; done
  for w in 11 12 13; do for _ in $(seq 50); do mina curl -s -m 1 -o /dev/null "172.28.79.$w:8090/" && break; sleep 0.2; done; done; }

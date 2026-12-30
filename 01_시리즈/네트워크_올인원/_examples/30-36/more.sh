# 30-36에서 쓰는 짧은 이름들.  23-01의 lib.sh를 읽은 뒤에 읽어요
# door 이름 [설정]   Redis를 그 모습으로 켜요. plain: 그대로, tls: TLS만 받음, pass: 비밀번호를 물음, load: 켜지면서 15초쯤 데이터를 읽음
door() { local how=$1; shift; docker volume create net2301-tls >/dev/null
  docker run --rm -v net2301-tls:/tls netlab:1 sh -c '[ -f /tls/r.crt ] || openssl req -x509 -newkey rsa:2048 -nodes -days 30 -subj /CN=redis -addext subjectAltName=DNS:redis -keyout /tls/r.key -out /tls/r.crt 2>/dev/null; chmod 644 /tls/r.key; chmod 777 /tls'
  case $how in tls) set -- --port 0 --tls-port 6379 --tls-cert-file /tls/r.crt --tls-key-file /tls/r.key --tls-auth-clients no "$@" ;; pass) set -- --requirepass practice "$@" ;;
    load) box redis redis:8.4 -v net2301-tls:/tls -- redis-server --dir /tls --bind 10.0.20.30 --protected-mode no; wait6379; r eval 'for i=1,15000 do redis.call("set","k"..i,i) end' 0 >/dev/null; r save >/dev/null; set -- --dir /tls --key-load-delay 1000 --loading-process-events-interval-bytes 1024 "$@" ;; esac
  [ "$how" = load ] || set -- --save "" "$@"
  box redis redis:8.4 -v net2301-tls:/tls -- redis-server --bind 10.0.20.30 --protected-mode no "$@"; wait6379; }
wait6379() { until data ss -tlnH 'sport = :6379' | grep -q LISTEN; do sleep 0.2; done; }
step()  { app java --enable-native-access=ALL-UNNAMED -cp '/ex/23-01/kv/target/lib/*' /ex/30-36/Step.java "$@" 2>/dev/null; }      # step redis://redis:6379   앱에서 연결해 GET 한 번
cli()   { docker run --rm --network "container:$($DC ps -q app-line)" -v net2301-tls:/tls:ro redis:8.4 redis-cli -h redis "$@" 2>&1; }      # cli [--tls …] ping   앱의 컴퓨터에서 redis-cli로 물어요
rlog()  { docker logs net2301-redis 2>&1 | grep -v "oO0\|Redis version\|Configuration loaded" | tail -n "${1:-3}"; }      # Redis가 적은 기록
end36() { down; docker volume rm net2301-tls >/dev/null 2>&1; true; }
wall()  { data nft "add table ip wall; add chain ip wall in { type filter hook input priority 0; }; add rule ip wall in ip saddr 10.0.10.87 tcp dport 6379 drop"; }      # 보안 그룹이 앱을 막은 것처럼 조용히 버려요. 풀기: nowall
nowall() { data nft delete table ip wall; }
knock() { app bash -c 'exec 3<>/dev/tcp/redis/6379 && printf "PING\r\n" >&3 && timeout 2 head -1 <&3; echo "끝 $?"' 2>&1 | sed 's/^head: .*: //; s/^bash: .*: //' | awk '!seen[$0]++'; }      # 도구 없이 평문으로 PING을 보내 봐요. 끝 0은 답이 옴, 1은 끊김, 124는 2초 동안 조용함

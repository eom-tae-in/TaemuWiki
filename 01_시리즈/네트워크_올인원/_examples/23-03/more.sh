# 23-03 실습에서 더 쓰는 짧은 이름들. 23-01/lib.sh를 먼저 읽어요
N=10.0.20
n()    { local i=$1; shift; docker exec -i "net2301-r$i" redis-cli -h "$N.$i" "$@"; }        # n 31 info replication   10.0.20.31의 Redis에게
# node 31 [--설정 값]   10.0.20.31에 Redis 한 대를 켜요. 자기 주소로 말하고 자기 주소로 알려요
node() { local i=$1; shift; box "r$i" redis:8.4 -- redis-server --save "" --bind "$N.$i" --bind-source-addr "$N.$i" --protected-mode no --repl-diskless-sync-delay 0 "$@"; until n "$i" ping 2>/dev/null | grep -q PONG; do sleep 0.2; done; }
rep()  { node "$1" --replica-announce-ip "$N.$1" ${2:+--replicaof "$N.$2" 6379} "${@:3}"; }     # rep 32 31   31을 따라 하는 복제본. 둘째가 빈칸이면 대장
# eyes 3000   세 대에 하나씩 Sentinel을 켜요. 대장이 3초 답이 없으면 죽었다고 봐요
eyes() { local i; for i in 31 32 33; do docker rm -f "net2301-s$i" >/dev/null 2>&1
  box "s$i" redis:8.4 -- sh -c "printf 'port 26379\nbind $N.$i\nbind-source-addr $N.$i\nprotected-mode no\nsentinel announce-ip $N.$i\nsentinel monitor shop $N.31 6379 2\nsentinel down-after-milliseconds shop ${1:-3000}\nsentinel failover-timeout shop 10000\n' > /tmp/s.conf; exec redis-sentinel /tmp/s.conf"; done; sleep 3; }
boss() { docker exec net2301-s32 redis-cli -h $N.32 -p 26379 sentinel get-master-addr-by-name shop | head -1; }   # 지금 대장의 주소
# alone 31   31번 컴퓨터를 다른 데이터 서버들과 떼어 놓아요. 앱과는 계속 이어져 있어요.   heal   되돌려요
alone() { data nft "add table ip cut; add chain ip cut in { type filter hook input priority 0; }; add rule ip cut in ip saddr $N.$1 ip daddr $N.32/28 ip daddr != $N.$1 drop; add rule ip cut in ip daddr $N.$1 ip saddr $N.32/28 ip saddr != $N.$1 drop"; }
heal()  { data nft delete table ip cut; }
# group   여섯 대로 클러스터를 만들어요(대장 셋, 복제본 셋)
group() { local i; for i in 31 32 33 34 35 36; do node $i --cluster-enabled yes --cluster-announce-ip $N.$i --cluster-node-timeout 3000 & done; wait
  docker exec net2301-r31 redis-cli --cluster create $N.31:6379 $N.32:6379 $N.33:6379 $N.34:6379 $N.35:6379 $N.36:6379 --cluster-replicas 1 --cluster-yes | tail -2; sleep 2; }
# three [--설정 값]   대장 31과 복제본 32, 33, Sentinel 셋을 새로 켜요
three() { local i; for i in 31 32 33 34 35 36; do docker rm -f net2301-r$i net2301-s$i >/dev/null 2>&1; done; rep 31 "" "$@"; rep 32 31 "$@"; rep 33 31 "$@"; sleep 1; eyes 3000; }
# away 100 10   복제본 32가 멈춘 사이 대장에 10바이트짜리 글 100개를 쓰고, 다시 깨우면 얼마나 받아 가는지 봐요
away() { docker pause net2301-r32 >/dev/null; n 31 client kill type replica >/dev/null
  n 31 eval "local v=string.rep('x',tonumber(ARGV[2])); for i=1,tonumber(ARGV[1]) do redis.call('set','w'..i,v) end" 0 "$1" "$2" >/dev/null
  docker unpause net2301-r32 >/dev/null; sleep 2.5; docker logs --since 4s net2301-r31 2>&1 | grep -o 'Partial resync.*\|Sending [0-9]* bytes.*\|Full resync.*\|Unable to partial.*'; }

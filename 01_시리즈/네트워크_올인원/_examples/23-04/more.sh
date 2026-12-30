# 23-04 실습에서 더 쓰는 짧은 이름들. 23-01/lib.sh를 먼저 읽어요
# mute      지금 열려 있는 Redis 연결만 양쪽으로 조용히 죽여요. 새 연결은 돼요(중간 장비가 연결을 잊은 것과 같아요)
mute() { local p; p=$(data ss -tnH state established 'sport = :6379' | awk '{sub(/.*:/, "", $4); print $4}' | paste -sd,)
  data nft "add table ip mute; add chain ip mute in { type filter hook input priority 0; }; add chain ip mute out { type filter hook output priority 0; }
    add rule ip mute in tcp dport 6379 tcp sport { $p } drop; add rule ip mute out tcp sport 6379 tcp dport { $p } drop"; }
unmute() { data nft delete table ip mute 2>/dev/null; }

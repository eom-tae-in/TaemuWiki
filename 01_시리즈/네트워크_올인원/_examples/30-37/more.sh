# 30-37에서 쓰는 짧은 이름들.  23-01의 lib.sh와 23-05의 more.sh를 읽은 뒤에 읽어요
third()  { app java --enable-native-access=ALL-UNNAMED -cp '/ex/23-05/kk/target/lib/*' /ex/30-37/Third.java "$@" 2>/dev/null; }      # third map | reach | send | read
wall()   { data nft "add table ip wall; add chain ip wall in { type filter hook input priority 0; }; add rule ip wall in ip saddr 10.0.10.87 ip daddr 10.0.20.5$1 tcp dport 9092 drop"; }      # wall 3   보안 그룹에 3번 브로커를 빠뜨린 것처럼, 앱에서 가는 것만 버려요
nowall() { data nft delete table ip wall; }

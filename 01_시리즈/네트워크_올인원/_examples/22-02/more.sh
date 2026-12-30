# 22-02에서 더 쓰는 짧은 이름들.  22-01/lib.sh 다음에 . ../22-02/more.sh
ask() { on rental java /ex/22-02/Ask.java "$1"; }                       # 대여 상자가 결제를 한 번 부탁해요
paid() { get pay/sum | head -1; get pay/sum -X DELETE -o /dev/null >/dev/null; }     # 결제가 몇 건인지 보고 장부를 비워요
# lose syn | request | answer   대여와 결제 사이에서 그것만 버려요.  heal  다시 이어요
lose() { local rule; case $1 in
    syn)     rule='chain in  { type filter hook input  priority 0; ip saddr rental tcp flags syn drop; }' ;;
    request) rule='chain in  { type filter hook input  priority 0; ip saddr rental tcp dport 8080 ip length > 60 drop; }' ;;   # 60바이트가 넘으면 내용이 든 패킷이에요
    answer)  rule='chain out { type filter hook output priority 0; ip daddr rental tcp sport 8080 ip length > 60 drop; }' ;; esac
  printf 'table ip lose { %s\n}\n' "$rule" | on pay nft -f -; }
heal() { on pay nft delete table ip lose; }

# 28-02에서 더 쓰는 짧은 이름.  . _examples/28-01/lib.sh; . _examples/28-02/more.sh
jump()  { docker exec net28 python3 /ex/28-02/jump.py; }                                                   # jump                배스천을 놓고 sshd를 띄워요
mina()  { on office ssh -F /office/config "$@"; }                                                          # mina -J bastion db hostname   사무실 노트북에서 mina로 접속해요
diary() { docker exec net28 sh -c "grep -hoE '($2).*' /srv/$1.log | cut -c1-108"; }                          # diary db Accepted   그 서버의 접속 기록에서 찾아요
agent() { on office sh /ex/28-02/agent.sh "$@"; }                                                          # agent -A            열쇠 대리인을 켜고 접속해서, 저쪽에서 내 열쇠가 보이는지 봐요
peek()  { docker exec -d net28 sh -c "timeout 5 ip netns exec bastion tcpdump -U -A -ni eth0 tcp > /tmp/seen 2>/dev/null"; sleep 1   # peek order-7781     배스천에서 지켜보며 db에 글을 보내요
  mina -J bastion db "echo $1"; sleep 1; docker exec net28 sh -c "echo \"배스천이 본 패킷 \$(grep -c ' IP ' /tmp/seen)개, 그 안의 $1 \$(grep -c '$1' /tmp/seen)번\""; }

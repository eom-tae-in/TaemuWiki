# 같은 read()가 상황마다 어떤 시스템 콜이 되는지 봐요. 7번이 손님과의 소켓이에요.  상자 안에서 bash calls.sh
for w in plain timeout virtual; do echo "== $w"
  strace -f -o s.txt -e trace=read,poll,epoll_ctl java /ex/18-01/Calls.java $w
  grep -E 'poll\(\[\{fd=7|EPOLL_CTL_ADD, (7|8|9|10|11),|read\([0-9]+, "!' s.txt | cut -d' ' -f2- | cut -c1-90; done

# 30-45에서 쓰는 짧은 이름들.  cd _examples/30-45 && . ./more.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
D45="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
dc()    { docker compose --progress quiet -f "$D45/compose.yaml" "$@"; }
me()    { dc exec -T me "$@"; }
door()  { me python3 -c 'import socket,sys; s=socket.create_connection(("lb",91)); s.sendall(sys.argv[1].encode()+b"\n"); print(s.recv(4096).decode().strip())' "$*"; }      # door disable frontend door    켜진 앞문에게 부탁해요
alive() { me python3 -c 'import urllib.request as u; print(sum(l.startswith("photo,photo") and ",UP," in l for l in u.urlopen("http://lb:90/;csv").read().decode().splitlines()))'; }
all3()  { until [ "$(alive 2> /dev/null)" = 3 ]; do sleep 0.5; done; }                    # 셋이 모두 살아날 때까지 기다려요
up()    { dc down -t 0 2> /dev/null; dc up -d; all3; }
load()  { me python3 /w/load.py "$@"; }                                                   # load 80 39 40
kill1() { docker kill net3045-photo1-1 > /dev/null; docker start net3045-photo1-1 > /dev/null; }      # 한 대를 죽여요. docker kill로 죽인 것은 저절로 안 켜져서 다시 켜 줘요
deaths() { local n; for n in 1 2 3; do echo "photo$n  메모리가 모자라 꺼진 횟수 $(docker logs "net3045-photo$n-1" 2>&1 | grep -c OutOfMemoryError)"; done; }
down()  { dc down -t 0; }

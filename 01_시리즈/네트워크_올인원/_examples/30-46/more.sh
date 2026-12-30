# 30-46에서 쓰는 짧은 이름들.  cd _examples/30-46 && . ./more.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
D46="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
dc()   { docker compose --progress quiet -f "$D46/compose.yaml" "$@"; }
up()   { dc down -t 0 2> /dev/null; dc up -d; sleep 10; }                        # 켜고 10초 동안 평소대로 둬요
setto() { dc exec -T shop bash -c "exec 3<>/dev/tcp/localhost/8081; printf 'GET /set?timeout=$1&retry=$2 HTTP/1.0\r\n\r\n' >&3; cat <&3 > /dev/null"; }     # setto 1000 2   시간 제한 1000ms, 두 번 더
watch46() { sleep "$1"; dc logs --no-log-prefix shop | tail -n "$(($1 / 4))"; }   # watch46 12    12초를 기다렸다가 그동안의 기록을 봐요
# 추천 서버를 다시 켜요. 줄 서 있던 일이 모두 사라져요
again() { dc restart -t 0 reco; }
down() { dc down -t 0; }

# 30-39에서 쓰는 짧은 이름들.  cd _examples/30-39 && . ./more.sh
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch
X39="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")/.." && pwd)"
# hidden 400 [크롬 깃발]   채팅 서버를 켜고, 진짜 크롬에서 채팅 탭을 뒤로 보낸 채 그만큼(초) 기다려요
hidden() { docker run --rm --init --shm-size 1g -v "$X39:/ex:ro" -w /lab netlab-browser:1 sh -c 'cp /ex/30-39/*.mjs /lab/; node beat.mjs & sleep 1; node tab.mjs "$@"' sh "$@"; }
SOON="--enable-features=IntensiveWakeUpThrottling:grace_period_seconds/10"      # 5분 대신 10초 뒤부터 늦추게 하는 크롬의 실험용 깃발

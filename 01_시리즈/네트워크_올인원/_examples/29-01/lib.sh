# PART 29에서 함께 쓰는 가게 서버와 부하 도구예요. JDK 25만 있으면 돼요.   . _examples/29-01/lib.sh
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch
BOX29="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"; OUT29="${TMPDIR:-/tmp}/net29"
up29()   {   # 컴파일하고 켜요
  mkdir -p "$OUT29"; javac -encoding UTF-8 -d "$OUT29" "$BOX29/Shop.java" "$BOX29/Load.java" 2>&1 | grep -v "^Picked up"; down29
  (java -cp "$OUT29" Shop 8080 >/dev/null 2>&1 & echo $! > "$OUT29/pid")
  local n=0; until curl -s localhost:8080/stat >/dev/null; do n=$((n + 1)); [ $n -lt 60 ] || { echo "켜지 못했어요. 8080을 다른 프로그램이 쓰는지 봐요"; return 1; }; sleep 0.2; done
}
down29() {   # 끄고, 8080이 빌 때까지 기다려요
  [ -f "$OUT29/pid" ] || return 0
  kill "$(cat "$OUT29/pid")" 2>/dev/null; while kill -0 "$(cat "$OUT29/pid")" 2>/dev/null; do sleep 0.1; done; rm -f "$OUT29/pid"
}
shop()   { curl -s "localhost:8080/set?$1"; }                                                              # shop "workers=20&work=fixed:50"
stat29() { curl -s localhost:8080/stat; }                                                                  # 서버가 센 것
load()   { java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT29" Load "$@" 2>&1 | grep -v "^Picked up"; }   # load open rate=200 sec=8

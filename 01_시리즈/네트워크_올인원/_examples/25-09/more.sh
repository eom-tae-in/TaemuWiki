# 25-09에서 더 쓰는 짧은 이름들.  cd _examples/25-09 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../25-01/lib.sh"
# four [web]    대여 서비스(web)를 네 자리에서 불러 보고, 자리마다 어떻게 됐는지 한 낱말로 보여 줘요. 침묵은 3초까지 기다려요
four() { local w="${1:-web}" p; p=$(server docker inspect -f '{{.State.Pid}}' "$w")
  if [ "$p" = 0 ]; then echo "방 안   꺼짐"; else echo "방 안   $(server nsenter -n -t "$p" curl -sS -m 3 localhost:8080/ 2>&1 | word)"; fi
  echo "이웃    $(server docker exec side wget -qO- -T 3 "http://$w:8080/" 2>&1 | word)"
  echo "서버    $(server curl -sS -m 3 localhost:8080/ 2>&1 | word)"
  echo "손님    $(guest curl -sS -m 3 http://198.51.100.20:8080/ 2>&1 | word)"; }
# word    도구가 남긴 오류 글을 한 낱말로 줄여요
word() { local s; s=$(tail -1); case "$s" in
  *answered_by*) echo 됨 ;; *"bad address"*) echo "이름 없음" ;; *"timed out"*) echo 침묵 ;;
  *reset*|*"Empty reply"*) echo 끊김 ;; *refused*|*"Couldn't connect"*) echo 거절 ;; *) echo "$s" ;; esac; }
# trouble 신고    그 신고의 고장을 내요. 원인은 trouble.sh에 있으니 다 푼 뒤에 열어 보세요.  trouble 아무거나    모르는 채로 풀어요
trouble() { server bash /ex/25-09/trouble.sh "$1"; }
answer()  { server cat /tmp/answer; }                              # answer    답을 보여 줘요

# 63장: 10분 시연. 켠 뒤부터 끌 때까지 여덟 걸음을 이어서 돌리고, 걸음마다 걸린 시간과 나온 증거를 적어요
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/kcap-lab.sh"; unset KEEP; use_kcap; t0=$(date +%s)
clock() { local s=$(($(date +%s) - t0)); printf '%d:%02d' $((s / 60)) $((s % 60)); }
row() { printf '%s\t%s\t%s\n' "$AT" "$1" "$2"; }
accept() { $PY capstone/accept.py k8s "$@" > "$TMP/$1" 2>&1; grep -oE '확인 [0-9]+개 가운데 통과 [0-9]+개' "$TMP/$1"; }
val() { grep -F "$2" "$TMP/$1" | sed 's/.*: //' | head -1; }
{ printf '때\t보여 주는 것\t나온 증거\n'
  AT=$(clock); accept base > "$TMP/n"; row "1. 정상인 모습" "$("$C" say | tail -1 | sed 's/이용자: //'), $(cat "$TMP/n")"
  AT=$(clock); img=$(k get pod -l app=api -o jsonpath='{.items[0].status.containerStatuses[0].imageID}'); row "2. 지금 도는 것은 누가 올렸나" "${img: -64:7}… ← 커밋 $("$C" git log -1 --format='%h %s' -S "${img#*@}")"
  AT=$(clock); users; "$C" set RELEASE_ID=r2 MAP_ENABLED=false; "$C" push "지도를 끈 r2" && why="통과" || why=$(check_said candidate | tail -1 | sed 's/ (.*//'); row "3. 나쁜 설정을 올려 봄" "$why, 이용자의 실패 $(users_end | cut -f1)"; "$C" back > /dev/null
  AT=$(clock); accept lost > /dev/null; row "4. 저장하고 앱이 죽음" "$(val lost '이용자가 본 것') → 다시 누르니 $(grep -oE '다시 누르니 [0-9]+' "$TMP/lost" | grep -oE '[0-9]+'), 대여 $(val lost '대여 수')건, 열림 $(val lost '자물쇠가')번"
  AT=$(clock); accept reward > /dev/null; row "5. 같은 반납이 세 번 옴" "지급 $(val reward '지급 원장')"
  AT=$(clock); accept surge > /dev/null; row "6. AI 사진이 60개 몰림" "대여의 95번째 백분위 $(val surge '백분위')"
  AT=$(clock); W=$(k get pod db-0 -o jsonpath='{.spec.nodeName}'); W=$([ "$W" = if-lab-worker ] && echo if-lab-worker2 || echo if-lab-worker); undo "kubectl uncordon $W"; users; n=$(kubectl drain "$W" --pod-selector=app=api --delete-emptydir-data --timeout=120s 2>&1 | grep -c "evicted"); k rollout status deploy/api --timeout=120s > /dev/null; row "7. 노드 하나를 비움" "대여 Pod ${n}개를 옮김, 이용자의 실패 $(users_end | cut -f1)"; kubectl uncordon "$W" > /dev/null
  AT=$(clock); accept books > /dev/null; row "8. 장부를 맞춤" "어긋난 것 $(grep -c '✕' "$TMP/books")개 (질의 $(grep -c '✓' "$TMP/books")개)"
  AT=$(clock); row "끝" ""; } | table
head_ "끄고 나서 남은 것"
#region left
left() {
  echo "이름공간 $(kubectl get ns -o name | grep -c '/moduta$')개"
  echo "Application $(kubectl -n argocd get app -o name | grep -c moduta)개"
  echo "디스크(PV) $(kubectl get pv -o json | grep -c '"namespace": "moduta"')개"
  echo "설정 저장소 $(docker exec if-git ls /srv | grep -c moduta)개"
}
#endregion left
left | paste -sd, | sed 's/,/, /g; s/^/끄기 전: /'; "$C" down > /dev/null; sleep 5; left | paste -sd, | sed 's/,/, /g; s/^/끈 뒤:   /'

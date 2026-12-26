# 16부의 실험이 함께 쓰는 것: 쿠버네티스에 켠 통합 프로젝트(capstone/kcap), 이용자 흉내, 짧은 물음들
C=$LAB/capstone/kcap; D=$RUN/kcap/deploy; export KUBECONFIG=$RUN/lab/config
k() { kubectl -n moduta "$@"; }
use_kcap() {      # KEEP=1이면 이미 켜진 것을 쓰고 끝나도 안 꺼요
  if [ -n "${KEEP:-}" ] && kubectl get ns moduta > /dev/null 2>&1; then :; else "$C" up > "$TMP/up" 2>&1 || { cat "$TMP/up"; exit 1; }; fi
  [ -n "${KEEP:-}" ] || undo "$C down"; DOOR=$("$C" door); }
app_() { kubectl -n argocd get application moduta -o jsonpath="$1" 2> /dev/null; }
phase() { app_ '{.status.operationState.phase}'; }
check_said() { k logs "job/$1" -c check 2> /dev/null; }      # 점검 Job의 말
users() { rm -f "$TMP/stop" "$TMP/users"; $PY "$LAB/scripts/inside/knock.py" "$DOOR" "$TMP/stop" > "$TMP/users" 2>&1 & }      # 이용자를 흉내 내기 시작
users_end() { touch "$TMP/stop"; until_ok 100 "[ -s $TMP/users ]"; cat "$TMP/users"; }

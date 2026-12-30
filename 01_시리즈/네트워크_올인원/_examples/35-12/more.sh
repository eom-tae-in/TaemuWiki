# 35-12 실습에서 쓰는 이름들.  cd _examples/35-12 && . ../24-01/lib.sh && . ../24-13/more.sh && . ./more.sh
# exam            모르는 고장을 내고 시계를 켜요
exam() { trouble 아무거나 && EXAM=$(date +%s); }
# found "내 생각"   시계를 멈추고 답과 나란히 보여 줘요. 맞았는지는 스스로 정해요
found() { [ -n "${EXAM:-}" ] || { echo "먼저 exam으로 고장을 내요"; return 1; }
  local s=$(( $(date +%s) - EXAM )); EXAM=
  echo "걸린 시간  $((s / 60))분 $((s % 60))초"; echo "내 생각    $1"; echo "답         $(answer)"; }

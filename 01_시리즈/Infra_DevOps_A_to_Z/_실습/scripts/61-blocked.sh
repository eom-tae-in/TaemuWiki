# 61장: 잘못된 배포 셋을 진짜로 올려요. 후보 점검이 막는 것, 바꾼 뒤에야 아는 것, 그동안 이용자가 겪는 것
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/kcap-lab.sh"; use_kcap
#region faults
map_off()   { "$C" set RELEASE_ID=r2 MAP_ENABLED=false; }   # 지도를 끔
slow_ride() { "$C" set RELEASE_ID=r2 RECEIPT_TIME=7s; }     # 대여가 7초
lost_pods() {                                               # Service의 오타
  sed -i 's/selector: { app: api }/selector: { app: apl }/' "$D/base/api.yaml"
}
#endregion faults
try() { local name=$1 t0 t1 said by; users; sleep 3; $2; t0=$(date +%s); "$C" push "$name" && said="통과" || said="막음"; t1=$(date +%s)
  if [ $said = 막음 ]; then by=$(check_said smoke | grep -o '.*막음.*'); [ -n "$(k get job candidate -o jsonpath='{.status.failed}')" ] && by="후보 점검" || by="바꾼 뒤 점검"; else by="아무도"; fi
  { echo "[$name]"; check_said "$([ "$by" = "후보 점검" ] && echo candidate || echo smoke)" | grep 막음; } >> "$TMP/why"
  "$C" back > /dev/null || echo "되돌리기 실패"; local t2; t2=$(date +%s); sleep 3
  printf '%s\t%s, %s초\t%s초\t%s\n' "$name" "$by" $((t1 - t0)) $((t2 - t1)) "$(users_end)"; }
{ printf '올린 것\t막은 곳\t되돌리기\t지도 실패\t대여 실패\t못 쓴 시간\n'; try "지도를 끈 r2" map_off; try "대여가 7초인 r2" slow_ride; try "Service 이름표 오타" lost_pods; } | table
say; cat "$TMP/why"; head_ "설정 저장소에 남은 것"; "$C" git log --format='%h %s' | head -7

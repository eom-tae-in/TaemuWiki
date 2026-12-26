# 60장: 통합 프로젝트의 첫 단계. 컨테이너 없이 프로세스로 켜고, 같은 인수 시험을 돌리고, 전환 중인 요청이 어떻게 끝나는지 봐요
. "$(dirname "$0")/../common.sh"; H=$LAB/capstone/host; undo "$H down > /dev/null"; "$H" up; export LAB
E=http://127.0.0.1:19080; ps_() { ps -eo pid,args | grep "[m]oduta.jar" | wc -l; }
say "앱 프로세스 $(ps_)개, 앞문 하나, DB 하나"
head_ "같은 인수 시험"; $PY capstone/accept.py host base lost late reward books > "$TMP/a" 2>&1; tail -1 "$TMP/a"; grep '✕' "$TMP/a"
grep -E '이용자가 본 것|다시 누르니|자물쇠가 열린|지급 원장' "$TMP/a" | sort -u | sed 's/^ *✓* */  /'
head_ "전환하는 순간에 처리 중이던 요청"
#region switch
"$H" stop api-r1; sleep 3; RECEIPT_TIME=3s "$H" start api-r1; "$H" ready api-r1          # r1은 대여에 3초가 걸려요
curl -s -o /dev/null -w '전환 전에 보낸 대여: %{http_code}, %{time_total}초\n' -X POST \
  "$E/api/rides" -H 'Content-Type: application/json' -H 'Idempotency-Key: SW1' \
  -d '{"userId":"V9","region":"A","bikeId":"L77"}' > "$TMP/slow" &
sleep 1; "$H" front r2; sleep 0.3
echo "바꾼 직후의 지도: $(curl -s "$E/api/bikes/B17")"; wait $!; cat "$TMP/slow"
#endregion switch
say "저장된 대여: $("$H" sql "select count(*) from rides where idem_key = 'SW1'")건"

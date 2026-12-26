# 이 버전으로 지도를 보고, 점검용 지역 T의 자전거를 빌리고, 돌려줘요. 하나라도 틀리면 실패로 끝나요
#   check.sh 어디에 이름
at=$1 key=$2
say() { echo "$RELEASE_ID $1"; }
api() { wget -T "$1" -qO- --header 'Content-Type: application/json' --header "Idempotency-Key: $key" ${3:+--post-data "$3"} "$at$2" 2>&1; }
part() { sed -n "s/.*\"$1\":\"\([^\"]*\)\".*/\1/p"; }
ride='{"userId":"CHECK","region":"T","bikeId":"CHECK"}'
#region give
# 답이 늦었어도 대여는 저장됐을 수 있어요. 같은 열쇠로 물어 찾아서 돌려줘요
give_back() {
  id=$(api 20 /api/rides "$ride" | part id); [ -n "$id" ] || return
  for _ in $(seq 30); do
    [ "$(api 5 "/api/rides/$id" | part status)" = RIDING ] && break; sleep 1
  done
  ride_id="\"rideId\":\"$id\",\"region\":\"T\""
  api 20 /api/returns "{\"eventId\":\"$key\",$ride_id,\"spot\":\"S1\"}" > /dev/null
}
#endregion give
#region ask
map=$(api 2 /api/bikes/B17)
case $map in "$RELEASE_ID A:B17 "*) say "지도: 통과";; *) say "지도: 막음 (${map:-답이 없음})"; exit 1;; esac
# 처음 켜는 날에는 자물쇠를 열 일꾼이 아직 없어요. 빌려도 못 돌려주니 지도만 봐요
[ "$at" = http://api ] || wget -T 2 -qO- http://api/api/bikes/B17 > /dev/null 2>&1 ||
  { say "대여: 안 봄 (지금 도는 버전이 없어요)"; exit 0; }
got=$(api 2 /api/rides "$ride"); id=$(echo "$got" | part id)
if [ -n "$id" ]; then say "대여: 통과"; give_back; else say "대여: 막음 (2초 안에 $got)"; give_back; exit 1; fi
#endregion ask

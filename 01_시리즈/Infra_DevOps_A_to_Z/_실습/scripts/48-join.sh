# 48장: 이용자가 받은 요청 번호 하나로 추적을 열고, 대여 번호로 뒤에서 한 일까지 이어요
. "$(dirname "$0")/../common.sh"; . "$LAB/scripts/inside/observe.sh"; T="$PY $LAB/scripts/inside/tel.py"
for i in 1 2 3; do map_ > /dev/null; done      # 막 켠 자바는 첫 요청이 느려요
api /api/rides -H "Idempotency-Key: K-$$" -d '{"userId":"U1","region":"A","bikeId":"B18"}' > "$TMP/ride"; first=$RID; R=$(grep -oE 'R-[0-9a-f]+' "$TMP/ride" | head -1)
until_ok 60 "curl -s --noproxy '*' http://127.0.0.1:18090/api/rides/$R | grep -q RIDING"
api /api/returns -d "{\"eventId\":\"E-$$\",\"region\":\"A\",\"rideId\":\"$R\",\"spot\":\"S1\"}" > /dev/null; until_ok 60 "curl -s --noproxy '*' http://127.0.0.1:18090/api/rides/$R | grep -q RETURNED"
until_ok 60 "$T logs '{service_name=~\".+\"} |= \"ride=$R\"' | grep -q paid"; until_ok 60 "$T spans $first | grep -q api"
say "대여를 눌렀을 때 이용자가 받은 것: 202, 요청 번호 ${first:0:8}…, 대여 번호 $R"
head_ "그 요청 번호로 연 추적"; $T spans $first
head_ "대여 번호로 찾은 기록"; $T logs "{service_name=~\".+\"} |= \"ride=$R\""

# . ../12-03/bikes.sh   (12-01/lib.sh 다음에)
DC="docker compose -f compose.yaml -f ../12-03/bikes.yaml"
# api 메서드 경로 [JSON]: 요청을 보내고 상태 코드와 본문을 한 줄로 보여 줘요
api() { pc curl -s -X "$1" ${3:+-H 'Content-Type: application/json' -d "$3"} -w ' %{http_code}\n' "$U$2"; }

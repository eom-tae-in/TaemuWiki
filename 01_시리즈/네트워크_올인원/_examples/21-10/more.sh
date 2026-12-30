# 21-10에서 더 쓰는 짧은 이름들.  21-01/lib.sh 다음에 . ../21-10/more.sh
W="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"; . "$W/../21-08/more.sh"
db_on() { docker rm -f net2101-mysql >/dev/null 2>&1                                              # MySQL을 켜고 표 셋을 만들어요
  docker run -d --name net2101-mysql --network "container:$($DC ps -q srv-line)" -e MYSQL_ROOT_PASSWORD=lab -e MYSQL_DATABASE=shop mysql:8.4 >/dev/null
  until docker logs net2101-mysql 2>&1 | grep -q "port: 3306 "; do sleep 1; done; sql < "$W/../21-10/tables.sql"; }
# pay /payments 열쇠 금액 [curl 옵션]
pay() { local u=$1 k=$2 won=$3; shift 3; put POST "$u" "{\"order\":31,\"amount\":$won}" -H "Idempotency-Key: $k" "$@"; }
count() { get /count | head -1; }                                                                # 지금까지 나간 결제 수
clear_all() { get /count -X DELETE -o /dev/null >/dev/null; }                                    # 모두 지워요

# 32-08의 실습에서만 쓰는 이름들.  cd _examples/32-08 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../32-01/lib.sh"
again()  { export "$@"; dc up -d rental after; ready; load 20 5 > /dev/null; sleep 2; }       # again EVENTS=direct    설정을 바꿔 다시 켜고 데워요
# tally    결제된 대여, 아직 안 보낸 이벤트, 마일리지가 쌓인 대여를 견줘요. 셋이 맞으면 빠진 것도 겹친 것도 없어요
tally()  { sql "SELECT (SELECT count(*) FROM rentals WHERE state = 'PAID') AS '결제된 대여', (SELECT count(*) FROM outbox WHERE sent IS NULL) AS '안 보낸 이벤트', (SELECT round(sum(points) / 100) FROM mileage) AS '쌓인 마일리지'"; }
# broken    1초에 20명이 14초 동안 빌리고 반납해요. 2초에 Kafka를 끄고 10초에 다시 켜요
broken() { ( sleep 2; dc stop -t 1 kafka; sleep 6; dc start kafka ) & load 20 14 100; wait; }
resend() { sql "UPDATE outbox SET sent = NULL WHERE body LIKE '%paid%' ORDER BY id DESC LIMIT $1"; sleep 3; }      # resend 100    결제 이벤트 100개를 한 번 더 보내요
# late      반납을 적은 때부터 Kafka에 보낸 때까지
late()   { sql "SELECT count(*) AS n, round(avg(ms)) AS '평균 ms', round(max(ms)) AS '가장 늦은 ms' FROM (SELECT timestampdiff(MICROSECOND, r.ended, o.sent) / 1000 AS ms FROM outbox o JOIN rentals r ON r.id = json_value(o.body, '$.rental') WHERE json_value(o.body, '$.type') = 'returned' AND o.sent IS NOT NULL) t"; }
# pile 2000    보낼 것을 한꺼번에 쌓고, 다 나갈 때까지 걸린 시간을 재요
pile()   { sql "INSERT INTO outbox (topic, k, body) SELECT 'pile', concat('u', seq MOD 50), '{\"type\":\"test\",\"rental\":0,\"user\":\"x\"}' FROM seq_1_to_$1"
           sleep 1; while dc exec -T db mariadb -ubike -ppractice bike -N -e "SELECT count(*) FROM outbox WHERE sent IS NULL" | grep -qv '^0$'; do sleep 1; done
           sql "SELECT count(*) AS n, round(timestampdiff(MICROSECOND, min(sent), max(sent)) / 1000) AS '나른 ms' FROM outbox WHERE id > (SELECT max(id) - $1 FROM outbox)"; }
# events mina 5    한 손님의 마지막 이벤트 몇 개를 파티션과 함께
events() { dc exec -T kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic rental --from-beginning --timeout-ms 4000 --formatter-property print.partition=true --formatter-property print.key=true 2> /dev/null | grep "$1" | tail -n "$2"; }

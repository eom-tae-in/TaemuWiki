#: kafka-topics.sh --bootstrap-server $BS --create --topic lab06-move --replica-assignment 1:2 > /dev/null
#: kafka-producer-perf-test.sh --topic lab06-move --num-records 60000 --record-size 1000 --throughput -1 --bootstrap-server $BS > /dev/null 2>&1
# 옮길 곳을 적은 파일. 0번 파티션의 사본을 1번, 3번에 둬요
cat replicas/move.json
# 지금 자리를 함께 보여 줘요. 되돌릴 때 쓸 수 있게 따로 저장해요
kafka-reassign-partitions.sh --bootstrap-server $BS \
  --reassignment-json-file replicas/move.json \
  --execute --throttle 5000000 | fold -w 78
#: sleep 2
kafka-reassign-partitions.sh --bootstrap-server $BS \
  --reassignment-json-file replicas/move.json --verify
# 브로커에 걸린 속도 제한
kafka-configs.sh --bootstrap-server $BS --describe --broker 1 |
  grep -o 'follower.replication.throttled.rate=[0-9]*' | head -1
#: sleep 14
kafka-reassign-partitions.sh --bootstrap-server $BS \
  --reassignment-json-file replicas/move.json --verify

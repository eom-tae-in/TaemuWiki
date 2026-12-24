#: ./run ops.Mess > /dev/null 2>&1
# 1. 컨트롤러가 일하나요? 리더가 있고, 뒤처짐이 작아야 해요
kafka-metadata-quorum.sh --bootstrap-server $BS describe --status |
  grep -E 'LeaderId|MaxFollowerLag:'
# 2. 쓰기가 막힌 파티션이 있나요? 아무것도 안 나와야 정상이에요
kafka-topics.sh --bootstrap-server $BS --describe --unavailable-partitions
kafka-topics.sh --bootstrap-server $BS --describe --under-min-isr-partitions
# 3. 보상 그룹은 파티션마다 어디까지 했나요?
kafka-consumer-groups.sh --bootstrap-server $BS --describe \
  --group lab06-ops-rewards 2> /dev/null | awk 'NF {print $2, $3, $4, $5, $6}'
# 4. 그룹에 일하는 소비자가 있나요?
kafka-consumer-groups.sh --bootstrap-server $BS --describe --state \
  --group lab06-ops-rewards 2> /dev/null | awk 'NF {print $1, $(NF-1), $NF}'
# 5. 멈춘 자리의 한 건. 언제 적혔고, 누구의 것인가요?
kafka-console-consumer.sh --bootstrap-server $BS --topic lab06-ops-returns \
  --partition 1 --offset 7 --max-messages 1 --formatter-property print.key=true \
  --formatter-property print.offset=true --formatter-property print.timestamp=true \
  2> /dev/null
# 6. 격리 토픽에 몇 건이 있나요?
kafka-get-offsets.sh --bootstrap-server $BS --topic lab06-ops-returns-dlt
# 7. 안 끝난 트랜잭션이 있나요?
kafka-transactions.sh --bootstrap-server $BS list |
  awk 'NR == 1 || /Ongoing/ {print $1, $NF}'
# 8. 이 토픽에만 다르게 준 설정은 무엇인가요?
kafka-configs.sh --bootstrap-server $BS --describe --topic lab06-ops-returns |
  tr ' ' '\n' | grep '='

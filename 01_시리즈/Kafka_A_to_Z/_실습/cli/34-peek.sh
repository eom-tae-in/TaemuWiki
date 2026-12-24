#: kafka-topics.sh --bootstrap-server $BS --create --topic lab06-peek --partitions 1 --replication-factor 1 > /dev/null
#: printf '%s\n' 'A:R1|{"eventId":"E1","rideId":"R1"}' 'A:R2|{"eventId":"E2","ri' 'A:R3|{"eventId":"E3","rideId":"R3"}' | kafka-console-producer.sh --bootstrap-server $BS --topic lab06-peek --reader-property parse.key=true --reader-property 'key.separator=|'
#: kafka-consumer-groups.sh --bootstrap-server $BS --group reward-peek --topic lab06-peek --reset-offsets --to-offset 1 --execute > /dev/null
# 어디서 멈췄나: 현재 위치가 1에 붙어 있어요
kafka-consumer-groups.sh --bootstrap-server $BS \
  --group reward-peek --describe \
  2> /dev/null | awk 'NF {print $2, $3, $4, $5, $6}'
# 그 자리 한 건만, 바이트 그대로 봐요
kafka-console-consumer.sh --bootstrap-server $BS --topic lab06-peek \
  --partition 0 --offset 1 --max-messages 1 2> /dev/null | od -c
# 고칠 수 없다면 그 한 건만 건너뛰어요. 먼저 --dry-run
kafka-consumer-groups.sh --bootstrap-server $BS --group reward-peek \
  --topic lab06-peek --reset-offsets --shift-by 1 --dry-run |
  awk 'NF {print $2, $3, $4}'

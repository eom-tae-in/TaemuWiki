#: kafka-topics.sh --bootstrap-server $BS --create --topic lab06-reset --partitions 1 --replication-factor 1 > /dev/null
#: python3 -c "for i in range(6): print(f'A:R{i}|E{i},200')" | kafka-console-producer.sh --bootstrap-server $BS --topic lab06-reset --reader-property parse.key=true --reader-property 'key.separator=|'
#: kafka-console-consumer.sh --bootstrap-server $BS --topic lab06-reset --group reward --from-beginning --max-messages 6 > /dev/null 2>&1
# 보상 그룹의 지금 위치
kafka-consumer-groups.sh --bootstrap-server $BS --group reward --describe --offsets \
  2> /dev/null | awk 'NF {print $2, $3, $4, $5, $6}'
# 먼저 --dry-run으로 어떻게 될지만 봐요
kafka-consumer-groups.sh --bootstrap-server $BS --group reward \
  --topic lab06-reset --reset-offsets --to-offset 2 --dry-run |
  awk 'NF {print $2, $3, $4}'
# 마음에 들면 --execute
kafka-consumer-groups.sh --bootstrap-server $BS --group reward \
  --topic lab06-reset --reset-offsets --to-offset 2 --execute |
  awk 'NF {print $2, $3, $4}'
#: (kafka-console-consumer.sh --bootstrap-server $BS --topic lab06-reset --group reward > /dev/null 2>&1 & echo $! > /tmp/kf-reset.pid)
#: for i in $(seq 40); do kafka-consumer-groups.sh --bootstrap-server $BS --group reward --describe --state 2> /dev/null | grep -q Stable && break; sleep 0.2; done
# 소비자가 켜져 있으면 거절해요
kafka-consumer-groups.sh --bootstrap-server $BS --group reward \
  --topic lab06-reset --reset-offsets --to-offset 0 --execute 2>&1 | grep -v '^$' | cut -c1-84 | head -3
#: kill $(cat /tmp/kf-reset.pid); rm -f /tmp/kf-reset.pid

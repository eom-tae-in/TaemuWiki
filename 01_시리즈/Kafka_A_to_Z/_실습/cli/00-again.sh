kafka-topics.sh --bootstrap-server $BS --create --topic lab06-again --partitions 1 --replication-factor 1
# 한 번 보내고, 같은 자리를 두 번 읽어요
echo 'A:R1|E1,200' | kafka-console-producer.sh --bootstrap-server $BS \
  --topic lab06-again --reader-property parse.key=true \
  --reader-property 'key.separator=|'
kafka-console-consumer.sh --bootstrap-server $BS --topic lab06-again --partition 0 --offset 0 \
  --max-messages 1 --formatter-property print.offset=true 2> /dev/null
kafka-console-consumer.sh --bootstrap-server $BS --topic lab06-again --partition 0 --offset 0 \
  --max-messages 1 --formatter-property print.offset=true 2> /dev/null
kafka-get-offsets.sh --bootstrap-server $BS --topic lab06-again
# 이번에는 똑같은 내용을 한 번 더 보내요
echo 'A:R1|E1,200' | kafka-console-producer.sh --bootstrap-server $BS \
  --topic lab06-again --reader-property parse.key=true \
  --reader-property 'key.separator=|'
kafka-get-offsets.sh --bootstrap-server $BS --topic lab06-again

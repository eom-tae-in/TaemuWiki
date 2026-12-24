kafka-topics.sh --bootstrap-server $BS --create --topic lab06-fields --partitions 1 --replication-factor 1
printf 'correlation-id:demo-return-1\tA:R1|E1,200\n' |
  kafka-console-producer.sh --bootstrap-server $BS --topic lab06-fields \
    --reader-property parse.headers=true \
    --reader-property parse.key=true --reader-property 'key.separator=|'
kafka-console-consumer.sh --bootstrap-server $BS --topic lab06-fields --from-beginning --max-messages 1 \
  --formatter-property print.timestamp=true --formatter-property print.partition=true \
  --formatter-property print.offset=true --formatter-property print.headers=true \
  --formatter-property print.key=true 2> /dev/null

printf '%s\n' 'A:R1|E1,200' 'A:R1|E2,200' 'A:R1|E1,900' |
  kafka-console-producer.sh --bootstrap-server $BS --topic lab06-returns \
    --reader-property parse.key=true --reader-property 'key.separator=|' \
    --command-property acks=all

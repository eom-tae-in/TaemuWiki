kafka-console-consumer.sh --bootstrap-server $BS --topic lab06-returns \
  --partition 0 --offset earliest --max-messages 3 --timeout-ms 15000 \
  --formatter-property print.partition=true \
  --formatter-property print.offset=true \
  --formatter-property print.key=true

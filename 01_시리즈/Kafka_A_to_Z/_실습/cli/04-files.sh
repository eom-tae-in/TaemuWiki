kafka-topics.sh --bootstrap-server $BS --create --topic lab06-paper --partitions 1 --replication-factor 1
printf '%s\n' 'A:R1|E1,200' 'A:R1|E2,200' 'A:R1|E1,900' |
  kafka-console-producer.sh --bootstrap-server $BS --topic lab06-paper \
    --reader-property parse.key=true --reader-property 'key.separator=|'
(cd $RUN/data/lab06-paper-0 && ls -1 && wc -c 00000000000000000000.log)
kafka-dump-log.sh --print-data-log --files \
  $RUN/data/lab06-paper-0/00000000000000000000.log |
  grep '^|' | sed -E 's/CreateTime: [0-9]+ //; s/sequence.*\[\] //'

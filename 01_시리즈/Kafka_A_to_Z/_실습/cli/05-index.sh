kafka-topics.sh --bootstrap-server $BS --create --topic lab06-index --partitions 1 --replication-factor 1
kafka-producer-perf-test.sh --topic lab06-index --num-records 2000 --record-size 200 --throughput -1 \
    --bootstrap-server $BS --command-property batch.size=1000 | tail -1 | cut -d, -f1
(cd $RUN/data/lab06-index-0 && ls -l --block-size=1 *.log | awk '{print $5, $9}')
kafka-dump-log.sh --files $RUN/data/lab06-index-0/00000000000000000000.index | sed -n 2,5p
kafka-dump-log.sh --files $RUN/data/lab06-index-0/00000000000000000000.timeindex | sed -n 2,3p | sed 's/timestamp: [0-9]*/timestamp: …/'

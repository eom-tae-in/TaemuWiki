kafka-topics.sh --bootstrap-server $BS --create \
  --topic lab06-returns --partitions 1 --replication-factor 1
kafka-topics.sh --bootstrap-server $BS --describe --topic lab06-returns
kafka-get-offsets.sh --bootstrap-server $BS --topic lab06-returns --time earliest
kafka-get-offsets.sh --bootstrap-server $BS --topic lab06-returns --time latest

#: kafka-topics.sh --bootstrap-server $BS --create --topic lab06-marks --partitions 1 --replication-factor 1 > /dev/null
#: ./run ch22.Marks > /dev/null 2>&1
# 확정한 트랜잭션, 취소한 트랜잭션, 평범한 레코드가 남긴 것
kafka-dump-log.sh --print-data-log --files \
  $RUN/data/lab06-marks-0/00000000000000000000.log | python3 cli/short_dump.py
# 이 클러스터가 켠 트랜잭션 버전
kafka-features.sh --bootstrap-server $BS describe | grep -o 'transaction.version.*' | tr '\t' ' '

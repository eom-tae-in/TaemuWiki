"""파이썬 클라이언트(librdkafka)와 Java가 같은 키를 같은 파티션에 보내는지 봐요. pip install confluent-kafka==2.6.1 이 필요해요."""
import os, sys
from confluent_kafka import Producer, libversion
topic = sys.argv[1]
for name in ('consistent_random', 'murmur2_random'):
    p, where = Producer({'bootstrap.servers': os.environ['BS'], 'partitioner': name}), {}
    for key in ('A:B17', 'A:B18', 'A:B19', 'A:B20', 'B:B17'):
        p.produce(topic, key=key, value='E', on_delivery=lambda e, m: where.__setitem__(m.key().decode(), m.partition()))
    p.flush(20); print(f'librdkafka {libversion()[0]} {name}:', ', '.join(f'{k}→{where[k]}' for k in sorted(where)))

미완료 작업을 남기고 넘겨주기
실습 목적: 옛 주인의 늦은 쓰기가 어디까지 막히는지 가려요
관련 장과 파일: {{18}}, `ch18.LateOwner`, `ch18.Frozen`
환경: 파티션 하나, 소비자 둘, SQLite 원장, `max.poll.interval.ms=3000`
시작 상태와 바꾼 것: A가 0번을 받고 B의 지급이 끝날 때까지 멈춰요. 원장에 기본키가 있는 경우와 없는 경우를 견줘요
기대와 근거: B는 저장한 위치가 없어 0번부터. A의 커밋은 거절. DB 쓰기는 Kafka가 막지 못해요. [KafkaConsumer](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/KafkaConsumer.html)의 Detecting Consumer Failures
명령: `./record.sh 5`
관측값: 마지막 저장 위치 없음, B의 첫 입력 0번, A의 늦은 쓰기는 B보다 0.4초쯤 뒤. 막는 키가 없으면 지급 두 번 1,400점, 기본키가 있으면 한 번 1,200점. A의 커밋은 `CommitFailedException`
판정: **실행 통과**
한계와 남은 위험: 한 컴퓨터의 두 스레드예요. 프로세스를 얼린 경우(`java/Frozen`)도 결과가 같았어요. 외부 HTTP로 나간 늦은 요청은 다루지 않았어요

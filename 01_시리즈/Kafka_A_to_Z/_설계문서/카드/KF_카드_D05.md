옛 프로듀서 막기
실습 목적: 같은 트랜잭션 ID로 새 프로듀서가 켜지면 옛것이 못 나아감을 확인해요
관련 장과 파일: {{23}}, `ch23.Fenced`
환경: 새 토픽, 이 실험만 쓰는 트랜잭션 ID
시작 상태와 바꾼 것: 옛 프로듀서가 트랜잭션을 연 채로, 새 프로듀서가 같은 ID로 `initTransactions`를 불러요
기대와 근거: 옛것의 보내기와 확정이 거절돼요. 복구하지 말고 닫아요. [KafkaProducer](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/producer/KafkaProducer.html)
명령: `./record.sh 6`
관측값: `send`와 `commitTransaction`은 `InvalidProducerEpochException`, `abortTransaction`은 `ProducerFencedException`. 확정된 것은 새 프로듀서의 한 건. ID가 달라도 쫓겨난 소비자의 위치 등록은 `CommitFailedException`
판정: **실행 통과**
한계와 남은 위험: 예외 이름은 4.2.2의 것이에요. 옛 클라이언트에서는 다를 수 있어요

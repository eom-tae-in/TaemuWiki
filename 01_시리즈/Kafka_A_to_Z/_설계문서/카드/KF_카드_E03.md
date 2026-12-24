일을 넘기고 돌아온 리스너가 죽을 때
실습 목적: 업무가 끝나기 전에 저장된 위치 때문에 잃는 건수를 세요
관련 장과 파일: {{29}}, `ch29.HandOff`, `ch29.OutOfOrderAck`
환경: Boot 앱, 두 줄로 도는 스레드 풀, 한 건에 0.3초 걸리는 지급
시작 상태와 바꾼 것: 열 건을 넣고 네 건을 지급했을 때 프로세스를 끝낸 뒤 다시 켜요. 리스너가 바로 돌아오는 것과 Future를 돌려주는 것을 견줘요
기대와 근거: 바로 돌아오면 끝난 것으로 보고 위치를 저장해요. Future면 끝난 뒤에 저장해요. [Asynchronous @KafkaListener Return Types](https://docs.spring.io/spring-kafka/reference/kafka/receiving-messages/async-returns.html)
명령: `./record.sh 8`
관측값: 바로 돌아온 쪽은 죽을 때 저장된 위치 10, 지급 4건, 다시 켜도 여섯 건을 잃음. Future를 돌려준 쪽은 저장된 위치 4, 다시 켠 뒤 지급 10건, 잃은 것 0건
판정: **실행 통과**
한계와 남은 위험: Future 쪽도 죽는 순간에 따라 이미 지급한 것이 다시 올 수 있어요. 지급 원장의 고유 키가 함께 있어야 해요

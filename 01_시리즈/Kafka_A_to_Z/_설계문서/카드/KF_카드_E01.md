한 건 보내고, 받고, 저장된 위치까지 따로 확인하기
실습 목적: Boot 없이 `KafkaTemplate`과 리스너 컨테이너만으로 세 가지 성공을 나눠 확인해요
관련 장과 파일: {{28}}, `spring-probe/`의 `SpringProbe`, 그리고 같은 일을 하는 `ch28.ThreeWays`
환경: Boot BOM 4.1.3(Spring Kafka 4.1.3, `kafka-clients` 4.2.2), 새 토픽
시작 상태와 바꾼 것: 비어 있는 토픽에 `A:R1|E1,200` 한 건을 보내요
기대와 근거: 보낸 위치 0, 받은 내용이 같음, 그룹의 다음 위치 1. [Spring Kafka, Receiving Messages](https://docs.spring.io/spring-kafka/reference/kafka/receiving-messages.html)
명령: `./record.sh 8`
관측값: 두 실행 경로 모두 `sent=0 received=A:R1|E1,200 committed=1`. 위치는 소비자가 아니라 `Admin`으로 브로커에 다시 물었어요
판정: **실행 통과**
한계와 남은 위험: DB에는 아무것도 안 써요. "받고 위치를 저장했다"이지 "업무를 끝냈다"가 아니에요

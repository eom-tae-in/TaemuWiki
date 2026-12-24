classic 그룹에서 네 명이 세 명으로
실습 목적: 파티션보다 많은 소비자는 쉬고, 한 명이 나가면 이어받는 것을 Admin으로 확인해요
관련 장과 파일: {{15}}, {{14}}, `first/GroupProbe.java`, `ch15.Idle`, `ch14.Leaving`
환경: 파티션 3개, `group.protocol=classic`, 실행마다 새 그룹
시작 상태와 바꾼 것: 소비자 넷이 자리 잡은 뒤 하나를 정상 종료해요
기대와 근거: 넷일 때 `0, 1, 1, 1`, 셋일 때 `1, 1, 1`. 세 파티션의 주인이 겹치지 않아요. [KafkaConsumer 4.2](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/KafkaConsumer.html)의 Consumer Groups
명령: `./record.sh 4`
관측값: `classic four=[0, 1, 1, 1] three=[1, 1, 1]`. 구성원 수, 안정 상태, 겹치지 않음을 코드가 함께 확인
판정: **실행 통과**
한계와 남은 위험: 한 프로세스 안의 스레드예요. 갑자기 꺼질 때는 세션 시간(여기서 6초)만큼 비었어요(`java/Leaving`)

consumer 프로토콜로 되풀이
실습 목적: 결과의 숫자가 같아도 누가 나누고 어느 설정이 쓰이는지 다르다는 것을 확인해요
관련 장과 파일: {{14}}, {{15}}, `first/GroupProbe.java`, `ch14.WhoDecides`, `ch14.Moves`
환경: 파티션 3개와 6개, `group.protocol=consumer`
시작 상태와 바꾼 것: 앞의 시나리오({{C01}})와 같은 절차에서 프로토콜만 바꿔요
기대와 근거: 같은 할당 수. 나누기는 코디네이터가 하고 하트비트와 세션은 브로커 설정을 써요. [Consumer Rebalance Protocol 4.2](https://kafka.apache.org/42/operations/consumer-rebalance-protocol/)
명령: `./record.sh 4`
관측값: `consumer four=[0, 1, 1, 1] three=[1, 1, 1]`. 그룹 종류 `Consumer`, 나누는 방법 `uniform`(classic은 `range`). 브로커 세션 45,000ms, 하트비트 5,000ms. 소비자에 `session.timeout.ms` 등 셋을 적으면 시작 실패. 한 명이 더 올 때 놓은 파티션은 classic 6개, consumer 2개
판정: **실행 통과**
한계와 남은 위험: classic과 consumer가 섞인 채 옮기는 과정은 여기서 돌려 보지 않았어요. 문서의 절차예요

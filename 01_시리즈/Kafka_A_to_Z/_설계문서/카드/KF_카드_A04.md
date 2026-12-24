보상 그룹은 1건, 통계 그룹은 3건
실습 목적: 같은 파티션을 두 그룹이 각자의 진도로 읽는 것을, 소비자가 아닌 다른 연결로 확인해요
관련 장과 파일: {{04}}, `ch04.TwoGroups`, `ch04.SharedName`
환경: 파티션 1, 새 그룹 둘, `enable.auto.commit=false`, `auto.offset.reset=earliest`, `max.poll.records=1`
시작 상태와 바꾼 것: 기준 세 줄. 보상은 한 건, 통계는 세 건을 끝낼 때마다 `commitSync`로 저장해요. 견주는 실험에서는 두 서비스가 같은 `group.id`를 써요
기대와 근거: 저장한 위치는 1과 3. 레코드와 파일 크기는 그대로. [KafkaConsumer 4.2](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/KafkaConsumer.html)의 Offsets and Consumer Position
명령: `./record.sh 2`
관측값: Admin으로 물은 위치가 보상 `1`, 통계 `3`. 처음 0, 끝 3, 파일 크기 변화 없음. 이름이 같을 때는 여섯 건을 세 건씩 나눠 받음
판정: **실행 통과**
한계와 남은 위험: 한 프로세스 안의 소비자들이에요. 위치를 저장했다고 업무가 끝난 것은 아니에요({{B02}})

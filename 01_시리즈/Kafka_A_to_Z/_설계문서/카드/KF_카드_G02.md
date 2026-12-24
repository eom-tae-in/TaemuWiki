한 대만 내렸을 때 두 토픽의 결과가 갈리는 것 보기
실습 목적: 같은 `acks=all`에서 최소 ISR만 다른 두 토픽을 견주고, 리더를 기다리는 실패와 조건 미달을 나눠요
관련 장과 파일: {{42}}, {{41}}, `replicas/ReplicaProbe.java`, `ch42.OneDown`, `ch42.Grid`, `ch42.WithRetries`
환경: Kafka 4.2.2, 노드 세 대
시작 상태와 바꾼 것: 복제본 [1, 2, 3], 최소 ISR 2와 3. 1번 프로세스만 `KILL`로 죽이고 ISR이 2가 될 때까지 기다려요
기대와 근거: 최소 2는 성공, 최소 3은 `NotEnoughReplicasException`. [Kafka 4.2, 토픽 설정](https://kafka.apache.org/42/configuration/topic-configs/)의 `min.insync.replicas`
명령: `ONLY="first/ReplicaProbe java/OneDown java/Grid java/WithRetries" ./record.sh 11`
관측값: ISR 2에서 ha는 오프셋 1로 성공, strict는 거절. 새 리더가 정해지기 전에는 두 토픽 모두 `TimeoutException`. 재시도 기본 설정에서는 조건 미달도 `TimeoutException`으로 끝남
판정: **실행 통과**
한계와 남은 위험: 새 리더가 서기까지의 시간은 `broker.session.timeout.ms`(기본 9초)와 환경에 따라 달라요. 다음 리더의 번호는 정답으로 고정하지 않아요

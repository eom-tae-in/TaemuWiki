내렸던 한 대를 원래 데이터로 되살리고, 순서대로 재시작하기
실습 목적: ISR이 셋으로 돌아온 다음의 끝 위치와 값을 확인하고, 기다리는 재시작과 서두르는 재시작을 견줘요
관련 장과 파일: {{42}}, {{43}}, `replicas/ReplicaProbe.java`, `ch42.OneDown`, `ch42.Truncated`, `ch43.Rolling`
환경: Kafka 4.2.2, 노드 세 대
시작 상태와 바꾼 것: G02에서 죽인 1번을 같은 폴더로 다시 켜요. 이어서 세 대를 한 대씩 껐다 켜요
기대와 근거: 두 토픽 모두 ISR 3. 다시 보내기 직전의 끝 위치는 ha 2, strict 1. 지시서 10.1의 표
명령: `ONLY="first/ReplicaProbe java/OneDown java/Truncated java/Rolling" ./record.sh 11`
관측값: ISR 3으로 돌아온 뒤 ha는 오프셋 2, strict는 오프셋 1로 성공. 성공이라고 들은 것 가운데 빠진 것 없음. 기다린 재시작은 실패 0건, 서두른 재시작은 `TimeoutException`이 나옴
판정: **실행 통과**
한계와 남은 위험: 데이터가 작아 돌아오는 데 몇 초면 됐어요. 큰 데이터를 빠뜨린 브로커는 훨씬 오래 걸려요

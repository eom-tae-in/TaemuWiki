세 건 가운데 두 번째만 실패시키기
실습 목적: `ack-mode`마다 실패 때 어디부터 다시 오는지 재요
관련 장과 파일: {{29}}, `ch29.SecondFails`
환경: Boot 앱, 기본 오류 처리기, 지급 원장이 있는 PostgreSQL 17
시작 상태와 바꾼 것: `A:R1`, `A:R2`, `A:R3`을 넣고 R2에서 한 번은 예외를 던지고, 한 번은 프로세스를 끝내요
기대와 근거: 예외라면 오류 처리기가 앞의 위치를 저장하고 R2부터 다시 줘요. 죽으면 마지막에 저장한 위치부터예요. [Committing Offsets](https://docs.spring.io/spring-kafka/reference/kafka/receiving-messages/message-listener-container.html#committing-offsets)
명령: `./record.sh 8`
관측값: 예외는 RECORD와 BATCH 모두 R2부터. 죽음은 RECORD가 R2부터, BATCH가 R1부터(R1은 원장이 `REPLAY`로 거름). 네 경우 모두 지급 3건, 잔액 600점, 저장된 위치 3
판정: **실행 통과**
한계와 남은 위험: 원장의 고유 키가 없으면 BATCH에서 죽었을 때 R1이 두 번 지급돼요. 계속 실패하는 레코드는 {{32}}에서 다뤄요

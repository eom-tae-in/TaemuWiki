멱등 프로듀서로 같은 것을 두 번 send
실습 목적: 라이브러리의 재시도와 앱의 새 전송이 다르다는 것을 저장된 줄 수로 확인해요
관련 장과 파일: {{11}}, {{21}}, `ch11.RetryOrResend`, `lab.Proxy`
환경: 파티션 1, `enable.idempotence`를 끄고 켬, `linger.ms=0`. 프로그램과 브로커 사이의 중계기가 답을 끊어요
시작 상태와 바꾼 것: 빈 토픽. 첫 요청이 저장된 뒤 답만 끊고, 다시 보내는 쪽을 라이브러리와 앱으로 바꿔요
기대와 근거: 두 번 `send`하면 응답 두 개와 다른 오프셋. 라이브러리의 재시도는 한 줄. [KafkaProducer 4.2](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/producer/KafkaProducer.html)의 "avoid application level re-sends"
명령: `./record.sh 3`
관측값: 두 번 `send` → 오프셋 `0`과 `1`, 저장 2줄. 라이브러리의 재시도 → 멱등 켬 1줄(오프셋 0), 끔 2줄(오프셋 1). 답이 끊긴 뒤 앱이 다시 `send` → 멱등 켬인데도 2줄
판정: **실행 통과**
한계와 남은 위험: 브로커는 값과 `eventId`를 비교하지 않아요. 업무 중복은 받는 쪽의 수신 기록과 지급 키로 막아요({{B03}})

반납 저장 직후와 발행 직후에 멈추기
실습 목적: 편지함이 빠짐을 막고, 다시 보낸 사건은 ID로 걸러짐을 폴링과 실제 CDC에서 따로 확인해요
관련 장과 파일: {{24}}, {{26}}, `ch24.DualWrite`, `ch26.SentNotMarked`, `ch26.Cdc`, `connect/outbox-connector.json`
환경: PostgreSQL 17(논리 복제), Kafka Connect 4.2.2 일꾼 하나, Debezium PostgreSQL 커넥터 3.8.0.Final
시작 상태와 바꾼 것: 폴링은 브로커의 답을 받은 직후 세 번 죽여요. CDC는 20통을 보낸 뒤 일꾼을 `KILL`로 죽이고 5통을 더 넣은 다음 같은 설정으로 켜요
기대와 근거: 둘 다 빠짐 0, 중복 있음. [Debezium, PostgreSQL connector](https://debezium.io/documentation/reference/3.8/connectors/postgresql.html)의 "consumers should always anticipate some duplicate events"
명령: `./connect/setup.sh`(처음 한 번), `./record.sh 7`
관측값: 반납 저장 직후에 멈추면 편지함은 반납 1건과 사건 1건. 폴링은 토픽 23줄, 사건 20건, 지급 20건. CDC는 처음부터 다시 보내 토픽 45줄, 사건 25건, 지급 25건. 멈춘 동안 DB가 쥔 변경 기록 39MB
판정: **실행 통과**
한계와 남은 위험: CDC의 중복 수는 위치 저장 간격(기본 60초)과 죽은 때에 따라 달라요. 정확히 한 번 소스 설정은 {{39}}에서 봐요

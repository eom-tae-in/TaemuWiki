두 연결이 같은 지급을 동시에 하기
실습 목적: 고유 제약이 동시 처리를 줄 세우고, 지역과 금액이 다르면 다르게 판정함을 확인해요
관련 장과 파일: {{25}}, `ch25.TwoAtOnce`, `lab.Rewards`
환경: PostgreSQL 17, 서로 다른 연결 두 개, READ COMMITTED
시작 상태와 바꾼 것: 앞 연결이 지급을 넣고 0.3초 뒤에 커밋하거나 되돌리는 동안 뒤 연결이 처리해요. 300건을 두 서버가 문을 맞춰 동시에도 처리해요
기대와 근거: 뒤 연결은 앞의 결말을 기다려요. [PostgreSQL 17, INSERT](https://www.postgresql.org/docs/17/sql-insert.html)
명령: `./record.sh 7`
관측값: 커밋이면 SAME_GRANT, 되돌리면 APPLIED(둘 다 기다린 뒤), `B:R1`은 바로 APPLIED, 900점은 CONFLICT. 300건 동시 처리는 APPLIED 300, SAME_GRANT 300, 지급 300건, 원장과 잔액 모두 60,000점. 먼저 조회하고 넣는 코드는 지급 2건
판정: **실행 통과**
한계와 남은 위험: MySQL에서는 실행하지 않았어요. REPEATABLE READ에서는 40001이 나서 트랜잭션 전체를 다시 해야 해요(`ch25.AfterRefusal`)

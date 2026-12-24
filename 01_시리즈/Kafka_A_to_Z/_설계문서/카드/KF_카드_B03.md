지급하고 위치를 저장하기 전에 멈춘 뒤 다시 처리하기
실습 목적: 같은 사건, 같은 내용이면 두 번째는 REPLAY이고 첫 기록이 그대로임을 확인해요
관련 장과 파일: {{25}}, `ch25.Inbox`, `lab.Rewards`, {{00}}의 `first/LedgerProbe`
환경: PostgreSQL 17의 수신 기록과 지급 원장, 기준 세 건을 담은 새 토픽
시작 상태와 바꾼 것: E1의 지급을 커밋하고 위치를 저장하지 않은 채 소비자를 닫아요
기대와 근거: 저장한 위치가 없어 0번을 다시 읽고, 수신 기록의 기본키가 막아요
명령: `./record.sh 7`
관측값: `0번 E1,200 → APPLIED`, 저장한 위치 없음, 다시 `0번 E1,200 → REPLAY`. 잔액 1,200점. SQLite로 만든 `LedgerProbe`의 safe도 `[APPLIED, REPLAY, SAME_GRANT, CONFLICT]`
판정: **실행 통과**
한계와 남은 위험: 수신 기록을 보관 기간보다 일찍 지우면 REPLAY로 알아보지 못해요(`ch25.AfterCleanup`에서 지급 원장이 막는 것을 확인)

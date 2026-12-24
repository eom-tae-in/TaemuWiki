보내고 위치를 등록한 뒤 취소하기
실습 목적: 취소하면 결과와 위치가 함께 없던 일이 됨을 확인해요
관련 장과 파일: {{23}}, `first/TxProbe`
환경: 기준 세 건의 토픽 `lab06-returns`, 출력 토픽 `lab06-tx`, 그룹 `lab06-transform`
시작 상태와 바꾼 것: 0번을 읽고 결과를 보내 응답을 받은 뒤, 위치까지 등록하고 취소해요
기대와 근거: 그룹의 다음 위치 0. 첫 출력은 모두 읽기에만 보여요. [Design, Using Transactions](https://kafka.apache.org/42/design/design/)
명령: `./record.sh 6`
관측값: `abort groupNext=0`. 모두 읽기에는 `abort-E1,200`이 있고 확정된 것만 읽으면 없음. 취소 직후의 중간 모습은 `java/Waiting`에서 따로 봤어요(확정된 것만 읽기 `[P2]`)
판정: **실행 통과**
한계와 남은 위험: 소비자의 책갈피는 저절로 돌아가지 않아서 코드가 `seek`해요

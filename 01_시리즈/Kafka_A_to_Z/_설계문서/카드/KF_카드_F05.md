옛것과 새것의 네 조합
실습 목적: 작성자와 독자의 옛 판, 새 판 네 조합에서 읽히는 값과, 모양은 맞는데 뜻이 틀린 변경을 구분해요
관련 장과 파일: {{35}}, `ch35.FourCombos`, `ch35.Changes`, `ch35.DeployOrder`, `ch35.RegistryTalk`
환경: Jackson 3, Avro 1.12.2, Protobuf 4.37.1, Confluent Schema Registry 8.1.0
시작 상태와 바꾼 것: 2판에서 `memo`를 없애고 `station`을 더해요. 따로 일곱 가지 변경을 한 번에 하나씩 해요
기대와 근거: 기본값이 있는 칸은 양쪽으로 읽히고, 단위 변경은 모든 도구를 통과해요. [Avro, Schema Resolution](https://avro.apache.org/docs/1.12.0/specification/#schema-resolution)
명령: `./record.sh 9`
관측값: 네 조합 모두 읽힘. 1판을 2판이 읽으면 station은 JSON과 Avro에서 "모름", Protobuf에서 빈 글자. 단위 변경은 세 형식과 레지스트리의 네 규칙을 모두 통과했고, 40분 대여의 점수가 200점에서 0점이 됨. 한 번에 바꾸면 어느 쪽을 먼저 배포해도 5건 실패, 세 번에 나누면 0건
판정: **실행 통과**
한계와 남은 위험: 레지스트리의 규칙 이름과 기본값은 이 제품의 것이에요. 뜻이 바뀐 것은 이름과 리뷰로 막아요

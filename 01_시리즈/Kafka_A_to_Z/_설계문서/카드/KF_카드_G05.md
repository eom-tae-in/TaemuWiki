반납, 보상, 통계 서비스에 일에 필요한 권한만 주기
실습 목적: 허용한 토픽과 그룹만 쓸 수 있는지, 같은 토픽 안에서 지역(tenant)마다 읽기를 나눌 수 있는지 확인해요
관련 장과 파일: {{46}}, `secure/start.sh`, `secure/grant.sh`, `ch46.LeastPrivilege`, `ch46.SameTopic`, `ch46.CutOff`
환경: Kafka 4.2.2 브로커 한 대. 암호화(TLS), 로그인(SCRAM-SHA-512), 권한(StandardAuthorizer)을 켜요. 열쇠와 비밀번호는 켤 때 새로 만들고 끄면 지워요
시작 상태와 바꾼 것: 규칙이 하나도 없는 상태에서 앱마다 필요한 줄만 더해요. 지역 실험은 한 토픽, 지역마다 암호화, 지역마다 토픽의 세 방법을 견줘요
기대와 근거: 적어 준 것만 됨, 나머지는 권한 예외. 권한의 단위는 토픽, 그룹, 트랜잭션 이름, 클러스터이고 키는 없음. [Kafka 4.2, Authorization and ACLs](https://kafka.apache.org/42/security/authorization-and-acls/)
명령: `ONLY="java/LeastPrivilege java/SameTopic java/CutOff-off java/CutOff-on" ./record.sh 12`
관측값: 앱마다 해 본 13가지 가운데 기대와 다른 것 0건. 한 토픽에 함께 담으면 부산 앱이 서울 3건을 그대로 읽음. 지역마다 암호화하면 내용은 못 읽지만 키, 시각, 건수는 보임. 지역마다 토픽을 나누면 읽기 거절. 새어 나간 계정은 비밀번호를 바꿔도 옛 접속이 이어지고 권한을 빼면 0.2초 만에 막힘
판정: **실행 통과**
한계와 남은 위험: 직접 만든 인증 기관과 한 대짜리 브로커예요. 회사의 인증 기관, 비밀번호 보관소, 증명서 갱신은 해 보지 않았어요

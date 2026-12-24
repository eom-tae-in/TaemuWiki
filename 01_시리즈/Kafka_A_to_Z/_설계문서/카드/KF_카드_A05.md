저장한 위치와 새 그룹의 시작
실습 목적: 저장한 위치가 있으면 `auto.offset.reset`이 쓰이지 않음을 확인해요
관련 장과 파일: {{17}}, `ch17.Restart`
환경: 새 토픽, 파티션 하나, 기준 세 건
시작 상태와 바꾼 것: 보상 그룹은 위치 1을 저장하고 꺼졌어요. 같은 그룹과 새 그룹을 `earliest`, `latest`, `none`으로 켜요
기대와 근거: 저장한 위치가 있으면 1, 새 그룹은 0 또는 끝 3. [Consumer Configs](https://kafka.apache.org/42/configuration/consumer-configs/)의 `auto.offset.reset`
명령: `./record.sh 5`
관측값: 보상 그룹은 `earliest`와 `latest` 모두 1번부터. 새 그룹은 `earliest`면 0번, `latest`면 3번부터라 받은 것 없음. 할당과 위치를 확인한 뒤 새로 보낸 3번을 받음. `none`은 `NoOffsetForPartitionException`
판정: **실행 통과**
한계와 남은 위험: `assign`으로 되풀이했어요. 그룹 재할당과 섞인 경우는 {{18}}에서 따로 봐요

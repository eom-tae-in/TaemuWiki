못 잰 것과 0을 가르기
관련 장과 조건: {{33}}. 요청이 없는 컨테이너, 이름이 틀린 HPA, 멈춘 metrics-server
주장: `<unknown>`은 0%가 아니라 셈을 못 했다는 뜻이고, 이때 개수는 안 바뀌어요
환경: Kubernetes 1.35.0(kind, 노드 셋), metrics-server 0.8.0
시작 상태와 바꾼 것: 쉬는 앱, 요청을 안 적은 앱, 없는 대상을 가리킨 HPA를 견주고 지표의 길을 끊어요
재현과 정리: `bash scripts/33-metrics.sh`. 끊은 길은 끝나면 되돌려요
기대와 근거: 0%와 `<unknown>`이 갈리고 상태에 까닭이 적혀야 해요
관측값: 쉬는 앱 0%/65%, 나머지 셋은 `<unknown>`. 까닭은 `missing request for cpu`, `"nobody" not found`, `unable to get metrics`
판정: **실행 통과**
실패하면 볼 곳: `kubectl describe hpa`의 `ScalingActive`와 `AbleToScale`
한계와 남은 위험: 일부 Pod의 지표만 없는 경우는 문서로만 봤어요

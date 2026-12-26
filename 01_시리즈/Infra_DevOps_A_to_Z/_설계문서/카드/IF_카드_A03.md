같은 JAR에서 설정만 바꾸기
관련 장과 조건: {{00}}, {{10}}. JAR는 다시 만들지 않아요
주장: 같은 파일이 설정에 따라 200도 503도 답해요
환경: 자바 21.0.13, 스프링 부트 4.1.3
시작 상태와 바꾼 것: `MAP_ENABLED`만 안 줌, `false`, 이름의 오타, 값의 오타로 바꿨어요
재현과 정리: `./record.sh 3`의 `scripts/10-config`. 앱은 물어본 뒤 바로 꺼요
기대와 근거: 앱은 `${MAP_ENABLED:true}`로 읽으니 이름이 틀리면 기본값 `true`가 쓰여요
관측값: `false`면 `r1 MAP_UNAVAILABLE`, `MAP_ENABLE=false`면 `r1 A:B17 AVAILABLE v7`, `flase`면 켜지지 않음. 생존과 준비는 {{A02}}에서 둘 다 200이었어요
판정: **실행 통과**
실패하면 볼 곳: 실행 폴더에 남은 `application.properties`나 `config/`
한계와 남은 위험: 기본값이 있는 설정은 이름을 틀려도 조용해요. 배포 뒤 답을 불러 확인해야 해요

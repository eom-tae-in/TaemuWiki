Dockerfile과 Compose의 마지막 모양 검사하기
관련 장과 조건: {{13}}, {{15}}. 컨테이너를 켜지 않는 검사예요
주장: 어떤 파일이 이미지에 들어가고 어떤 값이 켤 때 바뀌는지를 켜기 전에 가를 수 있어요
환경: hadolint 2.14.0, Docker Compose, BuildKit
시작 상태와 바꾼 것: 지시서의 Dockerfile과 이 책의 Dockerfile 셋, 일부러 틀린 것 하나. `.dockerignore`를 뺀 폴더와 넣은 폴더
재현과 정리: `bash scripts/13-lint.sh`, `bash scripts/13-context.sh`, `bash scripts/15-data.sh`. 만든 이미지는 끝나면 지워져요
기대와 근거: 틀린 Dockerfile에만 경고가 나오고, `.dockerignore`가 있으면 JAR 하나만 들어가야 해요. 꼭 있어야 할 값이 빠지면 Compose가 켜지 않아야 해요
관측값: 책의 Dockerfile은 경고 0건이었어요. 보낸 크기는 87.54MB에서 24.53MB로 줄고 `.env`가 빠졌어요. 값이 빠진 Compose는 멈췄어요
판정: **실행 통과**
실패하면 볼 곳: `docker compose config`가 채워진 값을 보여 줘요
한계와 남은 위험: hadolint는 적는 방법을 봐요. 이미지가 켜지는지, 꾸러미에 취약점이 있는지는 몰라요

빌드 도구와 자바를 확인하고 깨끗하게 빌드하기
관련 장과 조건: {{08}}, {{09}}. 새로 받은 폴더에서 `clean verify`를 돌려요
주장: 시험 두 개가 통과하고 실행 JAR와 그 해시가 남아요
환경: 자바 21.0.13, Maven 3.9.11, 리눅스 x86_64
시작 상태와 바꾼 것: 기준 소스를 커밋 하나로 만들고 새 폴더에 복제했어요
재현과 정리: `./record.sh 3`의 `scripts/08-build`. 임시 폴더는 끝날 때 지워져요
기대와 근거: 지시서의 기준은 `Tests run: 2, Failures: 0`이에요
관측값: `Tests run: 2, Failures: 0, Errors: 0, Skipped: 0`. 실행 JAR 약 23.4MB, 다시 싸기 전의 JAR 4KB
판정: **실행 통과**
실패하면 볼 곳: `mvn -version`의 `Java version` 줄. `java -version`과 다를 수 있어요
한계와 남은 위험: 한 대의 컴퓨터에서 확인했어요. 윈도우와 Mac에서는 돌려 보지 못했어요

빈 폴더에서 처음 준비하기
관련 장과 조건: {{20}}. 계정과 바깥 공급자가 필요 없어요
주장: `terraform_data`는 Terraform에 들어 있어 아무것도 내려받지 않고 연습할 수 있어요
환경: Terraform 1.13.5, 바깥 공급자 없음
시작 상태와 바꾼 것: `main.tf` 하나만 있는 새 폴더. 상태 파일이 없음을 먼저 확인해요
재현과 정리: `bash scripts/20-first.sh`. 임시 폴더는 끝나면 지워져요
기대와 근거: `fmt -check`가 0, `validate`가 성공, 공급자는 `terraform.io/builtin/terraform` 하나여야 해요
관측값: 셋 다 기대와 같았어요. 바깥에서 받은 공급자가 없어 잠금 파일도 생기지 않았어요
판정: **실행 통과**
실패하면 볼 곳: `terraform providers`로 무엇을 쓰는지 봐요
한계와 남은 위험: AWS 공급자는 따로 받아야 해요. `-backend=false`는 원격 상태를 쓰지 않는 이 예제에만 맞아요

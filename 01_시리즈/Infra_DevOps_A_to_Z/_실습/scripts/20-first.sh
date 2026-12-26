# 20장: 계정 없이 하는 첫 Terraform. 지시서의 tf-sample을 새 폴더에서 처음부터 (D01, D02)
. "$(dirname "$0")/../common.sh"; unset TF_CLI_CONFIG_FILE; export CHECKPOINT_DISABLE=1; cp "$LAB08/tf-sample/main.tf" "$TMP"; cd "$TMP"
say "terraform version: $(terraform version | head -1)"; say "시작할 때의 파일: $(ls -A)"
terraform fmt -check && say "fmt -check: 종료 $?"
terraform init -backend=false -input=false -no-color > init.log; say "init: $(grep -E 'terraform.io/builtin|successfully' init.log | head -2 | sed 's/^- //' | paste -sd' ')"
say "쓰는 공급자: $(terraform providers -no-color | grep -oE 'provider\[[^]]+\]')"
say "validate: $(tfq validate 2>&1 | head -1)"
head_ "계획"; tfq plan -out=local.plan | sed -n '/will be created/,/Plan:/p' | sed '/^$/d'
head_ "적용"; tfq apply local.plan | grep -E 'Creation complete|Apply complete' | sed 's/ \[id=.*//'
say "output pool_ceiling: $(terraform output -raw pool_ceiling)"; say "state list: $(terraform state list)"; say "끝난 뒤의 파일: $(ls -A | grep -v log | paste -sd' ')"

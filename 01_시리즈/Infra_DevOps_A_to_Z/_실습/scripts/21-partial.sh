# 21장: 적용하다가 중간에 실패하면 Terraform이 되돌려 줄까요
. "$(dirname "$0")/../common.sh"; unset TF_CLI_CONFIG_FILE; export CHECKPOINT_DISABLE=1; cp "$LAB/infra/state/steps.tf" "$TMP"; cd "$TMP"; terraform init -input=false > /dev/null
look() { say "  진짜로 만든 것: $(paste -sd' ' made.txt)"; say "  상태에 적힌 것: $($PY -c "
import json; print(', '.join(r['name']+('(더럽혀짐)' if r['instances'][0].get('status')=='tainted' else '') for r in json.load(open('terraform.tfstate'))['resources']))")"; }
head_ "세 걸음 가운데 둘째가 실패하게 하고 apply"; terraform apply -no-color -auto-approve > a.log 2>&1; say "종료 코드: $?"; grep -E '^│ Error|exit status' a.log | sed 's/^│ */  /'; look
head_ "원인을 고치고 다시 plan"; terraform plan -no-color -input=false -var broken=false | grep -E 'will be|must be|is tainted|^Plan' | sed 's/^ */  /'
head_ "다시 apply"; terraform apply -no-color -auto-approve -var broken=false | grep '^Apply complete'; look

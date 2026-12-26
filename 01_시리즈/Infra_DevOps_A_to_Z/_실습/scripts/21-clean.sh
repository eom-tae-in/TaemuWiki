# 21장: 이 예제가 만든 것만 지워요. 계획에 다른 자원이 보이면 멈춰요 (D06)
. "$(dirname "$0")/../common.sh"; unset TF_CLI_CONFIG_FILE; export CHECKPOINT_DISABLE=1; cp "$LAB08/tf-sample/main.tf" "$TMP"; cd "$TMP"; terraform init -input=false > /dev/null; terraform apply -auto-approve > /dev/null
say "지우기 전: $(terraform state list | paste -sd' ')"
#region clean
terraform plan -destroy -input=false -out=clean.plan > /dev/null
others=$(terraform show -json clean.plan | $PY -c "
import json, sys
for r in json.load(sys.stdin)['resource_changes']:
    if r['address'] != 'terraform_data.capacity': print(r['address'])")
# 모르는 것이 보이면 멈춰요
[ -z "$others" ] || { echo "다른 자원이 있어요: $others"; exit 1; }
terraform apply -input=false -no-color clean.plan | grep 'Apply complete'
#endregion clean
say "지운 뒤 남은 자원: $(terraform state list | wc -l)개"; say "지운 뒤의 파일: $(ls | paste -sd' ')"

# 22장: sensitive로 표시한 비밀번호가 상태와 계획 파일에 남는지 봐요. 값은 모두 실습용이에요
. "$(dirname "$0")/../common.sh"; tf_env; fake_aws if-22c-$$; mkdir "$TMP/tf"; cd "$TMP/tf"; { sed -n '/#region head/,/#endregion head/p' "$LAB/infra/small/main.tf"; cat "$LAB/infra/state/secret.tf"; } > main.tf
terraform init -input=false > init.log 2>&1; export TF_VAR_seen=lab-only-pw-1 TF_VAR_half=lab-only-pw-2 TF_VAR_once=lab-only-pw-3
terraform plan -no-color -input=false -out=s.plan > a.log || cat a.log; terraform apply -no-color s.plan >> a.log || tail -5 a.log
terraform show -json s.plan > plan.json
has() { grep -q "$1" "$2" && echo "남아요" || echo "없어요"; }
#region look
{ printf '넘긴 방법\t화면\t저장한 계획\t상태 파일\tAWS에 들어간 값\n'
  while read -r pw name how; do
    printf '%s\t%s\t%s\t%s\t%s\n' "$how" "$(has $pw a.log)" "$(has $pw plan.json)" "$(has $pw terraform.tfstate)" \
      "$(awsc ssm get-parameter --name /lab/$name --with-decryption --query Parameter.Value --output text)"
  done; } <<'L' | table
lab-only-pw-1 plain value, sensitive 변수
lab-only-pw-2 half value_wo, sensitive 변수
lab-only-pw-3 writeonly value_wo, ephemeral 변수
L
#endregion look

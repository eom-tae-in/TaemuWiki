# 21장: 계획의 종료 코드, 거절되는 계획, 낡은 계획 (D02~D05)
. "$(dirname "$0")/../common.sh"; unset TF_CLI_CONFIG_FILE; export CHECKPOINT_DISABLE=1; cp "$LAB08/tf-sample/main.tf" "$TMP"; cd "$TMP"; terraform init -input=false > /dev/null
code() { local n=$1; shift; terraform plan -input=false -no-color -detailed-exitcode "$@" > p.log 2>&1; printf '%s\t%s\t%s\n' "$n" $? "$(grep -E '^(Plan:|No changes)|Error: Resource pre|DB budget' p.log | sed 's/^│ //; s/Your infra.*//' | paste -sd' ')"; }
{ printf '한 일\t종료 코드\t마지막 말\n'; code "처음. 아직 아무것도 없음"; terraform apply -auto-approve > /dev/null; code "적용한 뒤 그대로 (D03)"; code "평시 9개로 바꿈" -var steady=9; code "평시 11개로 바꿈 (D04)" -var steady=11; code "틀린 값 1.5개" -var steady=1.5; } | table
grep -E 'must be' p.log | sed 's/^│ */  /'
head_ "종료 중인 Pod가 3개라면 (D05)"
#region over
echo 'locals { terminating = 3 }' > more_override.tf          # 다른 값은 그대로 두고 이것만 덮어써요
for n in 10 9 8; do terraform plan -input=false -var steady=$n > /dev/null 2>&1 && r=통과 || r=거절
  echo "  평시 $n개: ($n + 1 + 3) × 12 = $((($n + 4) * 12)) → $r"; done
#endregion over
rm more_override.tf
head_ "저장해 둔 계획이 낡으면"
#region stale
# 내가 계획을 저장해요
terraform plan -input=false -var steady=9 -out=mine.plan > /dev/null
# 그사이 동료가 바꿔요
terraform apply -input=false -auto-approve -var steady=8 > /dev/null
# 저장해 둔 계획을 적용해요
terraform apply -input=false -no-color mine.plan 2>&1 |
  grep -E 'Error|stale|applied' | sed 's/^│ */  /'
#endregion stale
say "  지금 값: $(terraform output -raw pool_ceiling)"

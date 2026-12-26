# 21장: plan과 apply 사이에 콘솔에서 바꾸면. 저장한 계획은 상태가 바뀐 것만 알아채요. 가짜 AWS예요
. "$(dirname "$0")/../common.sh"; tf_env; fake_aws if-21-$$; mkdir "$TMP/tf"; cp "$LAB/infra/small/main.tf" "$TMP/tf"; cd "$TMP/tf"; terraform init -input=false > init.log 2>&1; terraform apply -auto-approve > /dev/null
id=$(awsc ec2 describe-vpcs --filters Name=isDefault,Values=false --query 'Vpcs[0].VpcId' --output text); name() { awsc ec2 describe-vpcs --vpc-ids "$id" --query 'Vpcs[0].Tags[0].Value' --output text; }
{ printf '때\tVPC의 이름표\n'; printf '처음\t%s\n' "$(name)"
#region between
# 이름표만 바꾸는 계획을 저장해요
terraform plan -input=false -var name=moduta-new -out=mine.plan > /dev/null
# 그사이 누가 콘솔에서 바꿔요
awsc ec2 create-tags --resources "$id" --tags Key=Name,Value=do-not-touch
printf 'plan을 저장한 뒤 콘솔에서 바꿈\t%s\n' "$(name)"
# 승인받은 계획을 적용해요
terraform apply -input=false -no-color mine.plan > a.log 2>&1; c=$?
#endregion between
echo "$c" > code; printf '저장한 계획을 적용\t%s\n' "$(name)"; } | table
say; say "적용의 종료 코드: $(cat code), $(grep '^Apply complete' a.log)"; say "화면에서 do-not-touch가 나온 줄: $(grep -c do-not-touch a.log)개"

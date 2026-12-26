# 22장: 두 사람이 같은 상태를 만지면. 상태를 가짜 S3에 두고 잠금을 켠 채 동시에 apply해요
. "$(dirname "$0")/../common.sh"; tf_env "$TMP/a/.terraform"; unset TF_CLI_CONFIG_FILE; fake_aws if-22-$$
export AWS_S3_USE_PATH_STYLE=true; awsc s3api create-bucket --bucket moduta-tfstate --create-bucket-configuration LocationConstraint=ap-northeast-2 > /dev/null
awsc s3api put-bucket-versioning --bucket moduta-tfstate --versioning-configuration Status=Enabled
ls_() { awsc s3api list-objects-v2 --bucket moduta-tfstate --query 'Contents[].Key' --output text | tr '\t' '\n' | sed 's/^/  /'; }
FAKE="-backend-config=use_path_style=true -backend-config=skip_credentials_validation=true -backend-config=skip_requesting_account_id=true -backend-config=skip_metadata_api_check=true"
for who in a b; do mkdir -p "$TMP/$who"; cp "$LAB/infra/state/main.tf" "$TMP/$who"; (cd "$TMP/$who"; TF_DATA_DIR=.terraform terraform init -input=false $FAKE > init.log 2>&1 || cat init.log); done
export TF_DATA_DIR=.terraform
head_ "동료가 apply하는 동안 내가 plan하면"
#region both
(cd "$TMP/a"                                       # 동료의 폴더
 terraform apply -no-color -auto-approve -var owner=mate -var slow=6 > a.log 2>&1) &
until_ok 40 'ls_ | grep -q tflock'; say "버킷 안:"; ls_
(cd "$TMP/b"                                       # 내 폴더
 terraform plan -no-color -input=false -var owner=me > b.log 2>&1)
say "내 종료 코드: $?"
#endregion both
grep -E 'Error:|Path:|Operation:|Created:' "$TMP/b/b.log" | sed 's/^│ */  /'; wait
say "동료: $(grep -oE 'Apply complete.*' "$TMP/a/a.log")"; say "버킷 안:"; ls_
head_ "기다리게 하면"
(cd "$TMP/a"; terraform apply -no-color -auto-approve -var owner=third -var slow=4 > a.log 2>&1) &
until_ok 40 'ls_ | grep -q tflock'
(cd "$TMP/b"; terraform plan -no-color -input=false -lock-timeout=60s -var owner=me > b.log 2>&1; say "종료 코드 $?: $(grep -E '^Plan:' b.log)"); wait
head_ "apply가 강제로 죽으면 잠금이 남아요"
(cd "$TMP/a"; exec setsid terraform apply -no-color -auto-approve -var owner=crash -var slow=60 > a.log 2>&1) & disown
until_ok 40 'ls_ | grep -q tflock'; until_ok 40 "grep -q Provisioning $TMP/a/a.log"; pkill -9 -f 'terraform apply .*owner=crash' ; sleep 1; say "버킷 안:"; ls_
(cd "$TMP/b"; terraform plan -no-color -input=false -var owner=me > b.log 2>&1; say "내 종료 코드: $?")
#region unlock
# 오류에 적힌 잠금 번호로 풀어요
id=$(grep -oE 'ID: +[0-9a-f-]{36}' "$TMP/b/b.log" | grep -oE '[0-9a-f-]{36}')
cd "$TMP/b"
terraform force-unlock -force "$id" 2>&1 | grep -oE 'successfully unlocked' | head -1
terraform plan -no-color -input=false -var owner=me | grep -E '^Plan:|tainted|must be'
#endregion unlock
say "상태의 옛 판: $(awsc s3api list-object-versions --bucket moduta-tfstate --prefix dev/network/terraform.tfstate --query 'length(Versions[?Key==`dev/network/terraform.tfstate`])')개"

# 22장: 환경마다 상태를 나누면 실수가 어디까지 번질까요. 같은 부품, 다른 폴더, 다른 상태예요. 가짜 AWS예요
. "$(dirname "$0")/../common.sh"; tf_env; unset TF_DATA_DIR; fake_aws if-22d-$$; cp -r "$LAB/infra/envs" "$TMP"; cd "$TMP/envs"
awsc s3api create-bucket --bucket moduta-tfstate --create-bucket-configuration LocationConstraint=ap-northeast-2 > /dev/null
FAKE="-backend-config=use_path_style=true -backend-config=skip_credentials_validation=true -backend-config=skip_requesting_account_id=true -backend-config=skip_metadata_api_check=true"
for e in dev prod; do (cd $e; terraform init -input=false $FAKE > init.log 2>&1 || tail -5 init.log; terraform apply -no-color -auto-approve > a.log; say "$e: $(grep '^Apply complete' a.log)"); done
say "상태의 자리: $(awsc s3api list-objects-v2 --bucket moduta-tfstate --query 'Contents[].Key' --output text | tr '\t' ' ')"
left() { awsc ec2 describe-vpcs --filters "Name=tag:Env,Values=$1" --query 'length(Vpcs)'; }
say; { printf '때\tdev의 VPC\tprod의 VPC\n'; printf '처음\t%s\t%s\n' "$(left dev)" "$(left prod)"
#region mistake
(cd dev; terraform destroy -no-color -auto-approve > d.log)      # 폴더를 착각해 다 지웠어요
#endregion mistake
printf 'dev 폴더에서 destroy\t%s\t%s\n' "$(left dev)" "$(left prod)"; } | table
say "dev: $(grep '^Destroy complete' dev/d.log)"

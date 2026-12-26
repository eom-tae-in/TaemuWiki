# 20장: 환경이 통째로 사라지면 코드로 다시 만들 수 있을까요. 가짜 AWS를 비우고 5부의 구성을 다시 적용해요
. "$(dirname "$0")/../common.sh"; tf_env; fake_aws if-20b-$$; mkdir "$TMP/tf"; cp "$LAB"/infra/aws/*.tf "$TMP/tf"; rm "$TMP/tf/photos.tf"; cd "$TMP/tf"
terraform init -input=false > init.log 2>&1 || tail init.log
make() { local t=$(date +%s); terraform apply -input=false -no-color -auto-approve > apply.log 2>&1; say "$(grep '^Apply complete' apply.log) ($(( $(date +%s) - t ))초)"; }
n() { awsc "$@" --output text; }
look() { printf '%s\t%s개\t%s개\t%s개\t%s개\n' "$1" "$(terraform state list | grep -vc '^data\.')" "$(n s3api list-objects-v2 --bucket hand-made-photos --query 'length(Contents[])' 2>/dev/null || echo 0)" "$(n rds describe-db-snapshots --query 'length(DBSnapshots[?SnapshotType==`manual`])')" "$(n ec2 describe-security-group-rules --query 'length(SecurityGroupRules[?Description==`added-by-hand`])')"; }
make; vpc=$(terraform output -raw vpc_id 2>/dev/null); say "VPC 번호: $(n ec2 describe-vpcs --filters Name=isDefault,Values=false --query 'Vpcs[0].VpcId')"
#region by-hand
awsc s3api create-bucket --bucket hand-made-photos --create-bucket-configuration LocationConstraint=ap-northeast-2 > /dev/null
awsc s3api put-object --bucket hand-made-photos --key B17.jpg > /dev/null                     # 자료 하나
db=$(n rds describe-db-instances --query 'DBInstances[0].DBInstanceIdentifier')
awsc rds create-db-snapshot --db-instance-identifier "$db" --db-snapshot-identifier before-lost > /dev/null
sg=$(n ec2 describe-security-groups --filters 'Name=group-name,Values=*db*' --query 'SecurityGroups[0].GroupId')
awsc ec2 authorize-security-group-ingress --group-id "$sg" --ip-permissions \
  'IpProtocol=tcp,FromPort=5432,ToPort=5432,IpRanges=[{CidrIp=10.20.9.9/32,Description=added-by-hand}]' > /dev/null
#endregion by-hand
a=$(look "사라지기 전")
curl -sf -X POST "$AWS_ENDPOINT_URL/moto-api/reset" > /dev/null; say "환경이 통째로 사라졌어요"
terraform plan -input=false -no-color > plan.log 2>&1; say "계획: $(grep '^Plan:' plan.log)"
make; say "VPC 번호: $(n ec2 describe-vpcs --filters Name=isDefault,Values=false --query 'Vpcs[0].VpcId')"; b=$(look "다시 만든 뒤")
say; { printf '때\t코드에 적은 자원\t손으로 만든 버킷의 사진\t손으로 뜬 DB 스냅샷\t손으로 넣은 보안 그룹 규칙\n'; echo "$a"; echo "$b"; } | table

# 20장: 같은 일을 두 번 시키면. 명령을 적은 대본과 원하는 모습을 적은 코드를 가짜 AWS에서 견줘요
. "$(dirname "$0")/../common.sh"; tf_env; fake_aws if-20-$$; mkdir "$TMP/tf"; cp "$LAB/infra/small/main.tf" "$TMP/tf"; cd "$TMP/tf"
count() { awsc ec2 describe-vpcs --filters "Name=tag:Name,Values=$1" --query 'length(Vpcs)'; }
#region script
by_hand() {
  awsc ec2 create-vpc --cidr-block 10.30.0.0/16 \
    --tag-specifications 'ResourceType=vpc,Tags=[{Key=Name,Value=by-hand}]' \
    > /dev/null
}
#endregion script
by_hand; one=$(count by-hand); by_hand; two=$(count by-hand)
terraform init -input=false > init.log 2>&1
#region code
terraform apply -no-color -auto-approve -var name=by-code > first.log; a=$(count by-code)
terraform apply -no-color -auto-approve -var name=by-code > second.log; b=$(count by-code)
#endregion code
{ printf '방법\t한 번 돌린 뒤 VPC\t두 번 돌린 뒤 VPC\n'; printf '명령을 적은 대본\t%s개\t%s개\n' "$one" "$two"; printf '모습을 적은 코드\t%s개\t%s개\n' "$a" "$b"; } | table
say; say "두 번째 apply가 한 말:"; grep -E '^(No changes|Apply complete)' second.log | sed 's/^/  /'
head_ "코드가 알아낸 순서"; grep -E "^[a-z_.]+: (Reading|Creating|Creation|Read c)" first.log | sed "s/^/  /; s/ \[id=.*//"

# 22장: 손으로 만든 자원을 들여오고, 코드의 이름을 바꾸고, 콘솔에서 바꾼 것을 찾아요
. "$(dirname "$0")/../common.sh"; tf_env; fake_aws if-22b-$$; mkdir "$TMP/tf"; cp "$LAB/infra/small/main.tf" "$TMP/tf"; cd "$TMP/tf"; terraform init -input=false > init.log 2>&1
sum_() { grep -E '^(Plan:|No changes|Apply complete)|will be (created|destroyed|updated|imported)|has moved|must be replaced|has changed' "$@" | sed 's/Your infra.*//; s/^/  /'; }
head_ "1. 콘솔에서 손으로 만든 VPC가 있어요"
id=$(awsc ec2 create-vpc --cidr-block 10.30.0.0/16 --query Vpc.VpcId --output text)
terraform plan -no-color -input=false > p.log; say "들여오기 전의 계획:"; sum_ p.log
#region import
cat > import.tf <<EOF
import {
  to = aws_vpc.main
  id = "$id"
}
EOF
terraform plan -no-color -input=false > p.log
#endregion import
say "들여오는 계획:"; sum_ p.log; terraform apply -no-color -auto-approve > a.log; say "  $(grep '^Apply complete' a.log)"; rm import.tf
head_ "2. 코드에서 이름을 main에서 core로 바꿔요"
sed -i 's/aws_vpc" "main"/aws_vpc" "core"/; s/aws_vpc\.main/aws_vpc.core/g' main.tf
terraform plan -no-color -input=false > p.log; say "이름만 바꾸면:"; sum_ p.log
#region moved
cat > moved.tf <<'EOF'
moved {
  from = aws_vpc.main
  to   = aws_vpc.core
}
EOF
terraform plan -no-color -input=false > p.log
#endregion moved
say "moved를 적으면:"; sum_ p.log; terraform apply -no-color -auto-approve > a.log
head_ "3. 누가 콘솔에서 꼬리표를 바꿨어요"
#region drift
awsc ec2 create-tags --resources "$id" --tags Key=Name,Value=changed-by-hand
terraform plan -no-color -input=false -refresh-only > p.log      # 진짜와 상태의 차이만 봐요
terraform plan -no-color -input=false > q.log                    # 진짜를 코드에 맞추는 계획이에요
#endregion drift
say "-refresh-only:"; sum_ p.log; grep -E '"Name"' p.log | head -1 | sed 's/^ */    /'; say "보통 계획:"; sum_ q.log; grep -E '"Name"' q.log | head -1 | sed 's/^ */    /'
head_ "4. 바꿀 수 없는 값을 바꾸면"
sed -i 's|10.30.0.0/16|10.40.0.0/16|' main.tf; terraform plan -no-color -input=false > p.log; sum_ p.log; grep 'forces replacement' p.log | grep cidr | sed -E 's/^ */    /; s/ +/ /g; s/^ /    /' | tail -1

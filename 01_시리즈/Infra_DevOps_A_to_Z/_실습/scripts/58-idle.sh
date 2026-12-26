# 58장: 아무도 안 쓰는데 돈이 나가는 것을 찾아요. 가짜 AWS에 버려진 것을 만들어 두고, 찾는 명령을 돌려요
. "$(dirname "$0")/../common.sh"; fake_aws if-idle-$$
aws_sh() { docker run --rm -i --network host -e AWS_ENDPOINT_URL -e AWS_ACCESS_KEY_ID -e AWS_SECRET_ACCESS_KEY -e AWS_REGION -e AWS_PAGER= -v "$TMP:/w" --entrypoint bash amazon/aws-cli:2.31.0 "$@"; }
aws_sh > /dev/null <<'EOF'
aws ec2 create-volume --size 500 --volume-type gp3 --availability-zone ap-northeast-2a --tag-specifications 'ResourceType=volume,Tags=[{Key=Name,Value=old-node}]' &
v=$(aws ec2 create-volume --size 100 --volume-type gp3 --availability-zone ap-northeast-2a --query VolumeId --output text)
aws ec2 create-snapshot --volume-id $v --description "before upgrade" &
aws ec2 allocate-address --domain vpc & aws ec2 allocate-address --domain vpc &
aws logs create-log-group --log-group-name /moduta/prod & aws logs create-log-group --log-group-name /moduta/debug & 
wait; aws logs put-retention-policy --log-group-name /moduta/prod --retention-in-days 30
vpc=$(aws ec2 describe-vpcs --query 'Vpcs[0].VpcId' --output text); s=$(aws ec2 describe-subnets --query 'Subnets[:2].SubnetId' --output text)
lb=$(aws elbv2 create-load-balancer --name old-stage --subnets $s --query 'LoadBalancers[0].LoadBalancerArn' --output text); tg=$(aws elbv2 create-target-group --name old-stage --protocol HTTP --port 80 --vpc-id $vpc --query 'TargetGroups[0].TargetGroupArn' --output text); aws elbv2 create-listener --load-balancer-arn $lb --protocol HTTP --port 80 --default-actions Type=forward,TargetGroupArn=$tg
EOF
cat > "$TMP/find.sh" <<'EOF'
#region find
# 아무 데도 안 붙은 디스크
aws ec2 describe-volumes --filters Name=status,Values=available \
  --query 'Volumes[].[VolumeId,Size]' --output text > /w/volumes
# 안 쓰는 공인 주소
aws ec2 describe-addresses --output text \
  --query 'Addresses[?!AssociationId].PublicIp' > /w/addresses
# 영원히 쌓이는 로그
aws logs describe-log-groups --output text \
  --query 'logGroups[?!retentionInDays].logGroupName' > /w/logs
# 손으로 뜬 스냅샷
aws ec2 describe-snapshots --owner-ids self \
  --query 'Snapshots[?!contains(Description, `for AMI`)].[StartTime,VolumeSize]' \
  --output text > /w/snaps
#endregion find
for t in $(aws elbv2 describe-target-groups --query 'TargetGroups[].TargetGroupArn' --output text); do [ "$(aws elbv2 describe-target-health --target-group-arn $t --query 'length(TargetHealthDescriptions)')" = 0 ] && echo $t; done > /w/empty
EOF
aws_sh /w/find.sh; $PY - "$TMP" "$LAB/infra/prices.json" <<'EOF' | table
import json, sys
w = lambda n: open(f'{sys.argv[1]}/{n}').read().split('\n'); P = json.load(open(sys.argv[2])); H = 730; rows = []
v = [int(l.split('\t')[1]) for l in w('volumes') if l]; rows.append(('안 붙은 디스크', f'{len(v)}개, {sum(v)}GB', sum(v) * P['gp3_gb'], '스냅샷을 뜨고 지워요'))
a = ' '.join(w('addresses')).split(); rows.append(('안 쓰는 공인 주소', f'{len(a)}개', len(a) * P['ipv4_hour'] * H, '돌려줘요'))
e = [l for l in w('empty') if l]; rows.append(('받을 곳이 없는 ALB', f'{len(e)}개', len(e) * (P['alb_hour'] + 2 * P['ipv4_hour']) * H, '누구 것인지 묻고 지워요'))
rows.append(('기한 없는 로그', ' '.join(w('logs')).split()[0], None, '30일로 정해요'))
n = [int(l.split('\t')[1]) for l in w('snaps') if l]; rows.append(('손으로 뜬 스냅샷', f'{len(n)}개, {sum(n)}GB', sum(n) * P['ebs_snap_gb'], '언제까지 둘지 적어요'))
print('찾은 것\t몇 개\t한 달 값\t할 일'); [print(n, c, f'${m:.2f}' if m else '쌓인 만큼', d, sep='\t') for n, c, m, d in rows]; print('모두', '', f'${sum(r[2] or 0 for r in rows):.2f}', '', sep='\t')
EOF

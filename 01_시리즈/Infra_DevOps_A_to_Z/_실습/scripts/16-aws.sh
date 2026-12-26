# 16장: 영역 둘에 걸친 네트워크를 코드로 적고 가짜 AWS에 만들어 봐요. 결과는 17장의 길 판정에도 써요
. "$(dirname "$0")/../common.sh"; tf_env; fake_aws if-16-$$; cp "$LAB"/infra/aws/*.tf "$TMP"; rm "$TMP/photos.tf"; cd "$TMP"
terraform init -input=false > init.log 2>&1 || { tail -20 init.log; exit 1; }
say "terraform validate: $(terraform validate -no-color | head -1)"
terraform plan -input=false -no-color -out=lab.plan > plan.log 2>&1; grep '^Plan:' plan.log
terraform apply -input=false -no-color lab.plan > apply.log 2>&1 || { tail -20 apply.log; exit 1; }
grep '^Apply complete' apply.log; mkdir -p "$RUN/aws"; terraform show -json > "$RUN/aws/state.json"
say; $PY - "$RUN/aws/state.json" <<'P' | table
import ipaddress, json, sys
R = json.load(open(sys.argv[1]))['values']['root_module']['resources']
route = {a['values']['subnet_id']: a['values']['route_table_id'] for a in R if a['type'] == 'aws_route_table_association'}
way = {t['values']['id']: next((('IGW' if r['gateway_id'] else 'NAT ' + next(k['index'] for k in R if k['type'] == 'aws_nat_gateway' and k['values']['id'] == r['nat_gateway_id'])) for r in t['values']['route'] if r['cidr_block'] == '0.0.0.0/0'), '없음') for t in R if t['type'] == 'aws_route_table'}
print('서브넷\t영역\t범위\t쓸 수 있는 주소\t바깥으로 가는 길')
for s in sorted((r for r in R if r['type'] == 'aws_subnet'), key=lambda r: ('public private data'.split().index(r['name']), r['index'])):
    v = s['values']; n = ipaddress.ip_network(v['cidr_block']); print(f"{v['tags']['Name']}\t{v['availability_zone']}\t{n}\t{n.num_addresses - 5:,}\t{way[route[v['id']]]}")
P

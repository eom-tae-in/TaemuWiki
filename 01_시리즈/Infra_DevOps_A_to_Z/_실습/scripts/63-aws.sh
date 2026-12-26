# 63장: AWS 설계를 계정 없이 어디까지 확인할 수 있나. 네트워크는 가짜 AWS에 만들고, EKS는 계획까지, 배포 설정은 진짜 API 서버의 심사에
. "$(dirname "$0")/../common.sh"; tf_env; fake_aws if-63-$$; mkdir "$TMP/net" "$TMP/eks"; cp infra/aws/*.tf "$TMP/net/"; rm "$TMP/net/photos.tf"; cp infra/eks/*.tf "$TMP/eks/"
echo 'output "private" { value = [for s in aws_subnet.private : s.id] }' > "$TMP/net/out.tf"
{ printf '코드\t문법과 형식\t계획\t만들어 보기\t다시 계획\n'
  for d in net eks; do cd "$TMP/$d"; export TF_DATA_DIR=$TMP/$d/.terraform; terraform init -input=false > init.log 2>&1 || { tail -20 init.log; exit 1; }
    v=$(terraform validate -no-color | grep -q '^Success' && echo 맞음 || echo 틀림); terraform plan -input=false -no-color -out=p > plan.log 2>&1 || { tail -20 plan.log; exit 1; }; n=$(grep -oE '[0-9]+ to add' plan.log | cut -d' ' -f1)
    if [ $d = net ]; then terraform apply -input=false -no-color p > apply.log 2>&1 || { tail -20 apply.log; exit 1; }
      printf '%s\t%s\t%s\t%s\t%s\n' "infra/aws: 네트워크, ALB, DB" "$v" "${n}개" "가짜 AWS에 $(grep -oE '[0-9]+ added' apply.log | cut -d' ' -f1)개" "$(terraform plan -input=false -no-color 2>&1 | grep -q 'No changes' && echo '바꿀 것 없음' || echo '달라짐')"
      export TF_VAR_subnets=$(terraform output -json private) TF_VAR_admin_role_arn=arn:aws:iam::123456789012:role/platform-admin
    else printf '%s\t%s\t%s\t%s\t%s\n' "infra/eks: 클러스터, 노드 그룹 둘" "$v" "${n}개" "안 함" "-"; terraform show -json p > "$TMP/eks.json"; fi; done; } | table
head_ "EKS 계획에서 꼭 볼 값"; $PY - "$TMP/eks.json" <<'P' | table
import json, sys
R = {r['address']: r['change']['after'] for r in json.load(open(sys.argv[1]))['resource_changes']}; c = R['aws_eks_cluster.main']; v = c['vpc_config'][0]
print('칸\t값\t뜻'); print(f"버전\t{c['version']}\t한 해쯤 뒤에는 올려야 해요"); print(f"API 서버의 공개 주소\t{'열림' if v['endpoint_public_access'] else '닫힘'}\t안에서만 kubectl을 써요")
print(f"연장 지원\t{'안 함' if c['upgrade_policy'][0]['support_type'] == 'STANDARD' else '함'}\t미루면 저절로 올라가요. 비싼 값은 안 내요")
for g in ('platform', 'ai'): n = R[f'aws_eks_node_group.each["{g}"]']; s = n['scaling_config'][0]; print(f"노드 그룹 {g}\t{s['min_size']}에서 {s['max_size']}대\t{'taint가 있어 적은 앱만 들어가요' if n['taint'] else '대여, 일꾼, 컨트롤러'}")
P
cd "$LAB"; use_cluster lab; "$LAB/cluster" gateway lab > /dev/null; "$LAB/cluster" secrets lab > /dev/null; ns=prod-$$; new_ns $ns
kubectl kustomize capstone/deploy/overlays/prod | sed "s/namespace: moduta/namespace: $ns/; s/DIGEST/$(printf '0%.0s' $(seq 64))/; s/ACCOUNT/example/; s/DB_HOST/db.example.internal/" > "$TMP/prod.yaml"
head_ "운영 설정을 진짜 API 서버가 심사하면"; k apply --dry-run=server -f "$TMP/prod.yaml" > "$TMP/dry" 2>&1; say "받아들임 $(grep -c 'server dry run' "$TMP/dry")개, 거절 $(grep -c '^Error\|error' "$TMP/dry")개"; grep -i error "$TMP/dry" | head -5
say "실습에만 있는 기능(LAB_FAULTS): $(grep -c LAB_FAULTS "$TMP/prod.yaml")곳"

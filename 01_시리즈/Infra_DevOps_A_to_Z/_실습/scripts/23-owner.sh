# 23장: 같은 replicas를 두 자동화가 저마다 옳다고 믿으면. 진짜 API 서버(kind)와 진짜 Terraform이에요
. "$(dirname "$0")/../common.sh"; use_cluster lab; tf_env; ns=own-$$; new_ns $ns; "$LAB/cluster" load busybox:1.37
export KUBE_CONFIG_PATH=$KUBECONFIG TF_VAR_ns=$ns TF_VAR_image=busybox:1.37; mkdir "$TMP/tf"; cp "$LAB/infra/owner/main.tf" "$TMP/tf"; cd "$TMP/tf"; terraform init -input=false > init.log 2>&1 || cat init.log
live() { k get deploy ride -o jsonpath='{.spec.replicas}'; }
tf_side() { terraform apply -no-color -auto-approve > tf.log 2>&1 || tail -5 tf.log; }
#region git
cat > ride.yaml <<EOF
apiVersion: apps/v1
kind: Deployment
metadata: { name: ride, namespace: $ns }
spec: { replicas: 4 }
EOF
git_side() { kubectl apply --server-side --field-manager=gitops "$@" -f ride.yaml 2>&1; }
#endregion git
head_ "Terraform은 2개, GitOps 쪽은 4개라고 적었어요"
tf_side; say "Terraform이 만든 뒤: $(live)개"
say "GitOps 쪽이 자기 것도 달라고 하면:"; git_side | grep -oE 'conflict with "[^"]+"[^:]*|\.spec\.[a-z]+' | paste -sd' ' | sed 's/^/  /'
head_ "GitOps 쪽이 억지로 가져가게 하고 둘을 번갈아 돌리면"
#region fight
{ printf '바퀴\tGitOps가 맞춘 뒤\tTerraform이 맞춘 뒤\t설정이 바뀐 횟수(generation)\n'
  for r in 1 2 3; do
    git_side --force-conflicts > /dev/null; g=$(live)
    tf_side; n=$(k get deploy ride -o jsonpath='{.metadata.generation}')
    printf '%s\t%s개\t%s개\t%s\n' $r "$g" "$(live)" "$n"
  done; } | table
#endregion fight
say "계획만 봐도 보여요:"; git_side --force-conflicts > /dev/null; terraform plan -no-color -input=false | grep -E '~ replicas|^Plan' | sed 's/^ */  /'
head_ "누가 어느 칸을 쥐었나"
k get deploy ride --show-managed-fields -o json | $PY -c "
import json,sys
for m in json.load(sys.stdin)['metadata']['managedFields']:
    f=m['fieldsV1'].get('f:spec',{}); print(' ', m['manager'].ljust(26), m['operation'].ljust(7), ', '.join(sorted(k[2:] for k in f)) or '(상태만)')"
head_ "고치기: replicas는 GitOps만 말해요"
#region fix
sed -i 's/#hook/lifecycle { ignore_changes = [spec[0].replicas] }/' main.tf
tf_side; say "Terraform을 돌린 뒤: $(live)개"
terraform plan -no-color -input=false -detailed-exitcode > /dev/null; say "다시 계획한 종료 코드: $?"
#endregion fix
head_ "더 나은 고치기: Terraform의 장부에서 빼요"
#region removed
# 코드에서 앱을 지우고
sed -i '/^resource "kubernetes_deployment_v1"/,/^}/d' main.tf
cat >> main.tf <<'EOF'
removed {
  from = kubernetes_deployment_v1.ride
  lifecycle { destroy = false }          # 진짜는 지우지 않아요
}
EOF
#endregion removed
tf_side; say "$(grep -E '^Apply complete' tf.log)"; say "장부에 남은 것: $(terraform state list | wc -l)개, 진짜 Pod: $(live)개"

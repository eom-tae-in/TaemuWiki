# 42장: Synced이고 Healthy인데 이용자는 503. 같은 배포를 다섯 군데에서 물어요 (H03, H04)
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/argo-lab.sh"; use_cluster lab; ns=synced-$$; new_ns $ns; use_argo; repo cfg-$$; A=ride-$$
app $A deploy/overlays/lab '{ automated: { prune: true, selfHeal: true } }'; settled $A 400
row() { local d; d=$(k get deploy ride-api -o jsonpath='{.status.readyReplicas}/{.spec.replicas}'); printf '%s\t%s\t%s\t%s\t%s\n' "$1" "${REV:0:7}" "$(st $A)" "$d" "$(ask $MAP)"; }
step() { refresh $A; at_rev $A $REV; settled $A; until_ok 200 "kubectl rollout status deploy/ride-api --timeout=1s"; sleep 1; }
{ printf '한 일\t설정의 커밋\tArgo CD (같은가 / 건강한가)\t준비된 Pod\t이용자가 지도를 열면\n'
  row "r1 배포"
  setting r2 false; push "r2: 지도 끔"; step; row "r2: 설정만 바꿈"
  back; step; row "되돌림 커밋"; } | table
head_ "설정 저장소의 이력"; lgit -C "$CFG" log --format='  %h %s'

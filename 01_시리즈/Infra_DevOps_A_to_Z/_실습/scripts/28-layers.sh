# 28장: 잘못 하나를 어느 검사가 잡나. 스키마, 서버의 모의 적용, 파일끼리 대조, 진짜 요청
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=layer-$$; new_ns $ns; tag=${KUBECTL_VERSION:-1.35.0}
kubectl kustomize "$LAB08/deploy/overlays/lab" | sed "s/infra08-lab/$ns/" > "$TMP/ok.yaml"
$PY - "$TMP" <<'P'
import copy, sys, yaml
T = sys.argv[1]; base = [d for d in yaml.safe_load_all(open(T + '/ok.yaml'))]
def dep(x): return next(d for d in x if d['kind'] == 'Deployment')
def svc(x): return next(d for d in x if d['kind'] == 'Service')
def c(x): return dep(x)['spec']['template']['spec']['containers'][0]
#region faults
def typo(x): dep(x)['spec']['replica'] = dep(x)['spec'].pop('replicas')              # 필드 이름의 오타
def label(x): dep(x)['spec']['selector']['matchLabels'] = {'app.kubernetes.io/name': 'other'}
def pick(x): svc(x)['spec']['selector'] = {'app.kubernetes.io/name': 'other'}
def config(x): c(x)['envFrom'][0]['configMapRef']['name'] = 'ride-options'          # 접미사 없는 이름
def listen(x): c(x)['ports'][0]['containerPort'] = 9090                             # 앱은 8080에서 들어요
def image(x): c(x)['image'] = 'lab/ride-api:build-999'
#endregion faults
for f in (typo, label, pick, config, listen, image):
    x = copy.deepcopy(base); f(x); yaml.safe_dump_all(x, open(f'{T}/{f.__name__}.yaml', 'w'), allow_unicode=True)
P
k run client --image=busybox:1.37 -- sleep 3600 > /dev/null
#region checks
schema() { kubeconform -strict -kubernetes-version $tag "$1"; }
server() { k apply --dry-run=server --validate=strict -f "$1"; }
links()  { $PY "$LAB/models/links.py" "$1"; }
#endregion checks
live() { k delete deploy,svc,cm --all --wait=true > /dev/null 2>&1; k delete pod -l app.kubernetes.io/name=ride-api --grace-period=0 --force > /dev/null 2>&1; k apply -f "$1" > /dev/null 2>&1
  k rollout status deploy/ride-api --timeout=${2:-25s} > /dev/null 2>&1; sleep 2; k exec client -- wget -qO- -T 3 http://ride-api/api/bikes/B17 2>/dev/null | grep -q AVAILABLE; }
ox() { "$@" > "$TMP/out" 2>&1 && echo 통과 || echo 잡음; }
{ printf '잘못\t스키마\t서버의 모의 적용\t파일끼리 대조\t진짜 요청\n'
  while IFS=: read -r f t; do s=$(ox schema $TMP/$f.yaml); d=$(ox server $TMP/$f.yaml); l=$(ox links $TMP/$f.yaml)
    [ $d = 잡음 ] && r="못 올림" || { live $TMP/$f.yaml $([ $f = ok ] && echo 90s) && r=통과 || r=잡음; }; printf '%s\t%s\t%s\t%s\t%s\n' "$t" $s $d $l "$r"; done <<'L'
ok:없음
typo:replicas를 replica로
label:Deployment의 selector가 다른 이름
pick:Service의 selector가 다른 이름
config:없는 ConfigMap을 가리킴
listen:앱이 안 듣는 포트 번호
image:없는 이미지
L
} | table

# 41장: 겹쳐 쓰기가 조용히 빗나가는 경우. 오류가 나는 실수와 안 나는 실수를 갈라요
. "$(dirname "$0")/../common.sh"; cp -r "$LAB08/deploy" "$TMP/"; cd "$TMP"; mkdir deploy/overlays/try
try() { printf 'apiVersion: kustomize.config.k8s.io/v1beta1\nkind: Kustomization\nresources: [ ../lab ]\n%s\n' "$2" > deploy/overlays/try/kustomization.yaml
  if kubectl kustomize deploy/overlays/try > out.yaml 2> err; then says="오류 없음"; else says="멈춤: $(grep -oE 'no matches for Id|nonexistent key' err | head -1)"; fi
  printf '%s\t%s\t%s\n' "$1" "$says" "$([ -s out.yaml ] && eval "$3" || echo '완성본이 안 나와요')"; }
img() { grep -E '^ +(- )?image:' out.yaml | awk '{print $NF}' | paste -sd' '; }
boxes() { $PY -c "
import yaml; d = next(x for x in yaml.safe_load_all(open('out.yaml')) if x['kind'] == 'Deployment'); print('컨테이너 %d개:' % len(d['spec']['template']['spec']['containers']), ', '.join(c['name'] + ('' if 'image' in c else ' (이미지 없음)') for c in d['spec']['template']['spec']['containers']))"; }
{ printf '적은 것\t도구의 답\t완성본\n'
#region silent
  try "이미지 이름이 맞음" "images: [ { name: lab/ride-api, newTag: build-002 } ]" img
  try "이미지 이름이 틀림 (ride-api)" "images: [ { name: ride-api, newTag: build-002 } ]" img
  try "컨테이너 이름이 틀림 (app)" "patches: [ { patch: '{ apiVersion: apps/v1, kind: Deployment, metadata: { name: ride-api }, spec: { template: { spec: { containers: [ { name: app, env: [ { name: X, value: y } ] } ] } } } }' } ]" boxes
  try "없는 앱에 덧쓰기 (ride)" "patches: [ { patch: '{ apiVersion: apps/v1, kind: Deployment, metadata: { name: ride }, spec: { replicas: 3 } }' } ]" boxes
  try "고를 것이 없는 target" "patches: [ { target: { kind: Deployment, name: ride }, patch: '- { op: remove, path: /spec/replicas }' } ]" boxes
  try "없는 길을 지우기" "patches: [ { target: { kind: Deployment, name: ride-api }, patch: '- { op: remove, path: /spec/paused }' } ]" boxes
#endregion silent
} | table

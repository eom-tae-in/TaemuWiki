# 28장: 라벨과 포트를 한 곳씩 틀리게 적어 봐요. 받아 줬나, 명단이 찼나, 요청이 닿았나 (E01~E04)
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=conn-$$; new_ns $ns; "$LAB/cluster" load busybox:1.37
#region render
kubectl kustomize "$LAB08/deploy/overlays/lab" > "$TMP/rendered.yaml"
#endregion render
sed -i "s/infra08-lab/$ns/" "$TMP/rendered.yaml"
head_ "나온 것 (E01)"; k apply --dry-run=server --validate=strict -f "$TMP/rendered.yaml" | sed 's/^/  /'
cm=$(grep -oE 'ride-options-[a-z0-9]+' "$TMP/rendered.yaml" | sort | uniq -c | awk '{print $1"곳에 "$2}'); say "  ConfigMap의 이름: $cm"
k apply -f "$TMP/rendered.yaml" > /dev/null; k run client --image=busybox:1.37 -- sleep 3600 > /dev/null; k rollout status deploy/ride-api --timeout=120s > /dev/null; k wait pod/client --for=condition=Ready > /dev/null
#region look
ready() { k get endpointslice -l kubernetes.io/service-name=ride-api -o json | $PY -c "
import json, sys
S = json.load(sys.stdin)['items']; E = [e for s in S for e in s.get('endpoints') or []]; P = {str(p.get('port')) for s in S for p in s.get('ports') or [] if s.get('endpoints')}
print(f\"{sum(e['conditions'].get('ready', False) for e in E)}/{len(E)}\", ','.join(sorted(P)) or '-', sep='\t')"; }
call() { k exec client -- wget -qO- -T 3 http://ride-api/api/bikes/B17 2>&1 | grep -v '^command' | tail -1 | sed 's/wget: //; s/can.t connect to remote host ([0-9.]*): //; s/server returned error.*/앱에 안 닿음/'; }
#endregion look
row() { printf '%s\t%s\t%s\t%s\n' "$1" "$2" "$(ready)" "$(call)"; }
svc() { k patch svc ride-api --type=json -p "$1" 2>&1 | grep -q patched && echo "받음" || echo "거절"; }
{ printf '틀리게 적은 곳\tAPI 서버\t명단\t포트\t안에서 부르면\n'
  row "없음" "받음"
  m=$($PY - "$TMP/rendered.yaml" <<'P' | k apply -f - 2>&1 | grep -oE "does not match template .labels." | tr -d "\`" | head -1
import sys, yaml
for d in yaml.safe_load_all(open(sys.argv[1])):
    if d['kind'] == 'Deployment': d['metadata']['name'] = 'other'; d['spec']['selector']['matchLabels'] = {'app.kubernetes.io/name': 'other'}; print(yaml.safe_dump(d))
P
  ); printf 'E02 Deployment selector\t거절\t-\t-\t%s\n' "$m"
  a=$(svc '[{"op":"replace","path":"/spec/selector","value":{"app.kubernetes.io/name":"other"}}]'); sleep 3; row "E03 Service selector" "$a"
  svc '[{"op":"replace","path":"/spec/selector","value":{"app.kubernetes.io/name":"ride-api"}}]' > /dev/null
  a=$(svc '[{"op":"replace","path":"/spec/ports/0/targetPort","value":"web"}]'); sleep 3; row "E04 targetPort http → web" "$a"
  a=$(svc '[{"op":"replace","path":"/spec/ports/0/targetPort","value":9090}]'); sleep 3; row "E04 targetPort 9090" "$a"
  svc '[{"op":"replace","path":"/spec/ports/0/targetPort","value":"http"}]' > /dev/null
  a=$(svc '[{"op":"replace","path":"/spec/ports/0/port","value":8081}]'); sleep 3; row "E04 Service port 8081" "$a"
  svc '[{"op":"replace","path":"/spec/ports/0/port","value":80}]' > /dev/null
  k patch deploy ride-api --type=json -p '[{"op":"replace","path":"/spec/template/spec/containers/0/ports/0/containerPort","value":9090}]' > /dev/null; sleep 25; row "E04 containerPort 9090" "받음"
} | table
say; k get pods -l app.kubernetes.io/name=ride-api --no-headers | awk '{print "  "$2, $3, "다시 켜짐 "$4}'

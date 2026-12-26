# 47장: 같은 장애(지도가 꺼진 r2)를 네 가지 방법으로 되돌려요. 몇 초 만에 503이 그치나. 그치지 않는 방법도 있어요
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/argo-lab.sh"; use_cluster lab; use_gateway; ns=back-$$; new_ns $ns; . "$LAB/scripts/inside/door.sh"; use_argo
docker tag lab/ride-api:build-001 lab/ride-api:build-002; "$LAB/cluster" load lab/ride-api:build-002
cat > "$TMP/last.py" <<'EOF'
import http.client, sys, time      # 0.1초마다 새로 이어 물어봐요. 마지막으로 실패한 때를 적어요
host, name, sec = sys.argv[1], sys.argv[2], float(sys.argv[3]); t0 = time.time(); last = None
while time.time() - t0 < sec:
    try: c = http.client.HTTPConnection(host, timeout=2); c.request('GET', '/api/bikes/B17', headers={'Host': name}); ok = c.getresponse().status == 200
    except Exception: ok = False
    if not ok: last = time.time() - t0
    time.sleep(0.1)
print('그대로 503' if last and last > sec - 2 else '1초 안에' if (last or 0) < 1 else f'{last:.0f}초')
EOF
k cp "$TMP/last.py" client:/last.py > /dev/null
fix() { local sec=$1 host=$2; shift 2; k exec client -- python /last.py $host api.moduta.example $sec > "$TMP/last" & sleep 0.3; "$@" > "$TMP/said" 2>&1; wait; cat "$TMP/last"; }
bad() { until_ok 300 "kubectl exec client -- python -c \"import urllib.request, urllib.error
try: urllib.request.urlopen('http://$1/api/bikes/B17'); raise SystemExit(1)
except urllib.error.HTTPError as e: raise SystemExit(e.code != 503)\""; }
lab() { kubectl kustomize "$TMP/$1" | k apply -f - > /dev/null; k rollout status deploy/$2 --timeout=150s > /dev/null; }
one() { mkdir -p "$TMP/$1"; cat > "$TMP/$1/kustomization.yaml" <<EOF
namespace: $ns
nameSuffix: $2
resources: [ base ]
labels: [ { pairs: { app.kubernetes.io/name: ride$2 }, includeSelectors: true } ]
images: [ { name: lab/ride-api, newTag: $3 } ]
configMapGenerator: [ { name: ride-options, literals: [ RELEASE_ID=$4, MAP_ENABLED=$5 ] } ]
generatorOptions: { disableNameSuffixHash: $6 }
EOF
  cp -r "$LAB08/deploy/base" "$TMP/$1/"; }
{ printf '되돌리는 방법\t마지막 503까지\n'
  # 1. 두 벌이 떠 있고 게이트웨이가 r2로 보내는 중
  one a1 -r1 build-001 r1 true true; one a2 -r2 build-002 r2 false true; lab a1 ride-api-r1; lab a2 ride-api-r2; part gateway | k apply -f - > /dev/null
  part route | sed 's/backendRefs:.*/backendRefs: [ { name: ride-api-r1, port: 80, weight: 0 }, { name: ride-api-r2, port: 80, weight: 100 } ]/' | k apply -f - > /dev/null; until_ok 300 'at 80 | grep -q ^503'
  E=$(k -n envoy-gateway-system get svc -l gateway.envoyproxy.io/owning-gateway-namespace=$ns -o jsonpath='{.items[0].spec.clusterIP}')
  printf '트래픽 전환 (떠 있는 r1으로 무게를 옮김)\t%s\n' "$(fix 20 $E k patch httproute ride --type=json -p '[{"op":"replace","path":"/spec/rules/0/backendRefs/0/weight","value":100},{"op":"replace","path":"/spec/rules/0/backendRefs/1/weight","value":0}]')"
  k delete deploy ride-api-r1 ride-api-r2 --wait=false > /dev/null
  # 2. 설정 이름에 해시가 붙어, 배포 기록 하나가 이미지와 설정을 함께 가리켜요
  one b -undo build-001 r1 true false; lab b ride-api-undo; one b -undo build-002 r2 false false; lab b ride-api-undo; bad ride-api-undo
  printf 'kubectl rollout undo (이미지 + 설정)\t%s\n' "$(fix 60 ride-api-undo k rollout undo deploy/ride-api-undo)"; k delete deploy ride-api-undo --wait=false > /dev/null
  # 3. 설정 이름이 늘 같아요. 되돌린 이미지도 지금의 틀린 설정을 읽어요
  one c -image build-001 r1 true true; lab c ride-api-image; one c -image build-002 r2 false true; lab c ride-api-image; bad ride-api-image
  printf '이미지만 앞 버전으로 (설정은 그대로)\t%s\n' "$(fix 60 ride-api-image k set image deploy/ride-api-image ride=lab/ride-api:build-001)"; k delete deploy ride-api-image --wait=false > /dev/null
  # 4. git에서 되돌리고 Argo CD가 반영
  repo cfg-$$; A=ride-$$; app $A deploy/overlays/lab '{ automated: { prune: true, selfHeal: true } }'; settled $A 400; setting r2 false; push r2; refresh $A; at_rev $A $REV; settled $A 400; bad ride-api
  gitback() { back; refresh $A; }; printf 'git revert, Argo CD에 바로 알림\t%s\n' "$(fix 75 ride-api gitback)"; } | table

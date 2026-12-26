# 53장: 비밀을 밖에 두고 이름으로 가져와요. 밖에서 값을 바꾸면 어디까지 언제 바뀌나. AWS는 가짜(moto)예요
. "$(dirname "$0")/../common.sh"; use_cluster lab; "$LAB/cluster" secrets lab > /dev/null || exit 1; ns=ext-$$; new_ns $ns; "$LAB/cluster" load busybox:1.37
docker run -d --name if-aws --network kind -p 127.0.0.1::5000 motoserver/moto:5.2.7 > /dev/null; undo "docker rm -fv if-aws"
export AWS_ENDPOINT_URL=http://127.0.0.1:$(docker port if-aws 5000 | cut -d: -f2) AWS_ACCESS_KEY_ID=lab AWS_SECRET_ACCESS_KEY=lab AWS_REGION=ap-northeast-2; until_ok 60 "curl -sf $AWS_ENDPOINT_URL/moto-api/"
put() { awsc ssm put-parameter --name /moduta/lab/db-password --type SecureString --value "$1" --overwrite > /dev/null; }
put lab-old; k create secret generic lab-aws --from-literal=id=lab --from-literal=key=lab > /dev/null; k apply -f "$LAB/k8s/external.yaml" > /dev/null; until_ok 100 "kubectl get secret db"
cat > "$TMP/pod.yaml" <<'EOF'
apiVersion: v1
kind: Pod
metadata: { name: app }
spec:
  containers:
    - name: app
      image: busybox:1.37
      command: [ sleep, "3600" ]
      env: [ { name: DB_PASSWORD, valueFrom: { secretKeyRef: { name: db, key: password } } } ]
      volumeMounts: [ { name: db, mountPath: /secrets } ]
  volumes: [ { name: db, secret: { secretName: db } } ]
EOF
k apply -f "$TMP/pod.yaml" > /dev/null; k wait pod/app --for=condition=Ready --timeout=60s > /dev/null
say "[ExternalSecret 하나를 적었더니]"; { printf '종류\t이름\t상태\t만든 이\n'; k get externalsecret,secret -o json | $PY -c 'import json,sys
for i in json.load(sys.stdin)["items"]:
    m=i["metadata"]
    if m["name"]!="lab-aws": print(i["kind"],m["name"],i.get("status",{}).get("conditions",[{}])[0].get("reason","-"),m.get("ownerReferences",[{"kind":"내가 적음"}])[0]["kind"],sep="\t")'; } | table
in_secret() { k get secret db -o jsonpath='{.data.password}' | base64 -d; }; in_file() { k exec app -- cat /secrets/password; }; in_env() { k exec app -- printenv DB_PASSWORD; }
t0=$(date +%s); put lab-new; at() { for _ in $(seq 240); do [ "$($1)" = lab-new ] && { echo "$(($(date +%s) - t0))초 뒤"; return; }; sleep 1; done; echo "안 바뀜"; }
a=$(at in_secret); b=$(at in_file)
head_ "밖의 값을 lab-new로 바꾸면"; { printf '어디\t새 값이 보인 때\n'; printf 'AWS의 Parameter Store\t0초\n'; printf '쿠버네티스 Secret\t%s\n' "$a"; printf 'Pod 안의 파일\t%s\n' "$b"; [ "$(in_env)" = lab-old ] && c="$(($(date +%s) - t0))초가 지나도 옛 값. 다시 켜야 바뀌어요" || c="바뀜"; printf 'Pod 안의 환경 변수\t%s\n' "$c"; } | table
docker stop -t 1 if-aws > /dev/null; until_ok 300 "kubectl get externalsecret db -o jsonpath='{.status.conditions[0].reason}' | grep -q Error"; head_ "밖의 창고가 멈추면"
say "  ExternalSecret: $(k get externalsecret db -o jsonpath='{.status.conditions[0].reason}'), Secret의 값: $(in_secret)"

# 37장: 이미지를 못 받을 때. 까닭마다 말이 달라요 (27장의 약속)
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_registry; ns=pull-$$; new_ns $ns; undo "docker rmi $REG/only-arm-$$:1 $REG/only-arm-$$:2"
printf 'FROM scratch\nCOPY x /x\n' > "$TMP/Dockerfile"; echo x > "$TMP/x"; docker buildx build -q --push --provenance=mode=min --platform linux/arm64 -t "$REG/only-arm-$$:1" "$TMP" > /dev/null; [ "$(docker version -f '{{.Server.Arch}}')" = arm64 ] && docker buildx build -q --push --provenance=mode=min --platform linux/amd64 -t "$REG/only-arm-$$:1" "$TMP" > /dev/null
# 이름과 비밀번호를 묻는 창고 하나 더. 값은 실습용이에요
docker run --rm --entrypoint htpasswd httpd:2.4-alpine -Bbn ci lab-only-password > "$TMP/pw" 2>/dev/null; door=if-registry-auth-$$
docker run -d --name $door --network kind -v "$TMP/pw:/pw:ro" -e REGISTRY_AUTH=htpasswd -e REGISTRY_AUTH_HTPASSWD_REALM=lab -e REGISTRY_AUTH_HTPASSWD_PATH=/pw registry:2 > /dev/null; undo "docker rm -f -v $door"
for n in worker worker2; do docker exec if-$CLUSTER-$n sh -c "d=/etc/containerd/certs.d/$door:5000; mkdir -p \$d; printf 'server = \"http://$door:5000\"\n[host.\"http://$door:5000\"]\n  capabilities = [\"pull\", \"resolve\"]\n' > \$d/hosts.toml"; undo "docker exec if-$CLUSTER-$n rm -rf /etc/containerd/certs.d/$door:5000"; done
R=if-registry:5000; i=0
want() { i=$((i + 1)); k run p$i --image="$2" --overrides='{"spec":{"terminationGracePeriodSeconds":0}}' > /dev/null; names[$i]=$1; hide[$i]=$3; }
want "태그가 틀림" $R/only-arm-$$:2 "그런 이름표가 없어요"; want "저장소 이름이 틀림" $R/ride-apii:1 "그런 이름표가 없어요"; want "주소가 틀림" regsitry.lab.svc/ride-api:1 "주소를 못 찾아요"; want "이름과 비밀번호가 없음" $door:5000/ride-api:1 "들어올 수 없어요"; want "이 CPU의 이미지가 없음" $R/only-arm-$$:1 "맞는 CPU가 없어요"
said() { k get events --field-selector "involvedObject.name=$1,reason=Failed" -o jsonpath='{range .items[*]}{.message}{"\n"}{end}' | grep -oE 'not found$|no such host|no basic auth credentials|401 Unauthorized|authorization failed|no match for platform in manifest|connection refused|insufficient_scope[^"]*' | head -1; }
for j in $(seq $i); do until_ok 100 "[ -n \"\$(kubectl get events --field-selector involvedObject.name=p$j,reason=Failed --no-headers 2>/dev/null)\" ]"; done; sleep 2
{ printf '무엇이 틀렸나\t이벤트의 말\t뜻\n'; for j in $(seq $i); do printf '%s\t%s\t%s\n' "${names[$j]}" "$(said p$j)" "${hide[$j]}"; done; } | table
say; say "다섯 모두 상태는: $(k get pod --no-headers | awk '{print $3}' | sort | uniq -c | awk '{print $2" "$1"개"}' | paste -sd, | sed 's/,/, /g')"

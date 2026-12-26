# 37장: 같은 태그를 두 번 올리면 노드마다 다른 것이 돌아요. digest는 안 그래요
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_registry; ns=tag-$$; new_ns $ns; T=stable-$$; undo "docker rmi $REG/hello:$T"
put() { printf 'FROM busybox:1.37\nCMD ["sh","-c","echo %s; sleep 3600"]\n' "$1" | docker buildx build -q --push --provenance=false -t "$REG/hello:$T" - > /dev/null; docker buildx imagetools inspect "$REG/hello:$T" --format '{{.Manifest.Digest}}'; }
on() { k run "$1" --image="if-registry:5000/hello$3" --image-pull-policy=IfNotPresent --overrides="{\"spec\":{\"nodeName\":\"if-$CLUSTER-$2\",\"terminationGracePeriodSeconds\":0}}" > /dev/null; k wait "pod/$1" --for=condition=Ready --timeout=60s > /dev/null; }
row() { printf '%s\t%s\t%s\t%s\n' "$1" "$2" "$(k logs "$3")" "$(k get pod "$3" -o jsonpath='{.status.containerStatuses[0].imageID}' | cut -d@ -f2 | cut -c8-19)"; }
a=$(put "사진 있는 지도"); on a worker ":$T"; b=$(put "사진 없는 지도"); on b worker ":$T"; on c worker2 ":$T"; on d worker "@$b"; on e worker2 "@$b"
{ printf '배포에 적은 것\t노드\t앱의 말\t진짜 이미지\n'; row "$( echo stable ) (처음)" worker a; row "stable (다시 올린 뒤)" worker b; row "stable (다시 올린 뒤)" worker2 c; row "@sha256:$(cut -c8-13 <<< "$b")…" worker d; row "@sha256:$(cut -c8-13 <<< "$b")…" worker2 e; } | table

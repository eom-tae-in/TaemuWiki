# 54장: 네임스페이스에 등급을 붙이면 위험한 Pod를 문에서 돌려보내요
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=psa-$$; new_ns $ns; "$LAB/cluster" load busybox:1.37; image ride > /dev/null
pod() { printf 'apiVersion: v1\nkind: Pod\nmetadata: { name: %s }\nspec: %s\n' "$1" "$2"; }
C='containers: [ { name: c, image: "busybox:1.37", command: [ sleep, "600" ]'
#region safe
SAFE='runAsNonRoot: true, runAsUser: 1000, allowPrivilegeEscalation: false,
      capabilities: { drop: [ ALL ] }, seccompProfile: { type: RuntimeDefault }'
#endregion safe
want() { case $1 in
  "아무것도 안 적음") pod p "{ $C } ] }";;
  "root로 돌기") pod p "{ $C, securityContext: { runAsUser: 0 } } ] }";;
  "노드의 폴더 붙이기") pod p "{ $C, volumeMounts: [ { name: h, mountPath: /host } ] } ], volumes: [ { name: h, hostPath: { path: / } } ] }";;
  "특권 컨테이너") pod p "{ $C, securityContext: { privileged: true } } ] }";;
  "노드의 네트워크 쓰기") pod p "{ hostNetwork: true, $C } ] }";;
  "이 책의 앱처럼 적음") pod p "{ $C, securityContext: { $SAFE } } ] }";; esac; }
ask() { want "$1" | k create --dry-run=server -f - > "$TMP/o" 2>&1 && echo "받아 줌" || echo "막음"; }
rows=("아무것도 안 적음" "root로 돌기" "노드의 폴더 붙이기" "노드의 네트워크 쓰기" "특권 컨테이너" "이 책의 앱처럼 적음")
for lv in privileged baseline restricted; do k label ns $ns pod-security.kubernetes.io/enforce=$lv --overwrite > /dev/null 2>&1; for r in "${rows[@]}"; do ask "$r"; done > "$TMP/$lv"; done
{ printf '이런 Pod를 만들면\tprivileged\tbaseline\trestricted\n'; paste <(printf '%s\n' "${rows[@]}") "$TMP/privileged" "$TMP/baseline" "$TMP/restricted"; } | table
head_ "restricted가 '아무것도 안 적음'을 막으며 한 말"; want "아무것도 안 적음" | k create --dry-run=server -f - 2>&1 | grep -oE '(allowPrivilegeEscalation|unrestricted capabilities|runAsNonRoot|seccompProfile) ' | sort -u | sed 's/^/  /'
k label ns $ns pod-security.kubernetes.io/enforce- > /dev/null
k run peek --image=busybox:1.37 --overrides="$(printf '{"spec":{"volumes":[{"name":"h","hostPath":{"path":"/"}}],"containers":[{"name":"peek","image":"busybox:1.37","command":["sleep","600"],"volumeMounts":[{"name":"h","mountPath":"/host"}]}]}}')" > /dev/null; k wait pod/peek --for=condition=Ready --timeout=60s > /dev/null
head_ "등급이 없는 곳에서 노드의 폴더를 붙인 Pod가 본 것"
say "  이 노드에 있는 다른 Pod의 폴더: $(k exec peek -- sh -c 'ls /host/var/lib/kubelet/pods | wc -l')개, 그중 신분증(token) 파일: $(k exec peek -- sh -c 'find /host/var/lib/kubelet/pods -name token 2>/dev/null | wc -l')개"

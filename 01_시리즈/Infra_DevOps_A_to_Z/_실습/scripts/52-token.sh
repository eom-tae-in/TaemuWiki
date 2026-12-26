# 52장: Pod가 들고 있는 신분증을 열어 봐요. 누구인지, 누구에게 보일 것인지, 언제까지인지. 서명은 API 서버의 공개 열쇠로 확인해요
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=token-$$; new_ns $ns; k create sa ride-api > /dev/null
cat > "$TMP/pod.yaml" <<'EOF'
#region pod
apiVersion: v1
kind: Pod
metadata: { name: ride }
spec:
  serviceAccountName: ride-api
  automountServiceAccountToken: false            # 쿠버네티스용 신분증은 안 줘요
  containers:
    - name: app
      image: busybox:1.37
      command: [ sleep, "3600" ]
      volumeMounts: [ { name: aws, mountPath: /var/run/aws } ]
  volumes:
    - name: aws
      projected:
        sources:                                 # AWS에 보일 신분증만, 10분짜리로
          - serviceAccountToken:
              audience: sts.amazonaws.com
              expirationSeconds: 600
              path: token
#endregion pod
EOF
"$LAB/cluster" load busybox:1.37; k apply -f "$TMP/pod.yaml" > /dev/null; k wait pod/ride --for=condition=Ready --timeout=60s > /dev/null
k exec ride -- cat /var/run/aws/token > "$TMP/aws"; k create token ride-api --bound-object-kind=Pod --bound-object-name=ride > "$TMP/api"; k get --raw /openid/v1/jwks > "$TMP/jwks"; k get --raw /.well-known/openid-configuration > "$TMP/oidc"
cat > "$TMP/sts.py" <<'EOF'
import base64, hashlib, json, sys, time      # AWS의 STS가 하는 확인을 표준 라이브러리만으로 흉내 내요
b = lambda s: base64.urlsafe_b64decode(s + '=' * (-len(s) % 4))
#region sts
def verify(token, jwks):                                  # 서명: 클러스터의 공개 열쇠로
    h, p, s = token.split('.'); key = next(k for k in jwks['keys'] if k['kid'] == json.loads(b(h))['kid'])
    n, e = (int.from_bytes(b(key[x]), 'big') for x in 'ne'); size = (n.bit_length() + 7) // 8
    want = bytes.fromhex('3031300d060960864801650304020105000420') + hashlib.sha256(f'{h}.{p}'.encode()).digest()
    return pow(int.from_bytes(b(s), 'big'), e, n) == int.from_bytes(b'\0\1' + b'\xff' * (size - len(want) - 3) + b'\0' + want, 'big')
def assume(token, jwks, sub):                             # 신뢰 조건: 누구에게 보일 것인지, 누구인지, 기한
    c = json.loads(b(token.split('.')[1]))
    return '서명이 다름' if not verify(token, jwks) else '기한이 지남' if c['exp'] < time.time() else 'aud 다름' if c['aud'] != ['sts.amazonaws.com'] else 'sub 다름' if c['sub'] != sub else '빌려줌'
#endregion sts
if __name__ == '__main__':
    t = open(sys.argv[2]).read().strip()
    if sys.argv[1] == 'show':
        c = json.loads(b(t.split('.')[1])); print('iss', c['iss'], sep='\t'); print('aud', *c['aud'], sep='\t'); print('sub', c['sub'].replace(sys.argv[3], 'ride'), sep='\t'); print('기한', f"{(c['exp'] - c['iat']) // 60}분", sep='\t'); print('묶인 Pod', c['kubernetes.io']['pod']['name'], sep='\t')
    else: print(assume(t, json.load(open(sys.argv[3])), sys.argv[4]))
EOF
say "[Pod 안의 신분증]"; $PY "$TMP/sts.py" show "$TMP/aws" $ns | table | sed 's/^/  /'
S=$(k config view --raw --minify -o jsonpath='{.clusters[0].cluster.server}'); k config view --raw --minify -o jsonpath='{.clusters[0].cluster.certificate-authority-data}' | base64 -d > "$TMP/ca"
api() { curl -s --cacert "$TMP/ca" -H "Authorization: Bearer $(cat "$1")" "$S/apis/authentication.k8s.io/v1/selfsubjectreviews" -X POST -H 'Content-Type: application/json' -d '{"apiVersion":"authentication.k8s.io/v1","kind":"SelfSubjectReview"}' -o /dev/null -w '%{http_code}'; }
sts() { $PY "$TMP/sts.py" check "$1" "$TMP/jwks" "$2"; }; me=system:serviceaccount:$ns:ride-api
sed 's/\(.*\)\..*/\1/' "$TMP/aws" > "$TMP/head"; printf '%s.%s' "$(cat "$TMP/head")" "$(sed 's/.*\.//' "$TMP/api")" > "$TMP/bad"
head_ "어디에 보이면 받아 주나"
{ printf '신분증\tAPI 서버\t흉내 낸 STS\n'; printf 'AWS에 보일 것\t%s\t%s\n' "$(api "$TMP/aws")" "$(sts "$TMP/aws" $me)"; printf '쿠버네티스에 보일 것\t%s\t%s\n' "$(api "$TMP/api")" "$(sts "$TMP/api" $me)"
  printf '서명을 바꿔 붙인 것\t%s\t%s\n' "$(api "$TMP/bad")" "$(sts "$TMP/bad" $me)"; printf '역할이 worker만 믿을 때\t-\t%s\n' "$(sts "$TMP/aws" system:serviceaccount:$ns:worker)"; } | table
k delete pod ride --grace-period=0 --force > /dev/null 2>&1; for _ in $(seq 60); do [ "$(api "$TMP/api")" = 401 ] && break; sleep 1; done
head_ "Pod를 지운 뒤에 훔친 신분증을 쓰면"
{ printf '신분증\tAPI 서버\t흉내 낸 STS\n'; printf 'AWS에 보일 것\t-\t%s\n' "$(sts "$TMP/aws" $me)"; printf '쿠버네티스에 보일 것\t%s\t-\n' "$(api "$TMP/api")"; } | table

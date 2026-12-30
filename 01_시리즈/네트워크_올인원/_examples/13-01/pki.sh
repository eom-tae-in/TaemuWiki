# 연습용 인증 기관(CA)과 인증서를 만드는 방법들. lib.sh의 certs가 컨테이너 안에서 불러 써요.
# 진짜 서비스에는 쓰지 않아요. 루트의 개인 키를 이렇게 폴더에 두면 안 돼요.
mkdir -p certs; cd certs
CA='basicConstraints=critical,CA:TRUE'; USE='keyUsage=critical,keyCertSign,cRLSign'
END='basicConstraints=critical,CA:FALSE'; WEB='extendedKeyUsage=serverAuth'
FROM='' TO=''                                        # 비우면 지금부터예요. 지난 인증서를 만들 때만 적어요
# sign 파일이름 주체 서명하는쪽 날수 확장…             (서명하는쪽이 자기 이름이면 스스로 서명)
sign() { local n=$1 name=$2 by=$3 when="-days $4"; shift 4
  openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -out $n.key; chmod 644 $n.key
  printf '%s\n' "$@" authorityKeyIdentifier=keyid > $n.ext
  [ "$by" = "$n" ] && set -- -key $n.key || set -- -CA $by.crt -CAkey $by.key
  [ -n "$FROM" ] && when="-not_before $FROM -not_after $TO"
  openssl req -new -key $n.key -subj "$name" -out $n.csr
  openssl x509 -req -in $n.csr "$@" $when -extfile $n.ext -out $n.crt 2>/dev/null; rm $n.csr $n.ext; }
# leaf 파일이름 도메인 서명하는쪽 날수    서버 인증서와, 중간 인증서까지 이어 붙인 .chain
leaf() { sign $1 "/CN=${2#\*.}" $3 $4 "subjectAltName=DNS:$2" "$END" "$WEB" keyUsage=critical,digitalSignature
  cat $1.crt $( [ "$3" = "$1" ] || echo $3.crt ) > $1.chain; }
pki() { sign root '/O=Practice/CN=Practice Root' root 3650 "$CA" "$USE"
  sign inter '/O=Practice/CN=Practice Inter' root 1000 "$CA,pathlen:0" "$USE"
  leaf api api.example.com inter 90
  leaf fake api.example.com fake 90; }               # 스스로 서명한 가짜
# 13-04: 문제가 하나씩 있는 인증서
bad() { leaf shop shop.example.com inter 90          # 이름이 달라요
  leaf wild '*.example.com' inter 90                 # 별표
  sign nosan /CN=api.example.com inter 90 "$END" "$WEB"; cat nosan.crt inter.crt > nosan.chain      # 이름을 CN에만 적음
  sign byleaf /CN=api.example.com api 90 subjectAltName=DNS:api.example.com "$END" "$WEB"           # 서버 인증서로 또 서명
  cat byleaf.crt api.crt inter.crt > byleaf.chain
  sign aia /CN=api.example.com inter 90 subjectAltName=DNS:api.example.com "$END" "$WEB" \
    'authorityInfoAccess=caIssuers;URI:http://ca.example.com/inter.der'                             # 중간 인증서를 받을 주소를 적음
  openssl x509 -in inter.crt -outform DER -out inter.der
  FROM=20260801000000Z TO=20261130000000Z; leaf old api.example.com inter 0; FROM='' TO=''; }        # 기한이 지남
# 13-09: 폐기 목록(CRL). 인증 기관은 장부(.txt)에 적고, 목록에 서명해서 내놓아요
book() { : > $1.txt; echo 01 > $1.no
  printf '%s\n' [ca] default_ca=c [c] database=$1.txt crlnumber=$1.no default_md=sha256 \
    certificate=$1.crt private_key=$1.key > $1.cnf; list $1; }
list() { openssl ca -config $1.cnf -gencrl -crldays 7 -out $1.pem.crl 2>/dev/null
  openssl crl -in $1.pem.crl -outform DER -out $1.crl; }
revoke() { openssl ca -config $1.cnf -revoke $2.crt -crl_reason keyCompromise 2>/dev/null; list $1; }  # revoke 기관 인증서
gone() { sign gone /CN=api.example.com inter 90 subjectAltName=DNS:api.example.com "$END" "$WEB" \
    'crlDistributionPoints=URI:http://ca.example.com/inter.crl'                                     # 목록을 받을 주소를 적음
  cat gone.crt inter.crt > gone.chain; book inter; revoke inter gone; }
# p12 이름 서명한쪽   Java가 읽는 한 파일(.p12)로 묶어요
p12() { openssl pkcs12 -export -in $1.crt -inkey $1.key -certfile $2.crt -passout pass:changeit -name me -out $1.p12; chmod 644 $1.p12; }
# 13-10: 손님이 내미는 인증서. 서버의 인증서와 다른 기관(peers)이 서명해요
peers() { sign peers '/O=Practice/CN=Service CA' peers 1000 "$CA,pathlen:0" "$USE"
  local ASK='extendedKeyUsage=clientAuth'
  sign order  /CN=order-service  peers 1 subjectAltName=URI:spiffe://example.com/order  "$END" "$ASK"
  sign review /CN=review-service peers 1 subjectAltName=URI:spiffe://example.com/review "$END" "$ASK"
  sign wrong  /CN=order-service  peers 1 "$END" "$WEB"                                              # 용도가 서버용
  sign rogue  /CN=order-service  rogue 1 "$END" "$ASK"                                              # 스스로 서명
  FROM=20261101000000Z TO=20261201000000Z; sign late /CN=order-service peers 0 "$END" "$ASK"; FROM='' TO=''
  p12 api inter; p12 order peers; p12 review peers; }
# 13-12: 회사가 기기에 더 넣어 둔 루트와, 그 루트로 그때그때 만든 인증서
corp() { sign corp '/O=Our Company/CN=Our Company Inspection' corp 1000 "$CA" "$USE"
  leaf fakeapi api.example.com corp 7; cat root.crt corp.crt > office.crt; }                        # office.crt: 회사 기기가 믿는 목록

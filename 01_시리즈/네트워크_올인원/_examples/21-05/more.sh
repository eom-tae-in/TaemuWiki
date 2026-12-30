# 21-05에서 더 쓰는 짧은 이름들.  21-01/lib.sh 다음에 . ../21-05/more.sh
# gql '물음' [curl 옵션]    GraphQL로 물어요
gql() { local q=$1; shift; put POST /graphql "{\"query\":\"$q\"}" "$@"; }
# deep 3      같은 물음을 세 번 겹쳐 적어요
deep() { local q=name i; for i in $(seq "$1"); do q="rentals(last: 5) { bike { riders { $q } } }"; done; echo "{ user(id: 1) { $q } }"; }
# soap 8      SOAP 봉투에 자전거 번호를 넣어 보내요
soap() { get /services -H 'Content-Type: text/xml' -d "<e:Envelope xmlns:e=\"http://schemas.xmlsoap.org/soap/envelope/\">
  <e:Body><GetBikeRequest xmlns=\"http://example.com/bike\"><id>$1</id></GetBikeRequest></e:Body></e:Envelope>"; }

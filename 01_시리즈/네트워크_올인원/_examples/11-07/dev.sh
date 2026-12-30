# . ../11-07/dev.sh 로 읽어요 (_examples/11-02에서)
DC="docker compose -f compose.yaml -f slow.yaml -f ../11-07/dev.yaml"
# delegate 172.28.62.41: example.com에 "dev는 이 서버에 물으세요"를 적어요
delegate() { update "update delete dev.example.com. NS
update delete ns1.dev.example.com. A
update add dev.example.com. 300 NS ns1.dev.example.com.
update add ns1.dev.example.com. 300 A $1"; }
# edit 's/60$/61/': dev1의 구역 파일을 고치고 다시 읽게 해요
edit() { $DC exec -T dev1 sh -c "sed -i '$1' /var/cache/bind/dev.zone && rndc reload dev.example.com"; }

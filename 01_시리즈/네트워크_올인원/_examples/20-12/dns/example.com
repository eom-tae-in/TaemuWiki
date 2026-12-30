$TTL 300
@    IN SOA ns1 admin 1 3600 600 86400 60
     IN NS  ns1
ns1  IN A   192.0.2.53
api     IN A 198.51.100.20       ; CDN의 엣지
origin  IN A 198.51.100.150      ; 우리 로드밸런서

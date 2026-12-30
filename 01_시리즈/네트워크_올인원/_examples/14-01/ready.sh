# 브라우저 상자를 켤 때 한 번: 연습용 루트를 믿게 하고, 먼 길이 필요하면 회선을 만들어요
N=sql:$HOME/.pki/nssdb; mkdir -p ~/.pki/nssdb
certutil -d $N -N --empty-password; certutil -d $N -A -t C,, -n practice -i /certs/root.crt
[ -n "$FAR" ] && exec bash /ex/14-01/tun.sh 10.99.0.10
sleep infinity

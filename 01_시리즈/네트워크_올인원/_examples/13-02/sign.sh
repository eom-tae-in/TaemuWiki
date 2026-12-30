# 컨테이너 안에서:  sh sign.sh <이름>   공개키 암호로 감추기와 서명하기
set -e
printf 'price=2000' > good.txt; printf 'price=9000' > bad.txt
case $1 in
  keys) openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out rsa.key 2>/dev/null
        openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -out ec.key
        for k in rsa ec; do openssl pkey -in $k.key -pubout -out $k.pub; done; ls ;;
  hide) openssl pkeyutl -encrypt -pubin -inkey rsa.pub -pkeyopt rsa_padding_mode:oaep -in good.txt -out hidden
        echo "암호문 $(wc -c < hidden)바이트"
        echo "개인 키로: $(openssl pkeyutl -decrypt -inkey rsa.key -pkeyopt rsa_padding_mode:oaep -in hidden)"
        head -c 300 /dev/zero > big; openssl pkeyutl -encrypt -pubin -inkey rsa.pub -pkeyopt rsa_padding_mode:oaep -in big -out /dev/null 2>&1 | grep -o 'data too large.*' ;;
  sign) openssl dgst -sha256 -sign ec.key -out sig good.txt; echo "서명 $(wc -c < sig)바이트"
        for f in good.txt bad.txt; do echo "$(cat $f): $(openssl dgst -sha256 -verify ec.pub -signature sig $f 2>&1 | head -1)"; done ;;
esac

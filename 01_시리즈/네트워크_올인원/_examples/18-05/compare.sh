# 같은 손님을 세 방식의 앱에 보내요.  상자 안에서 bash compare.sh thread|virtual|loop
L="java /ex/18-05/Load.java"
case $1 in
  thread)  bash /ex/18-04/shop.sh ;;
  virtual) bash /ex/18-04/shop.sh --spring.threads.virtual.enabled=true ;;
  loop)    JAR=/ex/18-05/flux/target/app.jar bash /ex/18-04/shop.sh ;;
esac
echo "일하는 스레드: $(curl -s localhost:8080/who)"; $L '/slow?ms=1000' 2000; $L /cpu 200
[ "$1" != loop ] || $L '/block?ms=1000' 40

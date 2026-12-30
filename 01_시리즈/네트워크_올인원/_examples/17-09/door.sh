# 파일로 된 문: 권한, 누가 왔는지, 문을 연 프로그램이 죽은 뒤.  상자 안에서 bash door.sh
cd /tmp; rm -f shop.sock; id mina >/dev/null 2>&1 || useradd mina
come() { su "$1" -s /bin/bash -c 'python3 -c "
import socket
try: socket.socket(socket.AF_UNIX).connect(\"/tmp/shop.sock\"); print(\"   들어갔어요\")
except OSError as e: print(\"  \", e)"'; }
java /ex/17-09/Door.java rw-rw---- & sleep 3
ls -l shop.sock
echo "mina가 두드려요"; come mina
echo "root가 두드려요"; come root; sleep 0.5
pkill -9 -f Door.java; wait 2>/dev/null
echo "문을 연 프로그램을 강제로 끝냈어요. 파일은 남아 있어요"; ls shop.sock; come root
echo "다시 열어 봐요"; java /ex/17-09/Door.java rw-rw---- 2>&1 | grep -m1 -o 'Address.*'
echo "파일을 지웠어요"; rm shop.sock; come root
java /ex/17-09/Door.java rw-rw---- & sleep 3; come root; sleep 0.5; pkill -f Door.java; rm shop.sock

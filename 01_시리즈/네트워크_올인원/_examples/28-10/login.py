"""로그인을 마친 사람의 표를 만들어요(진짜 서비스에서는 로그인 서버가 해요).  login.py mina"""
import sys, time
sys.path.insert(0, "/ex/28-10"); import gate
print(gate.sign(gate.KEY, {"user": sys.argv[1], "at": time.time()}))

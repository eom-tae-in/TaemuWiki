"""바깥의 컴퓨터가 안쪽 주소(10.0.10.87)를 출발지로 적어 redis의 문을 한 번 두드려요. 답은 진짜 app에게 가니 연결은 안 돼요"""
import socket

s = socket.socket(); s.settimeout(0.8); s.bind(("10.0.10.87", 0))
try: s.connect(("198.51.100.22", 6379)); print("연결됨")
except OSError as e: print("연결은 안 됨:", e)

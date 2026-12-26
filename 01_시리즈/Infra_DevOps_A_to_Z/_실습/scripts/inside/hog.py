# 메모리를 10MB씩 계속 잡아요
import time
hold = []
while True:
    hold.append(bytearray(10 * 1024 * 1024)); print(len(hold) * 10, "MB", flush=True); time.sleep(0.05)

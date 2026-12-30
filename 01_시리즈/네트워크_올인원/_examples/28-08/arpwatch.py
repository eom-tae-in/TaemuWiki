"""같은 망에서 오가는 ARP를 듣고, 어떤 IP의 MAC이 바뀌면 알려요.  arpwatch.py 초"""
import socket, sys, time

s = socket.socket(socket.AF_PACKET, socket.SOCK_RAW, socket.htons(0x0806)); known, end = {}, time.time() + float(sys.argv[1])
while time.time() < end:
    s.settimeout(max(0.01, end - time.time()))
    try: frame = s.recv(64)
    except OSError: break
    mac, ip = frame[22:28].hex(":"), socket.inet_ntoa(frame[28:32])                    # ARP를 보낸 쪽이 말하는 자기 MAC과 IP
    if ip != "0.0.0.0" and known.setdefault(ip, mac) != mac: print(f"알림: {ip}의 MAC이 {known[ip]}에서 {mac}(으)로 바뀜", flush=True); known[ip] = mac

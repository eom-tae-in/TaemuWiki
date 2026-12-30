"""call.py template|glue 횟수    결제 번호를 바꿔 가며 불러요. 주소를 틀로 넘길지, 이어 붙일지 골라요"""
import http.client, sys
how, times, c = sys.argv[1], int(sys.argv[2]), http.client.HTTPConnection("open", 8080, timeout=20)
for i in range(1, times + 1): c.request("POST", f"/call/{how}/{i}"); c.getresponse().read()
print(f"{how} {times}번")

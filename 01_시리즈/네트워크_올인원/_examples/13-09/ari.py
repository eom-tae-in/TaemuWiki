"""언제 갱신하면 좋은지 인증 기관에 물어봐요(RFC 9773). certbot이 하는 일을 손으로 해 보는 거예요."""
import base64, json, sys, requests
from cryptography import x509

CA = "https://pebble:14000/dir"
b64 = lambda raw: base64.urlsafe_b64encode(raw).rstrip(b"=").decode()

cert = x509.load_pem_x509_certificate(open(f"/etc/letsencrypt/live/{sys.argv[1]}/cert.pem", "rb").read())
issuer = cert.extensions.get_extension_for_class(x509.AuthorityKeyIdentifier).value.key_identifier
serial = cert.serial_number.to_bytes(cert.serial_number.bit_length() // 8 + 1)

url = requests.get(CA).json()["renewalInfo"]
reply = requests.get(f"{url}/{b64(issuer)}.{b64(serial)}")          # 누가 발급했나.일련번호
print("인증서 기간:", cert.not_valid_before_utc.date(), "부터", cert.not_valid_after_utc.date())
print("갱신할 때  :", json.dumps(reply.json().get("suggestedWindow", reply.json())))
print("다시 묻기  :", reply.headers.get("Retry-After"), "초 뒤")

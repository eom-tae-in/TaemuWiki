// 첫 패킷(Initial)은 누구나 열 수 있다는 것을, 표준 문서의 예시 패킷으로 확인해요.
// initial.hex는 RFC 9001 부록 A.2의 1,200바이트짜리 패킷이에요. 실행: go run initial.go
package main

import (
	"bytes"
	"crypto/aes"
	"crypto/cipher"
	"crypto/hkdf"
	"crypto/sha256"
	"encoding/binary"
	"encoding/hex"
	"fmt"
	"log"
	"os"
	"strings"
)

func must[T any](v T, err error) T {
	if err != nil {
		log.Fatal(err)
	}
	return v
}

// TLS 1.3이 열쇠를 뽑는 방법(HKDF-Expand-Label)이에요. 이름마다 다른 값이 나와요
func label(secret []byte, name string, size int) []byte {
	info := binary.BigEndian.AppendUint16(nil, uint16(size))
	info = append(info, byte(len("tls13 ")+len(name)))
	info = append(info, "tls13 "+name...)
	return must(hkdf.Expand(sha256.New, secret, string(append(info, 0)), size))
}

func main() {
	text := strings.Join(strings.Fields(string(must(os.ReadFile("initial.hex")))), "")
	p := must(hex.DecodeString(text))

	// 1. 재료는 둘뿐이에요. 표준에 적힌 값과, 패킷 겉에 보이는 연결 이름
	salt := must(hex.DecodeString("38762cf7f55934b34d179ae6a4c80cadccbb7f0a"))
	name := p[6 : 6+int(p[5])]
	client := label(must(hkdf.Extract(sha256.New, name, salt)), "client in", 32)
	key, iv, hp := label(client, "quic key", 16), label(client, "quic iv", 12), label(client, "quic hp", 16)
	fmt.Printf("연결 이름   %x\n내용 열쇠   %x\n헤더 열쇠   %x\n", name, key, hp)

	// 2. 헤더의 가림막을 걷어요. 번호 칸은 18번째 바이트부터 4바이트예요
	fmt.Printf("받은 헤더   첫 바이트 %02x, 번호 칸 %x\n", p[0], p[18:22])
	mask := make([]byte, 16)
	must(aes.NewCipher(hp)).Encrypt(mask, p[22:38]) // 암호문의 일부를 견본으로 써요
	p[0] ^= mask[0] & 0x0f
	for i := range 4 {
		p[18+i] ^= mask[1+i]
	}
	fmt.Printf("걷은 헤더   첫 바이트 %02x, 번호 칸 %x\n", p[0], p[18:22])

	// 3. 번호와 iv를 섞어 내용을 풀어요
	for i := range 4 {
		iv[8+i] ^= p[18+i]
	}
	body := must(must(cipher.NewGCM(must(aes.NewCipher(key)))).Open(nil, iv, p[22:], p[:22]))
	at := bytes.Index(body, []byte("example"))
	fmt.Printf("풀린 내용   %d바이트, 도메인 이름 %q\n", len(body), body[at:at+11])
}

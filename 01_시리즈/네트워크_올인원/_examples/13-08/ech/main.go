// ECH를 한 프로그램 안에서 시험해요. 서버와 손님이 모두 127.0.0.1:8443에서만 이야기해요.
//
//	go run . plain   이름을 그대로 보내요
//	go run . ech     진짜 이름을 숨겨요
//	go run . stale   옛 열쇠로 숨겼다가 거절당하고, 새 열쇠를 받아 다시 해요
package main

import (
	"crypto/ecdh"
	"crypto/rand"
	"crypto/tls"
	"crypto/x509"
	"errors"
	"fmt"
	"net"
	"os"
)

const (
	secret = "api.example.com" // 진짜로 가려는 이름
	cover  = "cdn.example.com" // 겉에 적는 이름
)

func main() {
	mode := "ech"
	if len(os.Args) > 1 {
		mode = os.Args[1]
	}
	now, old := newKey(2), newKey(1)
	go serve(open(), now)

	config := &tls.Config{ServerName: secret, RootCAs: root(), MinVersion: tls.VersionTLS13}
	switch mode {
	case "ech":
		config.EncryptedClientHelloConfigList = len16(now.Config)
	case "stale":
		config.EncryptedClientHelloConfigList = len16(old.Config)
	}
	err := call(config)
	var rejected *tls.ECHRejectionError
	if errors.As(err, &rejected) {
		fmt.Println("손님: 거절당함. 새 열쇠를 받아 다시 보내요")
		config.EncryptedClientHelloConfigList = rejected.RetryConfigList
		err = call(config)
	}
	if err != nil {
		fmt.Println("손님:", err)
	}
}

// newKey는 ECH에 쓸 열쇠 한 쌍과, DNS에 올릴 설정(ECHConfig)을 만들어요. 바이트의 순서는 RFC 9849의 4절이에요.
func newKey(id byte) tls.EncryptedClientHelloKey {
	key, err := ecdh.X25519().GenerateKey(rand.Reader)
	check(err)
	body := []byte{id, 0x00, 0x20}                         // 설정 번호, X25519
	body = append(body, len16(key.PublicKey().Bytes())...) // 공개 키
	body = append(body, len16([]byte{0, 1, 0, 1})...)      // HKDF-SHA256, AES-128-GCM
	body = append(body, 32, byte(len(cover)))              // 이름을 32바이트까지 채워 보내요
	body = append(append(body, cover...), 0, 0)            // 겉에 적을 이름, 더 붙이는 것 없음
	config := append([]byte{0xfe, 0x0d}, len16(body)...)   // ECH의 확장 번호
	return tls.EncryptedClientHelloKey{Config: config, PrivateKey: key.Bytes(), SendAsRetry: true}
}

// len16은 앞에 두 바이트짜리 길이를 붙여요.
func len16(b []byte) []byte { return append([]byte{byte(len(b) >> 8), byte(len(b))}, b...) }

func open() net.Listener {
	door, err := net.Listen("tcp", "127.0.0.1:8443")
	check(err)
	return door
}

func serve(tcp net.Listener, key tls.EncryptedClientHelloKey) {
	api, err := tls.LoadX509KeyPair("/certs/api.chain", "/certs/api.key")
	check(err)
	wild, err := tls.LoadX509KeyPair("/certs/wild.chain", "/certs/wild.key") // 겉 이름의 인증서
	check(err)
	door := tls.NewListener(tcp, &tls.Config{
		MinVersion:               tls.VersionTLS13,
		EncryptedClientHelloKeys: []tls.EncryptedClientHelloKey{key},
		GetCertificate: func(h *tls.ClientHelloInfo) (*tls.Certificate, error) {
			if h.ServerName == secret {
				return &api, nil
			}
			return &wild, nil
		},
	})
	for {
		c, err := door.Accept()
		check(err)
		conn := c.(*tls.Conn)
		if conn.Handshake() == nil {
			s := conn.ConnectionState()
			fmt.Printf("서버: 이름 %s, ECH %v\n", s.ServerName, s.ECHAccepted)
			fmt.Fprint(conn, "ok")
		}
		conn.Close()
	}
}

func call(config *tls.Config) error {
	conn, err := tls.Dial("tcp", "127.0.0.1:8443", config)
	if err != nil {
		return err
	}
	defer conn.Close()
	conn.Read(make([]byte, 2))
	return nil
}

func root() *x509.CertPool {
	pem, err := os.ReadFile("/certs/root.crt")
	check(err)
	pool := x509.NewCertPool()
	pool.AppendCertsFromPEM(pem)
	return pool
}

func check(err error) {
	if err != nil {
		panic(err)
	}
}

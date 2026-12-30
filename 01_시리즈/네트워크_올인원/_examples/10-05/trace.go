package main

import (
	"context"
	"fmt"
	"os"
	"strings"
	"sync"
	"time"

	"github.com/quic-go/quic-go"
	"github.com/quic-go/quic-go/qlog"
	"github.com/quic-go/quic-go/qlogwriter"
)

// tracer는 LOG=1일 때 QUIC 패킷과 손실 판단을, LOG=2일 때 혼잡 창을 한 줄씩 보여 줘요. 암호를 푼 뒤의 내용이라 tcpdump로는 볼 수 없는 것들이에요
func tracer() func(context.Context, bool, quic.ConnectionID) qlogwriter.Trace {
	if os.Getenv("LOG") == "" {
		return nil
	}
	return func(context.Context, bool, quic.ConnectionID) qlogwriter.Trace { return &printer{start: time.Now()} }
}

type printer struct {
	start  time.Time
	mu     sync.Mutex
	window int
}

func (p *printer) AddProducer() qlogwriter.Recorder { return p }
func (p *printer) SupportsSchemas(string) bool      { return true }
func (p *printer) Close() error                     { return nil }
func (p *printer) say(format string, a ...any) {
	p.mu.Lock()
	defer p.mu.Unlock()
	fmt.Printf("%s  %s\n", ms(p.start), fmt.Sprintf(format, a...))
}

func (p *printer) RecordEvent(e qlogwriter.Event) {
	if os.Getenv("LOG") == "2" {
		switch e := e.(type) {
		case qlog.MetricsUpdated:
			if e.CongestionWindow != 0 && e.CongestionWindow != p.window {
				p.window = e.CongestionWindow
				p.say("혼잡 창 %6d바이트, 확인을 기다리는 것 %6d바이트", e.CongestionWindow, e.BytesInFlight)
			}
		case qlog.PacketLost:
			p.say("잃음으로 판단: %d번 (%s)", e.Header.PacketNumber, e.Trigger)
		}
		return
	}
	switch e := e.(type) {
	case qlog.PacketSent:
		p.say("보냄 %-9s %3d번 %4d바이트  %s", kind(e.Header), e.Header.PacketNumber, e.Raw.Length, list(e.Frames))
	case qlog.PacketReceived:
		p.say("받음 %-9s %3d번 %4d바이트  %s", kind(e.Header), e.Header.PacketNumber, e.Raw.Length, list(e.Frames))
	case qlog.PacketLost:
		p.say("잃음으로 판단: %s %d번 (%s)", kind(e.Header), e.Header.PacketNumber, e.Trigger)
	case qlog.SpuriousLoss:
		p.say("잃은 줄 알았던 %d번이 늦게 왔대요 (번호로 %d개, 시간으로%s 늦음)", e.PacketNumber, e.PacketReordering, fmt.Sprintf("%4.0fms", float64(e.TimeReordering.Microseconds())/1000))
	case qlog.PTOCountUpdated:
		if e.PTOCount > 0 {
			p.say("확인이 너무 안 와서 재촉해요 (%d번째)", e.PTOCount)
		}
	}
}

func kind(h qlog.PacketHeader) string {
	return map[string]string{"initial": "Initial", "handshake": "Handshake", "0RTT": "0-RTT", "1RTT": "1-RTT", "retry": "Retry"}[string(h.PacketType)]
}

func list(frames []qlog.Frame) string {
	var out []string
	for _, f := range frames {
		switch f := f.Frame.(type) {
		case *qlog.StreamFrame:
			out = append(out, fmt.Sprintf("STREAM(%d, %d~%d)", f.StreamID, f.Offset, f.Offset+f.Length))
		case *qlog.CryptoFrame:
			out = append(out, fmt.Sprintf("CRYPTO(%d~%d)", f.Offset, f.Offset+f.Length))
		case *qlog.AckFrame:
			var r []string
			for _, a := range f.AckRanges {
				if a.Smallest == a.Largest {
					r = append(r, fmt.Sprint(a.Largest))
				} else {
					r = append(r, fmt.Sprintf("%d~%d", a.Smallest, a.Largest))
				}
			}
			out = append(out, "ACK("+strings.Join(r, ", ")+")")
		case *qlog.PaddingFrame:
			out = append(out, fmt.Sprintf("PADDING %d", f.Length))
		default:
			name := fmt.Sprintf("%T", f)
			out = append(out, strings.TrimSuffix(name[strings.LastIndex(name, ".")+1:], "Frame"))
		}
	}
	return strings.Join(out, ", ")
}

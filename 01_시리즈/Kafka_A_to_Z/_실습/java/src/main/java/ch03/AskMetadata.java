package ch03;

import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.*;
import org.apache.kafka.common.protocol.ByteBufferAccessor;
import org.apache.kafka.common.requests.*;

/** 처음 적은 주소에 직접 붙어서, 브로커가 "앞으로 이 주소로 오세요"라고 돌려주는 목록을 그대로 봐요. */
public class AskMetadata {
    public static void main(String[] args) throws Exception {
        for (String address : args) {
            System.out.println("처음 적은 주소    " + address);
            // #region ask
            var request = MetadataRequest.Builder.allTopics().build((short) 12);
            var answer = ask(address, request);
            for (var b : answer.brokers())
                say("돌려받은 주소     %s:%d (브로커 %d)", b.host(), b.port(), b.id());
            for (var topic : answer.topicMetadata())
                for (var p : topic.partitionMetadata())
                    say("%s 파티션 %d의 리더  브로커 %d",
                            topic.topic(), p.partition(), p.leaderId.orElse(-1));
            // #endregion
        }
    }

    static void say(String format, Object... args) { System.out.printf(format + "%n", args); }

    /** 연결 하나에 요청 하나를 쓰고 답 하나를 읽어요. 앞의 4바이트는 길이예요. */
    static MetadataResponse ask(String address, MetadataRequest request) throws IOException {
        int colon = address.lastIndexOf(':');
        try (var socket = new Socket(address.substring(0, colon), Integer.parseInt(address.substring(colon + 1)))) { return ask(socket, request); }
    }

    private static MetadataResponse ask(Socket socket, MetadataRequest request) throws IOException {
        var header = new RequestHeader(request.apiKey(), request.version(), "ask-metadata", 1);
        ByteBuffer body = request.serializeWithHeader(header);
        var out = new DataOutputStream(socket.getOutputStream());
        out.writeInt(body.remaining()); out.write(body.array(), body.arrayOffset() + body.position(), body.remaining()); out.flush();
        var in = new DataInputStream(socket.getInputStream());
        byte[] reply = new byte[in.readInt()]; in.readFully(reply);
        var buffer = ByteBuffer.wrap(reply);
        ResponseHeader.parse(buffer, header.apiKey().responseHeaderVersion(header.apiVersion()));
        return MetadataResponse.parse(new ByteBufferAccessor(buffer), request.version());
    }
}

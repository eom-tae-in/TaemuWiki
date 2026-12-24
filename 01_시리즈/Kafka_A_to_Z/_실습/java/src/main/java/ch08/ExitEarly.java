package ch08;

import static lab.Lab.*;

import org.apache.kafka.clients.producer.ProducerRecord;

/** 세 건을 send하고 바로 끝내요. halt는 갑자기 꺼짐, return은 결과를 안 보고 끝냄, close는 제대로 닫음이에요. */
public class ExitEarly {
    public static void main(String[] args) throws Exception {
        if (args.length == 2) { child(args[0], args[1]); return; }
        for (String how : new String[] {"halt", "close"}) {
            String topic = topic("exit", 1);
            new ProcessBuilder(ProcessHandle.current().info().command().orElseThrow(), "-XX:TieredStopAtLevel=1", "-Djava.io.tmpdir=" + System.getProperty("java.io.tmpdir"), "-cp", System.getProperty("java.class.path"), "ch08.ExitEarly", how, topic)
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor();
            say("%-5s로 끝냄 → send 3번, 저장된 줄 %d", how, end(topic, 0));
        }
    }

    static void child(String how, String topic) {
        var producer = producer("linger.ms", 2000);
        // #region exit
        for (int i = 1; i <= 3; i++) producer.send(new ProducerRecord<>(topic, "A:R" + i, "E" + i));
        if (how.equals("close")) producer.close();        // 남은 것을 보내고, 답을 기다린 뒤 닫아요
        Runtime.getRuntime().halt(0);                     // 전원이 나간 것처럼 끝내요
        // #endregion
    }
}

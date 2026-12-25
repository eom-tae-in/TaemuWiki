package ch46;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** 이벤트를 듣는 쪽에 차례로 나눠 주는 작은 길. 지나간 것을 적어 둬요. */
public class Bus {
    final Map<String, List<Consumer<String>>> ears = new HashMap<>(); public final Map<String, List<String>> log = new HashMap<>();
    public void on(String event, Consumer<String> work) { ears.computeIfAbsent(event, k -> new ArrayList<>()).add(work); }
    public void say(String event, String id) { log.computeIfAbsent(id, k -> new ArrayList<>()).add(event); ears.getOrDefault(event, List.of()).forEach(e -> e.accept(id)); }
}

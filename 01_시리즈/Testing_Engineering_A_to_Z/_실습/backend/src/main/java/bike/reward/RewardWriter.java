package bike.reward;

import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** 보내는 쪽. 이벤트를 글자로 바꿔요. */
@Component
public class RewardWriter {
    private final JsonMapper json;
    public RewardWriter(JsonMapper json) { this.json = json; }
    public String write(RewardEvent e) { return json.writeValueAsString(e); }
}

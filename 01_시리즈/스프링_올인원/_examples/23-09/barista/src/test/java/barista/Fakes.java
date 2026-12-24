package barista;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import reactor.core.publisher.Flux;

/** 모델 없이 우리 코드만 시험해요. 모델이 "이렇게 말했다 치고" 그다음이 맞는지를 봐요. */
@TestConfiguration(proxyBeanMethods = false)
class Fakes {
    @Bean
    ScriptedModel chatModel() {
        return new ScriptedModel();
    }

    /** 글자 수만 보는 엉터리 임베딩. 저장과 검색의 길만 확인해요. */
    @Bean
    EmbeddingModel embeddingModel() {
        return new EmbeddingModel() {
            @Override
            public EmbeddingResponse call(EmbeddingRequest request) {
                var results = new ArrayList<Embedding>();
                request.getInstructions().forEach(text -> results.add(new Embedding(vector(text), results.size())));
                return new EmbeddingResponse(results);
            }

            @Override
            public float[] embed(Document document) {
                return vector(document.getText());
            }

            private float[] vector(String text) {
                var vector = new float[1024];
                vector[0] = 1;
                vector[text.length() % 1024] += 1;
                return vector;
            }
        };
    }

    static class ScriptedModel implements ChatModel {
        final List<Prompt> prompts = new ArrayList<>();
        private final Deque<Supplier<AssistantMessage>> script = new ArrayDeque<>();

        void willSay(String text) {
            script.add(() -> new AssistantMessage(text));
        }

        void willCall(String tool, String arguments) {
            script.add(() -> AssistantMessage.builder().content("").toolCalls(List.of(new ToolCall("call-1", "function", tool, arguments))).build());
        }

        void willFail() {
            script.add(() -> {
                throw new IllegalStateException("모델 서버가 꺼졌어요");
            });
        }

        void forget() {
            prompts.clear();
            script.clear();
        }

        /** 이게 없으면 도구가 조용히 안 불려요. */
        @Override
        public ChatOptions getOptions() {
            return ToolCallingChatOptions.builder().build();
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            prompts.add(prompt);
            return new ChatResponse(List.of(new Generation(script.remove().get())),
                    ChatResponseMetadata.builder().usage(new DefaultUsage(80, 20)).build());
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            return Flux.defer(() -> Flux.just(call(prompt)));
        }
    }
}

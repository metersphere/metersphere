package io.metersphere.ai.engine;

import io.metersphere.ai.engine.common.AIChatClient;
import io.metersphere.ai.engine.common.AIChatOptions;
import io.metersphere.ai.engine.common.AIRegister;
import io.metersphere.ai.engine.holder.ChatClientHolder;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.context.support.GenericApplicationContext;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ChatToolEngineTest {

    @Test
    void includesDefaultConversationInThePrompt() {
        try (var context = new GenericApplicationContext()) {
            context.registerBean(TestChatClient.class, TestChatClient::new);
            context.refresh();
            new ChatClientHolder(context);

            ChatToolEngine.Builder builder = ChatToolEngine.builder("test-chat-tool-engine", new AIChatOptions())
                    .system("system instructions")
                    .addMemory("default", "previous message")
                    .addMemory("other", "other conversation message")
                    .prompt("new message");

            assertThat(builder.executeStream().collectList().block(Duration.ofSeconds(5)))
                    .containsExactly("streamed ", "reply");
            assertThat(builder.prompt("follow-up").execute()).isEqualTo("""
                    SYSTEM: system instructions
                    USER: previous message
                    USER: new message
                    ASSISTANT: streamed reply
                    USER: follow-up""");
        }
    }

    @AIRegister("test-chat-tool-engine")
    private static class TestChatClient extends AIChatClient {

        @Override
        public ChatClient chatClient(AIChatOptions options) {
            return ChatClient.create(chatModel(options));
        }

        @Override
        public ChatModel chatModel(AIChatOptions options) {
            return new ChatModel() {
                @Override
                public ChatResponse call(Prompt prompt) {
                    String messages = prompt.getInstructions().stream()
                            .map(message -> message.getMessageType() + ": " + message.getText())
                            .collect(Collectors.joining("\n"));
                    return response(messages);
                }

                @Override
                public Flux<ChatResponse> stream(Prompt prompt) {
                    return Flux.just(response("streamed "), response("reply"));
                }
            };
        }

        private ChatResponse response(String text) {
            return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
        }
    }
}

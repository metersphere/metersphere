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
import org.springframework.context.support.GenericApplicationContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ChatToolEngineTest {

    @Test
    void includesDefaultConversationInThePrompt() {
        try (var context = new GenericApplicationContext()) {
            context.registerBean(TestChatClient.class, TestChatClient::new);
            context.refresh();
            new ChatClientHolder(context);

            String response = ChatToolEngine.builder("test-chat-tool-engine", new AIChatOptions())
                    .addMemory("default", "previous message")
                    .prompt("new message")
                    .execute();

            assertThat(response).contains("previous message");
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
            return prompt -> {
                var message = new AssistantMessage(prompt.getSystemMessage().getText());
                return new ChatResponse(List.of(new Generation(message)));
            };
        }
    }
}

package com.agenticai.agenticaidemo.controller;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SimpleChatController {

    private final ChatClient chatClient;

    public SimpleChatController(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    @GetMapping("/ai/chat")
    String generation(
            @RequestParam(value = "message", defaultValue = "Hello LLM") String userInput,
            @RequestParam(value = "conversationId", defaultValue = "001") String conversationId) {
        var result = this.chatClient.prompt("provide succinct answers.")
                .user(userInput)
                .advisors(a -> a.param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, conversationId))
                .call()
                .content();

        return result;
    }
}

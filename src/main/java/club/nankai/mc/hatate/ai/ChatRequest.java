package club.nankai.mc.hatate.ai;

import java.util.List;

/**
 * OpenAI-compatible request body (extended).
 */
public class ChatRequest {
    public String model;
    public List<ChatMessage> messages;
    public Integer max_tokens;
    public Double temperature;
    public Double top_p;
    public Double presence_penalty;
    public Double frequency_penalty;

    public ChatRequest(String model, List<ChatMessage> messages) {
        this.model = model;
        this.messages = messages;
    }
}
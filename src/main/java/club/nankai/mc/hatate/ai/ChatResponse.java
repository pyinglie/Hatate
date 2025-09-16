package club.nankai.mc.hatate.ai;

import java.util.List;

/**
 * Unified response model (OpenAI-like) with usage.
 */
public class ChatResponse {

    public String id;
    public Long created;
    public String model;
    public List<Choice> choices;
    public Usage usage;
    public Error error;

    public static ChatResponse error(String msg, String type) {
        ChatResponse cr = new ChatResponse();
        Error e = new Error();
        e.message = msg;
        e.type = type;
        cr.error = e;
        return cr;
    }

    public static ChatResponse single(String text, String model, String finishReason) {
        ChatResponse cr = new ChatResponse();
        cr.model = model;
        cr.created = System.currentTimeMillis() / 1000;
        Choice ch = new Choice();
        ch.index = 0;
        ch.finish_reason = finishReason == null ? "stop" : finishReason;
        Message m = new Message();
        m.role = "assistant";
        m.content = text;
        ch.message = m;
        cr.choices = java.util.List.of(ch);
        return cr;
    }

    public boolean hasError() {
        return error != null;
    }

    public String firstContent() {
        if (choices != null && !choices.isEmpty() && choices.get(0).message != null) {
            return choices.get(0).message.content;
        }
        return null;
    }

    public String content() {
        return firstContent();
    }

    public static class Choice {
        public Integer index;
        public Message message;
        public String finish_reason;
    }

    public static class Message {
        public String role;
        public String content;
    }

    public static class Usage {
        public Integer prompt_tokens;
        public Integer completion_tokens;
        public Integer total_tokens;
    }

    public static class Error {
        public String message;
        public String type;
    }
}
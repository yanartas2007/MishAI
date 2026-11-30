package com.mishai.assistant.llm;

import com.mishai.assistant.tools.ToolCall;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

// это кароче иммитация нейронки. мне просто лень пока апи подключать
public class FakeLlmGateway implements LlmGateway {

    private static final Logger log = LoggerFactory.getLogger(FakeLlmGateway.class);

    private final Deque<ChatResponse> scripted = new ArrayDeque<>();
    private final Function<ChatRequest, ChatResponse> fallback;

    public FakeLlmGateway() {
        this(req -> new ChatResponse(
                "FakeLlmGateway: сценарий пуст, получил " + req.messages().size() + " сообщений",
                List.of(),
                new Usage(0, 0, 0)));
    }

    public FakeLlmGateway(Function<ChatRequest, ChatResponse> fallback) {
        this.fallback = fallback;
    }

    public FakeLlmGateway enqueue(ChatResponse response) {
        scripted.addLast(response);
        return this;
    }

    public FakeLlmGateway enqueueText(String content) {
        return enqueue(new ChatResponse(content, List.of(), new Usage(10, 10, 20)));
    }

    public FakeLlmGateway enqueueToolCall(String callId, String toolName, Map<String, Object> args) {
        return enqueue(new ChatResponse(
                "",
                List.of(new ToolCall(callId, toolName, args)),
                new Usage(10, 5, 15)));
    }

    @Override
    public ChatResponse chat(ChatRequest request) throws LlmGatewayException {
        ChatResponse next = scripted.pollFirst();
        if (next != null) {
            log.debug("FakeLlmGateway -> scripted: content='{}' toolCalls={}",
                    next.content(), next.toolCalls().size());
            return next;
        }
        ChatResponse fb = fallback.apply(request);
        log.debug("FakeLlmGateway -> fallback: content='{}'", fb.content());
        return fb;
    }

    public int pendingScripted() {
        return scripted.size();
    }
}
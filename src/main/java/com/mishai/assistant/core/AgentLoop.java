package com.mishai.assistant.core;

public class AgentLoop {

//    private static final Logger log = LoggerFactory.getLogger(AgentLoop.class);

//    private final LlmGateway gateway;
//    private final ToolRegistry tools;
//    private final ContextManager context;
//    private final int maxIterations;

//    public AgentLoop(LlmGateway gateway, ToolRegistry tools, ContextManager context, int maxIterations) {
//        this.gateway = gateway;
//        this.tools = tools;
//        this.context = context;
//        this.maxIterations = maxIterations;
//    }

//    public AgentResponse run(String userInput) {
//        context.appendUserMessage(userInput);
//
//        for (int iteration = 0; iteration < maxIterations; iteration++) {
//            log.debug("agent iteration {}", iteration);
//
//            context.maybeCompact();
//
//            ChatRequest request = new ChatRequest(context.messages(), tools.definitions());
//
//            ChatResponse response;
//            try {
//                response = gateway.chat(request);
//            } catch (LlmGatewayException e) {
//                log.error("LLM gateway call failed", e);
//                return AgentResponse.error("LLM gateway недоступен: " + e.getMessage());
//            }
//
//            if (!response.hasToolCalls()) {
//                context.appendAssistantMessage(response.content());
//                return AgentResponse.ok(response.content());
//            }
//
//            context.appendAssistantToolCalls(response.content(), response.toolCalls());
//
//            for (ToolCall call : response.toolCalls()) {
//                log.debug("tool call {} {}", call.name(), call.id());
//                ToolResult result = tools.execute(call);
//                context.appendToolResult(call.id(), call.name(), result);
//                if (result.isError()) {
//                    log.warn("tool {} returned error: {}", call.name(), result.output());
//                }
//            }
//        }
//        log.warn("max iterations ({}) reached, forcing final answer", maxIterations);
//        ChatResponse finalResponse = gateway.chat(new ChatRequest(context.messages(), List.of()));
//        context.appendAssistantMessage(finalResponse.content());
//        return AgentResponse.ok(finalResponse.content());
//    }
}
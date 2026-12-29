package com.example.harnness.Models.Llm.Advisor;

import com.example.harnness.Models.Llm.DynamicToolSession;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

@Slf4j
public class DynamicToolCallingAdvisor extends ToolCallingAdvisor {

    private final DynamicToolSession session;
    private final AtomicInteger iteration = new AtomicInteger();

    public DynamicToolCallingAdvisor(DynamicToolSession session) {
        super(new FeedbackToolCallingManager(), DEFAULT_TOOL_EXECUTION_ELIGIBILITY_CHECKER, DEFAULT_ORDER, true);
        this.session = session;
    }

    @Override
    protected ChatClientRequest doBeforeCall(ChatClientRequest request, CallAdvisorChain chain) {
        return withCurrentTools(request);
    }

    @Override
    protected ChatClientRequest doBeforeStream(ChatClientRequest request, StreamAdvisorChain chain) {
        return withCurrentTools(request);
    }

    private ChatClientRequest withCurrentTools(ChatClientRequest request) {
        if (!(request.prompt().getOptions() instanceof ToolCallingChatOptions options)) {
            return request;
        }
        List<org.springframework.ai.tool.ToolCallback> tools = session.snapshot();
        int currentIteration = iteration.incrementAndGet();
        log.debug(
                "Dynamic tool iteration={}, tools={}, messages={}",
                currentIteration,
                tools.size(),
                request.prompt().getInstructions().size());
        ToolCallingChatOptions nextOptions =
                options.mutate().toolCallbacks(tools).build();
        Prompt prompt = new Prompt(request.prompt().getInstructions(), nextOptions);
        return request.mutate().prompt(prompt).build();
    }
}

package com.example.harnness.Models.Llm.Providers;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.core.env.Environment;
import org.springframework.web.client.RestClient;

import com.example.harnness.Models.Llm.LlmOptionsMapper;
import com.example.harnness.Models.Llm.Advisor.MainAdvisor;
import com.example.harnness.Models.Llm.Contracts.Llm;
import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RequiredArgsConstructor 
public class OpenAiFormat implements Llm{

    private final Environment environment;
    private final LlmOptionsMapper llmOptionsMapper;
    private List<ChatResponse> chunkList = new ArrayList<>();
    
    @Override
    public List<String> list(String provider) {

        String baseUrl = environment.getRequiredProperty(
                provider + ".base_url"
        );

        String apiKey = environment.getRequiredProperty(
                provider + ".api_key"
        );

        RestClient restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .build();

        JsonNode response = restClient.get()
            .uri("/models")
            .retrieve()
            .body(JsonNode.class);

        if (response == null || !response.has("data")) {
            return List.of();
        }

        return response.get("data").findValuesAsText("id");
    }

    @Override
    public Flux<LlmResponse> call(
        String provider,
        String system_prompt,
        String user_prompt,
        LlmOptions options,
        List<Advisor> advisor,
        List<ToolCallback> tools
    ) {

        String baseUrl = environment.getRequiredProperty(
                provider + ".base_url"
        );

        String apiKey = environment.getRequiredProperty(
                provider + ".api_key"
        );

        String chatBaseUrl = baseUrl.endsWith("/v1")
                ? baseUrl.substring(0, baseUrl.length() - 3)
                : baseUrl;

        OpenAiApi openAiApi = OpenAiApi.builder()
            .baseUrl(chatBaseUrl)
            .apiKey(apiKey)
            .build();

        OpenAiChatModel openAiChatModel = OpenAiChatModel.builder()
        .openAiApi(openAiApi)
        .build();

        List<Advisor> advisors = new ArrayList<>();
        advisors.add(new MainAdvisor());

        if(!advisor.isEmpty() && advisor !=null){
            advisors.addAll(advisor);
        }

        if(tools == null){
            tools = new ArrayList<>();
        }

        ChatClient chatClient = ChatClient.builder(openAiChatModel).build();
        return chatClient.prompt()
                .system(system_prompt)
                .user(user_prompt)
                .options(llmOptionsMapper.toOpenAiChatOptions(options))
                .toolCallbacks(tools)
                .advisors(advisors)
                .stream()
                .chatResponse()
                .doOnNext(this::everyResponse)
                .mapNotNull(this::customResponse)
                .concatWith(Mono.defer(() -> Mono.just(lastResponse())));
    }

    private void everyResponse(ChatResponse chunk){
        chunkList.add(
            chunk
        );
    }

    private LlmResponse customResponse(ChatResponse response){
        return LlmResponse.builder()
                    .metadata(false)
                    .text(response.getResult().getOutput().getText())
                    .build();
    }

    private LlmResponse lastResponse(){

        ChatResponse lastResponse = chunkList.get(chunkList.size()-1);

        return LlmResponse.builder()
                        .metadata(true)
                        .native_tokens(lastResponse.getMetadata().getUsage().getNativeUsage())
                        .input_tokens(lastResponse.getMetadata().getUsage().getPromptTokens())
                        .output_tokens(lastResponse.getMetadata().getUsage().getCompletionTokens())
                        .build();
    }
}

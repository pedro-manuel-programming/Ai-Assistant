package com.example.harnness.WorkFlow;

import org.springframework.stereotype.Service;

import com.example.harnness.Models.Llm.Contracts.LlmOptions;

@Service
public class LlmInference {

    public void inference(
        String user, 
        String path, 
        String model,
        String systemPrompt,
        String userPrompt,
        LlmOptions options
    ){
        
        
    }

}

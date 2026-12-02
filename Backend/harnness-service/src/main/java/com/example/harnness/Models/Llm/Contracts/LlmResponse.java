package com.example.harnness.Models.Llm.Contracts;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter 
@Setter
@Builder 
public class LlmResponse {
    boolean metadata; //if is true the response just contain metadata like tokens etec.
    String text;
    Object native_tokens;
    int input_tokens;
    int output_tokens;
}

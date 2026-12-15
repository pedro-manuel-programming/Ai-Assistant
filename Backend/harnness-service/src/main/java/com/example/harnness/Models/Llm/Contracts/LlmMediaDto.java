package com.example.harnness.Models.Llm.Contracts;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class LlmMediaDto {
    private String mediaType;
    private String data;
    private String url;
    private String name;
}

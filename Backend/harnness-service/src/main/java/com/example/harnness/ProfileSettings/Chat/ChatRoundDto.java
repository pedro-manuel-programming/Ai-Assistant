package com.example.harnness.ProfileSettings.Chat;

import jakarta.validation.constraints.NotBlank;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class ChatRoundDto {

    @NotBlank
    private String questionContent;

    private String responseContent;

    private List<AttachmentDto> attachments = List.of();
}

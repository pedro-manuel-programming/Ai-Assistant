package com.example.harnness.ProfileSettings.Chat;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AttachmentDto {
    private String reference;
    private String path;
    private boolean uploaded;
    private boolean document;
}

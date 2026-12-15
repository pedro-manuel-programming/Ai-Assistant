package com.example.harnness.Tools.Native;

import java.util.List;

public record NativeToolDto(Long id, String name, String description, List<NativeToolParameterDto> parameters) {
    public NativeToolDto(String name, String description) {
        this(null, name, description, List.of());
    }
}

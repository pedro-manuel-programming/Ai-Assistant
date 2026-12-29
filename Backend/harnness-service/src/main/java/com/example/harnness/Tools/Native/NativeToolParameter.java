package com.example.harnness.Tools.Native;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "native_tool_parameters",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_native_tool_parameter_name",
                        columnNames = {"native_tool_id", "name"}))
@Getter
@Setter
@NoArgsConstructor
public class NativeToolParameter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String name;

    private String value;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "native_tool_id", nullable = false)
    private NativeTool nativeTool;
}

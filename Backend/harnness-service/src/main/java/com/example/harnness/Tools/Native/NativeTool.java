package com.example.harnness.Tools.Native;

import com.example.harnness.ProfileSettings.ProfileSettings;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "native_tools",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_native_tool_lab_name",
                        columnNames = {"profile_settings_id", "name"}))
@Getter
@Setter
@NoArgsConstructor
public class NativeTool {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String name;

    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_settings_id", nullable = false)
    private ProfileSettings profileSettings;

    @OneToMany(mappedBy = "nativeTool", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<NativeToolParameter> parameters = new ArrayList<>();
}

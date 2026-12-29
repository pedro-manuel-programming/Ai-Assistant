package com.example.harnness.Models.Llm.credentials;

import com.example.harnness.User.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "user_llm_provider_credentials",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_user_llm_provider",
                        columnNames = {"user_id", "provider_name"}))
@Getter
@Setter
@NoArgsConstructor
public class LlmProviderCredential {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "provider_name", nullable = false, length = 100)
    private String providerName;

    @Column(name = "api_key", nullable = false, columnDefinition = "LONGTEXT")
    private String apiKey;
}

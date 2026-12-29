package com.example.harnness.ProfileSettings.Chat.Response;

import com.example.harnness.ProfileSettings.Chat.Response.Consumed.Consumed;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "responses")
@Getter
@Setter
@NoArgsConstructor
public class Response {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(columnDefinition = "LONGTEXT", nullable = false)
    private String content;

    @Column(name = "media_metadata", columnDefinition = "LONGTEXT")
    private String mediaMetadata;

    @Column(name = "mcp_app_metadata", columnDefinition = "LONGTEXT")
    private String mcpAppMetadata;

    // Client-reported usage for display, not a billing record.
    @Column(name = "reported_cost", precision = 24, scale = 14)
    private java.math.BigDecimal reportedCost;

    @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "consumed_id", unique = true)
    private Consumed consumed;
}

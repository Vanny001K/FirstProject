package com.example.invoicing.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "sale_drafts",
        indexes = {
                @Index(name = "idx_sale_draft_customer_id", columnList = "customer_id"),
                @Index(name = "idx_sale_draft_created_at", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class SaleDraft {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Customer customer;

    @OneToMany(mappedBy = "saleDraft", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SaleDraftItem> items = new ArrayList<>();

    private String remark;
    private LocalDateTime createdAt;
    private boolean converted;

    @OneToOne(fetch = FetchType.LAZY)
    private Sale convertedSale;

    @Version
    private Long version;

    @PrePersist
    void setCreatedAtIfMissing() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now(ZoneId.of("Asia/Phnom_Penh"));
        }
    }

    public BigDecimal getTotalPrice() {
        return items.stream()
                .map(SaleDraftItem::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}

package com.seven11.merchant.entities;

import com.seven11.common.entity.BaseEntity;
import com.seven11.common.enums.UserRole;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import lombok.*;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "app_user",
        indexes ={
        @Index(name = "idx_app_user_merchant_id",columnList ="merchant_id")
        } )
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AppUser  extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "merchant_id")
    private Merchant merchant;

    @Column(unique = true, nullable = false)
    @Email
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserRole role;

}

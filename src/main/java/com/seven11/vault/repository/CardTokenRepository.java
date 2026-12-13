package com.seven11.vault.repository;

import com.seven11.vault.entity.CardToken;
import com.seven11.vault.entity.VaultCard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CardTokenRepository extends JpaRepository<CardToken, UUID>
{
    Optional<CardToken> findByTokenAndRevokedAtIsNull(String token);
}

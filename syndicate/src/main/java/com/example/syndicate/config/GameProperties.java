package com.example.syndicate.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "syndicate.game")
@Validated
public record GameProperties(@Min(2) int minPlayers, @Max(6) int maxPlayers,
                             @Positive int startingCredits, @Positive int maxCredits,
                             @Positive int coupCost, @Positive int challengeWindowSeconds,
                             @Positive int blockWindowSeconds, @PositiveOrZero int botDelayMinMs,
                             @PositiveOrZero int botDelayMaxMs) {
}

package com.example.syndicate.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "syndicate.game")
@Validated
public record GameProperties(@Min(2) @Max(6) int minPlayers, @Min(2) @Max(6) int maxPlayers,
                             @Positive int startingCredits, @Positive int maxCredits,
                             @Positive int coupCost, @Positive int challengeWindowSeconds,
                             @Positive int blockWindowSeconds, @PositiveOrZero int botDelayMinMs,
                             @PositiveOrZero int botDelayMaxMs) {

    public GameProperties {
        if (botDelayMinMs > botDelayMaxMs) {
            throw new IllegalArgumentException("O delay minimo do bot nao pode ser maior que o delay maximo");
        }

        if (minPlayers > maxPlayers) {
            throw new IllegalArgumentException("O minimo de players nao pode ser maior que o maximo de players");
        }

        if (startingCredits > maxCredits) {
            throw new IllegalArgumentException("Os de creditos iniciais nao podem ser maiores que o maximo de creditos");
        }
    }
}

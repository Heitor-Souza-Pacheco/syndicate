package com.example.syndicate.domain.model;

import org.junit.jupiter.api.RepeatedTest;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class RoomTest {

    private static final int MAX_PLAYERS = 6;
    private static final int ATTEMPTS = 200;

    @RepeatedTest(100)
    void addPlayer_comVariasThreads_naoUltrapassaOLimite() throws InterruptedException {
        // Given
        Room room = new Room("r1");
        CountDownLatch startSignal = new CountDownLatch(1);

        // When
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < ATTEMPTS; i++) {
                Player player = Player.human("p" + i, "Jogador" + i, 2);
                executor.submit(() -> {
                    startSignal.await();
                    try {
                        room.withLock(() -> room.addPlayer(player, MAX_PLAYERS));
                    } catch (IllegalStateException ignored) {
                        // esperado: sala cheia para as tentativas excedentes
                    }
                    return null;
                });
            }
            startSignal.countDown();
        }

        // Then
        assertEquals(MAX_PLAYERS, room.getPlayers().size());
    }
}
package com.example.syndicate.service;

import com.example.syndicate.domain.model.Room;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

public class RoomRegistryTest {

        private final RoomRegistry registry = new RoomRegistry();

        @Test
        void createRoom_geraCodigoDeCincoCaracteresDoAlfabeto() {
            // When
            Room room = registry.createRoom();
            // Then
            assertTrue(room.getId().matches("[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{5}"));
        }

        @Test
        void find_comMinusculasEEspacos_achaASala() {
            // Given
            Room room = registry.createRoom();
            String messyCode = " " + room.getId().toLowerCase() + " ";

            // When
            Optional<Room> found = registry.find(messyCode);

            // Then
            assertTrue(found.isPresent());
            assertSame(room, found.get());
        }

        @Test
        void find_comCodigoInexistente_devolveVazio(){

            // Given
            Room room = registry.createRoom();
            String messyCode = "ZZZZZ";

            // When
            Optional<Room> found = registry.find(messyCode);

            // Then
            assertTrue(found.isEmpty());
        }

        @Test
        void find_comNuloOuEmBranco_devolveVazio() {
            // Given
            registry.createRoom();

            // When / Then
            assertTrue(registry.find(null).isEmpty());
            assertTrue(registry.find("   ").isEmpty());
        }


    @Test
        void remove_apagaASala(){

            // Given
            Room room = registry.createRoom();
            String id = room.getId();

            // When
            registry.remove(id);

            // Then
            assertTrue(registry.find(id).isEmpty());
            assertTrue(registry.size() == 0);
        }

        @Test
        void remove_comNuloOuEmBranco_naoLanca() {
            // Given
            registry.createRoom();

            // When / Then
            assertDoesNotThrow(() -> registry.remove(null));
            assertDoesNotThrow(() -> registry.remove("   "));
            assertEquals(1, registry.size());
        }

    @RepeatedTest(20)
    void createRoom_comVariasThreads_geraCodigosDistintos() throws Exception {
        // Given
        int attempts = 500;
        CountDownLatch startSignal = new CountDownLatch(1);
        Set<String> ids = ConcurrentHashMap.newKeySet();
        List<Future<?>> futures = new ArrayList<>();

        // When
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < attempts; i++) {
                futures.add(executor.submit(() -> {
                    startSignal.await();
                    ids.add(registry.createRoom().getId());
                    return null;
                }));
            }
            startSignal.countDown();
        }

        // Then
        for (Future<?> future : futures) {
            future.get();
        }
        assertEquals(attempts, ids.size());
        assertEquals(attempts, registry.size());
    }

}

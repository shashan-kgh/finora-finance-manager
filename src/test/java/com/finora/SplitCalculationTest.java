package com.finora;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SplitCalculationTest {
    private final FinoraService service = new FinoraService();

    @Test
    void equalSplitDistributesRemainderInPaise() {
        List<Double> shares = service.equalShares(100, 3);
        assertEquals(List.of(33.34, 33.33, 33.33), shares);
        assertEquals(10000, shares.stream().mapToLong(share -> Math.round(share * 100)).sum());
    }

    @Test
    void equalSplitHandlesExactAndSingleParticipantAmounts() {
        assertEquals(List.of(25.0, 25.0, 25.0, 25.0), service.equalShares(100, 4));
        assertEquals(List.of(12.34), service.equalShares(12.34, 1));
    }

    @Test
    void equalSplitRejectsInvalidAmountAndParticipantCount() {
        assertThrows(IllegalArgumentException.class, () -> service.equalShares(100, 0));
        assertThrows(IllegalArgumentException.class, () -> service.equalShares(0, 2));
        assertThrows(IllegalArgumentException.class, () -> service.equalShares(Double.NaN, 2));
    }

    @Test
    void manualSplitPreservesExactShares() {
        assertEquals(List.of(10.25, 20.75, 69.0),
                service.manualShares(3, "10.25, 20.75, 69", 100));
    }

    @Test
    void manualSplitRejectsMismatchedTotalAndParticipantCount() {
        assertThrows(IllegalArgumentException.class, () -> service.manualShares(2, "50,49.99", 100));
        assertThrows(IllegalArgumentException.class, () -> service.manualShares(3, "50,50", 100));
    }

    @Test
    void manualSplitRejectsInvalidAmounts() {
        assertThrows(IllegalArgumentException.class, () -> service.manualShares(2, "0,100", 100));
        assertThrows(IllegalArgumentException.class, () -> service.manualShares(2, "1.001,99", 100));
        assertThrows(IllegalArgumentException.class, () -> service.manualShares(2, "invalid,100", 100));
    }
}

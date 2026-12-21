package com.krikbuzz.krikbuzz_live.match.service;

import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ScoreCalculatorTest {

    private final ScoreCalculator calculator = new ScoreCalculator();

    @Test
    void shouldFormatOversCorrectly() {
        assertEquals("0.0", calculator.formatOvers(0));
        assertEquals("0.5", calculator.formatOvers(5));
        assertEquals("1.0", calculator.formatOvers(6));
        assertEquals("2.2", calculator.formatOvers(14));
        assertEquals("20.0", calculator.formatOvers(120));
    }

    @Test
    void shouldRejectNegativeLegalBalls() {
        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.formatOvers(-1)
        );
    }

    @Test
    void shouldCalculateScoreAndRunRate() {
        Innings innings = mock(Innings.class);

        when(innings.getTotalRuns()).thenReturn(30);
        when(innings.getWickets()).thenReturn((short) 2);
        when(innings.getLegalBalls()).thenReturn(15);

        ScoreSnapshot snapshot = calculator.calculate(innings);

        assertEquals(30, snapshot.totalRuns());
        assertEquals((short) 2, snapshot.wickets());
        assertEquals(15, snapshot.legalBalls());
        assertEquals("2.3", snapshot.overs());
        assertEquals(12.0, snapshot.runRate(), 0.001);
    }

    @Test
    void shouldReturnZeroRunRateBeforeAnyLegalDelivery() {
        Innings innings = mock(Innings.class);

        when(innings.getTotalRuns()).thenReturn(0);
        when(innings.getWickets()).thenReturn((short) 0);
        when(innings.getLegalBalls()).thenReturn(0);

        ScoreSnapshot snapshot = calculator.calculate(innings);

        assertEquals(0.0, snapshot.runRate());
        assertEquals("0.0", snapshot.overs());
    }
}
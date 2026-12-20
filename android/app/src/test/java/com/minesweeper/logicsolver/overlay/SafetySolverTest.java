package com.minesweeper.logicsolver.overlay;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class SafetySolverTest {
    private int[] hidden() {
        int[] board=new int[81]; Arrays.fill(board,SafetySolver.HIDDEN); return board;
    }
    @Test public void zeroClueForcesOnlyNeighbours() {
        int[] b=hidden(); b[0]=0;
        SafetySolver.Result r=SafetySolver.solve(b,-1);
        assertTrue(r.complete); assertTrue(r.safe[1]); assertTrue(r.safe[9]); assertTrue(r.safe[10]); assertFalse(r.safe[2]);
    }
    @Test public void inconsistentClueProducesNoHints() {
        int[] b=hidden(); b[0]=4;
        SafetySolver.Result r=SafetySolver.solve(b,-1);
        assertFalse(r.complete); for (boolean safe:r.safe) assertFalse(safe);
    }
    @Test public void flagsAreNotAssumedToBeMines() {
        int[] b=hidden(); b[0]=SafetySolver.FLAG; b[1]=1;
        SafetySolver.Result r=SafetySolver.solve(b,-1);
        assertTrue(r.complete); assertFalse(r.safe[0]); assertFalse(r.safe[2]);
    }
    @Test public void totalCountAndUnreadCluesAreHandled() {
        int[] b=hidden(); b[0]=SafetySolver.OPEN_UNKNOWN;
        SafetySolver.Result r=SafetySolver.solve(b,0);
        assertTrue(r.complete); assertTrue(r.safe[1]); assertFalse(r.safe[0]);
    }
    @Test public void repeatedBlankRowsCannotAnchor() {
        BoardTracker tracker=new BoardTracker();
        int[] zeros=new int[9];
        BoardVision.Row row=new BoardVision.Row(0,0,10,zeros);
        BoardVision.Observation obs=new BoardVision.Observation(java.util.Collections.singletonList(row),-1);
        assertEquals(-1,tracker.update(obs));
    }
}

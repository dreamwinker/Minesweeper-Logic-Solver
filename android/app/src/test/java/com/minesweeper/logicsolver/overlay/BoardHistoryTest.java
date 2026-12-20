package com.minesweeper.logicsolver.overlay;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class BoardHistoryTest {
    private static int[] hidden() {
        int[] row=new int[9]; Arrays.fill(row,SafetySolver.HIDDEN); return row;
    }
    private static BoardVision.Observation view(int first,int[]... cells) {
        List<BoardVision.Row> rows=new ArrayList<>();
        for (int r=0;r<cells.length;r++) rows.add(new BoardVision.Row(10,20+100*r,100,cells[r]));
        return new BoardVision.Observation(rows,first);
    }
    @Test public void middleViewCanProveSafeCellsWithoutAnEdge() {
        int[] top=hidden(), bottom=hidden(); top[4]=0;
        BoardVision.Observation obs=view(-1,top,bottom);
        HintMemory memory=new HintMemory(); memory.accept(obs);
        assertTrue(memory.hasBoard()); assertTrue(memory.infer(-1).complete);
        boolean[] safe=memory.visible(obs);
        assertTrue(safe[3]); assertTrue(safe[5]);
        assertTrue(safe[9+3]); assertTrue(safe[9+4]); assertTrue(safe[9+5]);
        assertFalse(safe[0]);
    }
    @Test public void offscreenFlagsAreNotAssumedCurrent() {
        int[] top=hidden(); top[0]=SafetySolver.FLAG;
        BoardTracker tracker=new BoardTracker(); tracker.update(view(0,top,hidden()),9);
        tracker.update(view(1,hidden(),hidden()),10);
        BoardTracker.Placement state=tracker.placements().get(0);
        assertEquals(10,state.minTotal); assertTrue(state.maxTotal>10);
    }
    @Test public void newRoundClearsOldProofs() {
        int[] top=hidden(), bottom=hidden(); top[0]=0; top[1]=0; top[2]=0;
        HintMemory memory=new HintMemory(); memory.accept(view(-1,top,bottom));
        assertTrue(memory.infer(-1).complete); assertTrue(memory.hasProofs());
        BoardVision.Observation next=view(-1,hidden(),hidden()); memory.accept(next);
        assertFalse(memory.hasProofs());
        for (boolean hint:memory.visible(next)) assertFalse(hint);
    }
    @Test public void counterAndFlagsCanDetermineTotalOnACompleteView() {
        int[][] rows=new int[9][]; for (int i=0;i<9;i++) rows[i]=hidden();
        rows[2][0]=SafetySolver.FLAG; rows[4][1]=SafetySolver.FLAG;
        BoardTracker tracker=new BoardTracker(); tracker.update(view(0,rows),8);
        BoardTracker.Placement p=tracker.placements().get(0);
        assertEquals(10,p.minTotal); assertEquals(10,p.maxTotal);
    }
}

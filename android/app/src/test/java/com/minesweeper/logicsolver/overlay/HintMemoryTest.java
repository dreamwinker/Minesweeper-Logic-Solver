package com.minesweeper.logicsolver.overlay;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class HintMemoryTest {
    private static BoardVision.Observation view(int first,float x,int[]... cells) {
        List<BoardVision.Row> rows=new ArrayList<>();
        for (int r=0;r<cells.length;r++) rows.add(new BoardVision.Row(x,20+100*r,100,cells[r].clone()));
        return new BoardVision.Observation(rows,first);
    }
    private static int[] hidden() { int[] a=new int[9]; Arrays.fill(a,SafetySolver.HIDDEN); return a; }
    private static HintMemory withProofs(int[] top,int[] next) {
        HintMemory memory=new HintMemory(); top[0]=0;
        assertEquals(0,memory.accept(view(0,10,top,next)));
        memory.remember(SafetySolver.solve(memory.snapshot(),-1));
        return memory;
    }
    @Test public void clickingOneSafeCellKeepsTheOthersVisible() {
        int[] top=hidden(), next=hidden(); HintMemory memory=withProofs(top,next);
        boolean[] initial=memory.visible(view(0,10,top,next));
        assertTrue(initial[1]); assertTrue(initial[9]); assertTrue(initial[10]);
        top[1]=0;
        boolean[] preview=memory.visible(view(0,10,top,next));
        assertFalse(preview[1]); assertTrue(preview[9]); assertTrue(preview[10]);
        assertEquals(0,memory.accept(view(0,10,top,next)));
        next[0]=0;
        preview=memory.visible(view(0,10,top,next));
        assertFalse(preview[9]); assertTrue(preview[10]);
    }
    @Test public void movementHidesUntilPositionIsConfirmedThenReprojects() {
        int[] top=hidden(), next=hidden(); HintMemory memory=withProofs(top,next);
        BoardVision.Observation shifted=view(0,50,top,next);
        for (boolean b:memory.visible(shifted)) assertFalse(b);
        assertEquals(0,memory.accept(shifted));
        assertTrue(memory.visible(shifted)[1]);
        BoardVision.Observation scrolled=view(1,50,next,hidden());
        for (boolean b:memory.visible(scrolled)) assertFalse(b);
        assertEquals(1,memory.accept(scrolled));
        assertTrue(memory.visible(scrolled)[0]); assertTrue(memory.visible(scrolled)[1]);
    }
    @Test public void aChangedClueOrNewBoardDiscardsOldProofs() {
        int[] top=hidden(), next=hidden(); HintMemory memory=withProofs(top,next);
        top[0]=1; BoardVision.Observation changed=view(0,10,top,next);
        for (boolean b:memory.visible(changed)) assertFalse(b);
        assertEquals(0,memory.accept(changed));
        assertFalse(memory.hasProofs());
    }
    @Test public void ambiguousScrollDoesNotShowOldHints() {
        int[] top=hidden(), next=hidden(); HintMemory memory=withProofs(top,next);
        BoardVision.Observation ambiguous=view(-1,10,hidden(),hidden());
        assertEquals(-1,memory.accept(ambiguous));
        for (boolean b:memory.visible(ambiguous)) assertFalse(b);
        memory.reset(); assertFalse(memory.hasProofs());
    }
}

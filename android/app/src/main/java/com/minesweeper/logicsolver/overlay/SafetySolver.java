package com.minesweeper.logicsolver.overlay;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Exact constraint search for a 9 by 9 board. Unread clues carry no equation. */
public final class SafetySolver {
    public static final int HIDDEN = -1, OPEN_UNKNOWN = -2, FLAG = -3, UNSEEN = -4;
    private static final int LIMIT = 300_000;
    public static final class Result {
        public final boolean[] safe;
        public final boolean complete;
        public final boolean searchLimited;
        public final String status;
        Result(boolean[] safe, boolean complete, String status) {
            this(safe,complete,false,status);
        }
        Result(boolean[] safe, boolean complete, boolean searchLimited, String status) {
            this.safe = safe; this.complete = complete; this.searchLimited=searchLimited; this.status = status;
        }
    }
    private static final class Rule {
        int[] cells; int need;
        Rule(int[] cells, int need) { this.cells = cells; this.need = need; }
    }
    private final List<Rule> rules = new ArrayList<>();
    private final int[] state, assignment = new int[81];
    private final boolean[] canMine = new boolean[81], canSafe = new boolean[81];
    private final int minTotal, maxTotal;
    private int[] order;
    private int nodes, maxFree = -1, freeCount;
    private long deadline;
    private boolean aborted, found;

    private SafetySolver(int[] board, int minTotal, int maxTotal) {
        this.state = board.clone(); this.minTotal=minTotal; this.maxTotal=maxTotal;
        Arrays.fill(assignment, -1);
    }
    private static boolean variable(int v) { return v == HIDDEN || v == FLAG || v == UNSEEN; }
    public static Result solve(int[] board, int total) {
        boolean[] empty = new boolean[81];
        if (board == null || board.length != 81 || total < -1 || total > 81)
            return new Result(empty, false, "棋盘参数无效");
        return solveRange(board,total<0?0:total,total<0?81:total);
    }
    /** The counter and observed flags may constrain the total to an interval. */
    public static Result solveRange(int[] board, int minTotal, int maxTotal) {
        if (board==null || board.length!=81 || minTotal<0 || maxTotal>81 || minTotal>maxTotal)
            return new Result(new boolean[81],false,"总雷数与棋盘矛盾");
        SafetySolver s = new SafetySolver(board,minTotal,maxTotal);
        return s.run();
    }
    private Result run() {
        boolean[] frontier = new boolean[81];
        int variables = 0;
        for (int i = 0; i < 81; i++) {
            int v = state[i];
            if (variable(v)) { variables++; continue; }
            if (v == OPEN_UNKNOWN) continue;
            if (v < 0 || v > 8) return new Result(new boolean[81], false, "格子状态无效");
            int[] tmp = new int[8]; int n = 0;
            for (int r = Math.max(0, i / 9 - 1); r <= Math.min(8, i / 9 + 1); r++)
                for (int c = Math.max(0, i % 9 - 1); c <= Math.min(8, i % 9 + 1); c++) {
                    int j = r * 9 + c;
                    if (j != i && variable(state[j])) { tmp[n++] = j; frontier[j] = true; }
                }
            if (v > n) return new Result(new boolean[81], false, "线索矛盾");
            if (n > 0) rules.add(new Rule(Arrays.copyOf(tmp, n), v));
        }
        if (minTotal > variables) return new Result(new boolean[81], false, "总雷数与棋盘矛盾");
        List<Integer> list = new ArrayList<>();
        int[] degree = new int[81];
        for (Rule rule : rules) for (int cell : rule.cells) degree[cell]++;
        for (int i = 0; i < 81; i++) if (frontier[i]) list.add(i);
        Collections.sort(list,(a, b) -> Integer.compare(degree[b], degree[a]));
        order = new int[list.size()];
        for (int i = 0; i < order.length; i++) order[i] = list.get(i);
        freeCount = variables - order.length;
        deadline = System.nanoTime() + 150_000_000L;
        search(0, 0);
        if (aborted) return new Result(new boolean[81], false, true, "搜索范围过大，暂不新增提示");
        if (!found) return new Result(new boolean[81], false, "线索矛盾");
        boolean[] safe = new boolean[81];
        for (int i = 0; i < 81; i++) if (state[i] == HIDDEN) {
            if (frontier[i]) safe[i] = canSafe[i] && !canMine[i];
            else safe[i] = maxFree == 0;
        }
        return new Result(safe, true, "推理完成");
    }
    private void search(int depth, int mines) {
        if (aborted) return;
        if (++nodes > LIMIT) { aborted = true; return; }
        if ((nodes & 255) == 0 && System.nanoTime() > deadline) { aborted = true; return; }
        if (mines > maxTotal || mines + order.length - depth + freeCount < minTotal) return;
        for (Rule rule : rules) {
            int set = 0, open = 0;
            for (int cell : rule.cells) {
                if (assignment[cell] == 1) set++;
                else if (assignment[cell] < 0) open++;
            }
            if (set > rule.need || set + open < rule.need) return;
        }
        if (depth == order.length) {
            int lo = Math.max(0,minTotal-mines);
            int hi = Math.min(freeCount,maxTotal-mines);
            if (lo>hi) return;
            found = true; maxFree = Math.max(maxFree, hi);
            for (int cell : order) {
                if (assignment[cell] == 1) canMine[cell] = true; else canSafe[cell] = true;
            }
            return;
        }
        int cell = order[depth];
        assignment[cell] = 0; search(depth + 1, mines);
        assignment[cell] = 1; search(depth + 1, mines + 1);
        assignment[cell] = -1;
    }
}

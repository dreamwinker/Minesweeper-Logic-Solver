export function neighbors(index, rows = 9, cols = 9) {
  const row = Math.floor(index / cols), col = index % cols, result = [];
  for (let dr = -1; dr <= 1; dr++) for (let dc = -1; dc <= 1; dc++) {
    if (!dr && !dc) continue;
    const r = row + dr, c = col + dc;
    if (r >= 0 && r < rows && c >= 0 && c < cols) result.push(r * cols + c);
  }
  return result;
}

export function solveBoard(values, rows = 9, cols = rows, totalMines = null) {
  if (!Number.isInteger(rows) || !Number.isInteger(cols) || rows < 2 || rows > 30 || cols < 2 || cols > 30) throw Error('Board dimensions must be integers from 2 to 30');
  if (!Array.isArray(values) || values.length !== rows * cols) throw Error(`Expected ${rows * cols} cells`);
  if (totalMines !== null && (!Number.isInteger(totalMines) || totalMines < 0 || totalMines > values.length)) throw Error('Total mines must be an integer between 0 and the number of cells');
  const unknown = v => v === '' || v == null || v === '.';
  const hidden = values.map(unknown), flags = values.map(v => v === 'F');
  const hiddenCells = values.map((v, i) => hidden[i] ? i : -1).filter(i => i >= 0);
  const flagCount = flags.filter(Boolean).length;
  if (totalMines !== null && (totalMines < flagCount || totalMines - flagCount > hiddenCells.length)) throw Error('Contradiction: Total mine count conflicts with confirmed flags or revealed cells');
  const rules = [];
  for (let i = 0; i < values.length; i++) {
    if (hidden[i] || flags[i]) continue;
    if (!/^[0-8]$/.test(String(values[i]))) throw Error(`Invalid clue at R${Math.floor(i / cols) + 1} C${i % cols + 1}`);
    const around = neighbors(i, rows, cols), vars = around.filter(j => hidden[j]);
    const need = Number(values[i]) - around.filter(j => flags[j]).length;
    if (need < 0 || need > vars.length) throw Error(`Contradiction at R${Math.floor(i / cols) + 1} C${i % cols + 1}`);
    if (vars.length) rules.push({ vars, need });
    else if (need !== 0) throw Error(`Contradiction at R${Math.floor(i / cols) + 1} C${i % cols + 1}`);
  }
  // Split the frontier into independent constraint components.
  const frontier = new Set(rules.flatMap(r => r.vars)), unseen = new Set(frontier), components = [];
  while (unseen.size) {
    const pending = [unseen.values().next().value], vars = new Set(), ruleIds = new Set(); unseen.delete(pending[0]);
    while (pending.length) {
      const cell = pending.pop(); vars.add(cell);
      rules.forEach((rule, ri) => {
        if (rule.vars.includes(cell) && !ruleIds.has(ri)) {
          ruleIds.add(ri);
          rule.vars.forEach(v => { if (unseen.delete(v)) pending.push(v); });
        }
      });
    }
    components.push({ vars: [...vars], rules: [...ruleIds].map(i => rules[i]) });
  }
  const regions = components.map((component, ci) => {
    const index = new Map(component.vars.map((v, i) => [v, i]));
    const constraints = component.rules.map(r => ({ ids: r.vars.map(v => index.get(v)), need: r.need }));
    const assignment = Array(component.vars.length).fill(-1), degree = component.vars.map((_, i) => constraints.filter(r => r.ids.includes(i)).length);
    const order = component.vars.map((_, i) => i).sort((a, b) => degree[b] - degree[a]);
    const byMineCount = new Map(); let nodes = 0, aborted = false;
    function search(depth, mineCount) {
      if (++nodes > 1200000) { aborted = true; return; }
      for (const rule of constraints) {
        let set = 0, open = 0;
        for (const id of rule.ids) { if (assignment[id] === 1) set++; else if (assignment[id] < 0) open++; }
        if (set > rule.need || set + open < rule.need) return;
      }
      if (depth === assignment.length) {
        let row = byMineCount.get(mineCount);
        if (!row) { row = { count: 0, mines: Array(component.vars.length).fill(0) }; byMineCount.set(mineCount, row); }
        row.count++;
        assignment.forEach((v, i) => { if (v === 1) row.mines[i]++; });
        return;
      }
      const id = order[depth]; assignment[id] = 0; search(depth + 1, mineCount);
      if (aborted) { assignment[id] = -1; return; }
      assignment[id] = 1; search(depth + 1, mineCount + 1); assignment[id] = -1;
    }
    search(0, 0);
    if (aborted) return { ...component, byMineCount, incomplete: ci + 1 };
    if (!byMineCount.size) throw Error(`No valid arrangements in region ${ci + 1}; check entries`);
    return { ...component, byMineCount };
  });
  const incomplete = regions.filter(r => r.incomplete).map(r => r.incomplete);
  const freeCells = hiddenCells.filter(i => !frontier.has(i));
  let safe = [], mines = [], solutionCount = 1n;
  {
    for (const r of regions) if (!r.incomplete) for (let v = 0; v < r.vars.length; v++) {
      const possible = [...r.byMineCount.values()];
      const canMine = possible.some(x => x.mines[v] > 0), canSafe = possible.some(x => x.mines[v] < x.count);
      if (canSafe && !canMine) safe.push(r.vars[v]); else if (canMine && !canSafe) mines.push(r.vars[v]);
    }
  }
  if (totalMines !== null && !incomplete.length) {
      const remaining = totalMines - flagCount;
      const prefix = [new Set([0])];
      regions.forEach((r, i) => { const next = new Set(); for (const n of prefix[i]) for (const k of r.byMineCount.keys()) next.add(n + k); prefix.push(next); });
      const suffix = Array(regions.length + 1); suffix[regions.length] = new Set([0]);
      for (let i = regions.length - 1; i >= 0; i--) { const next = new Set(); for (const n of suffix[i + 1]) for (const k of regions[i].byMineCount.keys()) next.add(n + k); suffix[i] = next; }
      const globallyValid = k => k <= remaining && remaining - k <= freeCells.length;
      const validTotals = [...prefix[regions.length]].filter(globallyValid);
      if (!validTotals.length) {
        if (remaining === hiddenCells.length && safe.length) throw Error('Contradiction: global mine count marks every hidden cell as a mine');
        if (remaining === 0 && mines.length) throw Error('Contradiction: the global mine count leaves no mines');
        throw Error('Contradiction: global mine count conflicts with clue arrangements');
      }
      solutionCount = 0n;
      for (let i = 0; i < regions.length; i++) {
        const r = regions[i], validKs = [...r.byMineCount.keys()].filter(k => {
          for (const a of prefix[i]) for (const b of suffix[i + 1]) if (globallyValid(a + k + b)) return true;
          return false;
        });
        const allCount = validKs.reduce((n, k) => n + r.byMineCount.get(k).count, 0);
        r.vars.forEach((cell, v) => {
          const canMine = validKs.some(k => r.byMineCount.get(k).mines[v] > 0);
          const canSafe = validKs.some(k => r.byMineCount.get(k).mines[v] < r.byMineCount.get(k).count);
          if (canSafe && !canMine) safe.push(cell); else if (canMine && !canSafe) mines.push(cell);
        });
      }
      // Unconstrained cells are interchangeable; the global count can force them only at an endpoint.
      const possibleFreeMines = new Set();
      for (const n of validTotals) possibleFreeMines.add(remaining - n);
      if (possibleFreeMines.size === 1) {
        const k = [...possibleFreeMines][0];
        if (k === 0) safe.push(...freeCells); else if (k === freeCells.length) mines.push(...freeCells);
      }
      solutionCount = BigInt(validTotals.length);
  }
  safe = [...new Set(safe)]; mines = [...new Set(mines)];
  if (safe.some(i => mines.includes(i))) throw Error('Contradiction: a cell is forced to be both safe and a mine');
  return { safe, mines, frontierCount: frontier.size, hiddenCount: hiddenCells.length, components: components.length, incomplete, totalSolutions: solutionCount.toString(), unresolved: hiddenCells.length - safe.length - mines.length };
}

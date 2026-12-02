export function neighbors(index, rows = 9, cols = 9) {
  const row = Math.floor(index / cols), col = index % cols, result = [];
  for (let dr = -1; dr <= 1; dr++) for (let dc = -1; dc <= 1; dc++) {
    if (dr === 0 && dc === 0) continue;
    const r = row + dr, c = col + dc;
    if (r >= 0 && r < rows && c >= 0 && c < cols) result.push(r * cols + c);
  }
  return result;
}

export function solveBoard(values, rows = 9, cols = rows, totalMines = null) {
  if (!Number.isInteger(rows) || !Number.isInteger(cols) || rows < 2 || rows > 30 || cols < 2 || cols > 30)
    throw Error('Board dimensions must be integers from 2 to 30');
  if (!Array.isArray(values) || values.length !== rows * cols) throw Error(`Expected ${rows * cols} cells`);
  if (totalMines !== null && (!Number.isInteger(totalMines) || totalMines < 0 || totalMines > values.length))
    throw Error('Total mines must be an integer between 0 and the number of cells');
  const flags = values.map(v => v === 'F');
  const hiddenCount = values.filter(v => v === '' || v == null || v === '.').length;
  const confirmedFlags = flags.filter(Boolean).length;
  if (totalMines !== null) {
    const remainingMines = totalMines - confirmedFlags;
    if (remainingMines < 0 || remainingMines > hiddenCount)
      throw Error('Contradiction: total mine count conflicts with confirmed flags or revealed cells');
  }
  const hidden = values.map(v => v === '' || v == null || v === '.');
  const rules = [];
  for (let i = 0; i < values.length; i++) {
    if (values[i] === '' || values[i] == null || values[i] === 'F' || values[i] === '.') continue;
    const clue = Number(values[i]);
    if (!Number.isInteger(clue) || clue < 0 || clue > 8) throw Error(`Invalid clue at R${Math.floor(i / cols) + 1} C${i % cols + 1}`);
    const adjacent = neighbors(i, rows, cols);
    const need = clue - adjacent.filter(j => flags[j]).length;
    const vars = adjacent.filter(j => hidden[j]);
    if (need < 0 || need > vars.length) throw Error(`Contradiction at R${Math.floor(i / cols) + 1} C${i % cols + 1}`);
    if (vars.length) rules.push({ vars, need });
    else if (need !== 0) throw Error(`Contradiction at R${Math.floor(i / cols) + 1} C${i % cols + 1}`);
  }
  const frontier = new Set(rules.flatMap(rule => rule.vars));
  const unseen = new Set(frontier), components = [];
  while (unseen.size) {
    const stack = [unseen.values().next().value], vars = new Set(), ruleIds = new Set();
    unseen.delete(stack[0]);
    while (stack.length) {
      const cell = stack.pop(); vars.add(cell);
      rules.forEach((rule, k) => {
        if (rule.vars.includes(cell) && !ruleIds.has(k)) {
          ruleIds.add(k);
          rule.vars.forEach(other => { if (unseen.has(other)) { unseen.delete(other); stack.push(other); } });
        }
      });
    }
    components.push({ vars: [...vars], rules: [...ruleIds].map(k => rules[k]) });
  }
  const safe = [], mines = [], incomplete = [];
  let totalSolutions = 1n;
  components.forEach((component, componentIndex) => {
    const indexMap = new Map(component.vars.map((v, k) => [v, k]));
    const constraints = component.rules.map(rule => ({ ids: rule.vars.map(v => indexMap.get(v)), need: rule.need }));
    const assignment = Array(component.vars.length).fill(-1);
    const mineCounts = Array(component.vars.length).fill(0);
    const degree = component.vars.map((_, k) => constraints.filter(rule => rule.ids.includes(k)).length);
    const order = component.vars.map((_, k) => k).sort((a, b) => degree[b] - degree[a]);
    let solutions = 0, nodes = 0, aborted = false;
    function search(depth) {
      if (++nodes > 1200000) { aborted = true; return; }
      for (const rule of constraints) {
        let minesSoFar = 0, undecided = 0;
        for (const id of rule.ids) { if (assignment[id] === 1) minesSoFar++; else if (assignment[id] === -1) undecided++; }
        if (minesSoFar > rule.need || minesSoFar + undecided < rule.need) return;
      }
      if (depth === assignment.length) {
        solutions++;
        assignment.forEach((value, k) => { if (value === 1) mineCounts[k]++; });
        return;
      }
      const id = order[depth];
      assignment[id] = 0; search(depth + 1);
      if (aborted) { assignment[id] = -1; return; }
      assignment[id] = 1; search(depth + 1); assignment[id] = -1;
    }
    search(0);
    if (aborted) { incomplete.push(componentIndex + 1); return; }
    if (!solutions) throw Error(`No valid arrangements in region ${componentIndex + 1}; check entries`);
    totalSolutions *= BigInt(solutions);
    component.vars.forEach((cell, k) => {
      if (mineCounts[k] === 0) safe.push(cell);
      else if (mineCounts[k] === solutions) mines.push(cell);
    });
  });
  if (totalMines !== null) {
    const remainingMines = totalMines - confirmedFlags;
    if (remainingMines === 0) {
      if (mines.length) throw Error('Contradiction: clues require mines but the global mine count leaves none');
      for (let i = 0; i < hidden.length; i++) if (hidden[i] && !safe.includes(i)) safe.push(i);
    } else if (remainingMines === hiddenCount) {
      if (safe.length) throw Error('Contradiction: clues require safe cells but the global mine count marks every hidden cell as a mine');
      for (let i = 0; i < hidden.length; i++) if (hidden[i] && !mines.includes(i)) mines.push(i);
    }
  }
  return {
    safe, mines, frontierCount: frontier.size,
    hiddenCount: hidden.filter(Boolean).length,
    components: components.length, incomplete,
    totalSolutions: totalSolutions.toString(),
    unresolved: hidden.filter(Boolean).length - safe.length - mines.length
  };
}

import test from 'node:test'; import assert from 'node:assert/strict'; import { solveBoard } from '../src/solver.js';
test('finds a forced mine from a fully constrained clue', () => { const b = Array(81).fill(''); b[0] = '3'; b[1] = 'F'; b[9] = 'F'; const r = solveBoard(b); assert.ok(r.mines.includes(10)) });
test('rejects an inconsistent clue', () => { const b = Array(81).fill(''); b[0] = '1';[1, 9, 10].forEach(i => b[i] = '0'); assert.throws(() => solveBoard(b), /Contradiction/) });
test('does not call unconstrained cells safe', () => { const r = solveBoard(Array(81).fill('')); assert.equal(r.safe.length, 0); assert.equal(r.mines.length, 0) });

test('supports rectangular boards', () => {
  const b = Array(4 * 5).fill('');
  b[0] = '3'; b[1] = 'F'; b[5] = 'F';
  const r = solveBoard(b, 4, 5);
  assert.ok(r.mines.includes(6));
});
test('treats dot cells as unknown, never as zero clues', () => {
  const b = Array(81).fill('.');
  const r = solveBoard(b);
  assert.equal(r.safe.length, 0);
  assert.equal(r.mines.length, 0);
  assert.equal(r.hiddenCount, 81);
});
test('rejects dimensions outside the supported range', () => {
  assert.throws(() => solveBoard([], 1, 9), /dimensions/);
});


test('global mine count marks every hidden cell safe when no mines remain', () => {
  const b = Array(9).fill('');
  const r = solveBoard(b, 3, 3, 0);
  assert.equal(r.safe.length, 9);
  assert.equal(r.mines.length, 0);
});

test('global mine count marks every hidden cell as a mine when all remaining cells must be mines', () => {
  const b = Array(9).fill('');
  const r = solveBoard(b, 3, 3, 9);
  assert.equal(r.mines.length, 9);
  assert.equal(r.safe.length, 0);
});

test('rejects a global mine count conflicting with confirmed flags', () => {
  const b = Array(9).fill('');
  b[0] = 'F';
  assert.throws(() => solveBoard(b, 3, 3, 0), /Total mine count conflicts/);
});

test('rejects invalid total mine count', () => {
  assert.throws(() => solveBoard(Array(9).fill(''), 3, 3, 10), /Total mines/);
});

test('rejects global mine totals that conflict with local clue deductions', () => {
  const b = Array(9).fill('');
  b[0] = '0';
  assert.throws(() => solveBoard(b, 3, 3, 8), /global mine count marks every hidden cell/);
});

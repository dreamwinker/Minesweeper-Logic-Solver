import test from 'node:test'; import assert from 'node:assert/strict'; import { solveBoard } from '../src/solver.js';
test('finds a forced mine from a fully constrained clue', () => { const b = Array(81).fill(''); b[0] = '3'; b[1] = 'F'; b[9] = 'F'; const r = solveBoard(b); assert.ok(r.mines.includes(10)) });
test('rejects an inconsistent clue', () => { const b = Array(81).fill(''); b[0] = '1';[1, 9, 10].forEach(i => b[i] = '0'); assert.throws(() => solveBoard(b), /Contradiction/) });
test('does not call unconstrained cells safe', () => { const r = solveBoard(Array(81).fill('')); assert.equal(r.safe.length, 0); assert.equal(r.mines.length, 0) });

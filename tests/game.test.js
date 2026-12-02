import test from 'node:test';
import assert from 'node:assert/strict';
import { createGame, revealCell, toggleFlag } from '../src/game.js';

test('first revealed cell is always safe', () => {
  const game = createGame(5, 5, 5, () => 0.5);
  revealCell(game, 12);
  assert.equal(game.mines.has(12), false);
  assert.equal(game.revealed.has(12), true);
});

test('flags toggle and cannot exceed the mine total', () => {
  const game = createGame(3, 3, 2);
  toggleFlag(game, 0); toggleFlag(game, 1); toggleFlag(game, 2);
  assert.equal(game.flags.size, 2);
  toggleFlag(game, 1);
  assert.equal(game.flags.has(1), false);
});

test('invalid mine totals are rejected', () => {
  assert.throws(() => createGame(2, 2, 4), /Total mines/);
});

test('revealing a mine ends the game', () => {
  const game = createGame(3, 3, 1, () => 0);
  revealCell(game, 4);
  const mine = [...game.mines][0];
  revealCell(game, mine);
  assert.equal(game.gameOver, true);
  assert.equal(game.won, false);
});

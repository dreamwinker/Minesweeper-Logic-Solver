import { neighbors } from './solver.js';

export function createGame(rows = 9, cols = 9, totalMines = 10, random = Math.random) {
  if (!Number.isInteger(rows) || !Number.isInteger(cols) || rows < 2 || rows > 30 || cols < 2 || cols > 30)
    throw Error('Board dimensions must be integers from 2 to 30');
  if (!Number.isInteger(totalMines) || totalMines < 1 || totalMines >= rows * cols)
    throw Error('Total mines must be between 1 and board cells minus 1');
  return {
    rows, cols, totalMines, mines: new Set(), revealed: new Set(), flags: new Set(),
    numbers: Array(rows * cols).fill(0), started: false, gameOver: false, won: false
  , _random: random };
}

function placeMines(game, firstIndex) {
  const candidates = Array.from({ length: game.rows * game.cols }, (_, i) => i).filter(i => i !== firstIndex);
  for (let i = candidates.length - 1; i > 0; i--) {
    const j = Math.floor(game._random() * (i + 1));
    [candidates[i], candidates[j]] = [candidates[j], candidates[i]];
  }
  candidates.slice(0, game.totalMines).forEach(i => game.mines.add(i));
  game.mines.forEach(i => game.mines.forEach(() => {}));
  for (let i = 0; i < game.numbers.length; i++)
    game.numbers[i] = neighbors(i, game.rows, game.cols).filter(j => game.mines.has(j)).length;
  game.started = true;
}

export function toggleFlag(game, index) {
  if (game.gameOver || game.revealed.has(index)) return game;
  if (game.flags.has(index)) game.flags.delete(index);
  else if (game.flags.size < game.totalMines) game.flags.add(index);
  return game;
}

export function revealCell(game, index) {
  if (game.gameOver || game.flags.has(index) || index < 0 || index >= game.rows * game.cols) return game;
  if (!game.started) placeMines(game, index);
  if (game.mines.has(index)) {
    game.revealed.add(index); game.gameOver = true; game.won = false; return game;
  }
  const queue = [index];
  while (queue.length) {
    const cell = queue.pop();
    if (game.revealed.has(cell) || game.flags.has(cell) || game.mines.has(cell)) continue;
    game.revealed.add(cell);
    if (game.numbers[cell] === 0)
      neighbors(cell, game.rows, game.cols).forEach(next => {
        if (!game.revealed.has(next) && !game.flags.has(next)) queue.push(next);
      });
  }
  if (game.revealed.size === game.rows * game.cols - game.totalMines) {
    game.gameOver = true; game.won = true;
  }
  return game;
}

export function getGameCell(game, index) {
  return {
    revealed: game.revealed.has(index), flagged: game.flags.has(index),
    mine: game.mines.has(index), number: game.numbers[index]
  };
}

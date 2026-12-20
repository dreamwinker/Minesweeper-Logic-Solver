import { solveBoard, neighbors } from './solver.js';
import { createGame, revealCell, toggleFlag } from './game.js';
import { Capacitor, registerPlugin } from '@capacitor/core';
import './style.css';

const mineOverlay = registerPlugin('MineOverlay');

const app = document.querySelector('#app');
let rows = 9, cols = 9, totalMines = 10, values = Array(rows * cols).fill('');
let language = 'zh', mode = 'assistant', zeroMode = false, game = null, lastResult = null, cells = [];
const words = {
 zh:{title:'扫雷逻辑助手',subtitle:'录入已揭开的数字，推理必然安全格与地雷',assistant:'推理助手',play:'游玩模式',board:'棋盘设置',dimensions:'棋盘尺寸',rows:'行',cols:'列',totalMines:'总雷数',help:'输入已揭开的数字 0–8；F 表示你已确认的地雷；空白或 . 表示未知。',analyze:'⚡ 开始推理',example:'载入示例',clear:'清空棋盘',zero:'批量录入 0：关闭',zeroOn:'批量录入 0：开启（点击已确认空白格）',safe:'必然安全',mines:'必然地雷',unknown:'未确定',ready:'请输入线索后开始推理。',error:'输入可能有误，请检查数字、总雷数和已确认地雷。',found:(s,m)=>`找到 ${s} 个必然安全格、${m} 个必然地雷。`,none:'没有找到必然结论；可能需要更多线索。',partial:'部分区域搜索量较大，暂未判断。',warning:'请只将你独立确认的地雷标为 F。推理颜色会保留，修改输入后再次推理即可更新。',how:'使用指南',steps:['录入游戏中已经揭开的数字。','只对自己确认的地雷输入 F。','点击“开始推理”。','绿色表示必然安全，红色表示必然地雷；可把确定的数字录入棋盘。'],gameHelp:'左键揭开，右键插旗。首次揭开一定安全。',newGame:'重新开局',flags:'旗帜',remaining:'剩余雷数',won:'恭喜，棋盘已清空！',lost:'踩到地雷了。',reset:'修改棋盘或雷数会清空当前输入，是否继续？',bad:'输入有矛盾，请检查高亮信息和数字。',apply:'应用',invalid:'请输入有效的行列数和雷数。'},
 en:{title:'Minesweeper Logic Solver',subtitle:'Enter revealed clues to find guaranteed safe cells and mines',assistant:'Solver',play:'Play',board:'Board settings',dimensions:'Board size',rows:'Rows',cols:'Columns',totalMines:'Total mines',help:'Enter revealed numbers 0–8; F means a mine you confirmed; blank or . means unknown.',analyze:'⚡ Analyze board',example:'Load example',clear:'Clear board',zero:'Zero entry: OFF',zeroOn:'Zero entry: ON (tap confirmed empty cells)',safe:'Guaranteed safe',mines:'Guaranteed mines',unknown:'Unresolved',ready:'Enter clues, then analyze.',error:'Input may be incorrect. Check clues, total mines, and confirmed flags.',found:(s,m)=>`Found ${s} safe cells and ${m} mines.`,none:'No forced move found; more clues may be needed.',partial:'Some regions exceeded the search budget.',warning:'Only mark independently confirmed mines as F. Results stay visible while editing; analyze again to refresh.',how:'User Guide',steps:['Enter numbers already revealed in your game.','Enter F only for independently confirmed mines.','Select Analyze board.','Green cells are safe and red cells are mines; enter known clues as you go.'],gameHelp:'Left click to reveal; right click to flag. Your first reveal is always safe.',newGame:'New game',flags:'Flags',remaining:'Mines left',won:'Congratulations, board cleared!',lost:'You hit a mine.',reset:'Changing board size or mine count clears entries. Continue?',bad:'The entries conflict. Check the highlighted message and clues.',apply:'Apply',invalid:'Enter valid dimensions and mine count.'}
};
Object.assign(words.zh,{gameTitle:'扫雷游戏',gameSubtitle:'经典扫雷游戏，点击格子开始',gameHelp:'轻触揭开，长按插旗；电脑端可右键插旗。推理会把旗帜当作已确认地雷。首次揭开一定安全。',gameAnalyze:'⚡ 推理当前棋盘',gameAnalyzeOver:'游戏结束后无法继续推理。'});
Object.assign(words.en,{gameTitle:'Minesweeper Game',gameSubtitle:'Classic Minesweeper. Tap a cell to begin.',gameHelp:'Tap to reveal; long-press to flag. Right-click also flags on desktop. Reasoning treats flags as confirmed mines. Your first reveal is always safe.',gameAnalyze:'⚡ Analyze this board',gameAnalyzeOver:'The game has ended; reasoning is no longer available.'});
const t = k => words[language][k];
let gameHints = { safe: new Set(), mines: new Set() }, gameMessage = '';

function render() {
  document.title = mode==='play'?t('gameTitle'):t('title');
  app.innerHTML = `<header><div><small>MINESWEEPER · V1.2</small><h1>${mode==='play'?t('gameTitle'):t('title')}</h1><p>${mode==='play'?t('gameSubtitle'):t('subtitle')}</p></div><div class="top-controls"><button id="lang" class="subtle">${language==='zh'?'English':'中文'}</button><button id="assistant-mode" class="subtle ${mode==='assistant'?'selected':''}">${t('assistant')}</button><button id="play-mode" class="subtle ${mode==='play'?'selected':''}">${t('play')}</button></div></header><main>
  <section class="panel"><div class="head"><div><h2>${t('board')}</h2><p>${mode==='assistant'?t('help'):t('gameHelp')}</p></div><span class="legend">🟩 ${t('safe')}　🟥 ${t('mines')}　⬛ ${t('unknown')}</span></div>
  <div class="dimensions"><strong>${t('dimensions')}</strong><label>${t('rows')} <input id="rows" type="number" min="2" max="30" value="${rows}"></label><label>${t('cols')} <input id="cols" type="number" min="2" max="30" value="${cols}"></label><label>${t('totalMines')} <input id="mine-total" type="number" min="1" max="${rows*cols-1}" value="${totalMines}"></label><button id="apply-settings" class="subtle">${t('apply')}</button><span id="game-status" class="pill"></span></div>
  <div id="board" class="board" style="--cols:${cols}"></div><p id="game-message" class="game-message" aria-live="polite">${mode==='play'?gameMessage:''}</p><div class="actions">${mode==='assistant'?`<button id="solve" class="primary">${t('analyze')}</button><button id="zero" class="${zeroMode?'active':''}">${zeroMode?t('zeroOn'):t('zero')}</button><button id="example">${t('example')}</button><button id="clear">${t('clear')}</button>`:`<button id="game-analyze" class="primary">${t('gameAnalyze')}</button><button id="new-game">${t('newGame')}</button>`}</div><p class="hint">${mode==='assistant'?t('warning'):t('gameHelp')}</p></section>
  ${mode==='assistant'?`<section class="panel"><div class="head"><div><h2>${t('assistant')}</h2><p id="message" aria-live="polite">${t('ready')}</p></div><span id="status" class="pill">Ready</span></div><div class="stats"><div><small>${t('safe')}</small><strong id="safe-count" class="green">0</strong></div><div><small>${t('mines')}</small><strong id="mine-count" class="red">0</strong></div><div><small>${t('unknown')}</small><strong id="unknown-count">0</strong></div></div><div id="result-list" class="lists"></div></section><section class="panel"><h2>${t('how')}</h2><ol>${t('steps').map(s=>`<li>${s}</li>`).join('')}</ol></section><section class="panel credit-panel"><h2>梦饮酒制作，欢迎star⭐</h2><p>${language==='zh'?'项目地址':'Project'}：<a id="repository-link" href="https://github.com/dreamwinker/Minesweeper-Logic-Solver" target="_blank" rel="noopener noreferrer">https://github.com/dreamwinker/Minesweeper-Logic-Solver</a></p></section>`:''}</main><div id="toast" role="status" aria-live="assertive"></div><footer>Offline · Android ready</footer>`;
  if (Capacitor.isNativePlatform()) {
    const button = document.createElement('button');
    button.className = 'subtle';
    button.textContent = language === 'zh' ? '实时屏幕推理' : 'Live screen reasoning';
    button.onclick = () => mineOverlay.open().catch(() => toast('无法打开悬浮提示设置'));
    document.querySelector('.top-controls').append(button);
    const repositoryLink=document.querySelector('#repository-link');
    if(repositoryLink) repositoryLink.onclick=e=>{e.preventDefault();mineOverlay.openRepository().catch(()=>toast('无法打开项目地址'));};
  }
  buildBoard(); bindControls(); updateUnknown(); if (mode==='play' && game) drawGame();
}

function buildBoard() {
  const board=document.querySelector('#board'); board.classList.toggle('play-board',mode==='play'); cells=[];
  for(let i=0;i<values.length;i++){
    const el=document.createElement(mode==='assistant'?'input':'button'); el.className='cell'; el.dataset.index=i; el.setAttribute('aria-label',`R${Math.floor(i/cols)+1} C${i%cols+1}`);
    if(mode==='assistant'){
      el.maxLength=1;el.inputMode='text';el.value=values[i]==='.'?'':values[i];
      el.addEventListener('input',()=>{const raw=el.value.toUpperCase();if(raw&&!/^[0-8F]$/.test(raw)){el.value='';values[i]='';toast(t('error'));return;}el.value=raw;values[i]=raw;document.querySelector('#board').classList.add('stale');updateUnknown();if(raw){try{solveBoard(values,rows,cols,totalMines);}catch(err){toast(`${t('bad')} ${err.message}`);}}});
      el.addEventListener('click',()=>{if(zeroMode&&values[i]===''){values[i]='0';el.value='0';document.querySelector('#board').classList.add('stale');updateUnknown();}});
      el.addEventListener('keydown',e=>{const j=e.key==='ArrowRight'?i+1:e.key==='ArrowLeft'?i-1:e.key==='ArrowDown'?i+cols:e.key==='ArrowUp'?i-cols:-1;if(j>=0&&j<values.length){e.preventDefault();cells[j].focus();}});
    } else {
      el.type='button';
      el.addEventListener('click',()=>{if(el._suppressClick){el._suppressClick=false;return;}revealCell(game,i);if(game.gameOver)clearGameHints();drawGame();});
      el.addEventListener('contextmenu',e=>{e.preventDefault();if(el._longPressed){el._longPressed=false;el._suppressClick=true;setTimeout(()=>{el._suppressClick=false;},800);}else if(el._touchOrigin){clearTimeout(el._press);el._longPressed=true;el._suppressClick=true;toggleGameFlag(i);}else toggleGameFlag(i);});
      el.addEventListener('touchstart',e=>{if(e.touches.length!==1)return;const touch=e.touches[0];el._touchOrigin=[touch.clientX,touch.clientY];el._longPressed=false;clearTimeout(el._press);el._press=setTimeout(()=>{el._longPressed=true;el._suppressClick=true;toggleGameFlag(i);},500);},{passive:true});
      el.addEventListener('touchmove',e=>{if(!el._touchOrigin||!e.touches.length)return;const touch=e.touches[0];if(Math.abs(touch.clientX-el._touchOrigin[0])+Math.abs(touch.clientY-el._touchOrigin[1])>12){clearTimeout(el._press);el._touchOrigin=null;el._cancelTouchClick=true;}},{passive:true});
      el.addEventListener('touchend',e=>{clearTimeout(el._press);el._touchOrigin=null;if(el._longPressed||el._cancelTouchClick){e.preventDefault();el._suppressClick=true;setTimeout(()=>{el._suppressClick=false;el._longPressed=false;el._cancelTouchClick=false;},800);}},{passive:false});
      el.addEventListener('touchcancel',()=>{clearTimeout(el._press);el._touchOrigin=null;el._suppressClick=false;el._longPressed=false;el._cancelTouchClick=false;});
    }
    cells.push(el);board.append(el);
  }
}
function updateUnknown(){const n=document.querySelector('#unknown-count');if(n)n.textContent=values.filter(v=>v===''||v==='.').length;}
function toast(message){const el=document.querySelector('#toast');el.textContent=message;el.classList.add('show');clearTimeout(toast.timer);toast.timer=setTimeout(()=>el.classList.remove('show'),2800);}
function bindControls(){
  document.querySelector('#lang').onclick=()=>{language=language==='zh'?'en':'zh';render();};
  document.querySelector('#assistant-mode').onclick=()=>{mode='assistant';render();};
  document.querySelector('#play-mode').onclick=()=>{mode='play';game=createGame(rows,cols,totalMines);clearGameHints();render();};
  document.querySelector('#apply-settings').onclick=()=>{const r=Number(document.querySelector('#rows').value),c=Number(document.querySelector('#cols').value),m=Number(document.querySelector('#mine-total').value);if(!Number.isInteger(r)||!Number.isInteger(c)||r<2||r>30||c<2||c>30||!Number.isInteger(m)||m<0||m>=r*c){toast(t('invalid'));return;}rows=r;cols=c;totalMines=m;values=Array(rows*cols).fill('');lastResult=null;if(mode==='play'){game=createGame(rows,cols,totalMines);clearGameHints();}render();};
  if(mode==='play'){
    document.querySelector('#game-analyze').onclick=analyzeGame;
    document.querySelector('#new-game').onclick=()=>{game=createGame(rows,cols,totalMines);clearGameHints();drawGame.notified=false;gameMessage='';render();};return;
  }
  document.querySelector('#zero').onclick=()=>{zeroMode=!zeroMode;render();};
  document.querySelector('#solve').onclick=()=>{
    try{
      const result=solveBoard(values,rows,cols,totalMines);lastResult=result;document.querySelector('#board').classList.remove('stale');
      result.safe.forEach(i=>cells[i].classList.add('safe'));result.mines.forEach(i=>cells[i].classList.add('mine'));
      values.forEach((v,i)=>{if(v==='F')cells[i].classList.add('flagged');else if(/^[0-8]$/.test(v))cells[i].classList.add(`n${v}`);});
      // A forced-safe cell can be auto-filled only when every neighbor is classified.
      const safe=new Set(result.safe),mine=new Set(result.mines);
      for(const i of result.safe){if(values[i]!==''&&values[i]!=='.')continue;const around=neighbors(i,rows,cols);const allKnown=around.every(j=>values[j]==='F'||/^[0-8]$/.test(values[j])||safe.has(j)||mine.has(j));if(allKnown){const clue=around.filter(j=>values[j]==='F'||mine.has(j)).length;values[i]=String(clue);cells[i].value=String(clue);cells[i].classList.add(`n${clue}`);}}
      document.querySelector('#safe-count').textContent=result.safe.length;document.querySelector('#mine-count').textContent=result.mines.length;updateUnknown();document.querySelector('#status').textContent=result.incomplete.length?'Partial':'Analyzed';document.querySelector('#message').textContent=result.incomplete.length?t('partial'):(result.safe.length||result.mines.length?t('found')(result.safe.length,result.mines.length):t('none'));
      const list=document.querySelector('#result-list');list.replaceChildren();for(const [title,arr,cls] of [[t('safe'),result.safe,'green'],[t('mines'),result.mines,'red']])if(arr.length){const p=document.createElement('p');p.className=cls;p.textContent=`${title}: ${arr.map(i=>`R${Math.floor(i/cols)+1} C${i%cols+1}`).join(', ')}`;list.append(p);}
    }catch(err){document.querySelector('#status').textContent='Check input';document.querySelector('#message').textContent=err.message;document.querySelector('#message').classList.add('error');toast(t('bad'));}
  };
  document.querySelector('#clear').onclick=()=>{values=Array(rows*cols).fill('');lastResult=null;render();};
  document.querySelector('#example').onclick=()=>{const sample=['F........','.........','.........','.........','..F.1....','.....F...','.........','.........','.........'];values=Array.from({length:rows*cols},(_,i)=>{const r=Math.floor(i/cols),c=i%cols,ch=sample[r]?.[c];return ch&&/[0-8F]/.test(ch)?ch:'';});render();};
}
function clearGameHints(){gameHints={safe:new Set(),mines:new Set()};gameMessage='';}
function toggleGameFlag(index){const wasFlagged=game.flags.has(index);toggleFlag(game,index);if(wasFlagged!==game.flags.has(index))clearGameHints();drawGame();}
function analyzeGame(){
  if(game.gameOver){toast(t('gameAnalyzeOver'));return;}
  try{
    const entries=Array.from({length:rows*cols},(_,i)=>game.revealed.has(i)?String(game.numbers[i]):game.flags.has(i)?'F':'');
    const result=solveBoard(entries,rows,cols,totalMines);
    gameHints={safe:new Set(result.safe),mines:new Set(result.mines)};
    gameMessage=result.incomplete.length?t('partial'):(result.safe.length||result.mines.length?t('found')(result.safe.length,result.mines.length):t('none'));
    drawGame();
  }catch(error){clearGameHints();gameMessage=error.message;toast(t('bad'));drawGame();}
}
function drawGame(){
  if(!game)return;cells.forEach((el,i)=>{const isOpen=game.revealed.has(i),isFlagged=game.flags.has(i),isMine=game.mines.has(i);el.className='cell';el.disabled=game.gameOver;if(isOpen){el.classList.add('revealed');el.textContent=isMine?'💣':game.numbers[i]||'';if(game.numbers[i])el.classList.add(`n${game.numbers[i]}`);}else if(isFlagged){el.textContent='🚩';el.classList.add('flagged');}else{el.textContent='';if(gameHints.safe.has(i))el.classList.add('safe');else if(gameHints.mines.has(i))el.classList.add('mine');}if(game.gameOver&&isMine&&!isFlagged)el.classList.add('mine');});
  const message=document.querySelector('#game-message');if(message)message.textContent=gameMessage;
  const status=document.querySelector('#game-status');status.textContent=`${t('flags')}: ${game.flags.size}/${totalMines} · ${t('remaining')}: ${totalMines-game.flags.size}`;if(game.gameOver){status.textContent=game.won?t('won'):t('lost');if(!drawGame.notified){toast(status.textContent);drawGame.notified=true;}}else drawGame.notified=false;
}
render();

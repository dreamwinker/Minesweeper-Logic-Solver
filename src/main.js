import { solveBoard, neighbors } from './solver.js';
import './style.css';

const app = document.querySelector('#app');
let rows = 9, cols = 9, totalMines = 10, values = Array(rows * cols).fill('');
let language = 'zh', zeroMode = false, lastResult = null;
const translations = {
  zh: {
    title:'扫雷逻辑助手', subtitle:'输入已揭开的数字，推理必然安全格与地雷', board:'棋盘输入',
    dimensions:'棋盘尺寸', rows:'行', cols:'列', totalMines:'总雷数', clueHelp:'输入 0–8；F 表示你已独立确认的地雷；空白或 . 表示未知。',
    analyze:'⚡ 开始推理', example:'载入示例', clear:'清空棋盘', zero:'批量录入 0：关闭',
    zeroOn:'批量录入 0：开启（点击已确认的空白格）', paste:'粘贴文本棋盘', pasteHint:'每行一行；数字 0–8、F、.；也可用空格或逗号分隔。',
    apply:'应用文本', result:'推理结果', ready:'请输入线索后开始推理。', safe:'必然安全', mines:'必然地雷',
    unknown:'未确定', how:'使用方法', steps:['录入游戏中已经揭开的数字。','只对自己确认的地雷输入 F。','点击“开始推理”。','绿色格可安全揭开；揭开后继续录入新数字。'],
    warning:'不要把求解器建议的地雷直接输入为 F。未知格绝不能自动当作 0。',
    footer:'本地运行 · 无需账号 · 无需联网', edited:'棋盘已修改，请重新推理。', cleared:'棋盘已清空。',
    loaded:'示例已载入。', partial:'部分区域超过搜索上限，未对这些区域作出判断。',
    found:(s,m)=>`找到 ${s} 个必然安全格、${m} 个必然地雷。`, none:'没有找到必然安全格或必然地雷；需要更多线索。',
    safeList:'安全格', mineList:'地雷', regions:'已分析', frontier:'边界格', arrangements:'有效排列（已完成区域）',
    parseError:'文本格式无法识别。请使用 0–8、F、.，每行代表棋盘的一行。',
    reset:'修改棋盘尺寸会清空当前输入，是否继续？'
  },
  en: {
    title:'Minesweeper Logic Solver', subtitle:'Enter revealed clues to prove safe cells and mines', board:'Board input',
    dimensions:'Board size', rows:'Rows', cols:'Columns', totalMines:'Total mines', clueHelp:'Enter 0–8; F means a mine you independently confirmed; blank or . means unknown.',
    analyze:'⚡ Analyze board', example:'Load example', clear:'Clear board', zero:'Zero-entry mode: OFF',
    zeroOn:'Zero-entry mode: ON (tap confirmed empty cells)', paste:'Paste text board', pasteHint:'One row per line; use 0–8, F, .; spaces or commas are also accepted.',
    apply:'Apply text', result:'Reasoning results', ready:'Enter clues, then analyze.', safe:'Guaranteed safe', mines:'Guaranteed mines',
    unknown:'Unresolved', how:'How to use', steps:['Enter numbers already revealed in your game.','Enter F only for independently confirmed mines.','Select Analyze board.','Open a green cell, enter its revealed number, and analyze again.'],
    warning:'Do not enter solver suggestions as confirmed F flags. Unknown cells must never be assumed to be zero.',
    footer:'Local processing · No account · No network required', edited:'Board changed. Analyze again.', cleared:'Board cleared.',
    loaded:'Example loaded.', partial:'Some regions exceeded the search budget and were left unclassified.',
    found:(s,m)=>`Found ${s} guaranteed safe and ${m} guaranteed mine cells.`, none:'No forced move found; more clues may be needed.',
    safeList:'Safe cells', mineList:'Mines', regions:'Regions analyzed', frontier:'Frontier cells', arrangements:'Valid arrangements (completed regions)',
    parseError:'Invalid text format. Use 0–8, F, and . with one board row per line.',
    reset:'Changing board dimensions clears the current entries. Continue?'
  }
};
const t = key => translations[language][key];
function render() {
  app.innerHTML = `
  <header><div><small>OFFLINE LOGIC ASSISTANT</small><h1>${t('title')}</h1><p>${t('subtitle')}</p></div>
    <div class="top-controls"><button id="language" class="subtle">${language === 'zh' ? 'English' : '中文'}</button><span class="pill">V1.1.0 · ${rows}×${cols}</span></div></header>
  <main>
    <section class="panel"><div class="head"><div><h2>${t('board')}</h2><p>${t('clueHelp')}</p></div><span class="legend">🟩 ${t('safe')}　🟥 ${t('mines')}　⬛ ${t('unknown')}</span></div>
      <div class="dimensions"><strong>${t('dimensions')}</strong><label>${t('rows')} <input id="rows" type="number" min="2" max="30" value="${rows}"></label><label>${t('cols')} <input id="cols" type="number" min="2" max="30" value="${cols}"></label><label>${t('totalMines')} <input id="total-mines" type="number" min="0" max="${rows*cols}" value="${totalMines}"></label><button id="resize" class="subtle">应用</button></div>
      <div id="board" class="board" style="--cols:${cols}"></div>
      <div class="actions"><button id="solve" class="primary">${t('analyze')}</button><button id="zero" class="${zeroMode?'active':''}">${zeroMode?t('zeroOn'):t('zero')}</button><button id="example">${t('example')}</button><button id="clear">${t('clear')}</button></div>
      <p class="hint">${t('warning')}</p>
    </section>
    <section class="panel"><div class="head"><div><h2>${t('result')}</h2><p id="message" aria-live="polite">${t('ready')}</p></div><span id="status" class="pill">Ready</span></div>
      <div class="stats"><div><small>${t('safe')}</small><strong id="safe-count" class="green">0</strong></div><div><small>${t('mines')}</small><strong id="mine-count" class="red">0</strong></div><div><small>${t('unknown')}</small><strong id="unknown-count">${values.filter(v=>!v).length}</strong></div></div><div id="lists" class="lists"></div>
    </section>
    <section class="panel"><h2>${t('paste')}</h2><p class="hint">${t('pasteHint')}</p><textarea id="paste" rows="5" spellcheck="false" placeholder="..1F2.1..&#10;...12F.2."></textarea><div class="actions"><button id="apply-paste">${t('apply')}</button></div></section>
    <section class="panel"><h2>${t('how')}</h2><ol>${t('steps').map(s=>`<li>${s}</li>`).join('')}</ol></section>
  </main><footer>${t('footer')}</footer>`;
  buildBoard(); bindControls(); updateCounts();
}
let cells = [];
function buildBoard() {
  const board = document.querySelector('#board'); cells = [];
  for (let i=0;i<values.length;i++) {
    const el=document.createElement('input'); el.className='cell'; el.maxLength=1; el.inputMode='text';
    el.setAttribute('aria-label',`R${Math.floor(i/cols)+1} C${i%cols+1}`);
    el.title=`R${Math.floor(i/cols)+1} C${i%cols+1}`;
    el.value=values[i] === '.' ? '' : values[i];
    el.addEventListener('input',()=>{ const v=el.value.toUpperCase(); el.value=/^[0-8F]?$/.test(v)?v:''; values[i]=el.value; document.querySelector('#board').classList.add('stale'); setMessage(t('edited')); });
    el.addEventListener('click',()=>{ if(zeroMode && values[i]===''){ values[i]='0'; el.value='0'; document.querySelector('#board').classList.add('stale'); setMessage(t('edited')); } });
    el.addEventListener('keydown',e=>{ const next=e.key==='ArrowRight'?i+1:e.key==='ArrowLeft'?i-1:e.key==='ArrowDown'?i+cols:e.key==='ArrowUp'?i-cols:-1; if(next>=0&&next<values.length){e.preventDefault();cells[next].focus();} });
    cells.push(el); board.append(el);
  }
}
function setMessage(message,error=false){const el=document.querySelector('#message');el.textContent=message;el.className=error?'error':'';}
function updateCounts(){document.querySelector('#unknown-count').textContent=values.filter(v=>v===''||v==='.').length;}
function clearMarks(){cells.forEach(c=>c.classList.remove('safe','mine','flagged',...Array.from({length:9},(_,i)=>'n'+i)));['safe-count','mine-count'].forEach(id=>document.querySelector('#'+id).textContent='0');document.querySelector('#lists').replaceChildren();lastResult=null;updateCounts();}
function bindControls(){
  document.querySelector('#language').onclick=()=>{language=language==='zh'?'en':'zh';render();};
  document.querySelector('#resize').onclick=()=>{const r=Number(document.querySelector('#rows').value),c=Number(document.querySelector('#cols').value),m=Number(document.querySelector('#total-mines').value);if(!Number.isInteger(r)||!Number.isInteger(c)||r<2||r>30||c<2||c>30||!Number.isInteger(m)||m<0||m>r*c){setMessage('Rows and columns must be between 2 and 30.',true);return;}if(!confirm(t('reset')))return;rows=r;cols=c;totalMines=m;values=Array(rows*cols).fill('');render();};
  document.querySelector('#zero').onclick=()=>{zeroMode=!zeroMode;render();};
  document.querySelector('#solve').onclick=()=>{
    try{
      const result=solveBoard(values,rows,cols,totalMines);lastResult=result;document.querySelector('#board').classList.remove('stale');
      result.safe.forEach(i=>cells[i].classList.add('safe'));result.mines.forEach(i=>cells[i].classList.add('mine'));
      values.forEach((v,i)=>{if(v==='F')cells[i].classList.add('flagged');else if(/^[0-8]$/.test(v))cells[i].classList.add('n'+v);});
      const safeSet=new Set(result.safe), mineSet=new Set(result.mines);
      for(const i of result.safe){const around=neighbors(i,rows,cols);const known=around.every(j=>values[j]==='F'||/^[0-8]$/.test(values[j])||safeSet.has(j)||mineSet.has(j));if(known){const clue=around.filter(j=>values[j]==='F'||mineSet.has(j)).length;if(values[i]===''){values[i]=String(clue);cells[i].value=String(clue);cells[i].classList.add('n'+clue);}}}
      document.querySelector('#safe-count').textContent=result.safe.length;document.querySelector('#mine-count').textContent=result.mines.length;document.querySelector('#unknown-count').textContent=result.unresolved;
      document.querySelector('#status').textContent=result.incomplete.length?'Partial':'Analyzed';
      setMessage(result.incomplete.length?t('partial'):(result.safe.length||result.mines.length?t('found')(result.safe.length,result.mines.length):t('none')));
      const list=document.querySelector('#lists');
      for(const [name,arr,cls] of [[t('safeList'),result.safe,'green'],[t('mineList'),result.mines,'red']])if(arr.length){const p=document.createElement('p');p.className=cls;p.textContent=name+': '+arr.map(i=>`R${Math.floor(i/cols)+1} C${i%cols+1}`).join(', ');list.append(p);}
      const p=document.createElement('p');p.className='hint';p.textContent=`${t('regions')}: ${result.components} · ${t('frontier')}: ${result.frontierCount} · ${t('arrangements')}: ${result.totalSolutions}`;list.append(p);
    }catch(error){document.querySelector('#status').textContent='Check input';setMessage(error.message,true);}
  };
  document.querySelector('#clear').onclick=()=>{values=Array(rows*cols).fill('');render();setMessage(t('cleared'));};
  document.querySelector('#example').onclick=()=>{const sample=['..1F2.1..','...12F.2.','.....13..','11....2..','F1....1..','11...1.1.','...1.1...','...12.1F1','....1....'];values=Array.from({length:rows*cols},(_,i)=>{const rr=Math.floor(i/cols),cc=i%cols;return sample[rr]?.[cc]&&/[0-8F]/.test(sample[rr][cc])?sample[rr][cc]:'';});render();setMessage(t('loaded'));};
  document.querySelector('#apply-paste').onclick=()=>{
    const raw=document.querySelector('#paste').value.trim();if(!raw){setMessage(t('parseError'),true);return;}
    let parsed;
    if(raw.includes('\n')) parsed=raw.split(/\r?\n/).map(line=>line.trim().split(/[\s,]+/).filter(Boolean).join(''));
    else {const compact=raw.replace(/[\s,]+/g,'');parsed=Array.from({length:rows},(_,r)=>compact.slice(r*cols,(r+1)*cols));}
    if(parsed.length!==rows||parsed.some(line=>line.length!==cols||!/^[0-8F.]+$/.test(line))){setMessage(t('parseError'),true);return;}
    values=parsed.join('').split('').map(v=>v==='.'?'':v);render();setMessage(t('loaded'));
  };
}
render();

import { EditorState, StateEffect } from '@codemirror/state'
import { EditorView } from '@codemirror/view'
import { gsap } from 'gsap'
import { Flip } from 'gsap/Flip'
import { ScrollTrigger } from 'gsap/ScrollTrigger'
import { SplitText } from 'gsap/SplitText'
import { createCodeEditor, getEditorLanguage } from '../../features/editor/codeEditor'
import {
  LANDING_COMMUNITIES,
  LANDING_LANGUAGE_MS,
  LANDING_LEADERBOARD,
  LANDING_SUBMISSIONS,
  LANDING_TEST_CASES,
} from '../../sample/sampleLandingData'

gsap.registerPlugin(ScrollTrigger, SplitText, Flip)

export function mountLandingAnimations() {
  const windowListeners = new AbortController()
  const tickerCallbacks = []
  let animationContext = null
  let codeEditorInstance = null

  function trackTicker(callback) {
    tickerCallbacks.push(callback)
    gsap.ticker.add(callback)
  }

  function afterFontsLoad(callback) {
    document.fonts.ready.then(() => {
      // Công việc chạy sau khi font tải xong cũng phải nằm trong context, nếu không khi unmount sẽ không dừng được.
      if (!windowListeners.signal.aborted) animationContext.add(callback)
    })
  }

  // Đoạn script chuyển từ trang tĩnh gọi addEventListener toàn cục; hàm này gom các listener của window vào một abort signal.
  function addEventListener(type, listener) {
    window.addEventListener(type, listener, { signal: windowListeners.signal })
  }

  document.documentElement.classList.add('gs')
  gsap.ticker.lagSmoothing(0)
  animationContext = gsap.context(() => {
    codeEditorInstance = runLandingScript({ trackTicker, afterFontsLoad, addEventListener })
    revealOnScroll()
    afterFontsLoad(() => ScrollTrigger.refresh())
  })

  return function unmountLandingAnimations() {
    windowListeners.abort()
    tickerCallbacks.forEach((callback) => gsap.ticker.remove(callback))
    codeEditorInstance?.destroy()
    codeEditorInstance = null
    animationContext.revert()
    document.documentElement.classList.remove('gs')
  }
}

function revealOnScroll() {
  const revealElements = document.querySelectorAll('.landing-page .rv')
  if (matchMedia('(prefers-reduced-motion: reduce)').matches) {
    revealElements.forEach((element) => element.classList.add('in'))
    return
  }
  ScrollTrigger.batch(revealElements, {
    start: 'top 90%',
    end: 'max',
    once: true,
    onEnter: (batch) =>
      gsap.to(batch, {
        opacity: 1,
        y: 0,
        duration: 0.9,
        ease: 'power3.out',
        stagger: 0.09,
        overwrite: 'auto',
        onComplete: () => batch.forEach((element) => element.classList.add('in')),
      }),
  })
}

/* Chuyển từ trang landing tĩnh sang. Ô tìm kiếm trên navbar và chữ DEVCLIMB ở footer nay nằm trong
   components/layouts (NavSearch.vue, SiteFooter.vue). */
function runLandingScript({ trackTicker, afterFontsLoad, addEventListener }) {
  const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)').matches, animate = !reducedMotion;
  const $ = function(s){ return document.querySelector(s); }, $$ = function(s){ return [].slice.call(document.querySelectorAll(s)); };
  const small = function(){ return innerWidth < 760; };
  const RAMP = ' .:-=+*x#X';

  /* chỉ chạy vòng lặp khi phần tử đang hiển thị trên màn hình (tiết kiệm pin trên điện thoại) */
  function whileVisible(trigger, anim){ if (!animate) return; anim.pause(); ScrollTrigger.create({trigger:trigger,start:'top bottom',end:'bottom top',onToggle:function(s){ s.isActive ? anim.play() : anim.pause(); }}); }
  function onTicker(trigger, fps, fn){ if (!animate) { fn(0); return; } let vis = false, last = 0; ScrollTrigger.create({trigger:trigger,start:'top bottom',end:'bottom top',onToggle:function(s){ vis = s.isActive; }}); trackTicker(function(){ if (!vis) return; const n = performance.now(); if (n - last > 1000/fps){ last = n; fn(n/1000); } }); }

  /* hiệu ứng giải mã chữ ngẫu nhiên (như "Navia*Zia-" → "Navigation" của Firecrawl) */
  const GLYPH = '!<>-_\\/[]{}=+*^?#%01';
  function scramble(el, text, dur){ if (!animate) { el.textContent = text; return; } const o = {p:0};
    return gsap.to(o,{p:1,duration:dur||.8,ease:'none',onUpdate:function(){ const n = Math.floor(o.p*text.length); el.textContent = text.slice(0,n) + text.slice(n).replace(/[^ ]/g,function(){ return GLYPH[Math.random()*GLYPH.length|0]; }); },onComplete:function(){ el.textContent = text; }}); }

  /* ========== PHẦN HERO ========== */
  const hero = $('#hero'), cellsEl = $('#cells'), heroIn = $('#heroIn');
  let free = [];
  const ICONS = {code:'0010001000100010101000100',check:'0000000001000101010001000',flame:'0010001100011101111101110',cup:'1111111111011100010001110',user:'0111001110001001111110001',lines:'1111000000111000000011111',dots:'1010100000101010000010101',lt:'0001000100010000010000010'};
  const ICON_SEQ = ['code','check','lines','flame','cup','user','lt','dots'];
  function buildGrid(){
    const W = hero.clientWidth, H = hero.clientHeight, target = small() ? 72 : 104;
    const cols = Math.max(4, Math.round(W/target)), cs = W/cols, rows = Math.ceil(H/cs);
    cellsEl.style.gridTemplateColumns = 'repeat('+cols+','+cs+'px)'; cellsEl.style.gridAutoRows = cs+'px';
    const hr = hero.getBoundingClientRect(), br = heroIn.getBoundingClientRect();
    let c0 = Math.max(0, Math.floor((br.left-hr.left)/cs)), c1 = Math.min(cols-1, Math.floor((br.right-hr.left-1)/cs));
    let r0 = Math.max(1, Math.floor((br.top-hr.top+cs*.6)/cs)), r1 = Math.min(rows-1, Math.floor((br.bottom-hr.top-1)/cs));
    if (small()) { c0 = 0; c1 = cols-1; r0 = 1; r1 = rows-2; }
    let html = '';
    for (let r = 0; r < rows; r++) for (let c = 0; c < cols; c++){ const u = c >= c0 && c <= c1 && r >= r0 && r <= r1; html += '<div class="cell'+(u?' under':'')+'" data-c="'+c+'" data-r="'+r+'">'+(u?'':'<i class="f"></i>')+'</div>'; }
    cellsEl.innerHTML = html;
    free = $$('#cells .cell').filter(function(el){ return !el.classList.contains('under'); });
    $$('.spark').forEach(function(s){ s.remove(); });
    if (!small()) [[c0, r0],[c1+1, r0]].forEach(function(p){ const s = document.createElement('span'); s.className = 'spark'; s.innerHTML = '<svg viewBox="0 0 24 24"><path d="M12 0c.6 6.2 5.8 11.4 12 12-6.2.6-11.4 5.8-12 12-.6-6.2-5.8-11.4-12-12C6.2 11.4 11.4 6.2 12 0z"/></svg>'; s.style.left = (p[0]*cs)+'px'; s.style.top = (p[1]*cs)+'px'; hero.appendChild(s); });
    const pad = 14, last = Math.min(rows-1, r1 + (small() ? 1 : 0));
    [['#cl1',0,0],['#cl2',1,0],['#cl3',0,last],['#cl4',1,last]].forEach(function(l){ const el = $(l[0]); el.style.top = (l[2]*cs + pad)+'px'; el.style.left = l[1] ? 'auto' : pad+'px'; el.style.right = l[1] ? pad+'px' : 'auto'; });
    /* biểu tượng xen kẽ trái/phải, so le theo hàng và cột, không bao giờ nằm ở ô có nhãn góc */
    let spots = [];
    if (small()) spots = [[1,0],[cols-2,0]];
    else {
      const leftC = [], rightC = []; for (let cc = 0; cc < c0; cc++) leftC.push(cc); for (let cr = c1+1; cr < cols; cr++) rightC.push(cr);
      const rowsAvail = []; for (let rr = 1; rr < rows-1; rr++) rowsAvail.push(rr);
      [[0,.15],[1,.3],[0,.55],[1,.7],[0,.85],[1,.05]].forEach(function(s, k){
        const side = s[0] ? rightC : leftC; if (!side.length) return;
        spots.push([side[(k >> 1) % side.length], rowsAvail[Math.min(rowsAvail.length-1, Math.floor(s[1]*rowsAvail.length))]]);
      });
    }
    spots.forEach(function(s){ const cell = cellsEl.querySelector('.cell[data-c="'+s[0]+'"][data-r="'+s[1]+'"]'); if (!cell || cell.classList.contains('under') || cell.querySelector('.pix')) return;
      const p = document.createElement('div'); p.className = 'pix'; p.innerHTML = new Array(26).join('<i></i>'); cell.appendChild(p); });
  }
  function morph(pix, name){ const bits = ICONS[name], sq = pix.children;
    for (let i = 0; i < 25; i++){ const on = bits[i] === '1'; if (!animate) { sq[i].style.opacity = on ? 1 : 0; sq[i].style.transform = 'none'; continue; }
      gsap.to(sq[i],{opacity:on?1:0,scale:on?1:.4,duration:.25,delay:Math.random()*.45,ease:on?'back.out(3)':'power2.in',overwrite:true}); } }
  const asL = $('#asL'), asR = $('#asR');
  function asciiFrame(t){
    function block(mirror){ let out = ''; const C = 30, Rw = 11;
      for (let y = 0; y < Rw; y++){ let line = '';
        for (let x = 0; x < C; x++){ const xx = mirror ? C-1-x : x, v = (C-xx)/C*.55 + y/Rw*.55 - .45 + .35*Math.sin(xx*.45 + y*.8 - t*2.2) + .2*Math.sin(xx*.13 - t*1.1);
          line += (Rw-y)/Rw < (C-xx)/C*1.3 ? RAMP[Math.max(0, Math.min(9, Math.round(v*10)))] : ' '; }
        out += line + '\n'; }
      return out; }
    asL.textContent = block(false); asR.textContent = block(true);
  }
  function heroBoot(){
    buildGrid(); const pixes = $$('.pix');
    if (!animate) { $$('.cell').forEach(function(c){ c.style.setProperty('--dot',1); }); pixes.forEach(function(p,i){ morph(p, ICON_SEQ[i % 8]); }); asciiFrame(0); return; }
    const flashes = free.map(function(c){ return c.querySelector('.f'); }).filter(Boolean);
    const split = SplitText.create('#h1 span',{type:'lines',mask:'lines'});
    gsap.timeline({defaults:{ease:'power4.out'}})
      .fromTo(flashes,{opacity:0},{opacity:1,duration:.22,yoyo:true,repeat:1,ease:'power1.inOut',stagger:{each:.008,from:'random'}},0)
      .fromTo('.cell',{'--dot':0},{'--dot':1,duration:.6,stagger:{each:.004,from:'center'}},.25)
      .from('.spark',{scale:0,rotate:-90,duration:.8,ease:'back.out(2)',stagger:.12},.45)
      .from(split.lines,{yPercent:110,duration:1,stagger:.12},.35)
      .from('.hero .sub, .hero .cta-row',{y:16,autoAlpha:0,duration:.7,stagger:.1},.7)
      .add(function(){ $$('.corner-l').forEach(function(el){ scramble(el, el.textContent, .9); }); }, 1)
      .from('.ascii',{autoAlpha:0,duration:1.2},1.1)
      .add(function(){ pixes.forEach(function(p,i){ gsap.delayedCall(i*.25, function(){ morph(p, ICON_SEQ[i % 8]); }); }); }, 1.2);
    let step = 0; const cycle = gsap.timeline({repeat:-1,repeatDelay:2.6,delay:3.5,onRepeat:function(){ step++; $$('.pix').forEach(function(p,i){ gsap.delayedCall(i*.2, function(){ morph(p, ICON_SEQ[(i+step) % 8]); }); }); }}); cycle.to({},{duration:.01});
    const spin = gsap.to('.spark svg',{rotate:360,duration:12,ease:'none',repeat:-1});
    const blip = gsap.timeline({repeat:-1,repeatDelay:.9,delay:3}); blip.add(function(){ if (!free.length) return; const f = free[Math.random()*free.length|0].querySelector('.f'); if (f) gsap.fromTo(f,{opacity:.9},{opacity:0,duration:1.2,ease:'power2.out'}); });
    ScrollTrigger.create({trigger:hero,start:'top bottom',end:'bottom top',onToggle:function(s){ [cycle, spin, blip].forEach(function(a){ s.isActive ? a.resume() : a.pause(); }); }});
    onTicker(hero, 14, function(t){ if (!small()) asciiFrame(t); });
  }
  afterFontsLoad(heroBoot);
  let lastW = innerWidth, rz;
  addEventListener('resize', function(){ clearTimeout(rz); rz = setTimeout(function(){ if (innerWidth === lastW) return; lastW = innerWidth; buildGrid(); $$('.cell').forEach(function(c){ c.style.setProperty('--dot',1); }); $$('.pix').forEach(function(p,i){ morph(p, ICON_SEQ[i % 8]); }); }, 200); });

  /* ========== 01 · GIẢI BÀI: CodeMirror thật, chọn ngôn ngữ, test ẩn ========== */
  const srcEl = $('#src'), jEl = $('#judgeT'), vline = $('#vline'), ptabs = $('#ptabs');
  let cur = 'python', runTl;
  const codeEditor = createCodeEditor({
    parent: srcEl,
    language: cur,
    doc: getEditorLanguage(cur).starter,
    onRun: runTests,
  });
  // Khoá chỉnh sửa CodeMirror trên trang landing để chỉ xem minh hoạ.
  codeEditor.view.dispatch({
    effects: StateEffect.appendConfig.of([EditorView.editable.of(false), EditorState.readOnly.of(true)]),
  });
  jEl.innerHTML = LANDING_TEST_CASES.map(function(t,i){ return '<div><i></i>case '+(i+1)+' · '+t+'<small>–</small></div>'; }).join('');
  const rowsJ = [].slice.call(jEl.children);
  function settle(i, ms){ const d = rowsJ[i]; d.classList.add('ok'); d.querySelector('small').textContent = ms+' ms'; }
  function runTests(){ const ms = LANDING_LANGUAGE_MS[cur] || 12;
    rowsJ.forEach(function(d){ d.classList.remove('ok'); d.querySelector('small').textContent = '–'; });
    vline.innerHTML = '<span>running…</span>';
    const done = function(){ vline.innerHTML = '<b>ACCEPTED</b><span>5/5 tests · '+ms+' ms</span>'; };
    if (!animate) { rowsJ.forEach(function(d,i){ settle(i, Math.max(1, ms - 4 + i)); }); done(); return; }
    if (runTl) runTl.kill();
    runTl = gsap.timeline();
    rowsJ.forEach(function(d,i){ runTl.add(function(){ settle(i, Math.max(1, ms - 4 + i)); }, .25 + i*.3).fromTo(d,{x:-6},{x:0,duration:.3,ease:'power3.out'}, .25 + i*.3); });
    runTl.add(done, '+=.15');
  }
  function showLang(l){ cur = l;
    [].forEach.call(ptabs.querySelectorAll('.ptab'), function(b){ b.setAttribute('aria-selected', b.dataset.l === l); });
    codeEditor.setLanguage(l);
    codeEditor.setValue(getEditorLanguage(l).starter);
    runTests();
  }
  ptabs.addEventListener('click', function(e){ const b = e.target.closest('.ptab'); if (b) showLang(b.dataset.l); });
  $('#runBtn').addEventListener('click', runTests);
  runTests();
  if (animate) ScrollTrigger.create({trigger:'#solve .pg-body',start:'top 75%',once:true,onEnter:runTests});

  /* ========== 02 · CHẤM BÀI: luồng kết quả + sơ đồ gói tin ========== */
  const subrows = $('#subrows'); subrows.innerHTML = LANDING_SUBMISSIONS.concat(LANDING_SUBMISSIONS).map(function(s){ return '<div class="rw"><b>'+s[0]+'</b><span class="v'+(s[1]==='ACCEPTED'?' ok':'')+'">'+s[1]+'</span><span>'+s[2]+'</span></div>'; }).join('');
  if (animate) whileVisible('.feed', gsap.to(subrows,{yPercent:-50,duration:22,ease:'none',repeat:-1}));
  if (animate) {
    whileVisible('#diag', gsap.to('#diag svg.arc',{rotate:360,duration:3,ease:'none',repeat:-1,transformOrigin:'50% 50%'}));
    whileVisible('#diag', gsap.to('#diag svg.arc2',{rotate:-360,duration:6,ease:'none',repeat:-1,transformOrigin:'50% 50%'}));
    gsap.matchMedia().add({d:'(min-width: 901px)', m:'(max-width: 900px)'}, function(ctx){
      const tw = gsap.timeline({repeat:-1,repeatDelay:.5});
      const wires = $$('.wire i');
      const prop = ctx.conditions.d ? {x:48} : {y:24}, from = ctx.conditions.d ? {x:0} : {y:0};
      wires.forEach(function(w,i){
        const t0 = 0.05 + i * 0.8;
        tw.set(w, Object.assign({autoAlpha:0}, from), 0)
          .to(w, {autoAlpha:1, duration:0.05}, t0)
          .to(w, Object.assign({duration:0.7, ease:'power1.inOut'}, prop), t0)
          .to(w, {autoAlpha:0, duration:0.1}, t0 + 0.65);
      });
      const archDot = $('#diag .arch-dot');
      if (archDot) {
        const archProgress = { t: 0 };
        tw.set(archProgress, { t: 0 }, 0)
          .set(archDot, { autoAlpha: 0, attr: { cx: 364, cy: 52 } }, 0)
          .to(archDot, { autoAlpha: 1, duration: 0.05 }, 1.65)
          .to(archProgress, {
            t: 1,
            duration: 0.9,
            ease: 'power1.inOut',
            onUpdate: function () {
              const t = archProgress.t, u = 1 - t;
              const x = u * u * 364 + 2 * u * t * 210 + t * t * 56;
              const y = u * u * 52 + 2 * u * t * 2 + t * t * 52;
              archDot.setAttribute('cx', x.toFixed(1));
              archDot.setAttribute('cy', y.toFixed(1));
            },
          }, 1.65)
          .to(archDot, { autoAlpha: 0, duration: 0.1 }, 2.5);
      }
      whileVisible('#diag', tw);
    });
  }

  /* ========== 03 · THI ĐẤU: bảng xếp hạng, đồng hồ đếm ngược, khóa thảo luận ========== */
  const people = LANDING_LEADERBOARD.map(function(p){ return [p[0], p[1]]; });
  $('#lb').innerHTML = people.map(function(p,i){ return '<div data-n="'+p[0]+'"><b>'+String(i+1).padStart(2,'0')+'</b>'+p[0]+'<span>'+p[1]+'</span></div>'; }).join('');
  if (animate) { const lbl = gsap.timeline({repeat:-1,repeatDelay:2}); lbl.add(function(){ const rows = $$('#lb div'), st = Flip.getState(rows), k = 1 + (Math.random()*5|0); people[k][1] += 20 + (Math.random()*40|0); people.sort(function(a,b){ return b[1]-a[1]; });
      const by = {}; rows.forEach(function(r){ by[r.dataset.n] = r; }); people.forEach(function(p,i){ const r = by[p[0]]; r.querySelector('b').textContent = String(i+1).padStart(2,'0'); r.querySelector('span').textContent = p[1]; $('#lb').appendChild(r); }); Flip.from(st,{duration:.7,ease:'power3.inOut'}); });
    whileVisible('#lb', lbl); }

  /* ========== 04 · CỘNG ĐỒNG ========== */
  const CM = LANDING_COMMUNITIES;
  let cmCur = 0, cmTl;
  function showCM(i){ cmCur = i; const c = CM[i];
    $('#cmUrl').textContent = c.u;
    $('#cmName').innerHTML = c.n + ' <span class="badge">' + c.vis + '</span> <span class="cm-members">' + c.members + '</span>';
    $('#cmDesc').textContent = c.d;
    $('#cmRoles').innerHTML = c.roles.map(function(r){ return '<span><b>'+r[1]+'</b>'+r[0]+'</span>'; }).join('');
    $('#cmRows').innerHTML = c.rows.map(function(r){ return '<div><span>'+r[0]+'</span><b>'+r[1]+'</b></div>'; }).join('');
    if (!animate) return;
    if (cmTl) cmTl.kill();
    cmTl = gsap.timeline({onComplete:function(){ showCM((cmCur+1) % CM.length); }});
    cmTl.from('.cm-id > *, #cmRows div',{autoAlpha:0,y:8,duration:.4,stagger:.05,ease:'power3.out'},0);
    cmTl.to({},{duration:6},0);
  }
  showCM(0);
  if (animate) ScrollTrigger.create({trigger:'#communities',start:'top bottom',end:'bottom top',onToggle:function(s){ if (cmTl) s.isActive ? cmTl.resume() : cmTl.pause(); }});

  /* ========== 05 · CÂU HỎI THƯỜNG GẶP ========== */
  $$('.qa button').forEach(function(b){ b.addEventListener('click', function(){ const o = b.parentNode.classList.toggle('open'); b.setAttribute('aria-expanded', o); }); });

  /* ========== BẮT ĐẦU: danh sách việc được đánh dấu một lần khi cuộn tới ========== */
  const stEls = $$('#start .st');
  function tick(d){ d.classList.add('ok'); d.querySelector('small').textContent = 'done'; }
  if (!animate) stEls.forEach(tick);
  else ScrollTrigger.create({trigger:'#start',start:'top 80%',once:true,onEnter:function(){ stEls.forEach(function(d,i){ gsap.delayedCall(.3 + i*.45, function(){ tick(d); }); }); }});

  if (!animate) return;
  return codeEditor;
}

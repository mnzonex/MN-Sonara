const eqs=[...document.querySelectorAll('.eq')],P={Original:t=>.7,Warm:t=>.95-t*.5,Vocal:t=>.3+.7*Math.sin(t*Math.PI),Bass:t=>1-t*.7,Bright:t=>.3+t*.7,'Bass Boost':t=>t<.35?1:.35,'Volume Lift':t=>1,'8D':t=>.4+.6*Math.abs(Math.sin(t*9))};
const bars=eqs.flatMap(e=>Array.from({length:32},()=>e.appendChild(document.createElement('i'))));
function set(n){bars.forEach((b,i)=>{b.style.setProperty('--h',(P[n]((i%32)/31)*(.7+Math.random()*.3)).toFixed(2));b.style.setProperty('--d',(.35+Math.random()*.6).toFixed(2)+'s')})}
set('Original');
document.querySelectorAll('[data-p]').forEach(b=>b.onclick=()=>{document.querySelectorAll('[data-p]').forEach(x=>x.setAttribute('aria-pressed',x===b));set(b.dataset.p)});
const c=document.getElementById('copy');
if(c)c.onclick=async()=>{const m=document.getElementById('msg');try{await navigator.clipboard.writeText('766308505');m.textContent='Binance ID copied.'}catch(e){getSelection().selectAllChildren(document.getElementById('bid'));m.textContent='ID selected. Copy it from your menu.'}};
if('IntersectionObserver' in window){
const io=new IntersectionObserver(es=>es.forEach(e=>{if(e.isIntersecting){e.target.classList.add('in');io.unobserve(e.target)}}),{rootMargin:'0px 0px -60px'});
document.querySelectorAll('main>section:not(.hero):not(.donate)>*:not(input),.donate>*,footer>*').forEach(el=>{el.classList.add('reveal');io.observe(el)});
}

/* desktop home: every section fits one screen and scrolling locks to it */
if(document.querySelector('.hero')){
const desk=matchMedia('(min-width:900px) and (min-height:560px)'),calm=matchMedia('(prefers-reduced-motion:reduce)'),root=document.documentElement,
head=document.querySelector('header'),foot=document.querySelector('footer'),secs=[...document.querySelectorAll('main>section')],boxes=[...document.querySelectorAll('details')],DURATION=1000;
let busy=false,held=false,last=0,timer,current=0;
const stopAt=s=>Math.round(Math.min(s.getBoundingClientRect().top+scrollY-head.offsetHeight,root.scrollHeight-innerHeight));
const nearest=()=>secs.reduce((b,s,n)=>Math.abs(stopAt(s)-scrollY)<Math.abs(stopAt(secs[b])-scrollY)?n:b,0);
function fit(){
secs.forEach(s=>s.style.zoom=s.style.height=s.style.minHeight='');
root.classList.toggle('lock',desk.matches);
if(!desk.matches)return;
boxes.forEach(d=>d.open=true);
secs.forEach((s,i)=>{
const room=innerHeight-head.offsetHeight-(i===secs.length-1?foot.offsetHeight:0);
let z=1;s.style.height='auto';s.style.minHeight='0';
for(let k=0;k<4;k++){const h=s.getBoundingClientRect().height;if(h<=room+1)break;z=Math.max(.55,z*room/h*.99);s.style.zoom=z}
s.style.height=s.style.minHeight=room/z+'px';
});
scrollTo({top:stopAt(secs[current]),behavior:'instant'});
}
function go(n){
current=Math.max(0,Math.min(n,secs.length-1));
const from=scrollY,end=stopAt(secs[current]),t0=performance.now(),time=calm.matches?1:DURATION;busy=held=true;
requestAnimationFrame(function step(now){
const p=Math.min(1,Math.max(0,(now-t0)/time)),e=p<.5?4*p*p*p:1-Math.pow(-2*p+2,3)/2;
scrollTo({top:from+(end-from)*e,behavior:'instant'});
if(p<1)requestAnimationFrame(step);else busy=false});
}
addEventListener('wheel',ev=>{
if(!desk.matches||ev.ctrlKey||Math.abs(ev.deltaY)<=Math.abs(ev.deltaX))return;
ev.preventDefault();
const now=performance.now(),quiet=now-last>180;last=now;
if(busy||(held&&!quiet))return;
held=false;go(nearest()+(ev.deltaY>0?1:-1));
},{passive:false});
addEventListener('keydown',ev=>{
if(!desk.matches||ev.ctrlKey||ev.altKey||ev.metaKey||ev.target.closest('button,input,summary,a,label'))return;
const d={ArrowDown:1,PageDown:1,' ':ev.shiftKey?-1:1,ArrowUp:-1,PageUp:-1}[ev.key];
if(!d)return;ev.preventDefault();if(!busy)go(nearest()+d);
});
/* scrollbar drag or anything else: settle on the nearest section */
addEventListener('scroll',()=>{clearTimeout(timer);if(!busy&&desk.matches)timer=setTimeout(()=>{const n=nearest();if(Math.abs(stopAt(secs[n])-scrollY)>2)go(n);else current=n},220)},{passive:true});
document.querySelectorAll('img[loading]').forEach(i=>{if(desk.matches)i.loading='eager'});
addEventListener('resize',fit);addEventListener('load',fit);document.fonts.ready.then(fit);fit();
}

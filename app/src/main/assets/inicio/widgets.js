const leer=(k,d)=>{try{return JSON.parse(localStorage.getItem(k))??d}catch(e){return d}};
const poner=(k,v)=>{try{localStorage.setItem(k,JSON.stringify(v))}catch(e){alert('No se pudo guardar')}};
const nodo=(t,c,x)=>{const e=document.createElement(t);if(c)e.className=c;if(x!==undefined)e.textContent=x;if(t==='button')e.type='button';return e};
const TIPOS={reloj:'Reloj',crono:'Cronómetro',timer:'Temporizador',nota:'Nota',tareas:'Tareas',calendario:'Calendario',contador:'Contador',calc:'Calculadora'};
let relojes=[],tic=0;
// Cada página guarda solo su widget, para no pisar lo que cambió otra
function guardarUno(w){const a=leer('wg',[]),i=a.findIndex(o=>o.id===w.id);if(i<0)return;a[i]=w;poner('wg',a)}
const borrarUno=id=>poner('wg',leer('wg',[]).filter(o=>o.id!==id));
const esCristal=w=>w.v??leer('vidrio',true);
function latido(){clearTimeout(tic);if(document.hidden||!relojes.length)return;relojes.forEach(f=>f());tic=setTimeout(latido,500)}
document.addEventListener('visibilitychange',latido);
const PIN='<svg viewBox="0 0 24 24"><path d="M9 3h6l-1 6 4 4H6l4-4z M12 13v8"/></svg>';
const dos=n=>String(Math.floor(n)).padStart(2,'0');
function reloj_w(c){const svg=nodo('div');svg.innerHTML='<svg class="esfera" viewBox="0 0 100 100"><circle cx="50" cy="50" r="46"/><path d="M50 7v6M50 87v6M7 50h6M87 50h6"/><line class="h" x1="50" y1="50" x2="50" y2="28"/><line class="m" x1="50" y1="50" x2="50" y2="17"/><line class="s" x1="50" y1="56" x2="50" y2="14"/></svg>';
const t=nodo('div','lectura');c.append(svg,t);relojes.push(()=>{const d=new Date(),g=(k,a)=>svg.querySelector('.'+k).style.transform=`rotate(${a}deg)`;g('h',(d.getHours()%12)*30+d.getMinutes()/2);g('m',d.getMinutes()*6);g('s',d.getSeconds()*6);t.textContent=d.toLocaleDateString('es-MX',{weekday:'long'})})}
function tiempo_w(c,w){const atras=w.t==='timer';let[corre,desde,acum]=Array.isArray(w.c)?w.c:[false,0,0];const total=()=>(w.d||5)*60000,fijar=()=>{w.c=[corre,desde,acum];salvar(w)};
const l=nodo('div','grande'),m=nodo('div','trio'),ini=nodo('button','','Iniciar'),cero=nodo('button','','Reiniciar');m.append(ini,cero);c.append(l,m);
const ver=()=>{let t=acum+(corre?Date.now()-desde:0);if(atras){t=Math.max(0,total()-t);if(!t&&corre){corre=false;acum=total();ini.textContent='Iniciar';fijar();if(navigator.vibrate)navigator.vibrate([400,150,400])}}
const s=atras?Math.ceil(t/1000):Math.floor(t/1000);l.textContent=dos(s/60)+':'+dos(s%60)};
ini.onclick=()=>{if(corre){acum+=Date.now()-desde;corre=false}else{if(atras&&acum>=total())acum=0;desde=Date.now();corre=true}ini.textContent=corre?'Pausar':'Iniciar';fijar();ver()};
cero.onclick=()=>{corre=false;acum=0;ini.textContent='Iniciar';fijar();ver()};
if(corre)ini.textContent='Pausar';
if(atras){const a=nodo('div','trio');[['−1 min',-1],['+1 min',1]].forEach(([n,k])=>{const b=nodo('button','',n);b.onclick=()=>{w.d=Math.max(1,Math.min(99,(w.d||5)+k));cero.onclick()};a.append(b)});c.append(a)}
relojes.push(ver);ver()}
function nota_w(c,w){const a=nodo('textarea');a.maxLength=4000;a.placeholder='Escribe algo...';a.value=w.d||'';a.oninput=()=>{w.d=a.value;salvar(w)};c.append(a)}
function tareas_w(c,w){w.d=Array.isArray(w.d)?w.d:[];const l=nodo('div'),i=nodo('input');i.placeholder='Nueva tarea ↵';i.maxLength=80;
const ver=()=>{l.textContent='';w.d.forEach((t,n)=>{const f=nodo('div','tarea'),m=nodo('button',t[1]?'hecha':'',(t[1]?'☑ ':'☐ ')+t[0]),q=nodo('button','','×');m.onclick=()=>{t[1]=!t[1];salvar(w);ver()};q.onclick=()=>{w.d.splice(n,1);salvar(w);ver()};f.append(m,q);l.append(f)})};
i.onkeydown=e=>{if(e.key==='Enter'&&i.value.trim()&&w.d.length<20){w.d.push([i.value.trim(),false]);i.value='';salvar(w);ver()}};c.append(l,i);ver()}
function calendario_w(c){const h=new Date(),a=h.getFullYear(),m=h.getMonth();c.append(nodo('div','lectura',h.toLocaleDateString('es-MX',{month:'long',year:'numeric'})));
const g=nodo('div','mes');['L','M','M','J','V','S','D'].forEach(d=>g.append(nodo('i','',d)));for(let i=(new Date(a,m,1).getDay()+6)%7;i>0;i--)g.append(nodo('span'));
for(let d=1,n=new Date(a,m+1,0).getDate();d<=n;d++)g.append(nodo('span',d===h.getDate()?'hoy':'',d));c.append(g)}
function contador_w(c,w){w.d=+w.d||0;const n=nodo('div','grande',w.d),m=nodo('div','trio');[['−',-1],['0',0],['+',1]].forEach(([t,k])=>{const b=nodo('button','',t);b.onclick=()=>{w.d=k?w.d+k:0;n.textContent=w.d;salvar(w)};m.append(b)});c.append(n,m)}
function calcular(x){let t=x.trim().replace(/,/g,'.').replace(/[×x]/g,'*').replace(/÷/g,'/');
if(!/^[\d\s.+\-*\/^%()√]+$/.test(t)||!/[\d)%]\s*[+\-*\/^]\s*[\d(√\-]|√\s*[\d(]|\d%/.test(t))return null;
t=t.replace(/-/g,' - ').replace(/\^/g,'**').replace(/%/g,'/100').replace(/√\s*(\d+(\.\d+)?|\([^()]*\))/g,'Math.sqrt($1)');
try{const r=Function('return ('+t+')')();return Number.isFinite(r)?+r.toPrecision(10):null}catch(e){return null}}
function calc_w(c,w){const i=nodo('input','op_c'),r=nodo('div','res');i.placeholder='20+20';i.inputMode='tel';i.maxLength=60;i.value=w.d||'';
const ver=()=>{const t=calcular(i.value);r.textContent='= '+(t===null?0:t)};i.oninput=()=>{w.d=i.value;salvar(w);ver()};c.append(i,r);ver()}
const HACER={calc:calc_w,reloj:reloj_w,crono:tiempo_w,timer:tiempo_w,nota:nota_w,tareas:tareas_w,calendario:calendario_w,contador:contador_w};

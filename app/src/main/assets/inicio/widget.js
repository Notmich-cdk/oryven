const q=new URLSearchParams(location.search),id=+q.get('id');
let mio=null,visto='';
const salvar=w=>{guardarUno(w);visto=firma()};
const firma=()=>JSON.stringify([leer('wg',[]).find(o=>o.id===id),leer('vidrio',true),leer('color','')]);
if(q.get('n')&&TIPOS[q.get('t')]&&!leer('wg',[]).some(o=>o.id===id))poner('wg',[...leer('wg',[]),{id,t:q.get('t'),x:.1,y:.5,s:1}]);
function medir(){const e=document.querySelector('.w');if(e)location.href='app://alto-'+Math.ceil(e.offsetHeight)}
function pintar(){visto=firma();mio=leer('wg',[]).find(o=>o.id===id);document.body.textContent='';relojes=[];
document.documentElement.style.setProperty('--acento',leer('color','#c3b7fa'));
if(!mio||!TIPOS[mio.t])return;
const e=nodo('div','w '+(esCristal(mio)?'cristal':'solido')),d=nodo('div');HACER[mio.t](d,mio);e.append(d);document.body.append(e);
new ResizeObserver(()=>setTimeout(medir,0)).observe(e);escalar(+q.get('s')||1);latido()}
let escalaW=1;
window.escalar=s=>{escalaW=s;const e=document.querySelector('.w');if(e){e.style.transformOrigin='top left';e.style.transform='scale('+s+')'}};
window.revisar=()=>{if(firma()!==visto){const s=escalaW;pintar();escalar(s)}else latido()};
window.alternarVidrio=()=>{if(!mio)return;mio.v=!esCristal(mio);salvar(mio);visto='';revisar()};
window.addEventListener('storage',()=>{if(!document.activeElement||!['TEXTAREA','INPUT'].includes(document.activeElement.tagName))revisar()});
pintar();

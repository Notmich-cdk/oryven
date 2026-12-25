// Ahorro de datos y sitios bloqueados por ti
let ahorro = false, dominios = [];
function conectar() {
  const puerto = browser.runtime.connectNative('app');
  puerto.onMessage.addListener(m => { ahorro = m.ahorro; dominios = m.dominios; });
  puerto.onDisconnect.addListener(() => setTimeout(conectar, 500));
}
conectar();
browser.webRequest.onBeforeRequest.addListener(d => {
  if (d.type === 'main_frame') return {};
  const h = new URL(d.url).hostname;
  return { cancel: dominios.some(x => h === x || h.endsWith('.' + x)) || (ahorro && d.type === 'image') };
}, { urls: ['<all_urls>'] }, ['blocking']);

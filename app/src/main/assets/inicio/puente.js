// Recibe de la app las llamadas que antes llegaban con evaluateJavascript
(() => {
  const permitidas = ['cargarDatos', 'cargarSugerencias', 'cargarTendencias', 'verSeccion', 'margen',
    'escalar', 'revisar', 'alternarVidrio'];
  browser.runtime.connectNative('app').onMessage.addListener(paquete => {
    const m = JSON.parse(paquete.json);
    if (m.fn === 'atras') { if (!(window.atras && window.atras())) location.href = 'app://salir'; return; }
    if (permitidas.includes(m.fn) && typeof window[m.fn] === 'function') window[m.fn](...m.args);
  });
})();

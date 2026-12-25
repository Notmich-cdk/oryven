// Foto y nombre de tu cuenta de Bing, para mostrarlos en el inicio
if (window === top && /(^|\.)bing\.com$/.test(location.hostname)) {
  let intentos = 0;
  const buscar = async () => {
    const img = document.querySelector('img#id_p, #id_p img, img.id_avatar, img[src*="profile.live.com"]');
    const nombre = (document.querySelector('#id_n') || {}).textContent || '';
    let foto = img ? img.src : '';
    const real = /^https:/.test(foto) || (/^data:image/.test(foto) && foto.length > 1000);
    if (!real && !nombre.trim()) { if (++intentos < 10) setTimeout(buscar, 1000); return; }
    if (real && foto.startsWith('https:')) {
      try {
        const blob = await (await fetch(foto, { credentials: 'include' })).blob();
        if (blob.type.startsWith('image/')) foto = await new Promise(r => { const l = new FileReader(); l.onload = () => r(l.result); l.readAsDataURL(blob); });
      } catch (e) { console.log(e); }
    }
    browser.runtime.sendNativeMessage('app', { perfil: { foto: real ? foto : '', nombre: nombre.trim() } });
  };
  buscar();
}
// Modo oscuro y tus extensiones
browser.runtime.sendNativeMessage('app', { pagina: location.href }).then(r => {
  if (!r) return;
  if (r.oscuro) {
    const s = document.createElement('style');
    s.textContent = 'html{filter:invert(1) hue-rotate(180deg);background:#fff}img,video,iframe{filter:invert(1) hue-rotate(180deg)}';
    document.documentElement.appendChild(s);
  }
  for (const c of r.codigos) {
    try { new Function(c)(); } catch (e) { console.log(e); }
  }
});

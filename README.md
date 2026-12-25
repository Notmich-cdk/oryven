<div align="center">

<img src="docs/icono.png" width="140" alt="Venado de ORYVEN">

# ORYVEN

**Tu navegador, a tu estilo.**

![Versión](https://img.shields.io/badge/versión-Beta%201.0-7C5CFF)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84)
![Motor](https://img.shields.io/badge/motor-GeckoView-FF7139)
![Licencia](https://img.shields.io/badge/licencia-MPL%202.0-blue)

</div>

Navegador para Android hecho sobre GeckoView, el motor de Firefox.
Requiere Android 8.0 o más nuevo y procesador arm64.

## ✨ Funciones
- Pestañas normales y privadas
- Inicio personalizable: fondos de foto, color o video, widgets y accesos rápidos
- Calculadora en la barra y como widget
- Modo concentración y bloqueador de anuncios

## 🔒 Privacidad
Las búsquedas van al buscador que elijas. El clima usa Open-Meteo, las tendencias Google Trends y las sugerencias Bing (no en pestañas privadas).

## 🛠️ Compilar
Cada `push` compila en GitHub Actions y deja el APK en el artefacto `oryven`.
En tu computadora: `gradle assembleDebug` (Java 17, Gradle 9.3.1 y Android SDK).

Para firmar con tu propia clave, crea los secretos `CLAVE_BASE64` y `CLAVE_PASSWORD`
(clave PKCS12 con alias `oryven`). **Nunca subas la clave al repositorio.**

## 📂 Código
- `app/src/main/java/.../MainActivity.java`: barra, pestañas y menús
- `app/src/main/assets/inicio/`: página de inicio y widgets (si la cambias, sube `version` en `manifest.json`)
- `app/src/main/res/drawable*/`: iconos

## 📜 Licencia
[Mozilla Public License 2.0](LICENSE). GeckoView es de Mozilla y también usa MPL 2.0.

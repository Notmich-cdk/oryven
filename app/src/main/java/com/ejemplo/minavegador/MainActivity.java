package com.ejemplo.minavegador;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Message;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.webkit.URLUtil;
import org.mozilla.geckoview.*;
import android.widget.*;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class MainActivity extends Activity {
    // Se rellenan al cargar la extensión interna
    private static String INICIO = "about:blank";
    private static String WIDGET = "about:blank";
    private static GeckoRuntime motorWeb; // solo puede haber uno por proceso
    private WebExtension extension;
    private WebExtension.Port fondo;
    private static final String[] MOTORES = {"Bing", "Brave", "DuckDuckGo", "Google", "Startpage"};
    private static final String[] URLS = {
        "https://www.bing.com/search?q=", "https://search.brave.com/search?q=",
        "https://duckduckgo.com/?q=", "https://www.google.com/search?q=",
        "https://www.startpage.com/sp/search?query="};
    private static final int FONDO = Color.rgb(32, 33, 36);
    private static final int TEXTO = Color.rgb(232, 234, 237);
    private static final int BARRA = Color.rgb(53, 54, 58);

    private final ArrayList<Pagina> paginas = new ArrayList<Pagina>();
    private Pagina web;
    private ImageView captura;
    private LinearLayout cuadricula, filasTabs;
    private TextView cuentaTabs;
    private String filtro = "";
    private float gestoX, gestoY;
    private boolean gestoPosible, gestoHecho;
    private Bitmap fotoInicio;
    private final java.util.HashMap<String, WebExtension.Action> acciones = new java.util.HashMap<String, WebExtension.Action>();
    private boolean modoPc;
    private EditText direccion;
    private LinearLayout tiras;
    private FrameLayout contenedor;
    private ProgressBar progreso;
    private int motor;
    private int acento;
    private volatile boolean sinAnuncios;
    private volatile String[] bloqueados = new String[0];
    private final java.util.HashSet<Pagina> privadas = new java.util.HashSet<Pagina>();
    private LinearLayout barraBuscar;
    private LinearLayout barraNav;
    private LinearLayout encabezado;
    private boolean enInicio;
    private String tendencias;
    private long tendenciasHora;
    private boolean pidiendo;
    private LinearLayout listaSug;
    private ScrollView cajaSug;
    private int turno;
    private final Runnable atenuar = new Runnable() {
        public void run() {
            if (!enInicio && !direccion.hasFocus()) direccion.animate().alpha(0.35f).setDuration(700);
        }
    };
    private FrameLayout cajon;
    private View velo;
    private View hoja;
    private Pagina recienAbierta;
    private final java.util.HashSet<Pagina> fallidas = new java.util.HashSet<Pagina>();
    private final java.util.HashMap<Pagina, String> reintentos = new java.util.HashMap<Pagina, String>();
    private final java.util.HashMap<Pagina, String[]> pendientes = new java.util.HashMap<Pagina, String[]>();
    private EditText textoBuscar;
    private TextView cuentaBuscar;
    private long bytesAlAbrir;
    private String seccionPendiente;
    private GeckoSession.PromptDelegate.FilePrompt archivo;
    private GeckoResult<GeckoSession.PromptDelegate.PromptResponse> respuestaArchivo;
    private Pagina enPantallaCompleta;
    private FrameLayout cuerpoWeb;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        vigilarCierres();
        bytesAlAbrir = bytes();
        acento = getPreferences(MODE_PRIVATE).getInt("acento", Color.rgb(195, 183, 250));
        sinAnuncios = getPreferences(MODE_PRIVATE).getBoolean("x_anuncios", true);
        leerBloqueados();
        if (motorWeb == null) motorWeb = GeckoRuntime.create(getApplicationContext());
        aplicarMotor();
        getWindow().setStatusBarColor(FONDO);
        getWindow().setNavigationBarColor(FONDO);

        motor = Math.max(0, Math.min(MOTORES.length - 1, getPreferences(MODE_PRIVATE).getInt("motor2", 0)));
        tiras = new LinearLayout(this);
        tiras.setGravity(android.view.Gravity.BOTTOM);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(tiras);
        scroll.setPadding(dp(8), dp(6), dp(8), 0);

        direccion = new EditText(this);
        direccion.setHint("Buscar o escribir una dirección");
        direccion.setTextSize(17);
        direccion.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        direccion.setSingleLine();
        direccion.setSelectAllOnFocus(true);
        direccion.setImeOptions(EditorInfo.IME_ACTION_GO);
        direccion.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int id, KeyEvent e) {
                String total = calcular(v.getText().toString());
                if (total != null) { // calculadora: muestra el resultado en vez de buscar
                    return true;
                }
                if (web == null) return true;
                cargar(v.getText().toString());
                ocultarTeclado();
                web.requestFocus();
                cerrarSugerencias();
                return true;
            }
        });
        progreso = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        android.graphics.drawable.GradientDrawable capsula = new android.graphics.drawable.GradientDrawable();
        capsula.setColor(FONDO);
        capsula.setCornerRadius(dp(24));
        direccion.setBackground(capsula);
        direccion.setPadding(dp(18), dp(9), dp(18), dp(9));

        LinearLayout barra = new LinearLayout(this);
        barraNav = barra;
        barra.setGravity(android.view.Gravity.CENTER_VERTICAL);
        barra.setBackgroundColor(BARRA);
        barra.setPadding(dp(4), dp(5), dp(4), dp(5));
        barra.addView(boton("☰", new Runnable() { public void run() { abrirCajon(); } }),
                new LinearLayout.LayoutParams(dp(46), dp(44)));
        barra.addView(boton("←", new Runnable() { public void run() { if (web != null && web.atras) web.goBack(); } }),
                new LinearLayout.LayoutParams(dp(46), dp(44)));
        barra.addView(direccion, new LinearLayout.LayoutParams(0, -2, 1f));
        final Button mas = boton("⋮", null);
        mas.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (web != null) abrirMenu(v); }
        });
        Button cuantas = boton("", new Runnable() { public void run() { abrirCuadricula(); } });
        cuantas.setContentDescription("Ver pestañas");
        android.graphics.drawable.GradientDrawable cuadro = redondo(Color.TRANSPARENT, 6);
        cuadro.setStroke(dp(2), TEXTO);
        cuantas.setBackground(new android.graphics.drawable.InsetDrawable(cuadro, dp(12), dp(11), dp(12), dp(11)));
        barra.addView(cuantas, new LinearLayout.LayoutParams(dp(46), dp(44)));
        barra.addView(mas, new LinearLayout.LayoutParams(dp(46), dp(44)));
        contenedor = new FrameLayout(this);

        barraBuscar = new LinearLayout(this);
        barraBuscar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        barraBuscar.setBackgroundColor(BARRA);
        barraBuscar.setVisibility(View.GONE);
        textoBuscar = new EditText(this);
        textoBuscar.setHint("Buscar en la página");
        textoBuscar.setSingleLine();
        textoBuscar.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { if (web != null) buscarEnPagina(s.toString(), 0); }
            public void afterTextChanged(android.text.Editable s) { }
        });
        cuentaBuscar = new TextView(this);
        cuentaBuscar.setTextColor(TEXTO);
        barraBuscar.addView(textoBuscar, new LinearLayout.LayoutParams(0, -2, 1f));
        barraBuscar.addView(cuentaBuscar);
        barraBuscar.addView(boton("↑", new Runnable() { public void run() { buscarEnPagina(null, GeckoSession.FINDER_FIND_BACKWARDS); } }),
                new LinearLayout.LayoutParams(dp(42), dp(44)));
        barraBuscar.addView(boton("↓", new Runnable() { public void run() { buscarEnPagina(null, 0); } }),
                new LinearLayout.LayoutParams(dp(42), dp(44)));
        barraBuscar.addView(boton("×", new Runnable() { public void run() { cerrarBusqueda(); } }),
                new LinearLayout.LayoutParams(dp(42), dp(44)));

        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackgroundColor(FONDO);
        raiz.addView(scroll, new LinearLayout.LayoutParams(-1, -2));
        raiz.addView(barra, new LinearLayout.LayoutParams(-1, -2));
        raiz.addView(barraBuscar, new LinearLayout.LayoutParams(-1, -2));
        raiz.addView(progreso, new LinearLayout.LayoutParams(-1, dp(3)));
        FrameLayout todo = new FrameLayout(this);
        todo.setFitsSystemWindows(false);
        // La barra va encima de la página: en el inicio se transparenta y se ve el fondo
        FrameLayout cuerpo = new FrameLayout(this);
        cuerpo.setBackgroundColor(FONDO);
        cuerpo.setFitsSystemWindows(true);
        cuerpo.addView(contenedor, new FrameLayout.LayoutParams(-1, -1));
        cuerpo.addView(raiz, new FrameLayout.LayoutParams(-1, -2));
        encabezado = raiz;
        raiz.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            public void onLayoutChange(View v, int a, int b, int c, int d, int e, int f, int g, int h) {
                if (d - b != h - f) v.post(new Runnable() {
                    public void run() {
                        ajustarBarra(enInicio);
                        for (Flota x : flotas) colocarFlota(x);
                        if (web != null && enInicio) web.llamar("margen", margen());
                    }
                });
            }
        });
        capaFlotas = new FrameLayout(this);
        cuerpo.addView(capaFlotas, new FrameLayout.LayoutParams(-1, -1));
        capaFlotas.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            public void onLayoutChange(View v, int a, int b, int c, int d, int e, int f, int g, int h) {
                v.post(new Runnable() {
                    public void run() { for (Flota x : flotas) colocarFlota(x); }
                });
            }
        });
        listaSug = new LinearLayout(this);
        listaSug.setOrientation(LinearLayout.VERTICAL);
        cajaSug = new ScrollView(this);
        cajaSug.setBackgroundColor(con(FONDO, 248));
        cajaSug.setClickable(true);
        cajaSug.addView(listaSug);
        cajaSug.setVisibility(View.GONE);
        cuerpo.addView(cajaSug, new FrameLayout.LayoutParams(-1, -1));
        cuerpo.setFocusableInTouchMode(true);
        direccion.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean activo) {
                despertar();
                if (activo) {
                    pedirTendencias();
                    buscarSugerencias();
                } else cerrarSugerencias();
            }
        });
        direccion.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                if (direccion.hasFocus()) buscarSugerencias();
            }
            public void afterTextChanged(android.text.Editable s) { }
        });
        todo.addView(cuerpo);
        crearCajon(todo);
        cuerpoWeb = cuerpo;
        setContentView(todo);
        cargarExtension();
    }

    // ---- Calculadora de la barra: + - * / x ÷ ^ % √ y paréntesis ----
    private String cuentaTexto;
    private int pos;

    private String calcular(String entrada) {
        String t = entrada.replace(',', '.').replace('×', '*').replace('x', '*').replace('÷', '/').replace(" ", "");
        if (!t.matches("[0-9.+*/^%()√-]+") || !t.matches(".*([0-9)%][+*/^-][0-9(√-]|√[0-9(]|[0-9]%).*")) return null;
        cuentaTexto = t;
        pos = 0;
        try {
            double r = suma();
            if (pos != t.length() || Double.isNaN(r) || Double.isInfinite(r)) return null;
            return new java.math.BigDecimal(r).round(new java.math.MathContext(10)).stripTrailingZeros().toPlainString();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private boolean sigue(char c) {
        if (pos < cuentaTexto.length() && cuentaTexto.charAt(pos) == c) { pos++; return true; }
        return false;
    }

    private double suma() {
        double r = producto();
        while (true) {
            if (sigue('+')) r += producto();
            else if (sigue('-')) r -= producto();
            else return r;
        }
    }

    private double producto() {
        double r = signo();
        while (true) {
            if (sigue('*')) r *= signo();
            else if (sigue('/')) r /= signo();
            else return r;
        }
    }

    private double signo() {
        if (sigue('-')) return -signo();
        if (sigue('√')) return Math.sqrt(signo());
        double r = valor();
        return sigue('^') ? Math.pow(r, signo()) : r;
    }

    private double valor() {
        double r;
        if (sigue('(')) {
            r = suma();
            if (!sigue(')')) throw new IllegalArgumentException();
        } else {
            int inicio = pos;
            while (pos < cuentaTexto.length() && "0123456789.".indexOf(cuentaTexto.charAt(pos)) >= 0) pos++;
            r = Double.parseDouble(cuentaTexto.substring(inicio, pos));
        }
        while (sigue('%')) r /= 100;
        return r;
    }

    private Button boton(String texto, final Runnable accion) {
        Button b = new Button(this);
        b.setText(texto);
        b.setTextSize(21);
        b.setTextColor(TEXTO);
        b.setAllCaps(false);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(0, 0, 0, 0);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (accion != null) accion.run(); }
        });
        return b;
    }

    // ---- Widgets flotantes: se ven encima de las páginas ----
    private static final String[][] WIDGETS = {{"reloj", "Reloj"}, {"crono", "Cronómetro"}, {"timer", "Temporizador"},
            {"nota", "Nota"}, {"tareas", "Tareas"}, {"calendario", "Calendario"}, {"contador", "Contador"}, {"calc", "Calculadora"}};

    private static final class Flota {
        long id;
        String tipo;
        float x = 0.5f, y = 0.3f, escala = 1f;
        int alto = 150;
        boolean fija;
        Pagina solo;
        LinearLayout caja;
        Pagina vista;
        Button pin;
    }

    private final ArrayList<Flota> flotas = new ArrayList<Flota>();
    private FrameLayout capaFlotas;

    private static String nombreWidget(String tipo) {
        for (String[] w : WIDGETS) if (w[0].equals(tipo)) return w[1];
        return null;
    }

    private void recuperarFlotas() {
        try {
            JSONArray l = new JSONArray(getPreferences(MODE_PRIVATE).getString("flotantes", "[]"));
            for (int i = 0; i < l.length(); i++) {
                JSONObject o = l.getJSONObject(i);
                Flota f = new Flota();
                f.id = o.getLong("id");
                f.tipo = o.getString("t");
                f.x = (float) o.optDouble("x", 0.5);
                f.y = (float) o.optDouble("y", 0.3);
                f.escala = (float) o.optDouble("s", 1);
                f.fija = o.optBoolean("fija");
                if (nombreWidget(f.tipo) != null) crearFlota(f, false);
            }
        } catch (JSONException e) {
            android.util.Log.w("nav", e);
        }
    }

    private void guardarFlotas() {
        JSONArray l = new JSONArray();
        try {
            for (Flota f : flotas)
                if (f.solo == null)
                    l.put(new JSONObject().put("id", f.id).put("t", f.tipo).put("x", f.x).put("y", f.y)
                            .put("s", f.escala).put("fija", f.fija));
        } catch (JSONException e) {
            android.util.Log.w("nav", e);
        }
        getPreferences(MODE_PRIVATE).edit().putString("flotantes", l.toString()).apply();
    }

    private Flota buscarFlota(long id) {
        for (Flota f : flotas) if (f.id == id) return f;
        return null;
    }

    private void crearFlota(final Flota f, boolean nuevo) {
        if (flotas.size() >= 4 || buscarFlota(f.id) != null) return;
        flotas.add(f);
        f.caja = new LinearLayout(this);
        f.caja.setOrientation(LinearLayout.VERTICAL);
        f.caja.setElevation(dp(6));
        f.caja.setOutlineProvider(null);

        LinearLayout asa = new LinearLayout(this);
        asa.setGravity(android.view.Gravity.CENTER_VERTICAL);
        asa.setBackground(redondo(Color.argb(235, 28, 28, 32), 16));
        TextView titulo = new TextView(this);
        titulo.setText("⠿ " + nombreWidget(f.tipo));
        titulo.setTextColor(TEXTO);
        titulo.setTextSize(12);
        titulo.setSingleLine();
        titulo.setGravity(android.view.Gravity.CENTER_VERTICAL);
        titulo.setPadding(dp(10), 0, 0, 0);
        asa.addView(titulo, new LinearLayout.LayoutParams(0, -1, 1f));
        f.pin = boton("", new Runnable() {
            public void run() {
                f.fija = !f.fija;
                pintarPin(f);
                guardarFlotas();
                avisar(f.fija ? "Anclado" : "Suelto");
            }
        });
        f.pin.setContentDescription("Anclar");
        pintarPin(f);
        asa.addView(f.pin, new LinearLayout.LayoutParams(dp(34), -1));
        Button mas = boton("⋯", new Runnable() { public void run() { menuFlota(f); } });
        asa.addView(mas, new LinearLayout.LayoutParams(dp(34), -1));
        Button talla = boton("◢", null);
        talla.setTextSize(12);
        talla.setContentDescription("Cambiar tamaño");
        asa.addView(talla, new LinearLayout.LayoutParams(dp(34), -1));
        f.caja.addView(asa, new LinearLayout.LayoutParams(-1, dp(32)));

        titulo.setOnTouchListener(new View.OnTouchListener() {
            float dx, dy;
            public boolean onTouch(View v, android.view.MotionEvent e) {
                if (f.fija) return true;
                if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                    dx = f.caja.getX() - e.getRawX();
                    dy = f.caja.getY() - e.getRawY();
                    f.caja.bringToFront();
                } else if (e.getActionMasked() == android.view.MotionEvent.ACTION_MOVE) {
                    f.x = (e.getRawX() + dx) / Math.max(1, capaFlotas.getWidth());
                    f.y = (e.getRawY() + dy) / Math.max(1, capaFlotas.getHeight());
                    colocarFlota(f);
                } else {
                    // Se guarda la posición ya limitada
                    f.x = f.caja.getX() / Math.max(1, capaFlotas.getWidth());
                    f.y = f.caja.getY() / Math.max(1, capaFlotas.getHeight());
                    guardarFlotas();
                }
                return true;
            }
        });
        talla.setOnTouchListener(new View.OnTouchListener() {
            float x0, y0, s0;
            public boolean onTouch(View v, android.view.MotionEvent e) {
                if (f.fija) return true;
                if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                    x0 = e.getRawX();
                    y0 = e.getRawY();
                    s0 = f.escala;
                } else if (e.getActionMasked() == android.view.MotionEvent.ACTION_MOVE) {
                    f.escala = Math.max(0.8f, Math.min(1.7f, s0 + (e.getRawX() - x0 + e.getRawY() - y0) / dp(300)));
                    medirFlota(f);
                    f.vista.llamar("escalar", f.escala);
                } else guardarFlotas();
                return true;
            }
        });

        f.vista = new Pagina(this);
        f.vista.setViewBackend(GeckoView.BACKEND_TEXTURE_VIEW);
        f.vista.coverUntilFirstPaint(Color.TRANSPARENT);
        f.vista.sesion.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
            @Override
            public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession s, LoadRequest r) {
                String u = r.uri;
                if (u.startsWith(WIDGET)) return null;
                if (u.startsWith("app://alto-")) {
                    try {
                        f.alto = Math.max(40, Math.min(500, Integer.parseInt(u.substring(11))));
                        medirFlota(f);
                    } catch (NumberFormatException e) {
                        android.util.Log.w("nav", e);
                    }
                }
                return GeckoResult.fromValue(AllowOrDeny.DENY);
            }
        });
        f.vista.sesion.setPromptDelegate(dialogos());
        conectar(f.vista);
        f.vista.sesion.open(motorWeb);
        f.vista.sesion.getCompositorController().setClearColor(Color.TRANSPARENT);
        f.vista.setSession(f.vista.sesion);
        f.caja.addView(f.vista);
        capaFlotas.addView(f.caja, new FrameLayout.LayoutParams(-2, -2));
        medirFlota(f);
        f.vista.loadUrl(WIDGET + "?id=" + f.id + "&t=" + f.tipo + "&s=" + f.escala + (nuevo ? "&n=1" : ""));
        f.caja.setAlpha(0f);
        f.caja.animate().alpha(1f).setDuration(220);
        verFlotas();
    }

    private void pintarPin(Flota f) {
        f.pin.setText(f.fija ? "◉" : "○");
        f.pin.setTextSize(15);
        f.pin.setTextColor(f.fija ? acento : TEXTO);
    }

    private void medirFlota(Flota f) {
        int ancho = Math.round(dp(172) * f.escala);
        f.caja.getLayoutParams().width = ancho;
        LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) f.vista.getLayoutParams();
        p.width = ancho;
        p.height = Math.round(dp(f.alto) * f.escala);
        f.vista.setLayoutParams(p);
        f.caja.requestLayout();
        colocarFlota(f);
    }

    private void colocarFlota(Flota f) {
        int ancho = capaFlotas.getWidth(), alto = capaFlotas.getHeight();
        if (ancho == 0 || alto == 0) return;
        float minY = encabezado.getHeight() + (enInicio ? dp(78) : 0);
        float maxX = ancho - Math.round(dp(172) * f.escala);
        float maxY = alto - dp(32) - Math.round(dp(f.alto) * f.escala);
        f.caja.setX(Math.max(0, Math.min(maxX, f.x * ancho)));
        f.caja.setY(Math.max(minY, Math.min(maxY, f.y * alto)));
    }

    private void verFlotas() {
        for (Flota f : flotas) {
            boolean si = f.solo == null || f.solo == web;
            f.caja.setVisibility(si ? View.VISIBLE : View.GONE);
            if (si) f.vista.llamar("revisar");
        }
    }

    private void quitarFlota(Flota f) {
        flotas.remove(f);
        capaFlotas.removeView(f.caja);
        f.caja.removeView(f.vista);
        f.vista.destruir();
        guardarFlotas();
    }

    private void menuFlota(final Flota f) {
        final String[] ops = {f.solo == null ? "Mostrar solo en esta pestaña" : "Mostrar en todas las pestañas",
                "Cambiar entre cristal y sólido", "Regresarlo al inicio"};
        new android.app.AlertDialog.Builder(this)
                .setTitle(nombreWidget(f.tipo))
                .setItems(ops, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int i) {
                        if (!flotas.contains(f)) return;
                        if (i == 0) {
                            f.solo = f.solo == null ? web : null;
                            guardarFlotas();
                        } else if (i == 1) f.vista.llamar("alternarVidrio");
                        else {
                            quitarFlota(f);
                            enviarDatos(web);
                        }
                    }
                })
                .show();
    }

    private void anadirFlotante() {
        String[] nombres = new String[WIDGETS.length];
        for (int i = 0; i < WIDGETS.length; i++) nombres[i] = WIDGETS[i][1];
        new android.app.AlertDialog.Builder(this)
                .setTitle("Añadir widget flotante")
                .setItems(nombres, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int i) {
                        if (flotas.size() >= 4) {
                            avisar("Máximo 4 widgets flotantes");
                            return;
                        }
                        Flota f = new Flota();
                        f.id = System.currentTimeMillis();
                        f.tipo = WIDGETS[i][0];
                        f.x = 0.4f + flotas.size() * 0.03f;
                        f.y = 0.2f + flotas.size() * 0.12f;
                        crearFlota(f, true);
                        guardarFlotas();
                    }
                })
                .show();
    }

    private Pagina nueva(String url) {
        return nueva(url, false);
    }

    private Pagina nueva(String url, boolean privada) {
        Pagina w = preparar(privada);
        w.sesion.open(motorWeb);
        w.setSession(w.sesion);
        elegir(w);
        if (url != null) w.loadUrl(url);
        return w;
    }

    // Crea la pestaña con sus avisos; quien la llama abre la sesión (o la abre Gecko)
    private Pagina preparar(boolean privada) {
        final Pagina w = new Pagina(this, privada);
        w.coverUntilFirstPaint(FONDO);
        w.setActivityContextDelegate(() -> MainActivity.this);
        aplicarModo(w);
        conectar(w);
        w.sesion.setPromptDelegate(dialogos());
        w.sesion.setPermissionDelegate(new GeckoSession.PermissionDelegate() {
            @Override
            public GeckoResult<Integer> onContentPermissionRequest(GeckoSession s, ContentPermission permiso) {
                if (permiso.permission == PERMISSION_AUTOPLAY_AUDIBLE || permiso.permission == PERMISSION_AUTOPLAY_INAUDIBLE)
                    return GeckoResult.fromValue((permiso.permission == PERMISSION_AUTOPLAY_INAUDIBLE && permiso.uri.startsWith("moz-extension:"))
                            || getPreferences(MODE_PRIVATE).getBoolean("auto", false)
                            ? ContentPermission.VALUE_ALLOW : ContentPermission.VALUE_DENY);
                return GeckoResult.fromValue(ContentPermission.VALUE_DENY);
            }
        });
        w.sesion.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
            @Override
            public void onLocationChange(GeckoSession s, String u,
                    java.util.List<GeckoSession.PermissionDelegate.ContentPermission> permisos, Boolean gesto) {
                w.url = u;
                if (w == web) mostrarDireccion(u);
                pintarPestanas();
            }
            @Override
            public void onCanGoBack(GeckoSession s, boolean puede) { w.atras = puede; }
            @Override
            public void onCanGoForward(GeckoSession s, boolean puede) { w.adelante = puede; }
            @Override
            public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession s, LoadRequest r) {
                if (r.uri.startsWith("http") && w.url != null && interna(w.url)) {
                    w.cargando = true;
                    if (w == web) cubrir(w.foto, 2500);
                }
                return pedirCarga(w, r);
            }
            @Override
            public GeckoResult<GeckoSession> onNewSession(GeckoSession s, String u) {
                if (getPreferences(MODE_PRIVATE).getBoolean("ventanas", false)) return null;
                final Pagina hija = preparar(w.privada);
                hija.setSession(hija.sesion);
                hija.post(() -> elegir(hija));
                return GeckoResult.fromValue(hija.sesion);
            }
            @Override
            public GeckoResult<String> onLoadError(GeckoSession s, String u, WebRequestError error) {
                String limpia = android.text.TextUtils.htmlEncode(u == null ? "" : u);
                String pagina = "<meta charset=utf-8><meta name=viewport content='width=device-width'>"
                        + "<body style='background:#202124;color:#e8eaed;font-family:sans-serif;text-align:center;padding:25vh 24px'>"
                        + "<h2>No se pudo cargar</h2><p style='color:#9aa0a6'>Revisa tu conexión e inténtalo otra vez.</p>"
                        + "<a href='" + limpia + "' style='display:inline-block;margin-top:20px;padding:13px 28px;border-radius:24px;background:#c3b7fa;color:#202124;text-decoration:none'>Reintentar</a>";
                return GeckoResult.fromValue("data:text/html;charset=utf-8," + Uri.encode(pagina));
            }
        });
        w.sesion.setContentDelegate(new GeckoSession.ContentDelegate() {
            @Override
            public void onTitleChange(GeckoSession s, String titulo) {
                w.titulo = titulo;
                if (!w.privada) anotar("historial", titulo, w.getUrl());
                pintarPestanas();
            }
            @Override
            public void onCloseRequest(GeckoSession s) { cerrar(w); }
            @Override
            public void onFullScreen(GeckoSession s, boolean completa) { pantallaCompleta(w, completa); }
            @Override
            public void onExternalResponse(GeckoSession s, WebResponse respuesta) { bajar(w, respuesta); }
            @Override
            public void onFirstContentfulPaint(GeckoSession s) {
                // Un instante más para que el fondo de pantalla ya esté decodificado
                if (w == web && captura != null) captura.postDelayed(soltarCaptura, 120);
                programarRetrato(1200);
            }
            @Override
            public void onCrash(GeckoSession s) { revivir(w); }
            @Override
            public void onKill(GeckoSession s) { revivir(w); }
        });
        w.sesion.setProgressDelegate(new GeckoSession.ProgressDelegate() {
            @Override
            public void onPageStop(GeckoSession s, boolean bien) {
                w.cargando = false;
                if (w == web && captura != null) captura.post(soltarCaptura);
                if (w == web) programarRetrato(900);
                if (bien && !w.privada) anotar("historial", w.getTitle(), w.getUrl());
            }
            @Override
            public void onProgressChange(GeckoSession s, int n) {
                if (w != web) return;
                if (n >= 80 && captura != null) captura.postDelayed(soltarCaptura, 150);
                progreso.setProgress(n);
                progreso.setVisibility(n < 100 ? View.VISIBLE : View.INVISIBLE);
            }
        });
        paginas.add(w);
        recienAbierta = w;
        if (w.privada) privadas.add(w);
        contenedor.addView(w, new FrameLayout.LayoutParams(-1, -1));
        return w;
    }

    private void elegir(Pagina w) {
        if (web != null && web != w && barraBuscar.getVisibility() == View.VISIBLE) cerrarBusqueda();
        web = w;
        enviarDatos(w);
        if (cajaSug != null && cajaSug.getVisibility() == View.VISIBLE) {
            ocultarTeclado();
            w.requestFocus();
            cerrarSugerencias();
        }
        if (!w.sesion.isOpen()) w.sesion.open(motorWeb);
        if (w.getSession() == null) w.setSession(w.sesion);
        String[] espera = pendientes.remove(w);
        if (espera != null) {
            w.loadUrl(espera[0]);
        }
        quitarCaptura();
        for (Pagina p : paginas) {
            p.setVisibility(p == w ? View.VISIBLE : View.GONE);
            p.sesion.setActive(p == w);
            if (p.sesion.isOpen()) motorWeb.getWebExtensionController().setTabActive(p.sesion, p == w);
        }
        String u = w.getUrl();
        mostrarDireccion(u);
        progreso.setVisibility(View.INVISIBLE);
        verFlotas();
        pintarPestanas();
        // Mientras vuelve a dibujarse se ve su última imagen, no un cuadro negro
        cubrir(w.foto != null ? w.foto : INICIO.equals(u) && !privadas.contains(w) ? fotoInicio : null, 700);
        programarRetrato(1500);
    }

    private void margenPagina(Pagina w, int arriba) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) w.getLayoutParams();
        if (lp != null && lp.topMargin != arriba) {
            lp.topMargin = arriba;
            w.setLayoutParams(lp);
        }
    }

    private void cubrir(Bitmap foto, int maximo) {
        if (web == null || foto == null || captura != null) return;
        captura = new ImageView(this);
        captura.setScaleType(ImageView.ScaleType.FIT_XY);
        captura.setImageBitmap(foto);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -1);
        FrameLayout.LayoutParams deLaPagina = (FrameLayout.LayoutParams) web.getLayoutParams();
        if (deLaPagina != null) lp.topMargin = deLaPagina.topMargin;
        contenedor.addView(captura, lp);
        captura.postDelayed(soltarCaptura, maximo);
    }

    private final Runnable soltarCaptura = () -> {
        final ImageView v = captura;
        if (v == null) return;
        captura = null;
        v.animate().alpha(0f).setDuration(220).withEndAction(() -> contenedor.removeView(v));
    };

    private void quitarCaptura() {
        if (captura == null) return;
        captura.removeCallbacks(soltarCaptura);
        contenedor.removeView(captura);
        captura = null;
    }

    private final Runnable retratar = () -> {
        if (web != null && captura == null) miniatura(web);
    };

    private void programarRetrato(int espera) {
        contenedor.removeCallbacks(retratar);
        contenedor.postDelayed(retratar, espera);
    }

    // Se toma mientras la pestaña está a la vista: al ocultarla ya no hay nada que leer
    private void miniatura(final Pagina w) {
        if (w.getVisibility() != View.VISIBLE) return;
        final String deDonde = w.getUrl();
        try {
            w.capturePixels().accept(entera -> {
                if (entera == null || !paginas.contains(w) || deDonde == null || !deDonde.equals(w.getUrl())) return;
                w.foto = Bitmap.createScaledBitmap(entera, Math.max(1, entera.getWidth() / 2),
                        Math.max(1, entera.getHeight() / 2), true).copy(Bitmap.Config.RGB_565, false);
                int ancho = dp(180);
                int alto = Math.max(1, w.foto.getHeight() * ancho / w.foto.getWidth());
                Bitmap chica = Bitmap.createScaledBitmap(w.foto, ancho, alto, true);
                w.mini = Bitmap.createBitmap(chica, 0, 0, ancho, Math.min(alto, Math.round(ancho * 1.18f)))
                        .copy(Bitmap.Config.RGB_565, false);
                if (INICIO.equals(deDonde) && !privadas.contains(w)) fotoInicio = w.foto;
                if (cuadricula != null && w == web) llenarCuadricula();
            }, error -> android.util.Log.w("nav", error));
        } catch (RuntimeException e) {
            android.util.Log.w("nav", e);
        }
    }

    private java.io.File archivoMini(int i) {
        return new java.io.File(getCacheDir(), "mini_" + i + ".jpg");
    }

    // Solo pestañas normales: las privadas nunca tocan el disco
    private void guardarMini(int i, Bitmap mini) {
        java.io.File f = archivoMini(i);
        if (mini == null) {
            f.delete();
            return;
        }
        try (java.io.FileOutputStream salida = new java.io.FileOutputStream(f)) {
            mini.compress(Bitmap.CompressFormat.JPEG, 75, salida);
        } catch (java.io.IOException e) {
            android.util.Log.w("nav", e);
        }
    }

    // ---- Gestos: deslizar la barra cambia de pestaña; hacia abajo abre la cuadrícula ----
    private void deslizarA(int paso) {
        int i = paginas.indexOf(web) + paso;
        if (i < 0 || i >= paginas.size()) return;
        elegir(paginas.get(i));
        if (captura == null) return;
        captura.setTranslationX(paso * contenedor.getWidth());
        captura.animate().translationX(0).setDuration(240)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
    }

    private void abrirCuadricula() {
        if (cuadricula != null || web == null) return;
        ocultarTeclado();
        cerrarSugerencias();
        miniatura(web);
        filtro = "";
        cuadricula = new LinearLayout(this);
        cuadricula.setOrientation(LinearLayout.VERTICAL);
        cuadricula.setBackgroundColor(Color.rgb(20, 20, 20));
        cuadricula.setClickable(true);

        FrameLayout arriba = new FrameLayout(this);
        Button mas = boton("+", () -> { cerrarCuadricula(); nueva(INICIO); });
        mas.setTextSize(28);
        mas.setTextColor(Color.rgb(32, 33, 36));
        mas.setBackground(redondo(Color.rgb(232, 234, 246), 14));
        mas.setPadding(0, 0, 0, 0);
        arriba.addView(mas, new FrameLayout.LayoutParams(dp(48), dp(48),
                android.view.Gravity.LEFT | android.view.Gravity.CENTER_VERTICAL));
        cuentaTabs = new TextView(this);
        cuentaTabs.setTextColor(TEXTO);
        cuentaTabs.setTextSize(14);
        cuentaTabs.setTypeface(Typeface.DEFAULT_BOLD);
        cuentaTabs.setGravity(android.view.Gravity.CENTER);
        android.graphics.drawable.GradientDrawable marco = redondo(BARRA, 7);
        marco.setStroke(dp(2), TEXTO);
        cuentaTabs.setBackground(marco);
        arriba.addView(cuentaTabs, new FrameLayout.LayoutParams(dp(28), dp(28), android.view.Gravity.CENTER));
        final Button menuTabs = boton("⋮", null);
        menuTabs.setOnClickListener(v -> {
            PopupMenu m = new PopupMenu(this, menuTabs);
            m.getMenu().add("Cerrar todas las pestañas");
            m.setOnMenuItemClickListener(item -> {
                cerrarTodas();
                return true;
            });
            m.show();
        });
        arriba.addView(menuTabs, new FrameLayout.LayoutParams(dp(48), dp(48),
                android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL));
        LinearLayout.LayoutParams la = new LinearLayout.LayoutParams(-1, dp(64));
        la.setMargins(dp(12), 0, dp(12), 0);
        cuadricula.addView(arriba, la);

        ScrollView rollo = new ScrollView(this);
        filasTabs = new LinearLayout(this);
        filasTabs.setOrientation(LinearLayout.VERTICAL);
        filasTabs.setPadding(dp(6), dp(6), dp(6), dp(6));
        rollo.addView(filasTabs);
        cuadricula.addView(rollo, new LinearLayout.LayoutParams(-1, 0, 1f));

        llenarCuadricula();
        cuerpoWeb.addView(cuadricula, new FrameLayout.LayoutParams(-1, -1));
        cuadricula.setAlpha(0f);
        cuadricula.setScaleX(1.08f);
        cuadricula.setScaleY(1.08f);
        cuadricula.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220)
                .setInterpolator(new android.view.animation.DecelerateInterpolator());
    }

    private void llenarCuadricula() {
        filasTabs.removeAllViews();
        cuentaTabs.setText(String.valueOf(paginas.size()));
        int altoFoto = Math.round((contenedor.getWidth() / 2 - dp(34)) * 1.18f);
        LinearLayout fila = null;
        int puestas = 0;
        for (final Pagina w : paginas) {
            String t = pendientes.containsKey(w) ? pendientes.get(w)[1] : w.getTitle();
            if (t == null || t.length() == 0 || "Inicio".equals(t)) t = privadas.contains(w) ? "Privada" : "Nueva pestaña";
            String u = pendientes.containsKey(w) ? pendientes.get(w)[0] : w.getUrl();
            if (filtro.length() > 0 && !(t + " " + u).toLowerCase(java.util.Locale.ROOT).contains(filtro)) continue;
            if (puestas % 2 == 0) {
                fila = new LinearLayout(this);
                filasTabs.addView(fila, new LinearLayout.LayoutParams(-1, -2));
            }
            puestas++;
            LinearLayout tarjeta = new LinearLayout(this);
            tarjeta.setOrientation(LinearLayout.VERTICAL);
            android.graphics.drawable.GradientDrawable forma = redondo(Color.rgb(71, 71, 71), 20);
            if (w == web) forma.setStroke(dp(2), acento);
            tarjeta.setBackground(forma);
            tarjeta.setPadding(dp(5), 0, dp(5), dp(5));

            LinearLayout cab = new LinearLayout(this);
            cab.setGravity(android.view.Gravity.CENTER_VERTICAL);
            ImageView icono = new ImageView(this);
            icono.setImageResource(getResources().getIdentifier(
                    privadas.contains(w) ? "m_privada" : "icono", "drawable", getPackageName()));
            LinearLayout.LayoutParams li = new LinearLayout.LayoutParams(dp(22), dp(22));
            li.leftMargin = dp(6);
            cab.addView(icono, li);
            TextView titulo = new TextView(this);
            titulo.setText(t);
            titulo.setTextColor(TEXTO);
            titulo.setSingleLine();
            titulo.setEllipsize(android.text.TextUtils.TruncateAt.END);
            titulo.setPadding(dp(10), 0, 0, 0);
            cab.addView(titulo, new LinearLayout.LayoutParams(0, -2, 1f));
            cab.addView(boton("×", () -> {
                cerrar(w);
                if (cuadricula != null) llenarCuadricula();
            }), new LinearLayout.LayoutParams(dp(38), -1));
            tarjeta.addView(cab, new LinearLayout.LayoutParams(-1, dp(46)));

            ImageView foto = new ImageView(this);
            foto.setScaleType(ImageView.ScaleType.CENTER_CROP);
            foto.setBackground(redondo(FONDO, 16));
            foto.setClipToOutline(true);
            if (w.mini != null) foto.setImageBitmap(w.mini);
            tarjeta.addView(foto, new LinearLayout.LayoutParams(-1, altoFoto));
            View.OnClickListener ir = v -> { elegir(w); cerrarCuadricula(); };
            tarjeta.setOnClickListener(ir);
            LinearLayout.LayoutParams lt = new LinearLayout.LayoutParams(0, -2, 1f);
            lt.setMargins(dp(6), dp(6), dp(6), dp(6));
            fila.addView(tarjeta, lt);
        }
        if (puestas % 2 == 1) fila.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
    }

    private void cerrarTodas() {
        // La actual se cierra al final, para no cargar las demás por el camino
        for (Pagina w : new ArrayList<Pagina>(paginas)) if (w != web) cerrar(w);
        cerrar(web);
        cerrarCuadricula();
    }

    private void cerrarCuadricula() {
        final View v = cuadricula;
        if (v == null) return;
        cuadricula = null;
        ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(v.getWindowToken(), 0);
        v.animate().alpha(0f).scaleX(1.08f).scaleY(1.08f).setDuration(170)
                .withEndAction(() -> cuerpoWeb.removeView(v));
    }

    @Override
    public void onTrimMemory(int nivel) {
        super.onTrimMemory(nivel);
        if (nivel < TRIM_MEMORY_RUNNING_LOW) return;
        // Con poca memoria se sueltan las imágenes grandes; las miniaturas se quedan
        for (Pagina p : paginas) p.foto = null;
        fotoInicio = null;
    }

    private void cerrar(Pagina w) {
        int i = paginas.indexOf(w);
        if (i < 0) return;
        paginas.remove(i);
        pendientes.remove(w);
        privadas.remove(w);
        for (Flota f : new ArrayList<Flota>(flotas)) if (f.solo == w) quitarFlota(f);
        contenedor.removeView(w);
        w.destruir();
        if (paginas.isEmpty()) nueva(INICIO);
        else if (w == web) elegir(paginas.get(Math.max(0, i - 1)));
        else pintarPestanas();
    }

    private final Runnable repintar = new Runnable() {
        public void run() { pintarAhora(); }
    };

    private void pintarPestanas() {
        tiras.removeCallbacks(repintar);
        tiras.post(repintar);
    }

    private String firmaPestanas;

    private void pintarAhora() {
        StringBuilder firma = new StringBuilder().append(enInicio).append(acento);
        for (Pagina w : paginas)
            firma.append('|').append(System.identityHashCode(w)).append(w == web).append(privadas.contains(w))
                    .append(pendientes.containsKey(w) ? pendientes.get(w)[1] : w.getTitle())
                    .append(String.valueOf(w.getUrl()).startsWith("http"));
        if (recienAbierta == null && firma.toString().equals(firmaPestanas)) return;
        firmaPestanas = firma.toString();
        tiras.removeAllViews();
        int ancho = paginas.size() > 1 ? 168 : 210;
        for (final Pagina w : paginas) {
            String t = pendientes.containsKey(w) ? pendientes.get(w)[1] : w.getTitle();
            if (t == null || t.length() == 0 || "Inicio".equals(t)) t = privadas.contains(w) ? "Privada" : "Nueva pestaña";
            LinearLayout ficha = new LinearLayout(this);
            android.graphics.drawable.GradientDrawable forma = new android.graphics.drawable.GradientDrawable();
            forma.setColor(con(w == web ? BARRA : FONDO, enInicio ? (w == web ? 160 : 80) : 255));
            float r = dp(12);
            forma.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
            ficha.setBackground(forma);
            Button titulo = boton(t, new Runnable() { public void run() { elegir(w); } });
            titulo.setTextSize(15);
            titulo.setSingleLine();
            titulo.setEllipsize(android.text.TextUtils.TruncateAt.END);
            titulo.setGravity(android.view.Gravity.CENTER_VERTICAL);
            titulo.setPadding(dp(8), 0, dp(4), 0);
            ImageView icono = new ImageView(this);
            icono.setImageResource(getResources().getIdentifier(
                    privadas.contains(w) ? "m_privada" : "icono", "drawable", getPackageName()));
            LinearLayout.LayoutParams li = new LinearLayout.LayoutParams(dp(20), dp(20));
            li.gravity = android.view.Gravity.CENTER_VERTICAL;
            li.leftMargin = dp(12);
            ficha.addView(icono, li);
            ficha.addView(titulo, new LinearLayout.LayoutParams(0, -1, 1f));
            final View estaFicha = ficha;
            ficha.addView(boton("×", new Runnable() {
                public void run() {
                    estaFicha.animate().alpha(0f).scaleX(0.3f).translationY(dp(12)).setDuration(170);
                    tiras.postDelayed(new Runnable() { public void run() { cerrar(w); } }, 180);
                }
            }),
                    new LinearLayout.LayoutParams(dp(38), -1));
            LinearLayout.LayoutParams lf = new LinearLayout.LayoutParams(dp(ancho), dp(44));
            lf.rightMargin = dp(3);
            tiras.addView(ficha, lf);
            if (w == web) {
                forma.setStroke(dp(1), privadas.contains(w) ? Color.rgb(160, 110, 255) : acento);
                final View activa = ficha;
                activa.post(new Runnable() {
                    public void run() {
                        ((HorizontalScrollView) tiras.getParent()).smoothScrollTo(Math.max(0, activa.getLeft() - dp(40)), 0);
                    }
                });
            }
            if (w == recienAbierta) {
                recienAbierta = null;
                ficha.setAlpha(0f);
                ficha.setTranslationY(dp(20));
                ficha.animate().alpha(1f).translationY(0).setDuration(220);
            }
        }
        tiras.addView(boton("+", new Runnable() { public void run() { nueva(INICIO); } }),
                new LinearLayout.LayoutParams(dp(46), dp(44)));
    }

    private static int con(int color, int alfa) {
        return Color.argb(alfa, Color.red(color), Color.green(color), Color.blue(color));
    }

    private int margen() {
        return Math.round(encabezado.getHeight() / getResources().getDisplayMetrics().density);
    }

    private void ajustarBarra(boolean inicio) {
        if (web == null) return;
        boolean cambio = inicio != enInicio;
        enInicio = inicio;
        boolean privada = privadas.contains(web);
        barraNav.setBackgroundColor(con(privada ? Color.rgb(64, 40, 104) : BARRA, inicio ? 120 : 255));
        encabezado.setBackgroundColor(con(FONDO, inicio ? 70 : 255));
        ((android.graphics.drawable.GradientDrawable) direccion.getBackground()).setColor(con(FONDO, inicio ? 140 : 255));
        margenPagina(web, inicio ? 0 : encabezado.getHeight());
        for (Flota x : flotas) colocarFlota(x);
        if (cambio) pintarPestanas();
    }

    private void pedirTendencias() {
        if (tendencias != null && System.currentTimeMillis() - tendenciasHora < 30 * 60 * 1000) {
            ponerTendencias();
            return;
        }
        if (pidiendo) return;
        pidiendo = true;
        new Thread(new Runnable() {
            public void run() {
                final JSONArray temas = new JSONArray();
                java.net.HttpURLConnection con = null;
                try {
                    con = (java.net.HttpURLConnection) new java.net.URL(
                            "https://trends.google.com/trending/rss?geo=MX").openConnection();
                    con.setConnectTimeout(6000);
                    con.setReadTimeout(6000);
                    org.xmlpull.v1.XmlPullParser x = android.util.Xml.newPullParser();
                    x.setInput(con.getInputStream(), null);
                    boolean dentro = false;
                    for (int e = x.next(); e != org.xmlpull.v1.XmlPullParser.END_DOCUMENT && temas.length() < 8; e = x.next()) {
                        if (e != org.xmlpull.v1.XmlPullParser.START_TAG) continue;
                        if ("item".equals(x.getName())) dentro = true;
                        else if (dentro && "title".equals(x.getName())) {
                            temas.put(x.nextText());
                            dentro = false;
                        }
                    }
                } catch (Exception e) {
                    android.util.Log.w("nav", e);
                } finally {
                    if (con != null) con.disconnect();
                }
                runOnUiThread(new Runnable() {
                    public void run() {
                        pidiendo = false;
                        if (temas.length() == 0) return;
                        tendencias = temas.toString();
                        tendenciasHora = System.currentTimeMillis();
                        ponerTendencias();
                        if (direccion.hasFocus()) buscarSugerencias();
                    }
                });
            }
        }).start();
    }

    private void ponerTendencias() {
        for (Pagina w : paginas)
            if (INICIO.equals(w.getUrl()) && !privadas.contains(w))
                w.llamar("cargarTendencias", arreglo(tendencias));
    }

    private void despertar() {
        direccion.removeCallbacks(atenuar);
        direccion.animate().cancel();
        direccion.setAlpha(1f);
        if (!enInicio) direccion.postDelayed(atenuar, 8000);
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        int accion = e.getActionMasked();
        if (accion == android.view.MotionEvent.ACTION_DOWN && barraNav != null) {
            int[] lugar = new int[2];
            barraNav.getLocationOnScreen(lugar);
            float y = e.getRawY();
            if (y < lugar[1] + barraNav.getHeight()) despertar();
            gestoX = e.getRawX();
            gestoY = y;
            gestoHecho = false;
            gestoPosible = y >= lugar[1] && y < lugar[1] + barraNav.getHeight() && encabezado.isShown()
                    && cuadricula == null && cajon.getVisibility() != View.VISIBLE
                    && cajaSug.getVisibility() != View.VISIBLE && !direccion.hasFocus();
        }
        if (accion == android.view.MotionEvent.ACTION_UP && contenedor != null) programarRetrato(700);
        if (gestoHecho) return true; // el resto del toque ya no llega a los botones
        if (gestoPosible && accion == android.view.MotionEvent.ACTION_MOVE) {
            float dx = e.getRawX() - gestoX, dy = e.getRawY() - gestoY;
            boolean lado = Math.abs(dx) > dp(56) && Math.abs(dx) > 2 * Math.abs(dy);
            boolean abajo = dy > dp(40) && dy > 2 * Math.abs(dx);
            if (lado || abajo) {
                gestoHecho = true;
                android.view.MotionEvent fin = android.view.MotionEvent.obtain(e);
                fin.setAction(android.view.MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(fin);
                fin.recycle();
                if (abajo) abrirCuadricula();
                else deslizarA(dx < 0 ? 1 : -1);
                return true;
            }
        }
        return super.dispatchTouchEvent(e);
    }

    // Pide sugerencias a Bing fuera del hilo principal; nunca direcciones ni desde pestañas privadas
    private void sugerir(final String texto, final Recibe destino) {
        if (texto.length() == 0 || privadas.contains(web) || texto.contains("://")
                || (texto.contains(".") && !texto.contains(" "))) return;
        final int mio = ++turno;
        new Thread(new Runnable() {
            public void run() {
                final JSONArray lista = new JSONArray();
                java.net.HttpURLConnection con = null;
                try {
                    con = (java.net.HttpURLConnection) new java.net.URL(
                            "https://api.bing.com/osjson.aspx?market=es-MX&query=" + Uri.encode(texto)).openConnection();
                    con.setConnectTimeout(4000);
                    con.setReadTimeout(4000);
                    java.util.Scanner lector = new java.util.Scanner(con.getInputStream(), "UTF-8").useDelimiter("\\A");
                    JSONArray todas = new JSONArray(lector.next()).getJSONArray(1);
                    for (int i = 0; i < todas.length() && i < 7; i++) lista.put(todas.getString(i));
                } catch (Exception e) {
                    android.util.Log.w("nav", e);
                } finally {
                    if (con != null) con.disconnect();
                }
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (mio == turno) destino.listo(lista);
                    }
                });
            }
        }).start();
    }

    private interface Recibe {
        void listo(JSONArray lista);
    }

    private void buscarSugerencias() {
        turno++;
        final String t = direccion.getText().toString().trim();
        if (t.length() == 0 || t.startsWith("http")) {
            try {
                pintarSugerencias("Tendencias de búsqueda", "↗", new JSONArray(tendencias == null ? "[]" : tendencias));
            } catch (JSONException e) {
                android.util.Log.w("nav", e);
            }
            return;
        }
        String total = calcular(t);
        if (total != null) {
            pintarSugerencias("= " + total, "", new JSONArray());
            TextView res = (TextView) listaSug.getChildAt(0);
            res.setTextSize(28);
            res.setTypeface(Typeface.DEFAULT_BOLD);
            res.setGravity(android.view.Gravity.CENTER);
            return;
        }
        // Se conserva la lista anterior hasta que llegue la nueva, para que no parpadee
        if (cajaSug.getVisibility() != View.VISIBLE) pintarSugerencias("Sugerencias", "⌕", new JSONArray().put(t));
        sugerir(t, new Recibe() {
            public void listo(JSONArray lista) {
                if (direccion.hasFocus()) pintarSugerencias("Sugerencias", "⌕", lista);
            }
        });
    }

    private void pintarSugerencias(String titulo, String signo, JSONArray lista) {
        listaSug.removeAllViews();
        TextView cab = new TextView(this);
        cab.setText(titulo);
        cab.setTextColor(acento);
        cab.setTextSize(16);
        cab.setPadding(dp(18), dp(14), dp(18), dp(8));
        listaSug.addView(cab);
        for (int i = 0; i < lista.length(); i++) {
            final String v = lista.optString(i);
            Button b = boton(signo + "    " + v, new Runnable() {
                public void run() {
                    ocultarTeclado();
                    web.requestFocus();
                    cerrarSugerencias();
                    web.loadUrl(URLS[motor] + Uri.encode(v));
                }
            });
            b.setTextSize(16);
            b.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.LEFT);
            b.setPadding(dp(18), 0, dp(18), 0);
            listaSug.addView(b, new LinearLayout.LayoutParams(-1, dp(50)));
        }
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) cajaSug.getLayoutParams();
        lp.topMargin = encabezado.getHeight();
        cajaSug.setLayoutParams(lp);
        cajaSug.setVisibility(View.VISIBLE);
    }

    private void cerrarSugerencias() {
        turno++;
        if (cajaSug != null) cajaSug.setVisibility(View.GONE);
    }

    private void ocultarTeclado() {
        ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(direccion.getWindowToken(), 0);
    }

    private void mostrarDireccion(String u) {
        direccion.setText(u == null || interna(u) ? "" : u);
        boolean privada = privadas.contains(web);
        direccion.setHint(privada ? "Pestaña privada" : "Buscar o escribir una dirección");
        ajustarBarra(u == null || interna(u));
        despertar();
    }

    private void aplicarMotor() {
        android.content.SharedPreferences p = getPreferences(MODE_PRIVATE);
        int zoom = p.getInt("zoom", 100);
        if (p.getBoolean("x_letra", false)) zoom = Math.max(125, zoom);
        GeckoRuntimeSettings a = motorWeb.getSettings();
        a.setAutomaticFontSizeAdjustment(false);
        a.setFontSizeFactor(zoom / 100f);
        a.setRemoteDebuggingEnabled(p.getBoolean("depurar", false));
        a.getContentBlocking().setAntiTracking(ContentBlocking.AntiTracking.DEFAULT
                | (sinAnuncios ? ContentBlocking.AntiTracking.AD : 0));
        a.getContentBlocking().setCookieBehavior(!p.getBoolean("cookies", true) ? ContentBlocking.CookieBehavior.ACCEPT_NONE
                : p.getBoolean("terceros", false) ? ContentBlocking.CookieBehavior.ACCEPT_ALL
                : ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY);
    }

    private void leerBloqueados() {
        String t = getPreferences(MODE_PRIVATE).getString("bloqueados", "");
        bloqueados = t.length() == 0 ? new String[0] : t.split(" ");
        configurarFondo();
    }

    private void cambiarAjuste(String que) {
        android.content.SharedPreferences p = getPreferences(MODE_PRIVATE);
        if (que.equals("motor")) elegirMotor();
        else if (que.equals("predet")) predeterminado();
        else if (que.equals("zoom")) {
            int[] pasos = {85, 100, 115, 130, 150};
            int actual = p.getInt("zoom", 100), sigue = pasos[0];
            for (int paso : pasos)
                if (paso > actual) {
                    sigue = paso;
                    break;
                }
            p.edit().putInt("zoom", sigue).apply();
        } else if (que.startsWith("ua-")) {
            p.edit().putString("ua", Uri.decode(que.substring(3)).replaceAll("[\r\n]", " ").trim()).apply();
            for (Pagina w : paginas) aplicarModo(w);
        } else if (que.startsWith("bloqueados-")) {
            StringBuilder limpio = new StringBuilder();
            for (String d : Uri.decode(que.substring(11)).toLowerCase(java.util.Locale.ROOT).split("[\\s,]+")) {
                d = d.replaceFirst("^https?://", "").replaceFirst("^www\\.", "").replaceFirst("/.*$", "");
                if (d.indexOf('.') > 0) limpio.append(limpio.length() > 0 ? " " : "").append(d);
            }
            p.edit().putString("bloqueados", limpio.toString()).apply();
            leerBloqueados();
        } else if (que.equals("ventanas") || que.equals("auto") || que.equals("terceros") || que.equals("depurar")) {
            boolean si = !p.getBoolean(que, false);
            p.edit().putBoolean(que, si).apply();
            
        } else if (que.equals("recuperar")) {
            p.edit().putBoolean(que, !p.getBoolean(que, true)).apply();
        }
        aplicarMotor();
    }

    private JSONObject datosTecnicos() throws JSONException {
        android.content.SharedPreferences p = getPreferences(MODE_PRIVATE);
        Runtime r = Runtime.getRuntime();
        return new JSONObject()
                .put("zoom", p.getInt("zoom", 100))
                .put("ventanas", p.getBoolean("ventanas", false))
                .put("auto", p.getBoolean("auto", false))
                .put("terceros", p.getBoolean("terceros", false))
                .put("recuperar", p.getBoolean("recuperar", true))
                .put("depurar", p.getBoolean("depurar", false))
                .put("ua", p.getString("ua", ""))
                .put("bloqueados", p.getString("bloqueados", ""))
                .put("sistema", "Android " + android.os.Build.VERSION.RELEASE + " · " + android.os.Build.MODEL
                        + "\nMotor web: Gecko"
                        + "\nMemoria de la app (Java): " + (r.totalMemory() - r.freeMemory()) / 1048576 + " MB"
                        + "\nPestañas abiertas: " + paginas.size());
    }

    // Personalización siempre se abre en la pestaña de inicio, sin tocar las páginas abiertas
    private void personalizar() {
        Pagina principal = null;
        for (Pagina w : paginas) {
            String[] espera = pendientes.get(w);
            if (!privadas.contains(w) && INICIO.equals(espera != null ? espera[0] : w.getUrl())) {
                principal = w;
                break;
            }
        }
        seccionPendiente = null;
        if (principal == null) {
            seccionPendiente = "config";
            nueva(INICIO);
        } else if (pendientes.containsKey(principal)) {
            seccionPendiente = "config";
            elegir(principal);
        } else {
            if (web != principal) elegir(principal);
            seccion("config");
        }
    }

    private void aplicarModo(Pagina w) {
        String propio = getPreferences(MODE_PRIVATE).getString("ua", "");
        GeckoSessionSettings a = w.sesion.getSettings();
        a.setUserAgentOverride(propio.length() > 0 ? propio : null);
        a.setUserAgentMode(modoPc ? GeckoSessionSettings.USER_AGENT_MODE_DESKTOP : GeckoSessionSettings.USER_AGENT_MODE_MOBILE);
        a.setViewportMode(modoPc ? GeckoSessionSettings.VIEWPORT_MODE_DESKTOP : GeckoSessionSettings.VIEWPORT_MODE_MOBILE);
    }

    private void cambiarModo() {
        modoPc = !modoPc;
        for (Pagina w : paginas) aplicarModo(w);
        web.reload();
        avisar(modoPc ? "Vista de computadora" : "Vista de teléfono");
    }

    // dominio, nombre visible, paquete de la app
    private static final String[][] APPS = {
            {"youtube.com", "YouTube", "com.google.android.youtube"},
            {"youtu.be", "YouTube", "com.google.android.youtube"},
            {"tiktok.com", "TikTok", "com.zhiliaoapp.musically"},
            {"instagram.com", "Instagram", "com.instagram.android"},
            {"facebook.com", "Facebook", "com.facebook.katana"},
            {"x.com", "X", "com.twitter.android"},
            {"wa.me", "WhatsApp", "com.whatsapp"},
            {"discord.com", "Discord", "com.discord"},
            {"discord.gg", "Discord", "com.discord"},
            {"open.spotify.com", "Spotify", "com.spotify.music"}};

    private static String[] appDe(String host) {
        if (host == null) return null;
        for (String[] a : APPS)
            if (host.equals(a[0]) || host.endsWith("." + a[0])) return a;
        return null;
    }

    // Enlaces como whatsapp:, tel:, mailto: o intent:
    private void otraApp(final Pagina v, final String u) {
        final Intent i;
        try {
            if (u.startsWith("intent:")) i = Intent.parseUri(u, Intent.URI_INTENT_SCHEME);
            else i = new Intent(Intent.ACTION_VIEW, Uri.parse(u));
        } catch (java.net.URISyntaxException e) {
            return;
        }
        // La página no puede elegir un componente interno de otra app
        i.addCategory(Intent.CATEGORY_BROWSABLE);
        i.setComponent(null);
        i.setSelector(null);
        i.setFlags(0);
        new android.app.AlertDialog.Builder(this)
                .setTitle("¿Abrir en otra app?")
                .setMessage(u.length() > 80 ? u.substring(0, 80) + "…" : u)
                .setPositiveButton("Abrir", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int n) {
                        try {
                            startActivity(i);
                        } catch (RuntimeException e) {
                            String alterna = i.getStringExtra("browser_fallback_url");
                            if (alterna != null && (alterna.startsWith("https://") || alterna.startsWith("http://")))
                                v.loadUrl(alterna);
                            else avisar("No hay una app para abrirlo");
                        }
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ---- Mis extensiones: código JavaScript propio por sitio ----
    private JSONArray extensiones() {
        try {
            return new JSONArray(getPreferences(MODE_PRIVATE).getString("scripts", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private void guardarExtensiones(JSONArray lista) {
        getPreferences(MODE_PRIVATE).edit().putString("scripts", lista.toString()).apply();
    }

    // Lo que la extensión aplica a una página: modo oscuro y tus scripts
    private void guardarPerfil(Pagina w, JSONObject mensaje, String u) {
        String host = u == null ? null : Uri.parse(u).getHost();
        if (w.privada || host == null || !(host.equals("bing.com") || host.endsWith(".bing.com"))) return;
        JSONObject p = mensaje.optJSONObject("perfil");
        if (p == null) return;
        String foto = p.optString("foto");
        if (foto.length() > 300000 || !(foto.startsWith("https://") || foto.startsWith("data:image/"))) foto = "";
        String nombre = p.optString("nombre");
        getPreferences(MODE_PRIVATE).edit().putString("perfil_foto", foto)
                .putString("perfil_nombre", nombre.length() > 60 ? nombre.substring(0, 60) : nombre).apply();
    }

    private JSONObject paraPagina(Pagina v, String u) throws JSONException {
        JSONArray codigos = new JSONArray();
        String host = u == null ? null : Uri.parse(u).getHost();
        if (host != null && !v.privada) {
            JSONArray lista = extensiones();
            for (int i = 0; i < lista.length(); i++) {
                JSONObject x = lista.optJSONObject(i);
                if (x == null || !x.optBoolean("on")) continue;
                String sitio = x.optString("sitio");
                if (sitio.equals("*") || host.equals(sitio) || host.endsWith("." + sitio)) codigos.put(x.optString("codigo"));
            }
        }
        return new JSONObject().put("oscuro", getPreferences(MODE_PRIVATE).getBoolean("x_oscuro", false))
                .put("codigos", codigos);
    }

    private void prepararExtensiones() {
        WebExtensionController control = motorWeb.getWebExtensionController();
        control.setPromptDelegate(new WebExtensionController.PromptDelegate() {
            @Override
            public GeckoResult<WebExtension.PermissionPromptResponse> onInstallPromptRequest(
                    WebExtension x, String[] permisos, String[] sitios, String[] datos) {
                final GeckoResult<WebExtension.PermissionPromptResponse> respuesta =
                        new GeckoResult<WebExtension.PermissionPromptResponse>();
                StringBuilder pide = new StringBuilder("Esta extensión pide:\n");
                for (String t : permisos) pide.append("\n• ").append(t);
                for (String t : sitios) pide.append("\n• Acceso a ").append(t);
                new android.app.AlertDialog.Builder(MainActivity.this)
                        .setTitle("¿Instalar " + nombreDe(x) + "?")
                        .setMessage(pide.toString())
                        .setCancelable(false)
                        .setPositiveButton("Instalar", (d, n) -> respuesta.complete(
                                new WebExtension.PermissionPromptResponse(true, false, false)))
                        .setNegativeButton("Cancelar", (d, n) -> respuesta.complete(
                                new WebExtension.PermissionPromptResponse(false, false, false)))
                        .show();
                return respuesta;
            }
        });
        control.list().accept(todas -> {
            if (todas != null) for (WebExtension x : todas) if (!x.isBuiltIn) conectarExtension(x);
        }, error -> android.util.Log.w("nav", error));
    }

    private static String nombreDe(WebExtension x) {
        return x.metaData.name == null ? x.id : x.metaData.name;
    }

    private void conectarExtension(WebExtension x) {
        x.setActionDelegate(new WebExtension.ActionDelegate() {
            @Override
            public void onBrowserAction(WebExtension ext, GeckoSession sesion, WebExtension.Action accion) {
                if (sesion == null) acciones.put(ext.id, accion);
            }
            @Override
            public GeckoResult<GeckoSession> onTogglePopup(WebExtension ext, WebExtension.Action accion) {
                return ventanaExtension(nombreDe(ext));
            }
            @Override
            public GeckoResult<GeckoSession> onOpenPopup(WebExtension ext, WebExtension.Action accion) {
                return ventanaExtension(nombreDe(ext));
            }
        });
        x.setTabDelegate(new WebExtension.TabDelegate() {
            @Override
            public GeckoResult<GeckoSession> onNewTab(WebExtension origen, WebExtension.CreateTabDetails detalles) {
                final Pagina hija = preparar(false);
                hija.setSession(hija.sesion);
                hija.post(() -> elegir(hija));
                return GeckoResult.fromValue(hija.sesion);
            }
            @Override
            public void onOpenOptionsPage(WebExtension origen) {
                if (origen.metaData.optionsPageUrl != null) nueva(origen.metaData.optionsPageUrl);
            }
        });
    }

    private GeckoResult<GeckoSession> ventanaExtension(String titulo) {
        final GeckoSession s = new GeckoSession();
        s.open(motorWeb);
        final GeckoView vista = new GeckoView(this);
        vista.setSession(s);
        FrameLayout marco = new FrameLayout(this);
        marco.addView(vista, new FrameLayout.LayoutParams(-1, dp(460)));
        final android.app.AlertDialog dialogo = new android.app.AlertDialog.Builder(this)
                .setTitle(titulo)
                .setView(marco)
                .setNegativeButton("Cerrar", null)
                .create();
        dialogo.setOnDismissListener(d -> {
            vista.releaseSession();
            s.close();
        });
        s.setContentDelegate(new GeckoSession.ContentDelegate() {
            @Override
            public void onCloseRequest(GeckoSession cerrada) { dialogo.dismiss(); }
        });
        dialogo.show();
        return GeckoResult.fromValue(s);
    }

    private void instalar(String direccionXpi) {
        avisar("Descargando extensión…");
        motorWeb.getWebExtensionController().install(direccionXpi).accept(x -> {
            if (x == null) return;
            conectarExtension(x);
            avisar("Instalada: " + nombreDe(x));
        }, error -> {
            android.util.Log.w("nav", error);
            avisar("No se instaló la extensión");
        });
    }

    private void extensionesFirefox() {
        motorWeb.getWebExtensionController().list().accept(todas -> {
            final ArrayList<String> nombres = new ArrayList<String>();
            final ArrayList<Runnable> hacer = new ArrayList<Runnable>();
            if (todas != null) for (final WebExtension x : todas) {
                if (x.isBuiltIn) continue;
                nombres.add(nombreDe(x) + (x.metaData.enabled ? "" : "  (apagada)"));
                hacer.add(() -> menuExtension(x));
            }
            // En la página de una extensión de la tienda se puede instalar directamente
            Uri actual = web == null || web.getUrl() == null ? null : Uri.parse(web.getUrl());
            if (actual != null && "addons.mozilla.org".equals(actual.getHost())) {
                java.util.List<String> partes = actual.getPathSegments();
                int i = partes.indexOf("addon");
                if (i >= 0 && i + 1 < partes.size()) {
                    final String clave = partes.get(i + 1);
                    nombres.add("✓ Instalar la extensión de esta página");
                    hacer.add(() -> instalar(xpi(clave)));
                }
            }
            nombres.add("+ Instalar uBlock Origin (bloquea anuncios)");
            hacer.add(() -> instalar(xpi("ublock-origin")));
            nombres.add("+ Instalar Dark Reader (modo oscuro)");
            hacer.add(() -> instalar(xpi("darkreader")));
            nombres.add("Buscar más en la tienda de Firefox");
            hacer.add(() -> nueva("https://addons.mozilla.org/es-MX/android/"));
            new android.app.AlertDialog.Builder(this)
                    .setTitle("Extensiones de Firefox")
                    .setItems(nombres.toArray(new String[0]), (d, n) -> hacer.get(n).run())
                    .setNegativeButton("Cerrar", null)
                    .show();
        }, error -> avisar("No se pudieron leer las extensiones"));
    }

    private static String xpi(String clave) {
        return "https://addons.mozilla.org/firefox/downloads/latest/" + Uri.encode(clave) + "/latest.xpi";
    }

    private void menuExtension(final WebExtension x) {
        final WebExtensionController control = motorWeb.getWebExtensionController();
        String[] ops = {"Abrir", "Ajustes", x.metaData.enabled ? "Apagar" : "Encender", "Quitar"};
        new android.app.AlertDialog.Builder(this)
                .setTitle(nombreDe(x))
                .setItems(ops, (d, n) -> {
                    if (n == 0) {
                        WebExtension.Action a = acciones.get(x.id);
                        if (a != null) a.click();
                        else avisar("Esta extensión no tiene ventana; prueba Ajustes");
                    } else if (n == 1) {
                        if (x.metaData.optionsPageUrl != null) nueva(x.metaData.optionsPageUrl);
                        else avisar("Esta extensión no tiene ajustes");
                    } else if (n == 2) {
                        (x.metaData.enabled ? control.disable(x, WebExtensionController.EnableSource.USER)
                                : control.enable(x, WebExtensionController.EnableSource.USER))
                                .accept(nuevaX -> {
                                    if (nuevaX != null) conectarExtension(nuevaX);
                                    avisar("Listo. Recarga la página");
                                }, error -> avisar("No se pudo cambiar"));
                    } else {
                        control.uninstall(x).accept(listo -> {
                            acciones.remove(x.id);
                            avisar("Extensión quitada");
                        }, error -> avisar("No se pudo quitar"));
                    }
                })
                .show();
    }

    private void misExtensiones() {
        final JSONArray lista = extensiones();
        String[] nombres = new String[lista.length()];
        boolean[] activas = new boolean[lista.length()];
        for (int i = 0; i < lista.length(); i++) {
            JSONObject x = lista.optJSONObject(i);
            nombres[i] = x.optString("nombre") + "  (" + x.optString("sitio") + ")";
            activas[i] = x.optBoolean("on");
        }
        android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(this)
                .setTitle("Mis scripts")
                .setPositiveButton("Listo", null)
                .setNeutralButton("Nueva", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int n) { nuevaExtension(); }
                });
        if (lista.length() == 0) b.setMessage("Todavía no tienes ninguna. Toca Nueva para crear una.");
        else {
            b.setMultiChoiceItems(nombres, activas, new android.content.DialogInterface.OnMultiChoiceClickListener() {
                public void onClick(android.content.DialogInterface d, int i, boolean si) {
                    try {
                        lista.getJSONObject(i).put("on", si);
                        guardarExtensiones(lista);
                    } catch (JSONException e) {
                        android.util.Log.w("nav", e);
                    }
                }
            });
            b.setNegativeButton("Borrar desactivadas", new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface d, int n) {
                    JSONArray quedan = new JSONArray();
                    for (int i = 0; i < lista.length(); i++)
                        if (lista.optJSONObject(i).optBoolean("on")) quedan.put(lista.optJSONObject(i));
                    guardarExtensiones(quedan);
                }
            });
        }
        b.show();
    }

    private void nuevaExtension() {
        LinearLayout caja = new LinearLayout(this);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding(dp(20), 0, dp(20), 0);
        final EditText nombre = new EditText(this);
        nombre.setHint("Nombre");
        final EditText sitio = new EditText(this);
        sitio.setHint("Sitio (ej. wikipedia.org)");
        final EditText codigo = new EditText(this);
        codigo.setHint("Código JavaScript");
        codigo.setMinLines(3);
        codigo.setMaxLines(8);
        codigo.setTypeface(Typeface.MONOSPACE);
        caja.addView(nombre);
        caja.addView(sitio);
        caja.addView(codigo);
        ScrollView rollo = new ScrollView(this);
        rollo.addView(caja);
        new android.app.AlertDialog.Builder(this)
                .setTitle("Nueva extensión")
                .setMessage("Cuidado: este código puede leer lo que ves y escribes en ese sitio, incluidas contraseñas. Pega solo lo que entiendas.")
                .setView(rollo)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int n) {
                        String s = sitio.getText().toString().trim().toLowerCase(java.util.Locale.ROOT)
                                .replaceFirst("^https?://", "").replaceFirst("^www\\.", "").replaceFirst("/.*$", "");
                        String cod = codigo.getText().toString();
                        if (s.length() == 0 || cod.trim().length() == 0) {
                            avisar("Falta el sitio o el código");
                            return;
                        }
                        try {
                            String nom = nombre.getText().toString().trim();
                            guardarExtensiones(extensiones().put(new JSONObject()
                                    .put("nombre", nom.length() == 0 ? s : nom)
                                    .put("sitio", s).put("codigo", cod).put("on", true)));
                            avisar("Guardada. Recarga la página para usarla");
                        } catch (JSONException e) {
                            android.util.Log.w("nav", e);
                        }
                    }
                })
                .show();
    }

    private void salir() {
        if (paginas.size() > 1) cerrar(web);
        else finish();
    }

    private void crearCajon(FrameLayout todo) {
        cajon = new FrameLayout(this);
        cajon.setVisibility(View.GONE);
        cajon.setFitsSystemWindows(true);
        velo = new View(this);
        velo.setBackgroundColor(Color.argb(150, 0, 0, 0));
        velo.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { cerrarCajon(); }
        });
        cajon.addView(velo, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        lista.setPadding(dp(10), dp(18), dp(10), dp(10));
        lista.setClickable(true);
        android.graphics.drawable.GradientDrawable forma = new android.graphics.drawable.GradientDrawable();
        forma.setColor(BARRA);
        float r = dp(22);
        forma.setCornerRadii(new float[] {0, 0, r, r, r, r, 0, 0});
        lista.setBackground(forma);
        String[] nombres = {"Inicio", "Historial", "Marcadores", "Descargas", "Personalización", "Ajustes"};
        final String[] claves = {"inicio", "historial", "marcadores", "descargas", "config", "ajustes"};
        final String[] dibujos = {"inicio", "historial", "marcadores", "descargas", "paleta", "config"};
        for (int i = 0; i < nombres.length; i++) {
            final int n = i;
            Button b = boton(nombres[i], new Runnable() {
                public void run() {
                    cerrarCajon();
                    if ("config".equals(claves[n])) personalizar();
                    else seccion(claves[n]);
                }
            });
            b.setTextSize(17);
            b.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.LEFT);
            b.setPadding(dp(16), 0, dp(16), 0);
            b.setCompoundDrawablesWithIntrinsicBounds(
                    icono(dibujos[i]), 0, 0, 0);
            b.setCompoundDrawablePadding(dp(16));
            lista.addView(b, new LinearLayout.LayoutParams(-1, dp(54)));
        }
        hoja = lista;
        cajon.addView(lista, new FrameLayout.LayoutParams(dp(270), -1));
        todo.addView(cajon, new FrameLayout.LayoutParams(-1, -1));
    }

    private void abrirCajon() {
        android.view.inputmethod.InputMethodManager teclado =
                (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        teclado.hideSoftInputFromWindow(cajon.getWindowToken(), 0);
        hoja.animate().cancel();
        velo.animate().cancel();
        cajon.setVisibility(View.VISIBLE);
        hoja.setTranslationX(-dp(270));
        velo.setAlpha(0f);
        hoja.animate().translationX(0).setDuration(230)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).withEndAction(null);
        velo.animate().alpha(1f).setDuration(230);
    }

    private void cerrarCajon() {
        velo.animate().alpha(0f).setDuration(180);
        hoja.animate().translationX(-dp(270)).setDuration(180).withEndAction(new Runnable() {
            public void run() { cajon.setVisibility(View.GONE); }
        });
    }

    private static final int PANEL = Color.rgb(24, 24, 26);

    private android.graphics.drawable.GradientDrawable redondo(int color, int radio) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radio));
        return g;
    }

    private int icono(String nombre) {
        return getResources().getIdentifier("m_" + nombre, "drawable", getPackageName());
    }

    private void abrirMenu(View ancla) {
        final LinearLayout todo = new LinearLayout(this);
        todo.setOrientation(LinearLayout.VERTICAL);
        todo.setPadding(dp(6), dp(4), dp(6), dp(8));
        final PopupWindow menu = new PopupWindow(todo, dp(272), -2, true);
        menu.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));

        // Barra redondeada: atrás, adelante, recargar, favorito y compartir
        LinearLayout pildora = new LinearLayout(this);
        pildora.setBackground(redondo(PANEL, 28));
        pildora.setElevation(dp(6));
        pildora.setPadding(dp(6), dp(2), dp(6), dp(2));
        String[] dibujos = {"atras", "adelante", "recargar", "favorito", "compartir"};
        String[] nombres = {"Atrás", "Adelante", "Recargar", "Añadir a favoritos", "Compartir"};
        boolean[] activos = {web.atras, web.adelante, true, true, true};
        for (int i = 0; i < dibujos.length; i++) {
            final int n = i;
            ImageButton b = new ImageButton(this);
            b.setImageResource(icono(dibujos[i]));
            b.setContentDescription(nombres[i]);
            android.util.TypedValue onda = new android.util.TypedValue();
            getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, onda, true);
            b.setBackgroundResource(onda.resourceId);
            b.setEnabled(activos[i]);
            b.setAlpha(activos[i] ? 1f : 0.3f);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    menu.dismiss();
                    if (n == 0) web.goBack();
                    else if (n == 1) web.goForward();
                    else if (n == 2) web.reload();
                    else if (n == 3) marcar();
                    else compartir();
                }
            });
            pildora.addView(b, new LinearLayout.LayoutParams(0, dp(48), 1f));
        }
        todo.addView(pildora, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        lista.setPadding(0, dp(6), 0, dp(6));
        ScrollView rollo = new ScrollView(this);
        rollo.setBackground(redondo(PANEL, 8));
        rollo.setClipToOutline(true);
        rollo.setElevation(dp(6));
        rollo.addView(lista);

        fila(lista, menu, "nueva", "Nueva pestaña", new Runnable() { public void run() { nueva(INICIO); } });
        fila(lista, menu, "privada", "Pestaña de incógnito", new Runnable() { public void run() { opcion(11); } });
        fila(lista, menu, "inicio", "Inicio", new Runnable() { public void run() { web.loadUrl(INICIO); } });
        linea(lista);
        fila(lista, menu, "marcadores", "Favoritos", new Runnable() { public void run() { seccion("marcadores"); } });
        fila(lista, menu, "historial", "Historial", new Runnable() { public void run() { seccion("historial"); } });
        fila(lista, menu, "descargas", "Descargas", new Runnable() { public void run() { seccion("descargas"); } });
        linea(lista);
        fila(lista, menu, "acceso", "Añadir acceso directo", new Runnable() { public void run() { accesoDirecto(); } });
        fila(lista, menu, "buscar", "Encontrar en la página", new Runnable() { public void run() { opcion(12); } });
        LinearLayout pc = fila(lista, menu, "pc", "Modo de escritorio", new Runnable() { public void run() { cambiarModo(); } });
        Switch s = new Switch(this);
        s.setChecked(modoPc);
        s.setClickable(false);
        s.setFocusable(false);
        pc.addView(s);
        fila(lista, menu, "imprimir", "Imprimir", new Runnable() { public void run() { imprimir(); } });
        linea(lista);
        fila(lista, menu, "widget", "Añadir widget flotante", new Runnable() { public void run() { anadirFlotante(); } });
        fila(lista, menu, "extension", "Extensiones de Firefox", new Runnable() { public void run() { extensionesFirefox(); } });
        fila(lista, menu, "extension", "Mis scripts", new Runnable() { public void run() { misExtensiones(); } });
        fila(lista, menu, "buscar", "Buscador: " + MOTORES[motor], new Runnable() { public void run() { elegirMotor(); } });
        fila(lista, menu, "predet", "Usar como predeterminado", new Runnable() { public void run() { predeterminado(); } });
        fila(lista, menu, "config", "Ajustes", new Runnable() { public void run() { seccion("ajustes"); } });

        int[] lugar = new int[2];
        ancla.getLocationInWindow(lugar);
        int arriba = lugar[1] + ancla.getHeight() - dp(6);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        todo.addView(rollo, lp);
        // Si no cabe completo, el panel se puede deslizar
        int libre = getWindow().getDecorView().getHeight() - arriba - dp(12);
        todo.measure(View.MeasureSpec.makeMeasureSpec(dp(272), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        if (todo.getMeasuredHeight() > libre) menu.setHeight(libre);
        ocultarTeclado();
        menu.showAtLocation(ancla, android.view.Gravity.TOP | android.view.Gravity.RIGHT, dp(2), arriba);
        todo.setPivotX(dp(272));
        todo.setPivotY(0);
        todo.setAlpha(0f);
        todo.setScaleX(0.85f);
        todo.setScaleY(0.85f);
        todo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160).withLayer()
                .setInterpolator(new android.view.animation.DecelerateInterpolator());
    }

    private LinearLayout fila(LinearLayout lista, final PopupWindow menu, String dibujo, String texto, final Runnable accion) {
        LinearLayout f = new LinearLayout(this);
        f.setGravity(android.view.Gravity.CENTER_VERTICAL);
        f.setPadding(dp(16), 0, dp(12), 0);
        android.util.TypedValue onda = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, onda, true);
        f.setBackgroundResource(onda.resourceId);
        ImageView i = new ImageView(this);
        i.setImageResource(icono(dibujo));
        f.addView(i, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView t = new TextView(this);
        t.setText(texto);
        t.setTextColor(TEXTO);
        t.setTextSize(15);
        t.setSingleLine();
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(dp(18), 0, dp(8), 0);
        f.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        f.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                menu.dismiss();
                accion.run();
            }
        });
        lista.addView(f, new LinearLayout.LayoutParams(-1, dp(46)));
        return f;
    }

    private void linea(LinearLayout lista) {
        View l = new View(this);
        l.setBackgroundColor(Color.argb(30, 255, 255, 255));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Math.max(1, dp(1)));
        p.topMargin = dp(5);
        p.bottomMargin = dp(5);
        lista.addView(l, p);
    }

    private void opcion(int n) {
        if (n == 11) {
            nueva(INICIO, true);
            avisar("Privada: sin historial. Las cookies se comparten con las demás pestañas");
        } else {
            barraBuscar.setVisibility(View.VISIBLE);
            textoBuscar.requestFocus();
        }
    }

    private void imprimir() {
        web.sesion.printPageContent();
    }

    // Icono en la pantalla del teléfono (Android 8+). Se llama por reflexión porque se compila con la API 23
    private void accesoDirecto() {
        String u = web.getUrl();
        if (u == null || !u.startsWith("http")) {
            avisar("Abre una página para crear su acceso directo");
            return;
        }
        if (android.os.Build.VERSION.SDK_INT < 26) {
            avisar("Tu versión de Android no lo permite desde la app");
            return;
        }
        try {
            String titulo = web.getTitle() == null || web.getTitle().length() == 0 ? Uri.parse(u).getHost() : web.getTitle();
            Class<?> constructor = Class.forName("android.content.pm.ShortcutInfo$Builder");
            Object b = constructor.getConstructor(android.content.Context.class, String.class).newInstance(this, u);
            constructor.getMethod("setShortLabel", CharSequence.class).invoke(b, titulo);
            constructor.getMethod("setIcon", android.graphics.drawable.Icon.class).invoke(b,
                    android.graphics.drawable.Icon.createWithResource(this,
                            getResources().getIdentifier("icono", "drawable", getPackageName())));
            constructor.getMethod("setIntent", Intent.class).invoke(b,
                    new Intent(Intent.ACTION_VIEW, Uri.parse(u), this, MainActivity.class));
            Object dato = constructor.getMethod("build").invoke(b);
            Object gestor = getSystemService("shortcut");
            Object ok = gestor.getClass().getMethod("requestPinShortcut",
                    Class.forName("android.content.pm.ShortcutInfo"), android.content.IntentSender.class)
                    .invoke(gestor, dato, null);
            if (!Boolean.TRUE.equals(ok)) avisar("Tu pantalla de inicio no admite accesos directos");
        } catch (Exception e) {
            android.util.Log.w("nav", e);
            avisar("No se pudo crear el acceso directo");
        }
    }

    private void elegirMotor() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Buscador")
                .setSingleChoiceItems(MOTORES, motor, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int i) {
                        motor = i;
                        getPreferences(MODE_PRIVATE).edit().putInt("motor2", i).apply();
                        for (Pagina w : paginas) enviarDatos(w);
                        d.dismiss();
                    }
                })
                .show();
    }

    private void seccion(String nombre) {
        if (INICIO.equals(web.getUrl())) {
            enviarDatos(web);
            web.llamar("verSeccion", nombre);
        } else {
            seccionPendiente = nombre;
            web.loadUrl(INICIO);
        }
    }

    private void cerrarBusqueda() {
        barraBuscar.setVisibility(View.GONE);
        textoBuscar.setText("");
        web.sesion.getFinder().clear();
    }

    private void compartir() {
        String u = web.getUrl();
        if (u == null || !u.startsWith("http")) {
            avisar("Abre una página para compartirla");
            return;
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, u);
        startActivity(Intent.createChooser(i, "Compartir"));
    }

    private void predeterminado() {
        try {
            startActivity(new Intent("android.settings.MANAGE_DEFAULT_APPS_SETTINGS"));
        } catch (android.content.ActivityNotFoundException e) {
            avisar("Búscalo en Ajustes, en Apps predeterminadas");
        }
    }

    private void abrirDescarga(String url) {
        DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        long id = getPreferences(MODE_PRIVATE).getLong("dl:" + url, -1);
        Uri archivoBajado = id < 0 ? null : dm.getUriForDownloadedFile(id);
        if (archivoBajado == null) {
            avisar("El archivo no está listo o ya no existe");
            return;
        }
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(archivoBajado, dm.getMimeTypeForDownloadedFile(id));
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(i);
        } catch (android.content.ActivityNotFoundException e) {
            avisar("No hay una app para abrir este archivo");
        }
    }

    private void recuperar() {
        try {
            JSONArray guardadas = new JSONArray(getPreferences(MODE_PRIVATE).getBoolean("recuperar", true)
                    ? getPreferences(MODE_PRIVATE).getString("pestanas", "[]") : "[]");
            int actual = getPreferences(MODE_PRIVATE).getInt("actual", 0);
            for (int i = 0; i < guardadas.length(); i++) {
                JSONArray una = guardadas.optJSONArray(i);
                String url = una != null ? una.getString(0) : guardadas.getString(i);
                String titulo = una != null ? una.getString(1) : "Pestaña";
                if (url.length() == 0) url = INICIO;
                Pagina w = preparar(false);
                pendientes.put(w, new String[] {url, titulo});
                w.mini = android.graphics.BitmapFactory.decodeFile(archivoMini(i).getPath());
            }
            if (!paginas.isEmpty())
                elegir(paginas.get(actual >= 0 && actual < paginas.size() ? actual : 0));
        } catch (JSONException e) {
            android.util.Log.w("nav", e);
        }
        if (paginas.isEmpty()) nueva(INICIO);
    }

    private void abrirEnlace(Intent intento) {
        if (intento == null || !Intent.ACTION_VIEW.equals(intento.getAction())) return;
        // Si Android vuelve a crear la app desde Recientes, no repetir el enlace
        if ((intento.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return;
        Uri u = intento.getData();
        if (extension != null && u != null && ("http".equals(u.getScheme()) || "https".equals(u.getScheme()))) nueva(u.toString());
    }

    @Override
    protected void onNewIntent(Intent intento) {
        super.onNewIntent(intento);
        abrirEnlace(intento);
    }

    @Override
    protected void onPause() {
        if (extension == null) {
            super.onPause();
            return;
        }
        JSONArray urls = new JSONArray();
        int actual = 0;
        if (web != null) miniatura(web);
        for (Pagina w : paginas) {
            String[] espera = pendientes.get(w);
            String u = espera != null ? espera[0] : w.getUrl();
            if (u == null || privadas.contains(w)) continue;
            String titulo = espera != null ? espera[1] : INICIO.equals(u) ? "" : w.getTitle();
            if (w == web) actual = urls.length();
            guardarMini(urls.length(), w.mini);
            urls.put(new JSONArray().put(INICIO.equals(u) ? "" : u).put(titulo == null ? "" : titulo));
        }
        getPreferences(MODE_PRIVATE).edit().putString("pestanas", urls.toString()).putInt("actual", actual).apply();
        super.onPause();
    }

    private void marcar() {
        String u = web.getUrl();
        if (u == null || !u.startsWith("http")) avisar("Abre una página para marcarla");
        else {
            anotar("marcadores", web.getTitle(), u);
            avisar("Marcador guardado");
        }
    }

    private void cargar(String entrada) {
        String t = entrada.trim();
        String url;
        String[][] atajos = {{"img ", "https://www.bing.com/images/search?q="},
                {"video ", "https://www.bing.com/videos/search?q="},
                {"yt ", "https://m.youtube.com/results?search_query="},
                {"wiki ", "https://es.wikipedia.org/w/index.php?search="},
                {"mapa ", "https://www.google.com/maps/search/"}};
        for (String[] a : atajos)
            if (t.regionMatches(true, 0, a[0], 0, a[0].length())) {
                web.loadUrl(a[1] + Uri.encode(t.substring(a[0].length()).trim()));
                web.requestFocus();
                return;
            }
        if (t.startsWith("http://") || t.startsWith("https://")) url = t;
        else if (t.contains(".") && !t.contains(" ")) url = "https://" + t;
        else url = URLS[motor] + Uri.encode(t);
        web.loadUrl(url);
        web.requestFocus();
    }

    private static final String[] ANUNCIOS = {"doubleclick.net", "googlesyndication.com",
            "googleadservices.com", "google-analytics.com", "adservice.google.com", "amazon-adsystem.com",
            "adnxs.com", "taboola.com", "outbrain.com", "criteo.com", "criteo.net", "pubmatic.com",
            "rubiconproject.com", "scorecardresearch.com", "popads.net", "propellerads.com"};

    private static boolean esAnuncio(String host) {
        if (host == null) return false;
        for (String d : ANUNCIOS)
            if (host.equals(d) || host.endsWith("." + d)) return true;
        return false;
    }

    private long bytes() {
        int uid = android.os.Process.myUid();
        return android.net.TrafficStats.getUidRxBytes(uid) + android.net.TrafficStats.getUidTxBytes(uid);
    }

    private static final String[] DISTRACCIONES = {"youtube.com", "youtu.be", "x.com", "twitter.com",
            "discord.com", "facebook.com", "instagram.com", "tiktok.com", "reddit.com"};

    private boolean bloqueada(String u) {
        if (System.currentTimeMillis() >= getPreferences(MODE_PRIVATE).getLong("fin", 0)) return false;
        String host = Uri.parse(u).getHost();
        if (host == null) return false;
        host = host.toLowerCase(java.util.Locale.ROOT);
        for (String d : DISTRACCIONES)
            if (host.equals(d) || host.endsWith("." + d)) return true;
        return false;
    }

    private void premiarFoco() {
        android.content.SharedPreferences p = getPreferences(MODE_PRIVATE);
        long fin = p.getLong("fin", 0);
        if (fin > 0 && System.currentTimeMillis() >= fin) {
            p.edit().putLong("fin", 0).putInt("paginas", p.getInt("paginas", 0) + 5).apply();
            avisar("¡Lo lograste! Tu bosque tiene un árbol nuevo");
        }
    }

    private void accion(Pagina v, String que) {
        android.content.SharedPreferences p = getPreferences(MODE_PRIVATE);
        if (que.startsWith("sug-")) {
            final String texto = Uri.decode(que.substring(4));
            final Pagina pagina = v;
            sugerir(texto, new Recibe() {
                public void listo(JSONArray lista) {
                    if (paginas.contains(pagina) && INICIO.equals(pagina.getUrl()))
                        pagina.llamar("cargarSugerencias", texto, lista);
                }
            });
            return;
        }
        if (que.equals("salir")) {
            salir();
            return;
        }
        if (que.startsWith("aj-")) {
            cambiarAjuste(que.substring(3));
        } else if (que.startsWith("flota-")) {
            String[] d = que.substring(6).split("-");
            try {
                Flota f = new Flota();
                f.id = Long.parseLong(d[0]);
                f.tipo = d[1];
                f.escala = Math.max(0.8f, Math.min(1.7f, Integer.parseInt(d[2]) / 100f));
                if ("esta".equals(d[3])) f.solo = v;
                f.fija = "1".equals(d[4]);
                f.x = 0.45f - flotas.size() * 0.04f;
                f.y = 0.2f + flotas.size() * 0.12f;
                if (nombreWidget(f.tipo) != null) {
                    crearFlota(f, false);
                    guardarFlotas();
                }
            } catch (RuntimeException e) {
                android.util.Log.w("nav", e);
            }
        } else if (que.equals("vidrio")) {
            verFlotas();
        } else if (que.startsWith("color-")) {
            try {
                acento = Color.parseColor("#" + que.substring(6));
                p.edit().putInt("acento", acento).apply();
                pintarPestanas();
            } catch (IllegalArgumentException e) {
                android.util.Log.w("nav", e);
            }
        } else if (que.startsWith("ext-")) {
            String clave = "x_" + que.substring(4);
            boolean si = !p.getBoolean(clave, clave.equals("x_anuncios"));
            p.edit().putBoolean(clave, si).apply();
            sinAnuncios = p.getBoolean("x_anuncios", true);
            aplicarMotor();
            for (Pagina w : paginas)
                if (w != v && w.getUrl() != null && w.getUrl().startsWith("http")) w.reload();
        } else if (que.startsWith("abrir-")) {
            abrirDescarga(Uri.decode(que.substring(6)));
        } else if (que.startsWith("quitar-")) {
            String url = Uri.decode(que.substring(7));
            try {
                JSONArray antes = new JSONArray(p.getString("historial", "[]"));
                JSONArray queda = new JSONArray();
                for (int i = 0; i < antes.length(); i++)
                    if (!antes.getJSONArray(i).getString(1).equals(url)) queda.put(antes.getJSONArray(i));
                p.edit().putString("historial", queda.toString()).apply();
            } catch (JSONException e) {
                android.util.Log.w("nav", e);
            }
        } else if (que.equals("foco")) {
            p.edit().putLong("fin", System.currentTimeMillis() + 25 * 60 * 1000).apply();
        } else if (que.equals("salir-foco")) {
            p.edit().putLong("fin", 0).apply();
        } else if (que.equals("ahorro")) {
            boolean si = !p.getBoolean("ahorro2", false);
            p.edit().putBoolean("ahorro2", si).apply();
            configurarFondo();
        } else if (que.equals("cookies")) {
            boolean si = !p.getBoolean("cookies", true);
            p.edit().putBoolean("cookies", si).apply();
            aplicarMotor();
        } else if (que.equals("borrar-cookies")) {
            p.edit().remove("perfil_foto").remove("perfil_nombre").apply();
            motorWeb.getStorageController().clearData(StorageController.ClearFlags.COOKIES);
            avisar("Cookies borradas");
        } else if (que.equals("borrar-cache")) {
            motorWeb.getStorageController().clearData(StorageController.ClearFlags.ALL_CACHES);
            avisar("Caché borrada");
        } else if (que.equals("borrar-historial")) {
            p.edit().remove("historial").apply();
            for (Pagina w : paginas) w.sesion.purgeHistory();
            avisar("Historial borrado");
        }
        enviarDatos(v);
    }

    private void anotar(String clave, String titulo, String url) {
        if (url == null || !(url.startsWith("http://") || url.startsWith("https://"))) return;
        try {
            JSONArray antes = new JSONArray(getPreferences(MODE_PRIVATE).getString(clave, "[]"));
            if (clave.equals("historial") && (antes.length() == 0 || !antes.getJSONArray(0).getString(1).equals(url))) {
                android.content.SharedPreferences p = getPreferences(MODE_PRIVATE);
                p.edit().putInt("paginas", p.getInt("paginas", 0) + 1).apply();
            }
            JSONArray lista = new JSONArray();
            lista.put(new JSONArray().put(titulo).put(url).put(System.currentTimeMillis()));
            for (int i = 0; i < antes.length() && lista.length() < 100; i++)
                if (!antes.getJSONArray(i).getString(1).equals(url)) lista.put(antes.getJSONArray(i));
            getPreferences(MODE_PRIVATE).edit().putString(clave, lista.toString()).apply();
        } catch (JSONException e) {
            android.util.Log.w("nav", e);
        }
    }

    private void enviarDatos(Pagina w) {
        if (!INICIO.equals(w.getUrl())) return;
        premiarFoco();
        JSONObject todo = new JSONObject();
        try {
            todo.put("fin", getPreferences(MODE_PRIVATE).getLong("fin", 0));
            for (String c : new String[] {"historial", "marcadores", "descargas"})
                todo.put(c, new JSONArray(getPreferences(MODE_PRIVATE).getString(c, "[]")));
            int m = motor;
            todo.put("paginas", getPreferences(MODE_PRIVATE).getInt("paginas", 0));
            todo.put("cookies", getPreferences(MODE_PRIVATE).getBoolean("cookies", true));
            todo.put("ahorro", getPreferences(MODE_PRIVATE).getBoolean("ahorro2", false));
            todo.put("consumo", String.format("%.1f MB", Math.max(0, bytes() - bytesAlAbrir) / 1048576.0));
            todo.put("x_anuncios", sinAnuncios);
            todo.put("x_oscuro", getPreferences(MODE_PRIVATE).getBoolean("x_oscuro", false));
            todo.put("x_letra", getPreferences(MODE_PRIVATE).getBoolean("x_letra", false));
            todo.put("privada", privadas.contains(w));
            todo.put("perfil_foto", getPreferences(MODE_PRIVATE).getString("perfil_foto", ""));
            todo.put("perfil_nombre", getPreferences(MODE_PRIVATE).getString("perfil_nombre", ""));
            JSONArray fuera = new JSONArray();
            for (Flota f : flotas) fuera.put(f.id);
            todo.put("flotantes", fuera);
            todo.put("t", datosTecnicos());
            todo.put("margen", margen());
            todo.put("motor", MOTORES[m]);
            todo.put("url", URLS[m]);
        } catch (JSONException e) {
            android.util.Log.w("nav", e);
        }
        w.llamar("cargarDatos", todo);
        if (!privadas.contains(w)) pedirTendencias();
    }

    private void avisar(String texto) {
        Toast.makeText(this, texto, Toast.LENGTH_SHORT).show();
    }

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onActivityResult(int codigo, int resultado, Intent datos) {
        if (codigo != 1 || archivo == null) return;
        java.util.ArrayList<Uri> elegidos = new java.util.ArrayList<Uri>();
        if (resultado == RESULT_OK && datos != null) {
            android.content.ClipData varios = datos.getClipData();
            if (varios != null)
                for (int i = 0; i < varios.getItemCount(); i++) elegidos.add(varios.getItemAt(i).getUri());
            else if (datos.getData() != null) elegidos.add(datos.getData());
        }
        if (elegidos.isEmpty()) respuestaArchivo.complete(archivo.dismiss());
        else if (archivo.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE)
            respuestaArchivo.complete(archivo.confirm(this, elegidos.toArray(new Uri[0])));
        else respuestaArchivo.complete(archivo.confirm(this, elegidos.get(0)));
        archivo = null;
    }

    @Override
    public void onBackPressed() {
        if (enPantallaCompleta != null) enPantallaCompleta.sesion.exitFullScreen();
        else if (cuadricula != null) cerrarCuadricula();
        else if (cajon.getVisibility() == View.VISIBLE) cerrarCajon();
        else if (web == null) finish();
        else if (cajaSug.getVisibility() == View.VISIBLE) {
            web.requestFocus();
            cerrarSugerencias();
        }
        else if (web.atras) web.goBack();
        else if (INICIO.equals(web.getUrl()) && web.puerto != null) web.llamar("atras");
        else salir();
    }

    @Override
    protected void onDestroy() {
        for (Flota f : flotas) f.vista.destruir();
        for (Pagina w : paginas) w.destruir();
        super.onDestroy();
    }

    // ---- Pestaña: un GeckoView con su sesión ----
    private static final class Pagina extends GeckoView {
        final GeckoSession sesion;
        final boolean privada;
        String url, titulo;
        boolean atras, adelante, cargando;
        Bitmap mini, foto;
        WebExtension.Port puerto;

        Pagina(android.content.Context c) {
            this(c, false);
        }

        Pagina(android.content.Context c, boolean privada) {
            super(c);
            this.privada = privada;
            sesion = new GeckoSession(new GeckoSessionSettings.Builder().usePrivateMode(privada).build());
        }

        String getUrl() { return url; }
        String getTitle() { return titulo; }
        void loadUrl(String u) {
            url = u;
            sesion.loadUri(u);
        }
        void reload() { sesion.reload(); }
        void goBack() { sesion.goBack(); }
        void goForward() { sesion.goForward(); }
        void destruir() {
            releaseSession();
            sesion.close();
        }

        // Llama a una función de las páginas propias (inicio y widgets)
        void llamar(String funcion, Object... argumentos) {
            if (puerto == null) return;
            try {
                JSONArray a = new JSONArray();
                for (Object x : argumentos) a.put(x);
                // Va como texto: GeckoView no convierte listas anidadas ni de tipos mezclados
                puerto.postMessage(new JSONObject().put("json",
                        new JSONObject().put("fn", funcion).put("args", a).toString()));
            } catch (JSONException e) {
                android.util.Log.w("nav", e);
            }
        }
    }

    // Si la app se cierra por un error, lo muestra al volver a abrirla
    private void vigilarCierres() {
        final android.content.SharedPreferences p = getPreferences(MODE_PRIVATE);
        final String fallo = p.getString("fallo", null);
        final Thread.UncaughtExceptionHandler sistema = Thread.getDefaultUncaughtExceptionHandler();
        if (!(sistema instanceof Vigilante)) Thread.setDefaultUncaughtExceptionHandler(new Vigilante(p, sistema));
        if (fallo == null) return;
        p.edit().remove("fallo").apply();
        new android.app.AlertDialog.Builder(this)
                .setTitle("La app se cerró por un error")
                .setMessage(fallo)
                .setPositiveButton("Copiar", (d, n) -> ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                        .setPrimaryClip(android.content.ClipData.newPlainText("error", fallo)))
                .setNegativeButton("Cerrar", null)
                .show();
    }

    private static final class Vigilante implements Thread.UncaughtExceptionHandler {
        private final android.content.SharedPreferences p;
        private final Thread.UncaughtExceptionHandler sistema;

        Vigilante(android.content.SharedPreferences p, Thread.UncaughtExceptionHandler sistema) {
            this.p = p;
            this.sistema = sistema;
        }

        @Override
        public void uncaughtException(Thread hilo, Throwable error) {
            String texto = android.util.Log.getStackTraceString(error);
            p.edit().putString("fallo", texto.length() > 3000 ? texto.substring(0, 3000) : texto).commit();
            if (sistema != null) sistema.uncaughtException(hilo, error);
        }
    }

    private static JSONArray arreglo(String texto) {
        try {
            return new JSONArray(texto);
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private static boolean interna(String u) {
        return u.startsWith("moz-extension:") || u.startsWith("about:") || u.startsWith("data:");
    }

    // ---- Extensión interna: inicio, widgets, bloqueo y scripts ----
    private void cargarExtension() {
        final WebExtensionController control = motorWeb.getWebExtensionController();
        control.ensureBuiltIn("resource://android/assets/inicio/", "inicio@distrobrowser").accept(ext -> {
            extension = ext;
            INICIO = ext.metaData.baseUrl + "inicio.html";
            WIDGET = ext.metaData.baseUrl + "widget.html";
            ext.setMessageDelegate(new WebExtension.MessageDelegate() {
                @Override
                public void onConnect(WebExtension.Port puerto) {
                    fondo = puerto;
                    configurarFondo();
                }
            }, "app");
            control.setAllowedInPrivateBrowsing(ext, true).accept(listo -> arrancar(), error -> arrancar());
        }, error -> {
            android.util.Log.e("nav", "No se cargó la extensión interna", error);
            avisar("No se pudo cargar el inicio");
            arrancar();
        });
    }

    private void arrancar() {
        prepararExtensiones();
        recuperar();
        recuperarFlotas();
        abrirEnlace(getIntent());
    }

    private void configurarFondo() {
        if (fondo == null) return;
        try {
            JSONArray dominios = new JSONArray();
            for (String d : bloqueados) dominios.put(d);
            fondo.postMessage(new JSONObject().put("ahorro", getPreferences(MODE_PRIVATE).getBoolean("ahorro2", false))
                    .put("dominios", dominios));
        } catch (JSONException e) {
            android.util.Log.w("nav", e);
        }
    }

    private void conectar(final Pagina w) {
        if (extension == null) return;
        w.sesion.getWebExtensionController().setMessageDelegate(extension, new WebExtension.MessageDelegate() {
            @Override
            public void onConnect(WebExtension.Port puerto) {
                w.puerto = puerto;
                puerto.setDelegate(new WebExtension.PortDelegate() {
                    @Override
                    public void onDisconnect(WebExtension.Port cerrado) {
                        if (w.puerto == cerrado) w.puerto = null;
                    }
                });
                if (!paginas.contains(w)) return;
                enviarDatos(w);
                if (w == web && seccionPendiente != null) {
                    w.llamar("verSeccion", seccionPendiente);
                    seccionPendiente = null;
                }
            }

            @Override
            public GeckoResult<Object> onMessage(String app, Object mensaje, WebExtension.MessageSender remitente) {
                if (mensaje instanceof JSONObject && ((JSONObject) mensaje).has("perfil")) {
                    guardarPerfil(w, (JSONObject) mensaje, remitente.url);
                    return null;
                }
                try {
                    return GeckoResult.fromValue((Object) paraPagina(w, remitente.url));
                } catch (JSONException e) {
                    return null;
                }
            }
        }, "app");
    }

    private GeckoResult<AllowOrDeny> pedirCarga(final Pagina w, GeckoSession.NavigationDelegate.LoadRequest r) {
        final String u = r.uri;
        GeckoResult<AllowOrDeny> no = GeckoResult.fromValue(AllowOrDeny.DENY);
        if (u.startsWith("app://")) {
            // Solo la pantalla de inicio propia puede pedir estas acciones
            if (w.url != null && w.url.startsWith(INICIO)) accion(w, u.substring(6));
            return no;
        }
        String esquema = Uri.parse(u).getScheme();
        if (esquema == null || interna(u) || "blob".equals(esquema)) return null;
        if (!"http".equals(esquema) && !"https".equals(esquema)) {
            if (r.hasUserGesture && !"file".equals(esquema)) otraApp(w, u);
            return no;
        }
        if (bloqueada(u)) {
            avisar("Estás en modo concentración");
            return no;
        }
        final String host = Uri.parse(u).getHost();
        final String[] app = appDe(host);
        if (!r.hasUserGesture || r.isDirectNavigation || app == null
                || (w.url != null && appDe(Uri.parse(w.url).getHost()) == app)) return null;
        new android.app.AlertDialog.Builder(this)
                .setTitle("¿Cómo quieres abrirlo?")
                .setMessage(host)
                .setPositiveButton("App de " + app[1], (d, n) -> {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(u));
                    i.setPackage(app[2]);
                    try {
                        startActivity(i);
                    } catch (android.content.ActivityNotFoundException e) {
                        avisar("No se pudo abrir la app; se abre aquí");
                        w.loadUrl(u);
                    }
                })
                .setNegativeButton("Navegador", (d, n) -> w.loadUrl(u))
                .show();
        return no;
    }

    private void revivir(Pagina w) {
        if (!paginas.contains(w)) return;
        String u = w.url == null ? INICIO : w.url;
        w.puerto = null;
        if (w != web) {
            // Se recarga cuando vuelvas a ella
            pendientes.put(w, new String[] {u, w.titulo == null ? "" : w.titulo});
            return;
        }
        w.releaseSession();
        w.sesion.open(motorWeb);
        w.setSession(w.sesion);
        w.loadUrl(u);
    }

    private void buscarEnPagina(String texto, int modo) {
        if (texto != null && texto.length() == 0) {
            web.sesion.getFinder().clear();
            cuentaBuscar.setText("");
            return;
        }
        web.sesion.getFinder().find(texto, modo).accept(res -> {
            if (res != null) cuentaBuscar.setText(res.total <= 0 ? "0" : res.current + "/" + res.total);
        });
    }

    private void pantallaCompleta(Pagina w, boolean completa) {
        enPantallaCompleta = completa ? w : null;
        int ver = completa ? View.GONE : View.VISIBLE;
        encabezado.setVisibility(ver);
        capaFlotas.setVisibility(ver);
        margenPagina(w, completa || enInicio ? 0 : encabezado.getHeight());
        getWindow().getDecorView().setSystemUiVisibility(completa
                ? View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                : View.SYSTEM_UI_FLAG_VISIBLE);
    }

    private void bajar(Pagina w, WebResponse respuesta) {
        String u = respuesta.uri;
        try {
            if (respuesta.body != null) respuesta.body.close();
        } catch (java.io.IOException e) {
            android.util.Log.w("nav", e);
        }
        if (u.startsWith("https://addons.mozilla.org/") && u.contains(".xpi")) {
            instalar(u);
            return;
        }
        if (!u.startsWith("http")) {
            avisar("Este tipo de descarga todavía no se admite");
            return;
        }
        String disposicion = null, tipo = null;
        for (java.util.Map.Entry<String, String> h : respuesta.headers.entrySet()) {
            if ("content-disposition".equalsIgnoreCase(h.getKey())) disposicion = h.getValue();
            if ("content-type".equalsIgnoreCase(h.getKey())) tipo = h.getValue();
        }
        String nombre = URLUtil.guessFileName(u, disposicion, tipo);
        DownloadManager.Request r = new DownloadManager.Request(Uri.parse(u));
        r.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, nombre);
        r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        long id = ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(r);
        if (!w.privada) {
            getPreferences(MODE_PRIVATE).edit().putLong("dl:" + u, id).apply();
            anotar("descargas", nombre, u);
        }
        avisar("Descargando " + nombre);
    }

    // ---- Avisos, listas desplegables y archivos que piden las páginas ----
    private GeckoSession.PromptDelegate dialogos() {
        return new GeckoSession.PromptDelegate() {
            @Override
            public GeckoResult<PromptResponse> onAlertPrompt(GeckoSession s, AlertPrompt p) {
                final GeckoResult<PromptResponse> r = new GeckoResult<>();
                new android.app.AlertDialog.Builder(MainActivity.this)
                        .setMessage(p.message)
                        .setPositiveButton("Aceptar", null)
                        .setOnDismissListener(d -> r.complete(p.dismiss()))
                        .show();
                return r;
            }

            @Override
            public GeckoResult<PromptResponse> onButtonPrompt(GeckoSession s, ButtonPrompt p) {
                final GeckoResult<PromptResponse> r = new GeckoResult<>();
                final boolean[] si = {false};
                new android.app.AlertDialog.Builder(MainActivity.this)
                        .setMessage(p.message)
                        .setPositiveButton("Aceptar", (d, n) -> si[0] = true)
                        .setNegativeButton("Cancelar", null)
                        .setOnDismissListener(d -> r.complete(p.confirm(
                                si[0] ? ButtonPrompt.Type.POSITIVE : ButtonPrompt.Type.NEGATIVE)))
                        .show();
                return r;
            }

            @Override
            public GeckoResult<PromptResponse> onTextPrompt(GeckoSession s, TextPrompt p) {
                final GeckoResult<PromptResponse> r = new GeckoResult<>();
                final EditText campo = new EditText(MainActivity.this);
                campo.setText(p.defaultValue);
                final String[] valor = {null};
                new android.app.AlertDialog.Builder(MainActivity.this)
                        .setMessage(p.message)
                        .setView(campo)
                        .setPositiveButton("Aceptar", (d, n) -> valor[0] = campo.getText().toString())
                        .setNegativeButton("Cancelar", null)
                        .setOnDismissListener(d -> r.complete(valor[0] == null ? p.dismiss() : p.confirm(valor[0])))
                        .show();
                return r;
            }

            @Override
            public GeckoResult<PromptResponse> onChoicePrompt(GeckoSession s, ChoicePrompt p) {
                final GeckoResult<PromptResponse> r = new GeckoResult<>();
                final ArrayList<ChoicePrompt.Choice> opciones = new ArrayList<>();
                aplanar(p.choices, opciones);
                String[] nombres = new String[opciones.size()];
                final boolean[] marcadas = new boolean[opciones.size()];
                for (int i = 0; i < nombres.length; i++) {
                    nombres[i] = opciones.get(i).label;
                    marcadas[i] = opciones.get(i).selected;
                }
                final PromptResponse[] elegida = {null};
                android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(MainActivity.this)
                        .setOnDismissListener(d -> r.complete(elegida[0] == null ? p.dismiss() : elegida[0]));
                if (p.type == ChoicePrompt.Type.MULTIPLE) {
                    b.setMultiChoiceItems(nombres, marcadas, (d, i, si) -> marcadas[i] = si);
                    b.setPositiveButton("Aceptar", (d, n) -> {
                        ArrayList<ChoicePrompt.Choice> si = new ArrayList<>();
                        for (int i = 0; i < marcadas.length; i++) if (marcadas[i]) si.add(opciones.get(i));
                        elegida[0] = p.confirm(si.toArray(new ChoicePrompt.Choice[0]));
                    });
                } else b.setItems(nombres, (d, i) -> elegida[0] = p.confirm(opciones.get(i)));
                b.show();
                return r;
            }

            @Override
            public GeckoResult<PromptResponse> onFilePrompt(GeckoSession s, FilePrompt p) {
                if (archivo != null) respuestaArchivo.complete(archivo.dismiss());
                archivo = p;
                respuestaArchivo = new GeckoResult<>();
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType(p.mimeTypes != null && p.mimeTypes.length == 1 && p.mimeTypes[0].contains("/") ? p.mimeTypes[0] : "*/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, p.type == FilePrompt.Type.MULTIPLE);
                GeckoResult<PromptResponse> r = respuestaArchivo;
                try {
                    startActivityForResult(i, 1);
                } catch (android.content.ActivityNotFoundException e) {
                    archivo = null;
                    return GeckoResult.fromValue(p.dismiss());
                }
                return r;
            }
        };
    }

    private static void aplanar(GeckoSession.PromptDelegate.ChoicePrompt.Choice[] lista,
            ArrayList<GeckoSession.PromptDelegate.ChoicePrompt.Choice> destino) {
        for (GeckoSession.PromptDelegate.ChoicePrompt.Choice c : lista) {
            if (c.items != null) aplanar(c.items, destino);
            else if (!c.separator && !c.disabled) destino.add(c);
        }
    }
}

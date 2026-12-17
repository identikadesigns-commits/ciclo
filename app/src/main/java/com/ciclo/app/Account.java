package com.ciclo.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Cuentas con Firebase Authentication (correo y contraseña) y sincronización con Firestore,
 * usando sus API REST. Cada usuaria tiene un único documento users/{uid} que solo ella puede leer
 * y escribir (reglas de Firestore). Todas las llamadas son bloqueantes: usar fuera del hilo principal.
 */
final class Account {

    private static final String AUTH = "https://identitytoolkit.googleapis.com/v1/accounts:";
    private static final String TOKEN = "https://securetoken.googleapis.com/v1/token?key=";

    static boolean configured() {
        return !BuildConfig.FB_API_KEY.startsWith("PENDIENTE");
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("cuenta", Context.MODE_PRIVATE);
    }

    static boolean signedIn(Context c) {
        return prefs(c).getString("uid", null) != null;
    }

    static String email(Context c) {
        return prefs(c).getString("email", "");
    }

    /** Eligió usar la app sin cuenta (solo en el teléfono). */
    static boolean guest(Context c) {
        return prefs(c).getBoolean("guest", false);
    }

    static void setGuest(Context c, boolean g) {
        prefs(c).edit().putBoolean("guest", g).apply();
    }

    // ------------------------------------------------------------------ autenticación

    /** Crea la cuenta y sube los datos que ya hubiera en el teléfono. Devuelve null o un mensaje de error. */
    static String signUp(Context c, String email, String password) {
        try {
            JSONObject r = post(AUTH + "signUp?key=" + BuildConfig.FB_API_KEY, body(email, password));
            saveSession(c, r);
            new Store(c).markDirty();
            sync(c);
            return null;
        } catch (ApiError e) {
            return e.getMessage();
        } catch (Exception e) {
            return "Sin conexión. Inténtalo de nuevo.";
        }
    }

    /** Inicia sesión y descarga los datos de la cuenta. Devuelve null o un mensaje de error. */
    static String signIn(Context c, String email, String password) {
        try {
            JSONObject r = post(AUTH + "signInWithPassword?key=" + BuildConfig.FB_API_KEY, body(email, password));
            saveSession(c, r);
            pullOrPush(c);
            return null;
        } catch (ApiError e) {
            return e.getMessage();
        } catch (Exception e) {
            return "Sin conexión. Inténtalo de nuevo.";
        }
    }

    static String resetPassword(String email) {
        try {
            JSONObject b = new JSONObject().put("requestType", "PASSWORD_RESET").put("email", email.trim());
            post(AUTH + "sendOobCode?key=" + BuildConfig.FB_API_KEY, b);
            return null;
        } catch (ApiError e) {
            return e.getMessage();
        } catch (Exception e) {
            return "Sin conexión. Inténtalo de nuevo.";
        }
    }

    /** Cierra sesión y borra los datos de este teléfono (siguen guardados en la cuenta). */
    static void signOut(Context c) {
        prefs(c).edit().clear().apply();
        new Store(c).clearPersonalData();
    }

    /** Borra la cuenta y todos sus datos, en la nube y en el teléfono. Pide la contraseña para confirmar. */
    static String deleteAccount(Context c, String password) {
        try {
            JSONObject r = post(AUTH + "signInWithPassword?key=" + BuildConfig.FB_API_KEY, body(email(c), password));
            saveSession(c, r);
            request("DELETE", docUrl(c), null, token(c));
            post(AUTH + "delete?key=" + BuildConfig.FB_API_KEY, new JSONObject().put("idToken", token(c)));
            signOut(c);
            return null;
        } catch (ApiError e) {
            return e.getMessage();
        } catch (Exception e) {
            return "Sin conexión. Inténtalo de nuevo.";
        }
    }

    // ------------------------------------------------------------------ sincronización

    /**
     * Si hay cambios locales sin subir, los sube. Si no, descarga la versión de la nube cuando es más nueva.
     * Devuelve true si los datos del teléfono cambiaron.
     */
    static boolean sync(Context c) {
        if (!configured() || !signedIn(c)) return false;
        Store s = new Store(c);
        try {
            if (s.dirty()) {
                push(c, s);
                return false;
            }
            JSONObject doc = request("GET", docUrl(c), null, token(c));
            if (doc == null) return false;
            long updated = doc.getJSONObject("fields").getJSONObject("updated").optLong("integerValue");
            if (updated > s.syncedAt()) {
                s.importAll(new JSONObject(doc.getJSONObject("fields").getJSONObject("data").getString("stringValue")));
                s.setSynced(updated);
                return true;
            }
        } catch (Exception ignored) {
            // Sin conexión: se reintenta en la siguiente apertura o cambio.
        }
        return false;
    }

    /** Al iniciar sesión: si la cuenta ya tiene datos, ganan los de la cuenta; si no, sube los del teléfono. */
    private static void pullOrPush(Context c) throws Exception {
        Store s = new Store(c);
        JSONObject doc = request("GET", docUrl(c), null, token(c));
        if (doc != null) {
            long updated = doc.getJSONObject("fields").getJSONObject("updated").optLong("integerValue");
            s.importAll(new JSONObject(doc.getJSONObject("fields").getJSONObject("data").getString("stringValue")));
            s.setSynced(updated);
        } else {
            push(c, s);
        }
    }

    private static void push(Context c, Store s) throws Exception {
        long now = System.currentTimeMillis();
        JSONObject fields = new JSONObject()
                .put("data", new JSONObject().put("stringValue", s.exportAll().toString()))
                .put("updated", new JSONObject().put("integerValue", String.valueOf(now)));
        request("PATCH", docUrl(c), new JSONObject().put("fields", fields), token(c));
        s.setSynced(now);
    }

    /** Sincroniza en segundo plano tras un cambio local. */
    static void syncLater(Context c) {
        if (!configured() || !signedIn(c)) return;
        Context app = c.getApplicationContext();
        new Thread(() -> sync(app), "ciclo-sync").start();
    }

    // ------------------------------------------------------------------ sesión y HTTP

    private static void saveSession(Context c, JSONObject r) {
        long ttl = Long.parseLong(r.optString("expiresIn", r.optString("expires_in", "3600")));
        prefs(c).edit()
                .putString("uid", r.optString("localId", r.optString("user_id")))
                .putString("email", r.optString("email", email(c)))
                .putString("idToken", r.optString("idToken", r.optString("id_token")))
                .putString("refreshToken", r.optString("refreshToken", r.optString("refresh_token")))
                .putLong("expiresAt", System.currentTimeMillis() + (ttl - 120) * 1000)
                .putBoolean("guest", false)
                .apply();
    }

    /** Token vigente; lo renueva si caducó. */
    private static String token(Context c) throws Exception {
        SharedPreferences p = prefs(c);
        if (System.currentTimeMillis() < p.getLong("expiresAt", 0)) return p.getString("idToken", "");
        String form = "grant_type=refresh_token&refresh_token="
                + URLEncoder.encode(p.getString("refreshToken", ""), "UTF-8");
        HttpURLConnection h = open(TOKEN + BuildConfig.FB_API_KEY, "POST");
        h.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        try (OutputStream o = h.getOutputStream()) {
            o.write(form.getBytes(StandardCharsets.UTF_8));
        }
        JSONObject r = read(h);
        saveSession(c, r);
        return r.getString("id_token");
    }

    private static String docUrl(Context c) {
        return "https://firestore.googleapis.com/v1/projects/" + BuildConfig.FB_PROJECT
                + "/databases/(default)/documents/users/" + prefs(c).getString("uid", "");
    }

    private static JSONObject body(String email, String password) throws Exception {
        return new JSONObject().put("email", email.trim()).put("password", password).put("returnSecureToken", true);
    }

    private static JSONObject post(String url, JSONObject body) throws Exception {
        return request("POST", url, body, null);
    }

    /** Devuelve null si el recurso no existe (404). */
    private static JSONObject request(String method, String url, JSONObject body, String bearer) throws Exception {
        HttpURLConnection h = open(url, method.equals("PATCH") ? "POST" : method);
        if (method.equals("PATCH")) h.setRequestProperty("X-HTTP-Method-Override", "PATCH");
        if (bearer != null) h.setRequestProperty("Authorization", "Bearer " + bearer);
        if (body != null) {
            h.setRequestProperty("Content-Type", "application/json");
            try (OutputStream o = h.getOutputStream()) {
                o.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
        if (h.getResponseCode() == 404) return null;
        return read(h);
    }

    private static HttpURLConnection open(String url, String method) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setRequestMethod(method);
        h.setConnectTimeout(10000);
        h.setReadTimeout(15000);
        h.setDoOutput(!method.equals("GET") && !method.equals("DELETE"));
        return h;
    }

    private static JSONObject read(HttpURLConnection h) throws Exception {
        int code = h.getResponseCode();
        InputStream in = code < 400 ? h.getInputStream() : h.getErrorStream();
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        if (in != null) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            in.close();
        }
        String text = b.toString("UTF-8");
        JSONObject o = text.isEmpty() ? new JSONObject() : new JSONObject(text);
        if (code >= 400) throw new ApiError(friendly(o));
        return o;
    }

    /** Traduce los códigos de error de Firebase a mensajes claros. */
    private static String friendly(JSONObject err) {
        JSONObject e = err.optJSONObject("error");
        String m = e == null ? "" : e.optString("message", e.optString("status", ""));
        if (m.startsWith("EMAIL_EXISTS")) return "Ya existe una cuenta con ese correo. Inicia sesión.";
        if (m.startsWith("INVALID_EMAIL")) return "Ese correo no parece válido.";
        if (m.startsWith("WEAK_PASSWORD")) return "La contraseña debe tener al menos 6 caracteres.";
        if (m.startsWith("INVALID_LOGIN_CREDENTIALS") || m.startsWith("INVALID_PASSWORD")
                || m.startsWith("EMAIL_NOT_FOUND")) return "Correo o contraseña incorrectos.";
        if (m.startsWith("TOO_MANY_ATTEMPTS")) return "Demasiados intentos. Espera unos minutos.";
        if (m.startsWith("USER_DISABLED")) return "Esta cuenta está desactivada.";
        if (m.startsWith("PERMISSION_DENIED")) return "No tienes permiso para estos datos. Vuelve a iniciar sesión.";
        return "Algo salió mal. Inténtalo de nuevo.";
    }

    static final class ApiError extends Exception {
        ApiError(String m) {
            super(m);
        }
    }
}

package id.indonesianbakery.pesanan;

import android.content.Context;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.*;

public class Api {
  static final String URL_BASE = "https://usfehuwxyvqvjhveeoxx.supabase.co/rest/v1/rpc/";
  static final String ANON = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InVzZmVodXd4eXZxdmpodmVlb3h4Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3ODEzNDg1MzcsImV4cCI6MjA5NjkyNDUzN30.8zEUKF1qcBUXyGu3a50k2v92UbdXKbZ2xhJnb2blobY";
  static final String PAGE = "https://indonesianbakery.github.io/internal/pesanan/";

  static String key(Context c) { return c.getSharedPreferences("ib", 0).getString("key", null); }
  static void setKey(Context c, String k) { c.getSharedPreferences("ib", 0).edit().putString("key", k).apply(); }

  static String parseKey(String s) {
    if (s == null) return null;
    Matcher m = Pattern.compile("toko=([a-fA-F0-9]{16,})").matcher(s);
    if (m.find()) return m.group(1).toLowerCase();
    s = s.trim();
    return s.matches("[a-fA-F0-9]{16,}") ? s.toLowerCase() : null;
  }

  /** returns [httpCode, body] */
  static String[] rpc(String fn, String json) throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL(URL_BASE + fn).openConnection();
    c.setConnectTimeout(8000); c.setReadTimeout(8000);
    c.setRequestMethod("POST"); c.setDoOutput(true);
    c.setRequestProperty("apikey", ANON);
    c.setRequestProperty("Authorization", "Bearer " + ANON);
    c.setRequestProperty("Content-Type", "application/json");
    try (OutputStream o = c.getOutputStream()) { o.write(json.getBytes(StandardCharsets.UTF_8)); }
    int code = c.getResponseCode();
    InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream();
    return new String[]{ String.valueOf(code), read(in) };
  }

  static String get(String url) throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    c.setConnectTimeout(8000); c.setReadTimeout(8000);
    return read(c.getInputStream());
  }

  static String read(InputStream in) throws IOException {
    if (in == null) return "";
    ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] buf = new byte[4096]; int n;
    while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
    return b.toString("UTF-8");
  }
}

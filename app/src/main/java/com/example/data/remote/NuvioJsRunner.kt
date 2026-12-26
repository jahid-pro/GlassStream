package com.example.data.remote

import android.annotation.SuppressLint
import android.content.Context
import android.util.Base64
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class NuvioJsRunner(
    private val context: Context,
    private val httpClient: OkHttpClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initMutex = Mutex()
    private val pendingProviders = ConcurrentHashMap<String, CompletableDeferred<String>>()

    @Volatile
    private var webView: WebView? = null

    @Volatile
    private var isBootstrapped = false

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun ensureInitialized(): WebView? {
        val existing = webView
        if (existing != null && isBootstrapped) return existing

        return initMutex.withLock {
            val cached = webView
            if (cached != null && isBootstrapped) return@withLock cached

            val readyDeferred = CompletableDeferred<Unit>()
            val created = withContext(Dispatchers.Main) {
                runCatching {
                    WebView(context.applicationContext).apply {
                        // Headless JS sandbox never renders pixels; software layer avoids GPU/rendernode init
                        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                        visibility = View.GONE
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        addJavascriptInterface(AndroidBridge(this), "AndroidBridge")
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!readyDeferred.isCompleted) {
                                    readyDeferred.complete(Unit)
                                }
                            }
                        }
                        loadDataWithBaseURL(
                            "https://localhost/",
                            buildBootstrapHtml(),
                            "text/html",
                            "utf-8",
                            null
                        )
                    }
                }.getOrNull()
            } ?: return@withLock null
            withTimeoutOrNull(5_000L) { readyDeferred.await() }
            webView = created
            isBootstrapped = true
            created
        }
    }

    suspend fun executeProvider(
        providerId: String,
        scriptSource: String,
        tmdbId: Int,
        mediaType: String,
        season: Int?,
        episode: Int?,
        timeoutMs: Long = 16_000L
    ): String {
        val wv = ensureInitialized() ?: return JSONObject().apply {
            put("ok", false)
            put("error", "JS runtime unavailable")
            put("streams", JSONArray())
        }.toString()
        val callId = "${providerId}_${UUID.randomUUID().toString().replace("-", "")}"
        val deferred = CompletableDeferred<String>()
        pendingProviders[callId] = deferred

        val isTv = mediaType.equals("tv", ignoreCase = true)
        val payload = JSONObject().apply {
            put("callId", callId)
            put("providerId", providerId)
            put("code", scriptSource)
            put("tmdbId", tmdbId.toString())
            put("mediaType", mediaType)
            if (season != null) {
                put("season", season)
            } else if (isTv) {
                put("season", JSONObject.NULL)
            } else {
                put("season", JSONObject.NULL)
            }
            if (episode != null) {
                put("episode", episode)
            } else if (isTv) {
                put("episode", JSONObject.NULL)
            } else {
                put("episode", JSONObject.NULL)
            }
        }.toString()

        val encodedPayload = Base64.encodeToString(payload.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

        withContext(Dispatchers.Main) {
            wv.evaluateJavascript("window.__runNuvioProviderFromB64('$encodedPayload');", null)
        }

        val result = withTimeoutOrNull(timeoutMs) { deferred.await() }
        pendingProviders.remove(callId)
        return result ?: JSONObject().apply {
            put("ok", false)
            put("error", "Timed out after ${timeoutMs}ms")
            put("streams", JSONArray())
        }.toString()
    }

    private inner class AndroidBridge(private val targetWebView: WebView) {
        @JavascriptInterface
        fun httpRequest(reqId: String, url: String, method: String, headersJson: String, body: String?) {
            scope.launch {
                val responseJson = runCatching {
                    val reqBuilder = Request.Builder().url(url)
                    var contentType = "application/json"
                    if (headersJson.isNotBlank()) {
                        val hObj = JSONObject(headersJson)
                        val keys = hObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val v = hObj.optString(k)
                            if (v.isNotBlank()) {
                                if (k.equals("content-type", ignoreCase = true)) contentType = v
                                reqBuilder.header(k, v)
                            }
                        }
                    }
                    val upperMethod = method.uppercase().ifBlank { "GET" }
                    if (upperMethod == "GET" || upperMethod == "HEAD") {
                        reqBuilder.method(upperMethod, null)
                    } else {
                        val reqBody = (body ?: "").toRequestBody(contentType.toMediaTypeOrNull())
                        reqBuilder.method(upperMethod, reqBody)
                    }

                    httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                        val bytes = resp.body?.bytes() ?: ByteArray(0)
                        val text = String(bytes, Charsets.UTF_8)
                        val respHeaders = JSONObject()
                        for (name in resp.headers.names()) {
                            respHeaders.put(name.lowercase(), resp.headers(name).joinToString(", "))
                        }
                        JSONObject().apply {
                            put("ok", resp.isSuccessful)
                            put("status", resp.code)
                            put("statusText", resp.message)
                            put("url", resp.request.url.toString())
                            put("headers", respHeaders)
                            put("bodyB64", Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
                        }.toString()
                    }
                }.getOrElse { err ->
                    JSONObject().apply {
                        put("ok", false)
                        put("status", 0)
                        put("statusText", err.message ?: "Network error")
                        put("error", err.message ?: "Network error")
                        put("url", url)
                        put("headers", JSONObject())
                        put("bodyB64", "")
                    }.toString()
                }

                val respB64 = Base64.encodeToString(responseJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                withContext(Dispatchers.Main) {
                    targetWebView.evaluateJavascript("window.__androidHttpResolve('$reqId', '$respB64');", null)
                }
            }
        }

        @JavascriptInterface
        fun onProviderDone(callId: String, resultJson: String) {
            pendingProviders.remove(callId)?.complete(resultJson)
        }

        @JavascriptInterface
        fun aesCbcDecryptBase64(cipherB64: String, keyB64: String, ivB64: String): String {
            return runCatching {
                val cipherBytes = Base64.decode(cipherB64, Base64.DEFAULT)
                val keyBytes = Base64.decode(keyB64, Base64.DEFAULT)
                val ivBytes = if (ivB64.isNotBlank()) {
                    Base64.decode(ivB64, Base64.DEFAULT)
                } else {
                    ByteArray(16)
                }
                val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    SecretKeySpec(keyBytes, "AES"),
                    IvParameterSpec(ivBytes.copyOf(16))
                )
                String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            }.getOrDefault("")
        }

        @JavascriptInterface
        fun md5Hex(input: String): String = digestHex("MD5", input)

        @JavascriptInterface
        fun sha256Hex(input: String): String = digestHex("SHA-256", input)

        private fun digestHex(alg: String, input: String): String = runCatching {
            val md = MessageDigest.getInstance(alg)
            md.digest(input.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        }.getOrDefault("")
    }

    private fun buildBootstrapHtml(): String = """
        <!DOCTYPE html>
        <html>
        <head><meta charset="utf-8"></head>
        <body>
        <script>
        (function() {
          const __httpPending = new Map();
          let __reqSeq = 1;

          function b64ToUtf8(b64) {
            if (!b64) return "";
            try {
              const bin = atob(b64);
              const bytes = new Uint8Array(bin.length);
              for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
              return new TextDecoder("utf-8").decode(bytes);
            } catch (e) {
              try { return decodeURIComponent(escape(atob(b64))); } catch (_) { return ""; }
            }
          }

          function utf8ToB64(str) {
            try {
              const bytes = new TextEncoder().encode(String(str || ""));
              let bin = "";
              for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
              return btoa(bin);
            } catch (e) {
              return btoa(unescape(encodeURIComponent(String(str || ""))));
            }
          }

          window.__androidHttpResolve = function(reqId, respB64) {
            const cb = __httpPending.get(reqId);
            if (!cb) return;
            __httpPending.delete(reqId);
            try {
              const parsed = JSON.parse(b64ToUtf8(respB64));
              cb.resolve(parsed);
            } catch (e) {
              cb.reject(e);
            }
          };

          window.fetch = function(input, init = {}) {
            const url = typeof input === "string" ? input : (input && input.url ? input.url : String(input));
            const method = (init && init.method) || "GET";
            const headersObj = {};
            if (init && init.headers) {
              if (typeof init.headers.forEach === "function") {
                init.headers.forEach((v, k) => { headersObj[k] = String(v); });
              } else if (Array.isArray(init.headers)) {
                init.headers.forEach(([k, v]) => { headersObj[k] = String(v); });
              } else {
                Object.keys(init.headers).forEach(k => { headersObj[k] = String(init.headers[k]); });
              }
            }
            const body = init && init.body != null ? (typeof init.body === "string" ? init.body : String(init.body)) : null;

            return new Promise((resolve, reject) => {
              if (init && init.signal && init.signal.aborted) {
                reject(new Error("Aborted"));
                return;
              }
              const reqId = "req_" + (__reqSeq++);
              let settled = false;
              const onAbort = () => {
                if (!settled) {
                  settled = true;
                  __httpPending.delete(reqId);
                  reject(new Error("Aborted"));
                }
              };
              if (init && init.signal && typeof init.signal.addEventListener === "function") {
                init.signal.addEventListener("abort", onAbort, { once: true });
              }
              __httpPending.set(reqId, {
                resolve: (raw) => {
                  if (settled) return;
                  settled = true;
                  if (raw.error && raw.status === 0) {
                    reject(new Error(raw.error));
                    return;
                  }
                  const textBody = b64ToUtf8(raw.bodyB64 || "");
                  const headersMap = raw.headers || {};
                  const response = {
                    ok: !!raw.ok,
                    status: raw.status || 0,
                    statusText: raw.statusText || "",
                    url: raw.url || url,
                    headers: {
                      get: (name) => headersMap[String(name || "").toLowerCase()] || null,
                      has: (name) => Object.prototype.hasOwnProperty.call(headersMap, String(name || "").toLowerCase()),
                      entries: () => Object.entries(headersMap)
                    },
                    text: async () => textBody,
                    json: async () => JSON.parse(textBody),
                    arrayBuffer: async () => new TextEncoder().encode(textBody).buffer
                  };
                  resolve(response);
                },
                reject: (err) => {
                  if (settled) return;
                  settled = true;
                  reject(err);
                }
              });
              AndroidBridge.httpRequest(reqId, url, method, JSON.stringify(headersObj), body);
            });
          };

          // Buffer polyfill
          const BufferPolyfill = {
            from: (data, encoding) => {
              const str = String(data || "");
              return {
                toString: (outEnc = "utf8") => {
                  const enc = String(encoding || "utf8").toLowerCase();
                  const target = String(outEnc || "utf8").toLowerCase();
                  let utf8Str = str;
                  if (enc === "base64") utf8Str = b64ToUtf8(str);
                  if (target === "base64") return utf8ToB64(utf8Str);
                  return utf8Str;
                }
              };
            },
            isBuffer: () => false
          };
          window.Buffer = BufferPolyfill;

          // Cheerio DOMParser shim
          function makeCheerioDoc(html) {
            const parser = new DOMParser();
            const doc = parser.parseFromString(String(html || ""), "text/html");

            function wrap(nodes) {
              const arr = Array.isArray(nodes) ? nodes.filter(Boolean) : (nodes ? [nodes] : []);
              const obj = {
                length: arr.length,
                0: arr[0],
                toArray: () => arr,
                get: (idx) => (idx == null ? arr : arr[idx]),
                first: () => wrap(arr.length ? [arr[0]] : []),
                last: () => wrap(arr.length ? [arr[arr.length - 1]] : []),
                eq: (idx) => wrap(arr[idx] ? [arr[idx]] : []),
                find: (sel) => {
                  const found = [];
                  for (const el of arr) {
                    if (el && el.querySelectorAll) {
                      try { found.push(...el.querySelectorAll(sel)); } catch (_) {}
                    }
                  }
                  return wrap(found);
                },
                children: (sel) => {
                  const found = [];
                  for (const el of arr) {
                    if (el && el.children) {
                      for (const c of el.children) {
                        if (!sel || (c.matches && c.matches(sel))) found.push(c);
                      }
                    }
                  }
                  return wrap(found);
                },
                parent: () => wrap(arr.map(el => el && el.parentElement).filter(Boolean)),
                closest: (sel) => wrap(arr.map(el => el && el.closest ? el.closest(sel) : null).filter(Boolean)),
                next: () => wrap(arr.map(el => el && el.nextElementSibling).filter(Boolean)),
                prev: () => wrap(arr.map(el => el && el.previousElementSibling).filter(Boolean)),
                filter: (fnOrSel) => {
                  if (typeof fnOrSel === "string") {
                    return wrap(arr.filter(el => el && el.matches && el.matches(fnOrSel)));
                  }
                  return wrap(arr.filter((el, idx) => fnOrSel.call(el, idx, el)));
                },
                attr: (name) => (arr[0] && arr[0].getAttribute ? (arr[0].getAttribute(name) ?? undefined) : undefined),
                prop: (name) => (arr[0] ? arr[0][name] : undefined),
                data: (name) => (arr[0] && arr[0].getAttribute ? arr[0].getAttribute("data-" + name) : undefined),
                hasClass: (cls) => !!(arr[0] && arr[0].classList && arr[0].classList.contains(cls)),
                text: () => arr.map(el => el ? (el.textContent || "") : "").join(""),
                html: () => (arr[0] ? arr[0].innerHTML : ""),
                each: (fn) => {
                  arr.forEach((el, idx) => fn.call(el, idx, el));
                  return obj;
                },
                map: (fn) => {
                  const mapped = arr.map((el, idx) => fn.call(el, idx, el));
                  return { get: () => mapped, toArray: () => mapped };
                }
              };
              for (let i = 0; i < arr.length; i++) obj[i] = arr[i];
              return obj;
            }

            const dollar = function(sel, ctx) {
              if (!sel) return wrap([]);
              if (typeof sel === "string") {
                const trimmed = sel.trim();
                if (trimmed.startsWith("<")) {
                  const tmp = parser.parseFromString(trimmed, "text/html");
                  return wrap(Array.from(tmp.body.children));
                }
                const root = ctx && ctx.toArray ? (ctx.toArray()[0] || doc) : (ctx || doc);
                try { return wrap(Array.from(root.querySelectorAll(trimmed))); } catch (_) { return wrap([]); }
              }
              if (sel && sel.toArray) return sel;
              if (Array.isArray(sel)) return wrap(sel);
              return wrap([sel]);
            };
            dollar.html = () => doc.documentElement ? doc.documentElement.outerHTML : "";
            dollar.text = () => doc.body ? (doc.body.textContent || "") : "";
            return dollar;
          }

          const cheerioShim = {
            load: (html) => makeCheerioDoc(html)
          };
          cheerioShim.default = cheerioShim;

          // Axios shim over fetch
          async function axiosRequest(configOrUrl, maybeConfig) {
            let cfg = typeof configOrUrl === "string"
              ? Object.assign({ url: configOrUrl }, maybeConfig || {})
              : Object.assign({}, configOrUrl || {});
            let url = cfg.url || "";
            if (cfg.baseURL && !/^https?:/i.test(url)) {
              url = cfg.baseURL.replace(/\/+$/, "") + "/" + url.replace(/^\/+/, "");
            }
            if (cfg.params && typeof cfg.params === "object") {
              const u = new URL(url);
              Object.entries(cfg.params).forEach(([k, v]) => {
                if (v != null) u.searchParams.set(k, String(v));
              });
              url = u.toString();
            }
            const method = (cfg.method || "GET").toUpperCase();
            const headers = Object.assign({}, cfg.headers || {});
            let body = null;
            if (cfg.data != null) {
              if (typeof cfg.data === "string") body = cfg.data;
              else {
                body = JSON.stringify(cfg.data);
                if (!headers["Content-Type"] && !headers["content-type"]) headers["Content-Type"] = "application/json";
              }
            }
            const resp = await window.fetch(url, { method, headers, body });
            const txt = await resp.text();
            let data = txt;
            if (cfg.responseType !== "text") {
              try { data = JSON.parse(txt); } catch (_) {}
            }
            return { data, status: resp.status, statusText: resp.statusText, headers: {} };
          }
          const axiosShim = function(cfg, c2) { return axiosRequest(cfg, c2); };
          axiosShim.get = (url, cfg = {}) => axiosRequest(Object.assign({}, cfg, { url, method: "GET" }));
          axiosShim.post = (url, data, cfg = {}) => axiosRequest(Object.assign({}, cfg, { url, data, method: "POST" }));
          axiosShim.head = (url, cfg = {}) => axiosRequest(Object.assign({}, cfg, { url, method: "HEAD" }));
          axiosShim.request = (cfg) => axiosRequest(cfg);
          axiosShim.create = (defaults = {}) => {
            const inst = (cfg) => axiosRequest(Object.assign({}, defaults, cfg));
            inst.get = (url, cfg = {}) => axiosRequest(Object.assign({}, defaults, cfg, { url, method: "GET" }));
            inst.post = (url, data, cfg = {}) => axiosRequest(Object.assign({}, defaults, cfg, { url, data, method: "POST" }));
            return inst;
          };
          axiosShim.default = axiosShim;
          window.axios = axiosShim;

          // CryptoJS shim backed by Android JCA with real WordArray words/sigBytes
          function bytesToWords(bytes) {
            const words = [];
            for (let i = 0; i < bytes.length; i++) {
              words[i >>> 2] |= (bytes[i] & 0xff) << (24 - (i % 4) * 8);
            }
            return words;
          }
          function wordsToBytes(words, sigBytes) {
            const len = sigBytes != null ? sigBytes : words.length * 4;
            const out = new Uint8Array(len);
            for (let i = 0; i < len; i++) {
              out[i] = (words[i >>> 2] >>> (24 - (i % 4) * 8)) & 0xff;
            }
            return out;
          }
          function bytesToB64(bytes) {
            let bin = "";
            for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
            return btoa(bin);
          }
          function b64ToBytes(b64) {
            const bin = atob(String(b64 || ""));
            const out = new Uint8Array(bin.length);
            for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
            return out;
          }
          function makeWordArrayFromBytes(bytes, sigBytes) {
            const len = sigBytes != null ? sigBytes : bytes.length;
            const sliced = bytes.slice(0, len);
            const words = bytesToWords(sliced);
            const wa = {
              words,
              sigBytes: sliced.length,
              concat: (other) => {
                const b2 = wordsToBytes(other.words || [], other.sigBytes);
                const merged = new Uint8Array(sliced.length + b2.length);
                merged.set(sliced, 0);
                merged.set(b2, sliced.length);
                return makeWordArrayFromBytes(merged, merged.length);
              },
              toString: (enc) => {
                if (enc === CryptoJSShim.enc.Base64) return bytesToB64(sliced);
                return new TextDecoder("utf-8").decode(sliced);
              }
            };
            return wa;
          }
          const CryptoJSShim = {
            enc: {
              Base64: {
                parse: (b64) => makeWordArrayFromBytes(b64ToBytes(b64)),
                stringify: (wa) => bytesToB64(wordsToBytes((wa && wa.words) || [], wa && wa.sigBytes))
              },
              Utf8: {
                parse: (s) => makeWordArrayFromBytes(new TextEncoder().encode(String(s || ""))),
                stringify: (wa) => new TextDecoder("utf-8").decode(wordsToBytes((wa && wa.words) || [], wa && wa.sigBytes))
              }
            },
            lib: {
              WordArray: {
                create: (words = [], sigBytes) => {
                  const arr = Array.isArray(words) ? words : [];
                  const bytes = wordsToBytes(arr, sigBytes != null ? sigBytes : arr.length * 4);
                  return makeWordArrayFromBytes(bytes, sigBytes != null ? sigBytes : bytes.length);
                }
              }
            },
            mode: { CBC: "CBC" },
            pad: { Pkcs7: "Pkcs7" },
            AES: {
              decrypt: (cipher, key, options = {}) => {
                const cB64 = typeof cipher === "string"
                  ? cipher
                  : bytesToB64(wordsToBytes((cipher && cipher.words) || [], cipher && cipher.sigBytes));
                const kB64 = typeof key === "string"
                  ? utf8ToB64(key)
                  : bytesToB64(wordsToBytes((key && key.words) || [], key && key.sigBytes));
                const ivB64 = (options && options.iv)
                  ? bytesToB64(wordsToBytes(options.iv.words || [], options.iv.sigBytes))
                  : "";
                const plain = AndroidBridge.aesCbcDecryptBase64(cB64, kB64, ivB64);
                return makeWordArrayFromBytes(new TextEncoder().encode(plain));
              }
            },
            MD5: (s) => ({ toString: () => AndroidBridge.md5Hex(String(s || "")) }),
            SHA256: (s) => ({ toString: () => AndroidBridge.sha256Hex(String(s || "")) })
          };
          window.CryptoJS = CryptoJSShim;
          window.global = window;

          window.require = function(name) {
            const n = String(name || "");
            if (n.includes("cheerio")) return cheerioShim;
            if (n === "axios") return axiosShim;
            if (n.includes("crypto-js")) return CryptoJSShim;
            if (n === "crypto") return { createHash: (alg) => ({ update: (s) => ({ digest: () => alg === "md5" ? AndroidBridge.md5Hex(s) : AndroidBridge.sha256Hex(s) }) }) };
            return {};
          };

          window.__runNuvioProviderFromB64 = async function(payloadB64) {
            let callId = "";
            try {
              const payload = JSON.parse(b64ToUtf8(payloadB64));
              callId = payload.callId;
              const mod = { exports: {} };
              const runner = new Function(
                "module", "exports", "require", "axios", "CryptoJS", "Buffer", "fetch", "global",
                payload.code + "\n;return (module.exports && module.exports.getStreams) || (typeof getStreams === 'function' ? getStreams : null);"
              );
              const fn = runner(mod, mod.exports, window.require, axiosShim, CryptoJSShim, BufferPolyfill, window.fetch, window);
              if (typeof fn !== "function") {
                AndroidBridge.onProviderDone(callId, JSON.stringify({ ok: false, error: "getStreams not exported", streams: [] }));
                return;
              }
              const streams = await fn(payload.tmdbId, payload.mediaType, payload.season, payload.episode);
              AndroidBridge.onProviderDone(callId, JSON.stringify({
                ok: true,
                streams: Array.isArray(streams) ? streams : []
              }));
            } catch (err) {
              if (callId) {
                AndroidBridge.onProviderDone(callId, JSON.stringify({
                  ok: false,
                  error: (err && err.message) ? err.message : String(err),
                  streams: []
                }));
              }
            }
          };
        })();
        </script>
        </body>
        </html>
    """.trimIndent()
}

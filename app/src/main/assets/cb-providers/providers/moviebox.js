/* MovieBox Nuvio Provider - Upgraded Quality/Language Tracking & ExoPlayer Direct Playback */
(function() {
  "use strict";

  const PROVIDER_ID = "moviebox";
  const PROVIDER_NAME = "MovieBox";
  const API_BASE = "https://api3.aoneroom.com";
  const PLAYER_BASE = "https://moviebox.ph";
  const PLAYER_USER_AGENT = "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Mobile Safari/537.36";
  const HOST_POOL = [
    "https://api6.aoneroom.com",
    "https://api5.aoneroom.com",
    "https://api4.aoneroom.com",
    "https://api4sg.aoneroom.com",
    "https://api3.aoneroom.com"
  ];
  const KEY_B64_DEFAULT = "NzZpUmwwN3MweFNOOWpxbUVXQXQ3OUVCSlp1bElRSXNWNjRGWnIyTw==";
  const KEY_B64_ALT = "WHFuMm5uTzQxL0w5Mm8xaXVYaFNMSFRiWHZZNFo1Wlo2Mm04bVNMQQ==";
  const TMDB_API_KEY = "1865f43a0549ca50d341dd9ab8b29f49";
  const TMDB_BASE_URL = "https://api.tmdb.org/3";
  const BRAND_MODELS = {
    Samsung: ["SM-S918B", "SM-A528B", "SM-M336B"],
    Xiaomi: ["2201117TI", "M2012K11AI", "Redmi Note 11"],
    OnePlus: ["LE2111", "CPH2449", "IN2023"],
    Google: ["Pixel 6", "Pixel 7", "Pixel 8"],
    Realme: ["RMX3085", "RMX3360", "RMX3551"]
  };
  const TOKEN_URL = "https://apig.inmoviebox.com/wefeed-mobile-bff/tab/ranking-list?tabId=0&categoryType=4516404531735022304&page=1&perPage=1";
  const PACKAGE_INFO = {
    package_name: "com.community.mbox.in",
    version_name: "4.0.03.0920.03",
    version_code: 50020130
  };

  // --- Shared Quality, Language, Matching & ExoPlayer Helpers ---
  const QUALITY_RANK = { "4K": 2160, "1440p": 1440, "1080p": 1080, "720p": 720, "480p": 480, "360p": 360, "240p": 240, "CAM": 100, "Auto": 1 };
  const LANG_RULES = [
    { name: "Hindi", re: /\b(?:hindi|hin)\b/i },
    { name: "English", re: /\b(?:english|eng)\b/i },
    { name: "Tamil", re: /\b(?:tamil|tam)\b/i },
    { name: "Telugu", re: /\b(?:telugu|tel)\b/i },
    { name: "Malayalam", re: /\b(?:malayalam|mal)\b/i },
    { name: "Kannada", re: /\b(?:kannada|kan)\b/i },
    { name: "Bengali", re: /\b(?:bengali|bangla|beng|ben)\b/i },
    { name: "Marathi", re: /\b(?:marathi|mar)\b/i },
    { name: "Punjabi", re: /\b(?:punjabi|pun)\b/i },
    { name: "Gujarati", re: /\b(?:gujarati|guj)\b/i },
    { name: "Urdu", re: /\b(?:urdu|urd)\b/i },
    { name: "Japanese", re: /\b(?:japanese|japan|jpn|jap)\b/i },
    { name: "Korean", re: /\b(?:korean|kor)\b/i },
    { name: "Chinese", re: /\b(?:chinese|mandarin|cantonese|chi|zho)\b/i },
    { name: "Spanish", re: /\b(?:spanish|espanol|castellano|latino|spa|esp)\b/i },
    { name: "French", re: /\b(?:french|francais|fra|fre|vff|vfq|vf|vostfr)\b/i },
    { name: "German", re: /\b(?:german|deutsch|deu|ger)\b/i },
    { name: "Italian", re: /\b(?:italian|italiano|ita)\b/i },
    { name: "Portuguese", re: /\b(?:portuguese|portugues|por|ptbr)\b/i },
    { name: "Russian", re: /\b(?:russian|rus)\b/i },
    { name: "Arabic", re: /\b(?:arabic|ara)\b/i },
    { name: "Turkish", re: /\b(?:turkish|tur)\b/i },
    { name: "Indonesian", re: /\b(?:indonesian|indo|ind)\b/i },
    { name: "Vietnamese", re: /\b(?:vietnamese|vie)\b/i },
    { name: "Thai", re: /\b(?:thai|tha)\b/i }
  ];
  const ISO_LANG_MAP = {
    ar: "Arabic", bn: "Bengali", de: "German", en: "English", es: "Spanish",
    fr: "French", gu: "Gujarati", hi: "Hindi", id: "Indonesian", it: "Italian",
    ja: "Japanese", kn: "Kannada", ko: "Korean", ml: "Malayalam", mr: "Marathi",
    pa: "Punjabi", pt: "Portuguese", ru: "Russian", ta: "Tamil", te: "Telugu",
    th: "Thai", tr: "Turkish", ur: "Urdu", vi: "Vietnamese", zh: "Chinese"
  };

  function detectQualityInfo(explicitQuality) {
    const rest = Array.prototype.slice.call(arguments, 1).filter(Boolean).join(" ");
    const combined = [explicitQuality || "", rest].filter(Boolean).join(" ");
    function pickRes(text) {
      if (!text) return "";
      if (/\b(?:2160p?|4k|uhd)\b/i.test(text) || /(?:^|[^\d])2160(?:[^\d]|$)/.test(text)) return "4K";
      if (/\b(?:1440p?|2k|qhd)\b/i.test(text) || /(?:^|[^\d])1440(?:[^\d]|$)/.test(text)) return "1440p";
      if (/\b(?:1080p?|fhd)\b/i.test(text) || /(?:^|[^\d])1080(?:[^\d]|$)/.test(text)) return "1080p";
      if (/\b(?:720p?|hd)\b/i.test(text) || /(?:^|[^\d])720(?:[^\d]|$)/.test(text)) return "720p";
      if (/\b(?:480p?|sd)\b/i.test(text) || /(?:^|[^\d])480(?:[^\d]|$)/.test(text)) return "480p";
      if (/\b360p?\b/i.test(text) || /(?:^|[^\d])360(?:[^\d]|$)/.test(text)) return "360p";
      if (/\b240p?\b/i.test(text) || /(?:^|[^\d])240(?:[^\d]|$)/.test(text)) return "240p";
      if (/\b(?:hdcam|camrip|cam|hdtc|hdts|telesync|telecine|dvdscr|scr|ts|tc)\b/i.test(text)) return "CAM";
      return "";
    }
    const quality = pickRes(String(explicitQuality || "")) || pickRes(rest) || "Auto";
    let hdr = "";
    if (/\b(?:dolby[\s._-]*vision|dovi|dv)\b/i.test(combined)) hdr = "DV";
    else if (/\bhdr10\+/i.test(combined)) hdr = "HDR10+";
    else if (/\bhdr10?\b/i.test(combined)) hdr = "HDR";
    return { quality, hdr, rank: QUALITY_RANK[quality] || 1 };
  }

  function detectLanguagesInfo() {
    const args = Array.prototype.slice.call(arguments).filter(Boolean).map(String);
    const fullText = args.join(" ");
    const found = [];
    for (const part of args) {
      const trimmed = part.trim();
      const iso = ISO_LANG_MAP[trimmed.toLowerCase()];
      if (iso && !found.includes(iso)) found.push(iso);
    }
    for (const rule of LANG_RULES) {
      if (rule.re.test(fullText) && !found.includes(rule.name)) found.push(rule.name);
    }
    const isMulti = /\bmulti[\s._-]*(?:audio|lang|language)?\b/i.test(fullText);
    const isDual = /\bdual[\s._-]*audio\b/i.test(fullText);
    const isDubbed = /\b(?:dubbed|dub)\b/i.test(fullText);
    let label = "";
    let list = found.slice();
    if (isMulti && found.length <= 1) {
      label = "Multi Audio";
      if (list.length === 0) list = ["Multi Audio"];
    } else if (found.length >= 3) {
      label = "Multi Audio";
    } else if (found.length === 2) {
      label = found[0] + " + " + found[1];
    } else if (found.length === 1) {
      label = isDubbed && !/dub/i.test(found[0]) ? found[0] + " Dubbed" : found[0];
    } else if (isDual) {
      label = "Dual Audio";
      list = ["Dual Audio"];
    } else {
      label = "Original Audio";
      list = ["Original Audio"];
    }
    return { label, list };
  }

  function formatCleanTitle(quality, hdr, languageLabel) {
    const qPart = hdr ? (quality + " " + hdr) : quality;
    return qPart + " | " + (languageLabel || "Original Audio");
  }

  function detectStreamType(url, declaredFormat) {
    const u = String(url || "").toLowerCase();
    const f = String(declaredFormat || "").toLowerCase();
    if (u.includes(".mpd") || f === "dash" || f === "mpd") return "dash";
    if (u.includes(".m3u8") || f === "hls" || f === "m3u8") return "m3u8";
    if (u.includes(".mkv") || f === "mkv") return "mkv";
    if (u.includes(".mp4") || f === "mp4") return "mp4";
    return "mp4";
  }

  function isDirectPlayableUrl(url) {
    if (!url || typeof url !== "string") return false;
    const u = url.trim();
    if (!/^https?:\/\//i.test(u)) return false;
    const lower = u.toLowerCase();
    if (/\.(?:zip|rar|7z|tar|gz|iso|torrent)(?:$|\?|#)/i.test(lower)) return false;
    if (/^(?:magnet:|tg:)/i.test(lower)) return false;
    if (
      lower.includes("t.me/") ||
      lower.includes("telegram.me/") ||
      lower.includes("/slowdown") ||
      lower.includes("captcha") ||
      lower.includes("spammy") ||
      lower.includes("youtube.com/") ||
      lower.includes("youtu.be/") ||
      lower.includes("b164fbfb4347792950bdfbfb563d39d9") ||
      lower.includes("gamerxyt.com") ||
      lower.includes("/embed/") ||
      lower.includes("/iframe/")
    ) return false;
    return true;
  }

  function normalizeTitleTokens(str) {
    return String(str || "")
      .toLowerCase()
      .replace(/\[[^\]]*\]/g, " ")
      .replace(/\([^)]*\)/g, " ")
      .replace(/['\u2019]/g, "")
      .replace(/[^a-z0-9]+/g, " ")
      .trim()
      .split(/\s+/)
      .filter(Boolean);
  }

  function stripLeadingArticles(tokens) {
    if (tokens.length > 1 && (tokens[0] === "the" || tokens[0] === "a" || tokens[0] === "an")) {
      return tokens.slice(1);
    }
    return tokens;
  }

  function matchMovieBoxTitle(candidateTitle, expectedTitle, candidateYear, expectedYear, mediaType) {
    const cTokens = normalizeTitleTokens(candidateTitle);
    const eTokens = normalizeTitleTokens(expectedTitle);
    if (!cTokens.length || !eTokens.length) return 0;
    const cClean = cTokens.join(" ");
    const eClean = eTokens.join(" ");
    const cNoArt = stripLeadingArticles(cTokens).join(" ");
    const eNoArt = stripLeadingArticles(eTokens).join(" ");
    let score = 0;
    if (cClean === eClean) score = 100;
    else if (cNoArt === eNoArt) score = 95;
    else {
      // Allow strict word match only when extra tokens are purely known edition tags
      const extraMeta = new Set(["dub", "dubbed", "hindi", "english", "tamil", "telugu", "malayalam", "kannada", "bengali", "dual", "multi", "audio", "hd", "4k", "uhd", "season", "movie"]);
      const cFiltered = cTokens.filter((w) => !extraMeta.has(w)).join(" ");
      const eFiltered = eTokens.filter((w) => !extraMeta.has(w)).join(" ");
      if (cFiltered && eFiltered && (cFiltered === eFiltered || stripLeadingArticles(cFiltered.split(" ")).join(" ") === eNoArt)) {
        score = 88;
      } else {
        return 0;
      }
    }
    const ey = parseInt(String(expectedYear || "").slice(0, 4), 10);
    const cy = parseInt(String(candidateYear || "").slice(0, 4), 10);
    if (!isNaN(ey) && ey > 1900 && !isNaN(cy) && cy > 1900) {
      if (cy === ey) score += 35;
      else if (mediaType === "tv" && cy >= ey && cy <= ey + 12) score += 20;
      else if (Math.abs(cy - ey) <= 1) score += 25;
      else score -= 45;
    }
    return score;
  }

  function extractTechTags(rawText, filename) {
    const text = [rawText || "", filename || ""].join(" ");
    const tags = [];
    if (/\b(?:hevc|x265|h\.?265)\b/i.test(text)) tags.push("HEVC");
    else if (/\b(?:x264|h\.?264|avc)\b/i.test(text)) tags.push("x264");
    if (/\b(?:dolby[\s._-]*atmos|atmos)\b/i.test(text)) tags.push("Atmos");
    else if (/\b(?:ddp|dd\+|eac3)\b/i.test(text)) tags.push("DDP5.1");
    else if (/\b(?:ac3|dd5\.1)\b/i.test(text)) tags.push("DD5.1");
    else if (/\baac\b/i.test(text)) tags.push("AAC");
    return tags;
  }

  function normalizeSize(sizeVal, text) {
    if (typeof sizeVal === "number" && sizeVal > 0) {
      if (sizeVal >= 1024 ** 3) return (sizeVal / (1024 ** 3)).toFixed(2) + " GB";
      if (sizeVal >= 1024 ** 2) return (sizeVal / (1024 ** 2)).toFixed(0) + " MB";
      return (sizeVal / 1024).toFixed(0) + " KB";
    }
    const raw = String(sizeVal || "").trim();
    if (raw && !/unknown|direct|variable/i.test(raw)) {
      return raw.replace(/([0-9.]+)\s*([GMKT]B)/i, "$1 $2").toUpperCase();
    }
    const m = String(text || "").match(/\b([0-9]+(?:\.[0-9]+)?)\s*([GM]B)\b/i);
    return m ? (m[1] + " " + m[2].toUpperCase()) : "";
  }

  function buildStreamObject(opts) {
    const qualityInfo = detectQualityInfo(opts.quality, opts.rawText, opts.filename, opts.server, opts.url);
    const langInfo = detectLanguagesInfo(opts.languageHint || "", opts.rawText || "", opts.filename || "", opts.defaultLang || "");
    const cleanTitle = formatCleanTitle(qualityInfo.quality, qualityInfo.hdr, langInfo.label);
    const safeTitle = String(opts.title || "Video").trim() || "Video";
    const safeYear = opts.year ? String(opts.year).trim().slice(0, 4) : "";
    const isSeries = opts.season > 0 && opts.episode > 0;
    const seTag = isSeries ? ("S" + String(opts.season).padStart(2, "0") + "E" + String(opts.episode).padStart(2, "0")) : "";
    const slugTitle = safeTitle.replace(/[^a-zA-Z0-9]+/g, ".").replace(/^\.+|\.+$/g, "") || "Video";
    const langSlug = langInfo.label.replace(/[^a-zA-Z0-9]+/g, ".");
    const ext = opts.formatType === "MP4" ? "mp4" : "mkv";
    const filename = slugTitle + (safeYear ? "." + safeYear : "") + (seTag ? "." + seTag : "") + "." + qualityInfo.quality + (langSlug ? "." + langSlug : "") + "." + ext;
    const nameLine = "\u{1F3AC} " + safeTitle + (safeYear ? " (" + safeYear + ")" : "") + (seTag ? " \u2022 " + seTag : "") + " \u{1F4C4} " + filename;
    const sizeStr = normalizeSize(opts.size, opts.rawText);
    const serverStr = String(opts.server || PROVIDER_NAME).trim();
    const extras = extractTechTags(opts.rawText, opts.filename);
    const descParts = [safeTitle + (safeYear ? " (" + safeYear + ")" : "") + (seTag ? " \u2022 " + seTag : ""), cleanTitle];
    if (opts.formatType) descParts.push(opts.formatType);
    if (extras.length) descParts.push(extras.join(" \u2022 "));
    if (sizeStr) descParts.push(sizeStr);
    if (serverStr) descParts.push("\u{1F3F7}\uFE0F " + serverStr);
    const headers = Object.assign({}, opts.headers || {});
    const streamType = detectStreamType(opts.url, opts.formatType);
    return {
      name: nameLine,
      title: cleanTitle,
      description: descParts.join(" \u2022 "),
      url: opts.url,
      quality: qualityInfo.quality,
      language: langInfo.label,
      languages: langInfo.list,
      server: serverStr,
      provider: PROVIDER_ID,
      size: sizeStr,
      type: streamType,
      headers: headers,
      behaviorHints: { proxyHeaders: { request: headers } },
      subtitles: Array.isArray(opts.subtitles) ? opts.subtitles : []
    };
  }

  async function fetchWithTimeout(url, options, timeoutMs) {
    const ms = timeoutMs || 8000;
    let timer = null;
    let controller = null;
    if (typeof AbortController !== "undefined") {
      controller = new AbortController();
    }
    const reqOpts = Object.assign({}, options || {});
    if (controller) reqOpts.signal = controller.signal;
    const timeoutPromise = new Promise((_, reject) => {
      timer = setTimeout(() => {
        try { if (controller) controller.abort(); } catch (_) {}
        reject(new Error("Request timed out after " + ms + "ms"));
      }, ms);
    });
    try {
      return await Promise.race([fetch(url, reqOpts), timeoutPromise]);
    } finally {
      if (timer) clearTimeout(timer);
    }
  }

  // --- Pure-JS Base64 / UTF-8 / MD5 / HMAC-MD5 (guarantees working x-tr-signature on ALL runtimes) ---
  const B64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/=";
  function b64DecodeUtf8(input) {
    let str = String(input || "").replace(/[\s=]+$/g, "");
    let bytes = [];
    for (let bc = 0, bs = 0, buffer, idx = 0; (buffer = str.charAt(idx++)); ) {
      buffer = B64_CHARS.indexOf(buffer);
      if (~buffer) {
        bs = bc % 4 ? bs * 64 + buffer : buffer;
        if (bc++ % 4) bytes.push(255 & (bs >> ((-2 * bc) & 6)));
      }
    }
    if (typeof TextDecoder !== "undefined") {
      try { return new TextDecoder("utf-8").decode(new Uint8Array(bytes)); } catch (_) {}
    }
    let s = "";
    for (let i = 0; i < bytes.length; i++) s += String.fromCharCode(bytes[i]);
    try { return decodeURIComponent(escape(s)); } catch (_) { return s; }
  }

  function b64DecodeBytes(input) {
    let str = String(input || "").replace(/[\s=]+$/g, "");
    let bytes = [];
    for (let bc = 0, bs = 0, buffer, idx = 0; (buffer = str.charAt(idx++)); ) {
      buffer = B64_CHARS.indexOf(buffer);
      if (~buffer) {
        bs = bc % 4 ? bs * 64 + buffer : buffer;
        if (bc++ % 4) bytes.push(255 & (bs >> ((-2 * bc) & 6)));
      }
    }
    return bytes;
  }

  function bytesToBase64(bytes) {
    let out = "";
    for (let i = 0; i < bytes.length; i += 3) {
      const a = bytes[i];
      const b = i + 1 < bytes.length ? bytes[i + 1] : 0;
      const c = i + 2 < bytes.length ? bytes[i + 2] : 0;
      const n = (a << 16) | (b << 8) | c;
      out += B64_CHARS[(n >> 18) & 63];
      out += B64_CHARS[(n >> 12) & 63];
      out += i + 1 < bytes.length ? B64_CHARS[(n >> 6) & 63] : "=";
      out += i + 2 < bytes.length ? B64_CHARS[n & 63] : "=";
    }
    return out;
  }

  function utf8ToBytes(str) {
    const s = String(str || "");
    if (typeof TextEncoder !== "undefined") {
      return Array.from(new TextEncoder().encode(s));
    }
    const out = [];
    for (let i = 0; i < s.length; i++) {
      let c = s.charCodeAt(i);
      if (c < 0x80) out.push(c);
      else if (c < 0x800) out.push(0xc0 | (c >> 6), 0x80 | (c & 0x3f));
      else out.push(0xe0 | (c >> 12), 0x80 | ((c >> 6) & 0x3f), 0x80 | (c & 0x3f));
    }
    return out;
  }

  function md5Bytes(inputBytes) {
    function rl(x, c) { return (x << c) | (x >>> (32 - c)); }
    function add(x, y) { return (x + y) | 0; }
    const origLen = inputBytes.length;
    const msg = inputBytes.slice();
    msg.push(0x80);
    while ((msg.length % 64) !== 56) msg.push(0);
    const bitLenLow = (origLen * 8) >>> 0;
    const bitLenHigh = Math.floor((origLen * 8) / 0x100000000) >>> 0;
    for (let i = 0; i < 4; i++) msg.push((bitLenLow >>> (i * 8)) & 0xff);
    for (let i = 0; i < 4; i++) msg.push((bitLenHigh >>> (i * 8)) & 0xff);
    const s = [
      7,12,17,22,7,12,17,22,7,12,17,22,7,12,17,22,
      5,9,14,20,5,9,14,20,5,9,14,20,5,9,14,20,
      4,11,16,23,4,11,16,23,4,11,16,23,4,11,16,23,
      6,10,15,21,6,10,15,21,6,10,15,21,6,10,15,21
    ];
    const K = [];
    for (let i = 0; i < 64; i++) K[i] = Math.floor(Math.abs(Math.sin(i + 1)) * 0x100000000) | 0;
    let a0 = 0x67452301, b0 = 0xefcdab89 | 0, c0 = 0x98badcfe | 0, d0 = 0x10325476;
    for (let offset = 0; offset < msg.length; offset += 64) {
      const M = [];
      for (let j = 0; j < 16; j++) {
        const idx = offset + j * 4;
        M[j] = msg[idx] | (msg[idx + 1] << 8) | (msg[idx + 2] << 16) | (msg[idx + 3] << 24);
      }
      let A = a0, B = b0, C = c0, D = d0;
      for (let i = 0; i < 64; i++) {
        let F = 0, g = 0;
        if (i < 16) { F = (B & C) | (~B & D); g = i; }
        else if (i < 32) { F = (D & B) | (~D & C); g = (5 * i + 1) % 16; }
        else if (i < 48) { F = B ^ C ^ D; g = (3 * i + 5) % 16; }
        else { F = C ^ (B | ~D); g = (7 * i) % 16; }
        const tmp = D;
        D = C;
        C = B;
        B = add(B, rl(add(add(A, F), add(K[i], M[g])), s[i]));
        A = tmp;
      }
      a0 = add(a0, A); b0 = add(b0, B); c0 = add(c0, C); d0 = add(d0, D);
    }
    const out = [];
    for (const w of [a0, b0, c0, d0]) {
      for (let i = 0; i < 4; i++) out.push((w >>> (i * 8)) & 0xff);
    }
    return out;
  }

  function bytesToHex(bytes) {
    return bytes.map((b) => (b < 16 ? "0" : "") + b.toString(16)).join("");
  }

  function md5HexUtf8(str) {
    return bytesToHex(md5Bytes(utf8ToBytes(str)));
  }

  function hmacMd5Base64(keyBytes, messageStr) {
    let k = keyBytes.length > 64 ? md5Bytes(keyBytes) : keyBytes.slice();
    while (k.length < 64) k.push(0);
    const oPad = new Array(64);
    const iPad = new Array(64);
    for (let i = 0; i < 64; i++) {
      oPad[i] = k[i] ^ 0x5c;
      iPad[i] = k[i] ^ 0x36;
    }
    const inner = md5Bytes(iPad.concat(utf8ToBytes(messageStr)));
    const outer = md5Bytes(oPad.concat(inner));
    return bytesToBase64(outer);
  }

  const SECRET_KEY_DEFAULT_BYTES = b64DecodeBytes(b64DecodeUtf8(KEY_B64_DEFAULT));
  const SECRET_KEY_ALT_BYTES = b64DecodeBytes(b64DecodeUtf8(KEY_B64_ALT));

  let deviceId = "";
  let selectedBrand = "";
  let selectedModel = "";
  let bearerToken = null;

  function decodeJwtExpiry(token) {
    try {
      const parts = String(token || "").split(".");
      if (parts.length < 2) return 0;
      let b64 = parts[1].replace(/-/g, "+").replace(/_/g, "/");
      while (b64.length % 4) b64 += "=";
      const json = JSON.parse(b64DecodeUtf8(b64));
      return json.exp || 0;
    } catch (_) {
      return 0;
    }
  }

  function isTokenValid(token) {
    if (!token) return false;
    return decodeJwtExpiry(token) > Date.now() / 1000 + 3600;
  }

  function initializeSession() {
    if (!deviceId) {
      const chars = "0123456789abcdef";
      for (let i = 0; i < 32; i++) deviceId += chars[Math.floor(Math.random() * 16)];
      const brands = Object.keys(BRAND_MODELS);
      selectedBrand = brands[Math.floor(Math.random() * brands.length)];
      const models = BRAND_MODELS[selectedBrand];
      selectedModel = models[Math.floor(Math.random() * models.length)];
    }
  }

  function generateXClientToken(timestamp) {
    const ts = String(timestamp || Date.now());
    const reversed = ts.split("").reverse().join("");
    return ts + "," + md5HexUtf8(reversed);
  }

  function buildCanonicalString(method, accept, contentType, url, body, timestamp) {
    let path = "";
    let query = "";
    try {
      const urlObj = new URL(url);
      path = urlObj.pathname;
      const params = Array.from(urlObj.searchParams.keys()).sort();
      if (params.length > 0) {
        query = params.map((k) => urlObj.searchParams.getAll(k).map((v) => k + "=" + v).join("&")).join("&");
      }
    } catch (_) {
      if (url.includes("?")) {
        const parts = url.split("?");
        path = parts[0].replace(/https?:\/\/[^/]+/, "");
        query = parts[1].split("&").sort().join("&");
      } else {
        path = url.replace(/https?:\/\/[^/]+/, "");
      }
    }
    const canonicalUrl = query ? (path + "?" + query) : path;
    let bodyHash = "";
    let bodyLength = "";
    if (body) {
      const bodyBytes = utf8ToBytes(body);
      bodyHash = bytesToHex(md5Bytes(bodyBytes));
      bodyLength = String(bodyBytes.length);
    }
    return [method.toUpperCase(), accept || "", contentType || "", bodyLength, timestamp, bodyHash, canonicalUrl].join("\n");
  }

  function generateXTrSignature(method, accept, contentType, url, body, useAltKey, customTimestamp) {
    const timestamp = customTimestamp || Date.now();
    const canonical = buildCanonicalString(method, accept, contentType, url, body, timestamp);
    const keyBytes = useAltKey ? SECRET_KEY_ALT_BYTES : SECRET_KEY_DEFAULT_BYTES;
    return timestamp + "|2|" + hmacMd5Base64(keyBytes, canonical);
  }

  async function getCachedToken() {
    if (isTokenValid(bearerToken)) return bearerToken;
    const res = await movieBoxRequest("GET", TOKEN_URL, null, {}, true);
    if (res && res.headers) {
      const xUser = res.headers.get("x-user");
      if (xUser) {
        try {
          const token = JSON.parse(xUser).token;
          if (token && isTokenValid(token)) {
            bearerToken = token;
            return token;
          }
        } catch (_) {}
      }
    }
    return bearerToken || "";
  }

  async function movieBoxRequest(method, url, body, customHeaders, isTokenFetch) {
    initializeSession();
    const custom = customHeaders || {};
    const timestamp = Date.now();
    const contentType = custom["Content-Type"] || (body ? "application/json; charset=utf-8" : "application/json");
    const accept = custom["Accept"] || "application/json";
    const xClientInfo = JSON.stringify(Object.assign({}, PACKAGE_INFO, {
      os: "android",
      os_version: "14",
      device_id: deviceId,
      install_store: "official",
      gaid: "1b2212c1-dadf-43c3-a0c8-bd6ce48ae22d",
      brand: selectedBrand.toLowerCase(),
      model: selectedModel,
      system_language: "en",
      net: "NETWORK_WIFI",
      region: "IN",
      timezone: "Asia/Calcutta",
      sp_code: ""
    }));
    const headers = Object.assign({
      "Accept": accept,
      "Content-Type": contentType,
      "x-client-token": generateXClientToken(timestamp),
      "x-tr-signature": generateXTrSignature(method, accept, contentType, url, body, false, timestamp),
      "User-Agent": PACKAGE_INFO.package_name + "/" + PACKAGE_INFO.version_code + " (Linux; U; Android 14; en_IN; " + selectedModel + "; Build/UD1A.230803.041; Cronet/145.0.7582.0)",
      "x-client-info": xClientInfo,
      "x-client-status": "0"
    }, custom);
    if (!isTokenFetch) {
      const token = await getCachedToken();
      if (token) headers["Authorization"] = "Bearer " + token;
    }
    const reqOpts = { method: method, headers: headers };
    if (body) reqOpts.body = body;

    let originalUrl;
    try { originalUrl = new URL(url); } catch (_) { return null; }
    const apiHosts = new Set(HOST_POOL.map((h) => new URL(h).host));
    const hosts = apiHosts.has(originalUrl.host)
      ? [originalUrl.host].concat(HOST_POOL.map((h) => new URL(h).host).filter((h) => h !== originalUrl.host))
      : [originalUrl.host];
    const maxAttempts = Math.min(4, hosts.length);

    for (let attempt = 0; attempt < maxAttempts; attempt++) {
      try {
        const requestUrl = new URL(originalUrl.toString());
        requestUrl.host = hosts[attempt];
        const res = await fetchWithTimeout(requestUrl.toString(), reqOpts, 7000);
        if (!res.ok) {
          if ((res.status === 403 || res.status === 429 || res.status >= 500) && attempt + 1 < maxAttempts) continue;
          return null;
        }
        const text = await res.text();
        let parsed = text;
        try { parsed = JSON.parse(text); } catch (_) {}
        if (res.headers) {
          const xUser = res.headers.get("x-user");
          if (xUser) {
            try {
              const token = JSON.parse(xUser).token;
              if (token && isTokenValid(token)) bearerToken = token;
            } catch (_) {}
          }
        }
        return { data: parsed, headers: res.headers };
      } catch (_) {
        if (attempt + 1 === maxAttempts) return null;
      }
    }
    return null;
  }

  async function fetchTmdbDetails(tmdbId, mediaType) {
    try {
      const isSeries = mediaType === "tv" || mediaType === "series";
      const endpoint = isSeries ? "tv" : "movie";
      const url = TMDB_BASE_URL + "/" + endpoint + "/" + tmdbId + "?api_key=" + TMDB_API_KEY + "&append_to_response=external_ids";
      const res = await fetchWithTimeout(url, {
        headers: { "User-Agent": PLAYER_USER_AGENT, "Accept": "application/json" }
      }, 6000);
      if (!res.ok) return null;
      const data = await res.json();
      return {
        title: isSeries ? (data.name || data.original_name) : (data.title || data.original_title),
        year: (data.release_date || data.first_air_date || "").substring(0, 4),
        imdbId: (data.external_ids && data.external_ids.imdb_id) || null,
        originalTitle: data.original_title || data.original_name || ""
      };
    } catch (_) {
      return null;
    }
  }

  function extractPolicyResource(signCookie) {
    if (!signCookie || typeof signCookie !== "string") return null;
    const edgeMatch = signCookie.match(/Edge-Cache-Cookie=urlprefix=([^:;\s]+)/);
    if (edgeMatch) {
      try {
        let std = edgeMatch[1].replace(/_/g, "/").replace(/-/g, "+");
        const rem = (4 - (std.length % 4)) % 4;
        if (rem > 0) std += "=".repeat(rem);
        const decoded = b64DecodeUtf8(std).replace(/\/+$/, "");
        if (decoded && /^https?:\/\//i.test(decoded)) return decoded + "/index.mpd";
      } catch (_) {}
    }
    const cfMatch = signCookie.match(/CloudFront-Policy=([^;]+)/);
    if (cfMatch) {
      try {
        const policyRaw = cfMatch[1];
        let cfB64 = policyRaw.replace(/-/g, "+").replace(/~/g, "/").replace(/_/g, "=");
        const rem = cfB64.length % 4;
        if (rem > 0) cfB64 += "=".repeat(rem);
        const decodedJson = b64DecodeUtf8(cfB64);
        const root = JSON.parse(decodedJson);
        const resource = root && root.Statement && root.Statement[0] && root.Statement[0].Resource;
        if (resource && typeof resource === "string") {
          const trimmed = resource.replace(/[*/]+$/, "");
          return trimmed.toLowerCase().endsWith(".mpd") ? trimmed : (trimmed + "/index.mpd");
        }
      } catch (_) {}
    }
    return null;
  }

  async function searchMovieBox(query) {
    const url = API_BASE + "/wefeed-mobile-bff/subject-api/search/v2";
    const body = JSON.stringify({ page: 1, perPage: 20, keyword: query, restrictKid: 1 });
    const response = await movieBoxRequest("POST", url, body);
    if (response && response.data && response.data.data && Array.isArray(response.data.data.results)) {
      let allSubjects = [];
      response.data.data.results.forEach((group) => {
        if (Array.isArray(group.subjects)) allSubjects = allSubjects.concat(group.subjects);
      });
      return allSubjects;
    }
    return [];
  }

  function findBestMatch(subjects, tmdbTitle, tmdbYear, mediaType) {
    const targetType = mediaType === "movie" ? 1 : 2;
    let bestMatch = null;
    let bestScore = 0;
    for (const subject of subjects) {
      if (subject.subjectType !== targetType) continue;
      const year = subject.year || (subject.releaseDate ? String(subject.releaseDate).substring(0, 4) : null);
      const score = matchMovieBoxTitle(subject.title, tmdbTitle, year, tmdbYear, mediaType);
      if (score > bestScore) {
        bestScore = score;
        bestMatch = subject;
      }
    }
    return bestScore >= 75 ? bestMatch : null;
  }

  function getPlaybackPage(subjectData, subjectId) {
    const candidates = [subjectData.detailPath, subjectData.detail_path, subjectData.path, subjectData.slug];
    let detailPath = candidates.find((v) => typeof v === "string" && v.trim());
    let webBase = PLAYER_BASE;
    for (const value of [subjectData.detailDomain, subjectData.webDomain, subjectData.webUrl, subjectData.detailUrl, subjectData.shareUrl]) {
      if (typeof value !== "string") continue;
      try {
        const parsed = new URL(value.startsWith("http") ? value : "https://" + value);
        if (!parsed.hostname.endsWith("aoneroom.com")) webBase = parsed.origin;
        if (!detailPath && parsed.pathname && parsed.pathname !== "/") detailPath = parsed.pathname;
        break;
      } catch (_) {}
    }
    if (!detailPath) return { webBase, referer: webBase + "/" };
    detailPath = detailPath.replace(/^\/+/, "").replace(/^movies\//, "");
    const pageUrl = new URL("/movies/" + detailPath, webBase + "/");
    pageUrl.searchParams.set("id", subjectId);
    pageUrl.searchParams.set("type", "/movie/detail");
    pageUrl.searchParams.set("detailSe", "");
    pageUrl.searchParams.set("detailEp", "");
    pageUrl.searchParams.set("lang", "en");
    return { webBase, detailPath, referer: pageUrl.toString() };
  }

  function collectStreams(playData) {
    const streams = Array.isArray(playData && playData.streams) ? playData.streams.slice() : [];
    for (const [key, format] of [["netDash", "DASH"], ["netHls", "HLS"]]) {
      const val = (playData && playData[key] != null) ? playData[key] : (playData && playData.data && playData.data[key]);
      const values = Array.isArray(val) ? val : (val ? [val] : []);
      for (const item of values) {
        if (typeof item === "string") {
          streams.push({ url: item, format: format });
        } else if (item && typeof item === "object") {
          if (item.url || item.playUrl || item.resourceLink || item.streamUrl) {
            streams.push(Object.assign({}, item, { format: item.format || format }));
          } else {
            for (const [resKey, resVal] of Object.entries(item)) {
              if (typeof resVal === "string" && /^https?:\/\//i.test(resVal)) {
                streams.push({ url: resVal, resolution: resKey, format: format });
              } else if (resVal && typeof resVal === "object") {
                streams.push(Object.assign({}, resVal, { resolution: resVal.resolution || resKey, format: resVal.format || format }));
              }
            }
          }
        }
      }
    }
    const seen = new Set();
    return streams.filter((s) => {
      const key = (s && (s.url || s.playUrl || s.resourceLink || s.streamUrl)) || "";
      if (!key || seen.has(key)) return false;
      seen.add(key);
      return true;
    });
  }

  function getAudioLanguage(stream, fallbackLang) {
    const raw = [stream.languageName, stream.lanName, stream.language, stream.lan, fallbackLang]
      .find((v) => typeof v === "string" && v.trim()) || "";
    const cleaned = raw.replace(/\bdub\b/gi, " ").replace(/\baudio\b/gi, " ").replace(/[_-]+/g, " ").replace(/\s+/g, " ").trim();
    const codeMatch = cleaned.match(/^([a-z]{2,3})(?:\s|$)/i);
    if (codeMatch && ISO_LANG_MAP[codeMatch[1].toLowerCase()]) {
      return ISO_LANG_MAP[codeMatch[1].toLowerCase()];
    }
    if (cleaned && !/^(?:original|unknown)$/i.test(cleaned)) {
      return cleaned.charAt(0).toUpperCase() + cleaned.slice(1);
    }
    return raw && /original/i.test(raw) ? "Original Audio" : "";
  }

  async function fetchSubtitles(subjectId, streamId, langLabel) {
    const subtitles = [];
    const seen = new Set();
    const endpoints = [
      API_BASE + "/wefeed-mobile-bff/subject-api/get-stream-captions?subjectId=" + subjectId + "&streamId=" + streamId,
      API_BASE + "/wefeed-mobile-bff/subject-api/get-ext-captions?subjectId=" + subjectId + "&resourceId=" + streamId + "&episode=0"
    ];
    await Promise.all(endpoints.map(async (ep) => {
      try {
        const res = await movieBoxRequest("GET", ep, null);
        const list = res && res.data && res.data.data && res.data.data.extCaptions;
        if (Array.isArray(list)) {
          for (const cap of list) {
            if (cap && cap.url && !seen.has(cap.url)) {
              seen.add(cap.url);
              const langCode = cap.lan || cap.language || cap.lanName || "en";
              subtitles.push({
                url: cap.url,
                lang: langCode,
                label: (cap.lanName || cap.language || langCode) + (langLabel ? " (" + langLabel + ")" : "")
              });
            }
          }
        }
      } catch (_) {}
    }));
    return subtitles;
  }

  async function getStreamLinks(subjectId, season, episode, mediaTitle, mediaType, mediaYear) {
    const subjectUrl = API_BASE + "/wefeed-mobile-bff/subject-api/get?subjectId=" + subjectId;
    const detailRes = await movieBoxRequest("GET", subjectUrl);
    if (!detailRes || !detailRes.data || !detailRes.data.data) return [];
    const subjectData = detailRes.data.data;
    const playbackPage = getPlaybackPage(subjectData, subjectId);

    const subjectIds = [];
    let originalLang = "";
    if (Array.isArray(subjectData.dubs)) {
      subjectData.dubs.forEach((dub) => {
        if (String(dub.subjectId) === String(subjectId)) {
          originalLang = dub.lanName || dub.language || "";
        } else if (dub.subjectId) {
          subjectIds.push({ id: dub.subjectId, lang: dub.lanName || dub.language || "" });
        }
      });
    }
    subjectIds.unshift({ id: subjectId, lang: originalLang || "Original" });

    const playbackHeaders = {
      "Origin": playbackPage.webBase,
      "Referer": playbackPage.referer,
      "User-Agent": PLAYER_USER_AGENT,
      "x-request-lang": "en",
      "x-vip-restrict": "0",
      "x-no-high-risk-restrict": "0"
    };

    const allStreams = [];
    const seenUrls = new Set();

    await Promise.all(subjectIds.map(async (item) => {
      try {
        const playParams = new URLSearchParams({ subjectId: item.id, se: season, ep: episode, streamSignType: "1" });
        if (playbackPage.detailPath) playParams.set("detailPath", playbackPage.detailPath);
        playParams.set("supportCodecs[hevc]", "1");
        playParams.set("supportCodecs[h264]", "1");
        const playUrl = API_BASE + "/wefeed-mobile-bff/subject-api/play-info?" + playParams.toString();
        const playRes = await movieBoxRequest("GET", playUrl, null, playbackHeaders);
        if (!playRes || !playRes.data || !playRes.data.data) return;

        const playData = playRes.data.data;
        const streamsList = collectStreams(playData);
        let hasValidStream = false;

        for (const stream of streamsList) {
          const rawStreamUrl = stream.url || stream.playUrl || stream.resourceLink || stream.streamUrl || "";
          const signCookie = stream.signCookie || null;
          const policyUrl = extractPolicyResource(signCookie);
          const finalStreamUrl = policyUrl || rawStreamUrl;
          if (!isDirectPlayableUrl(finalStreamUrl)) continue;
          if (finalStreamUrl === rawStreamUrl && rawStreamUrl.includes("/other/2026/09/")) continue;
          if (seenUrls.has(finalStreamUrl)) continue;
          seenUrls.add(finalStreamUrl);

          const formatType = detectStreamType(finalStreamUrl, stream.format).toUpperCase();
          const qualHint = stream.resolutions || stream.resolution || stream.quality || "";
          const langHint = getAudioLanguage(stream, item.lang);
          const streamId = stream.id || (item.id + "|" + season + "|" + episode);
          const subtitles = await fetchSubtitles(item.id, streamId, langHint || item.lang);
          const signHeaderKey = stream.signHeaderKey || stream.sign_header_key || "Cookie";
          const finalHeaders = Object.assign({}, playbackHeaders, signCookie ? { [signHeaderKey]: signCookie } : {});

          allStreams.push(buildStreamObject({
            title: mediaTitle,
            year: mediaYear,
            season: season,
            episode: episode,
            url: finalStreamUrl,
            quality: qualHint,
            languageHint: langHint,
            defaultLang: item.lang,
            rawText: [stream.name, stream.title, stream.resolutions, stream.codec, item.lang].filter(Boolean).join(" "),
            size: stream.size || stream.fileSize || "",
            server: langHint ? ("MovieBox " + langHint) : "MovieBox CDN",
            formatType: formatType,
            headers: finalHeaders,
            subtitles: subtitles
          }));
          hasValidStream = true;
        }

        if (!hasValidStream) {
          const detectors = Array.isArray(playData.resourceDetectors) ? playData.resourceDetectors : subjectData.resourceDetectors;
          if (Array.isArray(detectors)) {
            for (const detector of detectors) {
              if (!Array.isArray(detector.resolutionList)) continue;
              for (const video of detector.resolutionList) {
                const link = video.resourceLink;
                if (!isDirectPlayableUrl(link) || seenUrls.has(link)) continue;
                const se = video.se != null ? Number(video.se) : 0;
                const ep = video.ep != null ? Number(video.ep) : 0;
                if ((season > 0 || episode > 0) && (se !== Number(season) || ep !== Number(episode))) continue;
                seenUrls.add(link);
                const langHint = getAudioLanguage(video, item.lang);
                allStreams.push(buildStreamObject({
                  title: mediaTitle,
                  year: mediaYear,
                  season: season,
                  episode: episode,
                  url: link,
                  quality: video.resolution ? (video.resolution + "p") : "",
                  languageHint: langHint,
                  defaultLang: item.lang,
                  rawText: [video.fileName, video.resolution, item.lang].filter(Boolean).join(" "),
                  size: video.size || "",
                  server: langHint ? ("MovieBox " + langHint) : "MovieBox Direct",
                  formatType: detectStreamType(link, "").toUpperCase(),
                  headers: playbackHeaders
                }));
              }
            }
          }
        }
      } catch (_) {}
    }));

    allStreams.sort((a, b) => (QUALITY_RANK[b.quality] || 0) - (QUALITY_RANK[a.quality] || 0));
    return allStreams;
  }

  async function getStreams(tmdbId, mediaType, seasonNum, episodeNum, userConfig) {
    try {
      void userConfig;
      const isSeries = mediaType === "tv" || mediaType === "series";
      const details = await fetchTmdbDetails(tmdbId, isSeries ? "tv" : "movie");
      if (!details || !details.title) return [];

      let subjects = await searchMovieBox(details.title);
      let bestMatch = findBestMatch(subjects, details.title, details.year, isSeries ? "tv" : "movie");
      if (!bestMatch && details.originalTitle && details.originalTitle !== details.title) {
        subjects = await searchMovieBox(details.originalTitle);
        bestMatch = findBestMatch(subjects, details.originalTitle, details.year, isSeries ? "tv" : "movie");
      }
      if (!bestMatch) return [];

      const s = isSeries ? (parseInt(seasonNum, 10) || 1) : 0;
      const e = isSeries ? (parseInt(episodeNum, 10) || 1) : 0;
      return await getStreamLinks(bestMatch.subjectId, s, e, details.title, isSeries ? "tv" : "movie", details.year);
    } catch (e) {
      console.error("[MovieBox] Error:", e && e.message);
      return [];
    }
  }

  if (typeof module !== "undefined" && module.exports) module.exports = { getStreams };
  if (typeof globalThis !== "undefined") globalThis.getStreams = getStreams;
  if (typeof global !== "undefined") global.getStreams = getStreams;
})();

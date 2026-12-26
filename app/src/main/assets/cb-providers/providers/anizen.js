var __defProp = Object.defineProperty;
var __defProps = Object.defineProperties;
var __getOwnPropDescs = Object.getOwnPropertyDescriptors;
var __getOwnPropSymbols = Object.getOwnPropertySymbols;
var __hasOwnProp = Object.prototype.hasOwnProperty;
var __propIsEnum = Object.prototype.propertyIsEnumerable;
var __defNormalProp = (obj, key, value) => key in obj ? __defProp(obj, key, { enumerable: true, configurable: true, writable: true, value }) : obj[key] = value;
var __spreadValues = (a, b) => {
  for (var prop in b || (b = {}))
    if (__hasOwnProp.call(b, prop))
      __defNormalProp(a, prop, b[prop]);
  if (__getOwnPropSymbols)
    for (var prop of __getOwnPropSymbols(b)) {
      if (__propIsEnum.call(b, prop))
        __defNormalProp(a, prop, b[prop]);
    }
  return a;
};
var __spreadProps = (a, b) => __defProps(a, __getOwnPropDescs(b));
var __async = (__this, __arguments, generator) => {
  return new Promise((resolve, reject) => {
    var fulfilled = (value) => {
      try {
        step(generator.next(value));
      } catch (e) {
        reject(e);
      }
    };
    var rejected = (value) => {
      try {
        step(generator.throw(value));
      } catch (e) {
        reject(e);
      }
    };
    var step = (x) => x.done ? resolve(x.value) : Promise.resolve(x.value).then(fulfilled, rejected);
    step((generator = generator.apply(__this, __arguments)).next());
  });
};
const TMDB_API_KEYS = [
  "1865f43a0549ca50d341dd9ab8b29f49",
  "439c478a771f35c05022f9feabcca01c",
  "e49339e830e014e414c2b9a71b2d4f82"
];
const TMDB_BASE_URL = "https://api.tmdb.org/3";
const ANIZEN_API_BASE = "https://anizen-api.vgdz6n57j7.workers.dev/anikototv";
const cheerio = (typeof require !== "undefined" ? function() {
  try {
    return require("cheerio-without-node-native");
  } catch (e) {
  }
  try {
    return require("cheerio");
  } catch (e) {
  }
  return null;
}() : null) || typeof global !== "undefined" && global.cheerio || typeof window !== "undefined" && window.cheerio || null;
const DEFAULT_HEADERS = {
  "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
  "Referer": "https://anikoto.net/"
};
function httpGet(_0) {
  return __async(this, arguments, function* (url, headers = {}) {
    if (typeof axios !== "undefined" && axios && axios.get) {
      const res = yield axios.get(url, { headers, timeout: 8e3 });
      return res.data;
    }
    if (typeof fetch === "function") {
      const res = yield fetch(url, { headers });
      const text = yield res.text();
      try {
        return JSON.parse(text);
      } catch (e) {
        return text;
      }
    }
    if (typeof require !== "undefined") {
      try {
        const https = require("https");
        return new Promise((resolve, reject) => {
          https.get(url, { headers }, (res) => {
            let data = "";
            res.on("data", (c) => data += c);
            res.on("end", () => {
              try {
                resolve(JSON.parse(data));
              } catch (e) {
                resolve(data);
              }
            });
          }).on("error", reject);
        });
      } catch (e) {
      }
    }
    throw new Error("No HTTP client available");
  });
}
function rc4(key, input) {
  const s = Array.from({ length: 256 }, (_, i) => i);
  let a = 0;
  for (let n = 0; n < 256; n++) {
    a = (s[n] + a + key.charCodeAt(n % key.length)) % 256;
    const tmp = s[n];
    s[n] = s[a];
    s[a] = tmp;
  }
  let out = "";
  let n2 = 0, a2 = 0;
  for (let r = 0; r < input.length; r++) {
    n2 = (n2 + 1) % 256;
    a2 = (s[n2] + a2) % 256;
    const tmp2 = s[n2];
    s[n2] = s[a2];
    s[a2] = tmp2;
    const k = s[(s[n2] + s[a2]) % 256];
    out += String.fromCharCode(input.charCodeAt(r) ^ k);
  }
  return out;
}
function encodeVrf(animeId) {
  try {
    const encrypted = rc4("simple-hash", String(animeId));
    if (typeof Buffer !== "undefined") {
      return Buffer.from(encrypted, "binary").toString("base64");
    }
    return btoa(encrypted);
  } catch (e) {
    return "";
  }
}
const AES_SBOX = [
  99,
  124,
  119,
  123,
  242,
  107,
  111,
  197,
  48,
  1,
  103,
  43,
  254,
  215,
  171,
  118,
  202,
  130,
  201,
  125,
  250,
  89,
  71,
  240,
  173,
  212,
  162,
  175,
  156,
  164,
  114,
  192,
  183,
  253,
  147,
  38,
  54,
  63,
  247,
  204,
  52,
  165,
  229,
  241,
  113,
  216,
  49,
  21,
  4,
  199,
  35,
  195,
  24,
  150,
  5,
  154,
  7,
  18,
  128,
  226,
  235,
  39,
  178,
  117,
  9,
  131,
  44,
  26,
  27,
  110,
  90,
  160,
  82,
  59,
  214,
  179,
  41,
  227,
  47,
  132,
  83,
  209,
  0,
  237,
  32,
  252,
  177,
  91,
  106,
  203,
  190,
  57,
  74,
  76,
  88,
  207,
  208,
  239,
  170,
  251,
  67,
  77,
  51,
  133,
  69,
  249,
  2,
  127,
  80,
  60,
  159,
  168,
  81,
  163,
  64,
  143,
  146,
  157,
  56,
  245,
  188,
  182,
  218,
  33,
  16,
  255,
  243,
  210,
  205,
  12,
  19,
  236,
  95,
  151,
  68,
  23,
  196,
  167,
  126,
  61,
  100,
  93,
  25,
  115,
  96,
  129,
  79,
  220,
  34,
  42,
  144,
  136,
  70,
  238,
  184,
  20,
  222,
  94,
  11,
  219,
  224,
  50,
  58,
  10,
  73,
  6,
  36,
  92,
  194,
  211,
  172,
  98,
  145,
  149,
  228,
  121,
  231,
  200,
  55,
  109,
  141,
  213,
  78,
  169,
  108,
  86,
  244,
  234,
  101,
  122,
  174,
  8,
  186,
  120,
  37,
  46,
  28,
  166,
  180,
  198,
  232,
  221,
  116,
  31,
  75,
  189,
  139,
  138,
  112,
  62,
  181,
  102,
  72,
  3,
  246,
  14,
  97,
  53,
  87,
  185,
  134,
  193,
  29,
  158,
  225,
  248,
  152,
  17,
  105,
  217,
  142,
  148,
  155,
  30,
  135,
  233,
  206,
  85,
  40,
  223,
  140,
  161,
  137,
  13,
  191,
  230,
  66,
  104,
  65,
  153,
  45,
  15,
  176,
  84,
  187,
  22
];
const AES_INV_SBOX = new Uint8Array(256);
for (let i = 0; i < 256; i++)
  AES_INV_SBOX[AES_SBOX[i]] = i;
const AES_RCON = [0, 1, 2, 4, 8, 16, 32, 64, 128, 27, 54];
function aesKeyExpansion(keyBytes) {
  const w = new Uint32Array(60);
  for (let i = 0; i < 8; i++) {
    w[i] = keyBytes[4 * i] << 24 | keyBytes[4 * i + 1] << 16 | keyBytes[4 * i + 2] << 8 | keyBytes[4 * i + 3];
  }
  for (let i = 8; i < 60; i++) {
    let temp = w[i - 1];
    if (i % 8 === 0) {
      temp = temp << 8 | temp >>> 24;
      temp = AES_SBOX[temp >>> 24 & 255] << 24 | AES_SBOX[temp >>> 16 & 255] << 16 | AES_SBOX[temp >>> 8 & 255] << 8 | AES_SBOX[temp & 255];
      temp ^= AES_RCON[i / 8] << 24;
    } else if (i % 8 === 4) {
      temp = AES_SBOX[temp >>> 24 & 255] << 24 | AES_SBOX[temp >>> 16 & 255] << 16 | AES_SBOX[temp >>> 8 & 255] << 8 | AES_SBOX[temp & 255];
    }
    w[i] = w[i - 8] ^ temp;
  }
  return w;
}
function aesMul(a, b) {
  let p = 0;
  for (let i = 0; i < 8; i++) {
    if (b & 1)
      p ^= a;
    const hi = a & 128;
    a = a << 1 & 255;
    if (hi)
      a ^= 27;
    b >>= 1;
  }
  return p;
}
function aesInvMixColumns(s) {
  for (let c = 0; c < 4; c++) {
    const i = c * 4;
    const a = s[i], b = s[i + 1], d = s[i + 2], e = s[i + 3];
    s[i] = aesMul(14, a) ^ aesMul(11, b) ^ aesMul(13, d) ^ aesMul(9, e);
    s[i + 1] = aesMul(9, a) ^ aesMul(14, b) ^ aesMul(11, d) ^ aesMul(13, e);
    s[i + 2] = aesMul(13, a) ^ aesMul(9, b) ^ aesMul(14, d) ^ aesMul(11, e);
    s[i + 3] = aesMul(11, a) ^ aesMul(13, b) ^ aesMul(9, d) ^ aesMul(14, e);
  }
}
function aesDecryptBlock(block, w) {
  const state = new Uint8Array(block);
  const Nr = 14;
  for (let c = 0; c < 4; c++) {
    const rk = w[Nr * 4 + c];
    state[c * 4] ^= rk >>> 24 & 255;
    state[c * 4 + 1] ^= rk >>> 16 & 255;
    state[c * 4 + 2] ^= rk >>> 8 & 255;
    state[c * 4 + 3] ^= rk & 255;
  }
  for (let round = Nr - 1; round >= 1; round--) {
    const t12 = state[13];
    state[13] = state[9];
    state[9] = state[5];
    state[5] = state[1];
    state[1] = t12;
    const t22 = state[2];
    state[2] = state[10];
    state[10] = t22;
    const t62 = state[6];
    state[6] = state[14];
    state[14] = t62;
    const t32 = state[3];
    state[3] = state[7];
    state[7] = state[11];
    state[11] = state[15];
    state[15] = t32;
    for (let i = 0; i < 16; i++)
      state[i] = AES_INV_SBOX[state[i]];
    for (let c = 0; c < 4; c++) {
      const rk = w[round * 4 + c];
      state[c * 4] ^= rk >>> 24 & 255;
      state[c * 4 + 1] ^= rk >>> 16 & 255;
      state[c * 4 + 2] ^= rk >>> 8 & 255;
      state[c * 4 + 3] ^= rk & 255;
    }
    aesInvMixColumns(state);
  }
  const t1 = state[13];
  state[13] = state[9];
  state[9] = state[5];
  state[5] = state[1];
  state[1] = t1;
  const t2 = state[2];
  state[2] = state[10];
  state[10] = t2;
  const t6 = state[6];
  state[6] = state[14];
  state[14] = t6;
  const t3 = state[3];
  state[3] = state[7];
  state[7] = state[11];
  state[11] = state[15];
  state[15] = t3;
  for (let i = 0; i < 16; i++)
    state[i] = AES_INV_SBOX[state[i]];
  for (let c = 0; c < 4; c++) {
    const rk = w[c];
    state[c * 4] ^= rk >>> 24 & 255;
    state[c * 4 + 1] ^= rk >>> 16 & 255;
    state[c * 4 + 2] ^= rk >>> 8 & 255;
    state[c * 4 + 3] ^= rk & 255;
  }
  return state;
}
function decryptMegaPlay(encStr) {
  if (!encStr || typeof encStr !== "string")
    return "";
  try {
    if (typeof crypto !== "undefined" && crypto.createDecipheriv) {
      const key = Buffer.alloc(32);
      Buffer.from("i?LMTAx0Q6,:}50U").copy(key);
      const iv = Buffer.alloc(16);
      Buffer.from("W0;27ToaUpl_P%'c").copy(iv);
      let b64 = encStr.replace(/-/g, "+").replace(/_/g, "/");
      const pad = b64.length % 4;
      if (pad)
        b64 += "====".slice(pad);
      const decipher = crypto.createDecipheriv("aes-256-cbc", key, iv);
      let decrypted = decipher.update(b64, "base64", "utf8");
      decrypted += decipher.final("utf8");
      return decrypted;
    }
  } catch (e) {
  }
  try {
    const keyStr = "i?LMTAx0Q6,:}50U";
    const ivStr = "W0;27ToaUpl_P%'c";
    const keyBytes = new Uint8Array(32);
    const ivBytes = new Uint8Array(16);
    for (let i = 0; i < Math.min(32, keyStr.length); i++)
      keyBytes[i] = keyStr.charCodeAt(i);
    for (let i = 0; i < Math.min(16, ivStr.length); i++)
      ivBytes[i] = ivStr.charCodeAt(i);
    let b64 = encStr.replace(/-/g, "+").replace(/_/g, "/");
    const pad = b64.length % 4;
    if (pad)
      b64 += "====".slice(pad);
    const binStr = typeof atob === "function" ? atob(b64) : Buffer.from(b64, "base64").toString("binary");
    const cipherBytes = new Uint8Array(binStr.length);
    for (let i = 0; i < binStr.length; i++)
      cipherBytes[i] = binStr.charCodeAt(i);
    const w = aesKeyExpansion(keyBytes);
    const out = new Uint8Array(cipherBytes.length);
    let prev = ivBytes;
    for (let offset = 0; offset < cipherBytes.length; offset += 16) {
      const block = cipherBytes.subarray(offset, offset + 16);
      const decrypted = aesDecryptBlock(block, w);
      for (let i = 0; i < 16; i++)
        out[offset + i] = decrypted[i] ^ prev[i];
      prev = block;
    }
    const pLen = out[out.length - 1];
    const resBytes = pLen > 0 && pLen <= 16 ? out.subarray(0, out.length - pLen) : out;
    let resStr = "";
    for (let i = 0; i < resBytes.length; i++)
      resStr += String.fromCharCode(resBytes[i]);
    return decodeURIComponent(escape(resStr));
  } catch (err) {
    return "";
  }
}
function formatCholeCard(opt) {
  const raw = [opt.filename || "", opt.server || "", opt.quality || "", opt.size || "", opt.title || ""].join(" ");
  const text = raw.trim();
  let res = "1080p FHD";
  if (/\b(?:2160p|4k|uhd)\b/i.test(text))
    res = "4K UHD";
  else if (/\b(?:1080p|fhd)\b/i.test(text))
    res = "1080p FHD";
  else if (/\b(?:720p|hd)\b/i.test(text))
    res = "720p HD";
  else if (/\b(?:480p|sd)\b/i.test(text))
    res = "480p";
  const langs = [];
  if (/\bdub\b/i.test(text) || /\benglish\b/i.test(text))
    langs.push("\u{1F1EC}\u{1F1E7} English");
  if (/\bsub\b/i.test(text) || /\bjapanese\b/i.test(text))
    langs.push("\u{1F1EF}\u{1F1F5} Japanese");
  if (!langs.length && opt.defaultLang)
    langs.push(opt.defaultLang);
  const nameParts = [opt.provider || "AniZen"];
  if (opt.server)
    nameParts.push("\u{1F3F7}\uFE0F " + opt.server);
  nameParts.push(res);
  nameParts.push("HLS");
  if (langs.length)
    nameParts.push(langs.join(" + "));
  let titleParts = [opt.title || "Anime"];
  if (opt.season && opt.episode) {
    titleParts.push(`S${String(opt.season).padStart(2, "0")}E${String(opt.episode).padStart(2, "0")}`);
  } else if (opt.episode) {
    titleParts.push(`Episode ${opt.episode}`);
  }
  if (opt.audioLabel)
    titleParts.push(`[${opt.audioLabel}]`);
  return {
    name: nameParts.join(" \u2022 "),
    title: titleParts.join(" ")
  };
}
function fetchTMDBDetails(tmdbId, mediaType) {
  return __async(this, null, function* () {
    for (const key of TMDB_API_KEYS) {
      try {
        const url = `${TMDB_BASE_URL}/${mediaType === "tv" ? "tv" : "movie"}/${tmdbId}?api_key=${key}`;
        const data = yield httpGet(url);
        if (data && (data.title || data.name)) {
          return {
            title: data.title || data.name || "",
            originalTitle: data.original_title || data.original_name || "",
            year: (data.release_date || data.first_air_date || "").split("-")[0]
          };
        }
      } catch (e) {
      }
    }
    return null;
  });
}
function formatCholeCard(opt) {
  var res = opt.quality ? String(opt.quality).trim() : "1080p FHD";
  var audio = opt.audioLabel || "SUB";
  var server = opt.server || "Stream";
  var provider = opt.provider || "AniZen";
  var seasonEp = opt.season && opt.episode ? " \u2022 S" + String(opt.season).padStart(2, "0") + "E" + String(opt.episode).padStart(2, "0") : opt.episode ? " \u2022 Ep " + opt.episode : "";
  var specTags = [res, "WEB-DL", "HLS"].filter(Boolean);
  var line1 = "\u{1F3AC} " + (opt.title || "Anime") + seasonEp + " [" + specTags.join(" \u2022 ") + "]";
  var cleanTitle = (opt.title || "Anime").replace(/[^a-zA-Z0-9]+/g, ".");
  var filename = `${cleanTitle}${seasonEp ? seasonEp.replace(/[^a-zA-Z0-9]/g, ".") : ""}.1080p.HLS.${audio}-${provider}.mkv`;
  var line2 = "\u{1F4C4} " + filename;
  var line3 = "\u{1F48E} AAC 2.0 \u2022 Softsub";
  var line4 = audio === "DUB" ? "\u{1F310} \u{1F1EC}\u{1F1E7} English DUB" : "\u{1F310} \u{1F1EF}\u{1F1F5} Japanese SUB \u2022 Multi-Subs";
  var metaArr = ["\u{1F4E6} Adaptive HLS", "\u{1F3F7}\uFE0F " + server, "\u{1F517} " + provider];
  var line5 = metaArr.join(" \u2022 ");
  var body = [line1, line2, line3, line4, line5].filter(Boolean).join(" ");
  return {
    name: body,
    description: body,
    title: body,
    quality: "1080p",
    format: "m3u8",
    type: "m3u8",
    size: "Adaptive HLS",
    provider: provider.toLowerCase()
  };
}
function getStreams(tmdbId, mediaType, seasonNum = 1, episodeNum = 1) {
  return __async(this, null, function* () {
    try {
      console.log(`[AniZen] Scraping streams for TMDB:${tmdbId}, Type:${mediaType}, S:${seasonNum} E:${episodeNum}`);
      const mediaInfo = yield fetchTMDBDetails(tmdbId, mediaType);
      if (!mediaInfo || !mediaInfo.title) {
        console.log("[AniZen] Could not extract media title from TMDB");
        return [];
      }
      const queryTitle = mediaInfo.title.replace(/[:\-]/g, " ").replace(/\s+/g, " ").trim();
      const searchUrl = `${ANIZEN_API_BASE}/search?keyword=${encodeURIComponent(queryTitle)}`;
      const searchHtml = yield httpGet(searchUrl, DEFAULT_HEADERS);
      const $ = cheerio.load(searchHtml);
      let matchHref = "";
      let matchTitle = "";
      const cleanQuery = queryTitle.toLowerCase().replace(/[^a-z0-9]/g, "");
      $(".ani.items .item, .items .item, div.item").each((_, el) => {
        if (matchHref)
          return;
        const itemTitle = $(el).find(".info a.name, .info a.d-title, a.name.d-title").first().text().trim();
        const href = $(el).find("a.poster, a.name").first().attr("href");
        if (!itemTitle || !href)
          return;
        const cleanItem = itemTitle.toLowerCase().replace(/[^a-z0-9]/g, "");
        if (cleanItem.includes(cleanQuery) || cleanQuery.includes(cleanItem)) {
          matchHref = href;
          matchTitle = itemTitle;
        }
      });
      if (!matchHref) {
        const firstEl = $(".ani.items .item, .items .item, div.item").first();
        matchHref = firstEl.find("a.poster, a.name").first().attr("href") || "";
        matchTitle = firstEl.find(".info a.name, .info a.d-title, a.name.d-title").first().text().trim() || mediaInfo.title;
      }
      if (!matchHref) {
        console.log("[AniZen] No matching anime found for", queryTitle);
        return [];
      }
      const slugMatch = matchHref.match(/\/watch\/([^/]+)/);
      const slug = slugMatch ? slugMatch[1] : "";
      if (!slug)
        return [];
      const targetEp = mediaType === "tv" ? episodeNum || 1 : 1;
      const watchUrl = `${ANIZEN_API_BASE}/watch/${slug}/ep-1`;
      const watchHtml = yield httpGet(watchUrl, DEFAULT_HEADERS);
      const $w = cheerio.load(watchHtml);
      const animeId = $w("#watch-page, #watch-main, .watch-wrap, [data-id]").first().attr("data-id");
      if (!animeId)
        return [];
      const vrf = encodeURIComponent(encodeVrf(animeId));
      const epAjaxUrl = `${ANIZEN_API_BASE}/ajax/episode/list/${animeId}?vrf=${vrf}&style=default`;
      const epJson = yield httpGet(epAjaxUrl, __spreadProps(__spreadValues({}, DEFAULT_HEADERS), { "X-Requested-With": "XMLHttpRequest" }));
      if (!epJson || !epJson.result)
        return [];
      const $ep = cheerio.load(epJson.result);
      let targetEpEl = $ep(`ul.ep-range a[data-num="${targetEp}"], a[data-ids][data-num="${targetEp}"]`).first();
      if (!targetEpEl.length) {
        targetEpEl = $ep("ul.ep-range a, a[data-ids]").first();
      }
      const dataIds = targetEpEl.attr("data-ids");
      if (!dataIds)
        return [];
      const srvUrl = `${ANIZEN_API_BASE}/ajax/server/list?servers=${encodeURIComponent(dataIds)}`;
      const srvJson = yield httpGet(srvUrl, __spreadProps(__spreadValues({}, DEFAULT_HEADERS), { "X-Requested-With": "XMLHttpRequest" }));
      if (!srvJson || !srvJson.result)
        return [];
      const $s = cheerio.load(srvJson.result);
      const serverTasks = [];
      $s("div.type").each((_, typeEl) => {
        const dataType = $s(typeEl).attr("data-type") || "sub";
        $s(typeEl).find("[data-link-id]").each((_2, sEl) => {
          const linkId = $s(sEl).attr("data-link-id");
          const serverName = $s(sEl).text().trim() || "Server";
          if (linkId)
            serverTasks.push({ dataType, serverName, linkId });
        });
      });
      const streams = [];
      yield Promise.all(serverTasks.slice(0, 6).map((task) => __async(this, null, function* () {
        var _a, _b, _c, _d, _e;
        try {
          const getUrl = `${ANIZEN_API_BASE}/ajax/server?get=${encodeURIComponent(task.linkId)}`;
          const getRes = yield httpGet(getUrl, __spreadProps(__spreadValues({}, DEFAULT_HEADERS), { "X-Requested-With": "XMLHttpRequest" }));
          const iframeUrl = (_a = getRes == null ? void 0 : getRes.result) == null ? void 0 : _a.url;
          if (!iframeUrl)
            return;
          const urlObj = new URL(iframeUrl.startsWith("//") ? "https:" + iframeUrl : iframeUrl);
          const host = urlObj.host;
          const iframeHtml = yield httpGet(iframeUrl, { "User-Agent": DEFAULT_HEADERS["User-Agent"], Referer: "https://anikoto.net/" });
          const $i = cheerio.load(iframeHtml);
          const dataId = $i("#megaplay-player").attr("data-id");
          if (!dataId)
            return;
          const getSrcUrl = `https://${host}/stream/getSources?id=${dataId}&id=${dataId}`;
          const srcData = yield httpGet(getSrcUrl, { "X-Requested-With": "XMLHttpRequest", Referer: iframeUrl });
          if (!srcData)
            return;
          let streamUrl = "";
          if (srcData.enc) {
            const dec = decryptMegaPlay(srcData.enc);
            try {
              const parsed = JSON.parse(dec);
              streamUrl = parsed.file || ((_c = (_b = parsed.sources) == null ? void 0 : _b[0]) == null ? void 0 : _c.file) || (typeof parsed === "string" ? parsed : "");
            } catch (e) {
              if (dec.startsWith("http"))
                streamUrl = dec;
            }
          } else if ((_e = (_d = srcData.sources) == null ? void 0 : _d[0]) == null ? void 0 : _e.file) {
            streamUrl = srcData.sources[0].file;
          } else if (srcData.file) {
            streamUrl = srcData.file;
          }
          if (streamUrl && streamUrl.startsWith("http")) {
            const isDub = task.dataType.toLowerCase() === "dub";
            const audioLabel = isDub ? "DUB" : "SUB";
            const card = formatCholeCard({
              provider: "AniZen",
              server: task.serverName,
              quality: "1080p",
              title: mediaInfo.title,
              season: mediaType === "tv" ? seasonNum : null,
              episode: mediaType === "tv" ? targetEp : null,
              audioLabel,
              defaultLang: isDub ? "\u{1F1EC}\u{1F1E7} English" : "\u{1F1EF}\u{1F1F5} Japanese"
            });
            const subtitles = (srcData.tracks || []).filter((t) => t.file && t.kind === "captions").map((t) => ({
              name: t.label || "English",
              url: t.file,
              language: t.label ? t.label.slice(0, 3).toLowerCase() : "en"
            }));
            streams.push(__spreadProps(__spreadValues({}, card), {
              url: streamUrl,
              quality: "1080p FHD",
              size: "Unknown",
              type: "m3u8",
              provider: "anizen",
              headers: {
                "User-Agent": DEFAULT_HEADERS["User-Agent"],
                "Referer": `https://${host}/`,
                "Origin": `https://${host}`
              },
              behaviorHints: {
                proxyHeaders: {
                  request: {
                    "User-Agent": DEFAULT_HEADERS["User-Agent"],
                    "Referer": `https://${host}/`,
                    "Origin": `https://${host}`
                  }
                }
              },
              subtitles: subtitles.length > 0 ? subtitles : void 0
            }));
          }
        } catch (err) {
        }
      })));
      console.log(`[AniZen] Successfully scraped ${streams.length} stream links`);
      return streams;
    } catch (e) {
      console.error("[AniZen] Scraping error:", e.message);
      return [];
    }
  });
}
if (typeof module !== "undefined" && module.exports) {
  module.exports = { getStreams };
}
if (typeof globalThis !== "undefined") {
  globalThis.getStreams = getStreams;
}
if (typeof global !== "undefined") {
  global.getStreams = getStreams;
}

/* === CB-PROVIDERS QUALITY/LANGUAGE/EXOPLAYER STANDARDIZER v2.7.0 === */
(function () {
  var __CB_CFG = {"id":"anizen","display":"AniZen","origin":"https://anikoto.net","referer":"https://anikoto.net/","anime":true,"french":false,"defaultLang":"Japanese + English Sub"};
  var __CB_TMDB_KEY = "1865f43a0549ca50d341dd9ab8b29f49";
  var __CB_UA = "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";

  var __CB_ISO_MAP = {
    hi: "Hindi", hin: "Hindi",
    en: "English", eng: "English",
    ta: "Tamil", tam: "Tamil",
    te: "Telugu", tel: "Telugu",
    ml: "Malayalam", mal: "Malayalam",
    kn: "Kannada", kan: "Kannada",
    bn: "Bengali", ben: "Bengali",
    mr: "Marathi", mar: "Marathi",
    pa: "Punjabi", pan: "Punjabi",
    gu: "Gujarati", guj: "Gujarati",
    ur: "Urdu", urdu: "Urdu",
    ja: "Japanese", jpn: "Japanese",
    ko: "Korean", kor: "Korean",
    zh: "Chinese", zho: "Chinese", chi: "Chinese",
    es: "Spanish", spa: "Spanish",
    fr: "French", fre: "French", fra: "French",
    de: "German", ger: "German", deu: "German",
    it: "Italian", ita: "Italian",
    pt: "Portuguese", por: "Portuguese",
    ru: "Russian", rus: "Russian",
    ar: "Arabic", ara: "Arabic",
    tr: "Turkish", tur: "Turkish",
    id: "Indonesian", ind: "Indonesian",
    vi: "Vietnamese", vie: "Vietnamese",
    th: "Thai", tha: "Thai"
  };

  var __CB_LANG_RULES = [
    { label: "Hindi", rx: /\b(hindi|hinde|bollywood|hin)\b/i },
    { label: "English", rx: /\b(english|eng)\b/i },
    { label: "Tamil", rx: /\b(tamil|tam)\b/i },
    { label: "Telugu", rx: /\b(telugu|tel)\b/i },
    { label: "Malayalam", rx: /\b(malayalam|mal)\b/i },
    { label: "Kannada", rx: /\b(kannada|kan)\b/i },
    { label: "Bengali", rx: /\b(bengali|bangla|ben)\b/i },
    { label: "Marathi", rx: /\b(marathi|mar)\b/i },
    { label: "Punjabi", rx: /\b(punjabi|pan)\b/i },
    { label: "Gujarati", rx: /\b(gujarati|guj)\b/i },
    { label: "Urdu", rx: /\b(urdu|urd)\b/i },
    { label: "Japanese", rx: /\b(japanese|jpn|jap)\b/i },
    { label: "Korean", rx: /\b(korean|kor)\b/i },
    { label: "Chinese", rx: /\b(chinese|mandarin|cantonese|zho|chi)\b/i },
    { label: "Spanish", rx: /\b(spanish|espanol|castellano|latino|spa)\b/i },
    { label: "French", rx: /\b(french|francais|truefrench|vff|vfi|vfq|vf2|vf|fre|fra)\b/i },
    { label: "German", rx: /\b(german|deutsch|ger|deu)\b/i },
    { label: "Italian", rx: /\b(italian|italiano|ita)\b/i },
    { label: "Portuguese", rx: /\b(portuguese|portugues|por)\b/i },
    { label: "Russian", rx: /\b(russian|rus)\b/i },
    { label: "Arabic", rx: /\b(arabic|ara)\b/i },
    { label: "Turkish", rx: /\b(turkish|tur)\b/i },
    { label: "Indonesian", rx: /\b(indonesian|bahasa)\b/i },
    { label: "Vietnamese", rx: /\b(vietnamese|vie)\b/i },
    { label: "Thai", rx: /\b(thai|tha)\b/i }
  ];

  var __CB_QUALITY_RANK = {
    "4K": 100, "1440p": 90, "1080p": 80, "720p": 70,
    "480p": 60, "360p": 50, "240p": 40, "Auto": 30, "TS": 20, "CAM": 10
  };

  function __cbCleanJunk(s) {
    return String(s || "")
      .replace(/[\u{1F300}-\u{1FAFF}\u{2600}-\u{27BF}]/gu, " ")
      .replace(/<[^>]+>/g, " ")
      .replace(/\s+/g, " ")
      .trim();
  }

  function __cbIsPlayableUrl(url) {
    if (!url || typeof url !== "string") return false;
    var u = url.trim();
    if (!/^https?:\/\//i.test(u)) return false;
    var lower = u.toLowerCase();
    if (/^(magnet:|torrent:|tg:|intent:|javascript:)/i.test(lower)) return false;
    if (/\.(zip|rar|7z|tar|gz|iso|exe|apk|srt|vtt|ass|ssa|jpg|jpeg|png|webp|gif|svg|pdf|txt)(\?|#|$)/i.test(lower)) return false;
    if (/(\/|\.)(t\.me|telegram\.(me|org)|youtube\.com|youtu\.be|recaptcha|hcaptcha|turnstile)/i.test(lower)) return false;
    if (/\/(embed|iframe|player\.html?)(\b|\/|\?|#)/i.test(lower) && !/\.(m3u8|mp4|mkv|mpd|webm|ts)(\?|#|$)/i.test(lower)) return false;
    if (/\.(html?|php|asp|aspx)(\?|#|$)/i.test(lower) && !/\.(m3u8|mp4|mkv|mpd|webm|ts)(\?|#|$)/i.test(lower) && !/(video|stream|play|download|file|media|cdn|hubcloud|pixeldrain|workers\.dev|r2\.dev)/i.test(lower)) return false;
    return true;
  }

  function __cbDetectQuality(rawText, url) {
    var combined = [rawText || "", url || ""].join(" ");
    var quality = "Auto";
    if (/\b(2160p?|4k|uhd)\b/i.test(combined)) quality = "4K";
    else if (/\b(1440p?|2k|qhd)\b/i.test(combined)) quality = "1440p";
    else if (/\b(1080p?|fhd|full\s*hd)\b/i.test(combined)) quality = "1080p";
    else if (/\b(720p?|hdrip|hd-rip|(?<![a-z0-9])hd(?![a-z0-9]))\b/i.test(combined) && !/\b(hdhub|gokuhd|hdplay|4khd)\b/i.test(combined)) quality = "720p";
    else if (/\b(480p?|sd)\b/i.test(combined)) quality = "480p";
    else if (/\b(360p?)\b/i.test(combined)) quality = "360p";
    else if (/\b(240p?)\b/i.test(combined)) quality = "240p";
    else if (/\b(camrip|hdcam|cam)\b/i.test(combined)) quality = "CAM";
    else if (/\b(hdts|ts-rip|telesync|telecine|ts)\b/i.test(combined) && !/\.ts(\?|$)/i.test(url || "")) quality = "TS";
    else if (/\b720p?\b/i.test(url || "")) quality = "720p";
    else if (/\b1080p?\b/i.test(url || "")) quality = "1080p";

    var isHdr = /\b(hdr10\+?|hdr|dolby\s*vision|dovi|dvhe|dvh1)\b/i.test(combined);
    var label = (quality === "4K" && isHdr) ? "4K HDR" : quality;
    return { quality: quality, label: label, isHdr: isHdr };
  }

  function __cbDetectLanguages(item, rawText) {
    var found = [];
    var seen = {};
    function add(lang) {
      if (!lang) return;
      var k = lang.toLowerCase();
      if (!seen[k]) { seen[k] = true; found.push(lang); }
    }
    // Check explicit language fields first (safe ISO mapping)
    var explicitList = [];
    if (Array.isArray(item.languages)) explicitList = explicitList.concat(item.languages);
    if (item.language) explicitList.push(String(item.language));
    if (item.lang) explicitList.push(String(item.lang));
    if (item.audio) explicitList.push(String(item.audio));
    for (var i = 0; i < explicitList.length; i++) {
      var tok = String(explicitList[i] || "").trim();
      var parts = tok.split(/[+,/|&\u2022]+/);
      for (var p = 0; p < parts.length; p++) {
        var clean = parts[p].trim();
        var lower = clean.toLowerCase();
        if (__CB_ISO_MAP[lower]) add(__CB_ISO_MAP[lower]);
        else {
          for (var r = 0; r < __CB_LANG_RULES.length; r++) {
            if (__CB_LANG_RULES[r].rx.test(clean)) add(__CB_LANG_RULES[r].label);
          }
        }
      }
    }
    // Scan metadata text safely (no bare 2-letter ISO codes)
    var text = rawText || "";
    for (var r2 = 0; r2 < __CB_LANG_RULES.length; r2++) {
      if (__CB_LANG_RULES[r2].rx.test(text)) add(__CB_LANG_RULES[r2].label);
    }
    var isMulti = /\b(multi[\s._-]*(audio|lang)|all[\s._-]*lang)\b/i.test(text) || found.length >= 3;
    var isDual = /\bdual[\s._-]*audio\b/i.test(text) && found.length <= 2;
    var isDub = /\b(dubbed|dub)\b/i.test(text);
    var isSub = /\b(vostfr|eng\s*sub|english\s*sub|esub|subbed|subtitles?)\b/i.test(text);
    var isVostfr = /\bvostfr\b/i.test(text);

    var display = "";
    if (isVostfr) {
      add("French");
      display = found.indexOf("English") >= 0 ? "English + French Sub" : (__CB_CFG.anime ? "Japanese + French Sub" : "French Sub");
    } else if (isMulti && found.length >= 3) {
      display = "Multi Audio";
    } else if (found.length >= 2) {
      display = found.slice(0, 3).join(" + ") + (isSub && __CB_CFG.anime ? " Sub" : "");
    } else if (found.length === 1) {
      var single = found[0];
      if (__CB_CFG.anime && single === "Japanese") display = isSub ? "Japanese + English Sub" : "Japanese";
      else if (__CB_CFG.anime && single === "English" && isSub && !isDub) display = "Japanese + English Sub";
      else if (isDub && single !== "English") display = single + " Dubbed";
      else if (isDub && __CB_CFG.anime) display = single + " Dubbed";
      else display = single;
    } else if (isMulti) {
      display = "Multi Audio";
    } else if (isDual) {
      display = "Dual Audio";
    } else {
      display = __CB_CFG.defaultLang || "English";
      var defs = display.split(/\s*\+\s*/);
      for (var d = 0; d < defs.length; d++) {
        var dl = defs[d].replace(/\s+(Sub|Dubbed|Dub)$/i, "").trim();
        if (dl) add(dl);
      }
    }
    return { languages: found, display: display };
  }

  function __cbInferType(item, url) {
    var raw = String(item.type || "").toLowerCase();
    if (raw === "m3u8" || raw === "hls" || /\.m3u8(\?|#|$)/i.test(url)) return "hls";
    if (raw === "mpd" || raw === "dash" || /\.mpd(\?|#|$)/i.test(url)) return "dash";
    if (raw === "mkv" || /\.mkv(\?|#|$)/i.test(url)) return "mkv";
    return "mp4";
  }

  function __cbExtractSize(text) {
    var m = String(text || "").match(/(\d+(?:\.\d+)?\s*(?:GB|MB|TB))/i);
    return m ? m[1].toUpperCase().replace(/\s+/, " ") : "";
  }

  async function __cbFetchMeta(tmdbId, mediaType) {
    var isTv = String(mediaType || "movie").toLowerCase() === "tv" || String(mediaType || "").toLowerCase() === "series" || String(mediaType || "").toLowerCase() === "anime";
    var endpoint = isTv ? "tv" : "movie";
    var idStr = String(tmdbId || "").trim();
    if (!idStr || typeof fetch !== "function") return { title: "", year: "" };
    if (/^tt\d+$/i.test(idStr)) {
      try {
        var cRes = await fetch("https://v3-cinemeta.strem.io/meta/" + (isTv ? "series" : "movie") + "/" + idStr + ".json");
        if (cRes && cRes.ok) {
          var cd = await cRes.json();
          if (cd && cd.meta) return { title: String(cd.meta.name || ""), year: String(cd.meta.releaseInfo || cd.meta.year || "").slice(0, 4) };
        }
      } catch (_) {}
      return { title: "", year: "" };
    }
    try {
      var res = await fetch("https://api.tmdb.org/3/" + endpoint + "/" + encodeURIComponent(idStr) + "?api_key=" + __CB_TMDB_KEY);
      if (res && res.ok) {
        var data = await res.json();
        var t = data.title || data.name || data.original_title || data.original_name || "";
        var y = String(data.release_date || data.first_air_date || "").slice(0, 4);
        if (t) return { title: String(t), year: y };
      }
    } catch (_) {}
    return { title: "", year: "" };
  }

  function __cbMergeHeaders(item) {
    var h = {};
    var srcA = (item && item.behaviorHints && item.behaviorHints.proxyHeaders && item.behaviorHints.proxyHeaders.request) || {};
    var srcB = (item && item.headers) || {};
    var keysA = Object.keys(srcA);
    for (var i = 0; i < keysA.length; i++) {
      var ka = keysA[i];
      if (srcA[ka] !== undefined && srcA[ka] !== null && String(srcA[ka]).trim() !== "") h[ka] = String(srcA[ka]);
    }
    var keysB = Object.keys(srcB);
    for (var j = 0; j < keysB.length; j++) {
      var kb = keysB[j];
      if (srcB[kb] !== undefined && srcB[kb] !== null && String(srcB[kb]).trim() !== "") h[kb] = String(srcB[kb]);
    }
    var hasUA = Object.keys(h).some(function (k) { return k.toLowerCase() === "user-agent"; });
    if (!hasUA) h["User-Agent"] = __CB_UA;
    var hasRef = Object.keys(h).some(function (k) { return k.toLowerCase() === "referer"; });
    if (!hasRef && __CB_CFG.referer) h["Referer"] = __CB_CFG.referer;
    var hasOrig = Object.keys(h).some(function (k) { return k.toLowerCase() === "origin"; });
    if (!hasOrig && __CB_CFG.origin) h["Origin"] = __CB_CFG.origin;
    return h;
  }

  function __cbNormalize(rawList, meta, mediaType, season, episode) {
    if (!Array.isArray(rawList)) return [];
    var isTv = String(mediaType || "movie").toLowerCase() === "tv" || String(mediaType || "").toLowerCase() === "series";
    var seTag = (isTv && season != null && episode != null)
      ? ("S" + String(season).padStart(2, "0") + "E" + String(episode).padStart(2, "0"))
      : "";
    var out = [];
    var seen = {};
    for (var i = 0; i < rawList.length; i++) {
      var item = rawList[i];
      if (!item || typeof item !== "object") continue;
      var url = String(item.url || "").trim();
      if (!__cbIsPlayableUrl(url)) continue;
      if (seen[url]) continue;
      seen[url] = true;

      var rawMeta = [item.quality, item.title, item.name, item.description, item.server, item.fileName, item.filename].filter(Boolean).join(" ");
      var qInfo = __cbDetectQuality(rawMeta, url);
      var lInfo = __cbDetectLanguages(item, rawMeta);
      var streamType = __cbInferType(item, url);
      var ext = streamType === "hls" ? "m3u8" : (streamType === "dash" ? "mpd" : (streamType === "mkv" ? "mkv" : "mp4"));
      var cleanTitle = qInfo.label + " | " + lInfo.display;
      var sizeStr = item.size ? String(item.size).trim() : __cbExtractSize(rawMeta);
      var serverLabel = __cbCleanJunk(item.server || item.serverName || __CB_CFG.display) || __CB_CFG.display;
      var safeTitle = (meta && meta.title) ? meta.title : __cbCleanJunk(item.name || item.title || __CB_CFG.display);
      var safeYear = (meta && meta.year) ? meta.year : "";
      var slugTitle = safeTitle.replace(/[^a-zA-Z0-9]+/g, ".").replace(/^\.+|\.+$/g, "") || __CB_CFG.id;
      var langSlug = lInfo.languages.slice(0, 3).join(".").replace(/[^a-zA-Z0-9.]/g, "");
      var filename = slugTitle + (safeYear ? "." + safeYear : "") + (seTag ? "." + seTag : "") + "." + qInfo.quality + (langSlug ? "." + langSlug : "") + "." + ext;
      var nameLine = "\u{1F3AC} " + safeTitle + (safeYear ? " (" + safeYear + ")" : "") + (seTag ? " \u2022 " + seTag : "") + " \u{1F4C4} " + filename;
      var descParts = [safeTitle + (safeYear ? " (" + safeYear + ")" : "")];
      if (seTag) descParts.push(seTag);
      descParts.push(cleanTitle);
      if (sizeStr && sizeStr !== "Unknown") descParts.push(sizeStr);
      descParts.push("\u{1F3F7}\u{FE0F} " + serverLabel);

      var headers = __cbMergeHeaders(item);
      var normalized = {
        name: nameLine,
        title: cleanTitle,
        description: descParts.join(" \u2022 "),
        url: url,
        quality: qInfo.quality,
        language: lInfo.display,
        languages: lInfo.languages,
        type: streamType,
        server: serverLabel,
        provider: __CB_CFG.id,
        headers: headers,
        behaviorHints: {
          notWebReady: false,
          proxyHeaders: { request: headers }
        }
      };
      if (sizeStr) normalized.size = sizeStr;
      if (Array.isArray(item.subtitles) && item.subtitles.length > 0) normalized.subtitles = item.subtitles;
      out.push(normalized);
    }
    out.sort(function (a, b) {
      var ra = __CB_QUALITY_RANK[a.quality] || 30;
      var rb = __CB_QUALITY_RANK[b.quality] || 30;
      return rb - ra;
    });
    return out;
  }

  var __prevGetStreams = (typeof module !== "undefined" && module.exports && typeof module.exports.getStreams === "function")
    ? module.exports.getStreams
    : ((typeof globalThis !== "undefined" && typeof globalThis.getStreams === "function")
      ? globalThis.getStreams
      : ((typeof global !== "undefined" && typeof global.getStreams === "function") ? global.getStreams : null));

  if (typeof __prevGetStreams === "function") {
    async function getStreams(tmdbId, mediaType, season, episode, userConfig = {}) {
      void userConfig;
      try {
        var metaPromise = __cbFetchMeta(tmdbId, mediaType);
        var rawStreams = await __prevGetStreams(tmdbId, mediaType, season, episode, userConfig);
        var meta = await metaPromise;
        return __cbNormalize(rawStreams, meta, mediaType, season, episode);
      } catch (err) {
        try { console.error("[" + __CB_CFG.display + "] Error:", err && err.message ? err.message : err); } catch (_) {}
        return [];
      }
    }
    if (typeof module !== "undefined" && module.exports) {
      module.exports = Object.assign({}, module.exports, { getStreams: getStreams });
    }
    if (typeof globalThis !== "undefined") globalThis.getStreams = getStreams;
    if (typeof global !== "undefined") global.getStreams = getStreams;
  }
})();

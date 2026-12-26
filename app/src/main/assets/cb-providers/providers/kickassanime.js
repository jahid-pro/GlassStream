var KAA_BASE = "https://kaa.al";
var KAA_HLS_BASE = "https://hls.krussdomi.com/manifest";
var TMDB_API_KEY = "1865f43a0549ca50d341dd9ab8b29f49";
var CINEMETA_URL = "https://v3-cinemeta.strem.io/meta";
var UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

function formatCholeCard(opt) {
  var raw = [opt.filename || "", opt.rawText || "", opt.server || "", opt.quality || "", opt.size || "", opt.title || ""].join(" ");
  var text = raw.trim();
  var res = "1080p FHD";
  var qCheck = opt.quality ? String(opt.quality).trim() : "";
  if (/\b(?:2160p|4k|uhd)\b/i.test(qCheck) || /\b(?:2160p|4k|uhd)\b/i.test(text)) res = "4K UHD";
  else if (/\b(?:1080p|fhd)\b/i.test(qCheck) || /\b(?:1080p|fhd)\b/i.test(text)) res = "1080p FHD";
  else if (/\b(?:720p|hd)\b/i.test(qCheck) || /\b(?:720p|hd)\b/i.test(text)) res = "720p HD";
  else if (/\b(?:480p|sd)\b/i.test(qCheck) || /\b(?:480p|sd)\b/i.test(text)) res = "480p";

  var isHls = /\bm3u8\b|hls/i.test(text) || opt.type === "m3u8";
  var isDub = /\b(dub|dubbed|english|en-us)\b/i.test(text);
  var lang = isDub ? "English Dub" : "Japanese Sub";
  var srv = opt.server || "KAA";
  var badge = [res, isHls ? "HLS" : "", lang].filter(Boolean).join(" \u2022 ");
  return {
    name: opt.title ? `${opt.title} [${badge}]` : `KickAssAnime (${srv}) [${badge}]`,
    description: `${srv} \u2022 ${badge}`,
    quality: res.split(" ")[0]
  };
}

async function fetchJson(url, options = {}) {
  var headers = Object.assign({
    "User-Agent": UA,
    "Accept": "application/json, text/plain, */*",
    "Accept-Language": "en-US,en;q=0.9"
  }, options.headers || {});
  var opts = Object.assign({}, options, { headers });
  if (!opts.signal && typeof AbortSignal !== "undefined" && typeof AbortSignal.timeout === "function") {
    opts.signal = AbortSignal.timeout(10000);
  }
  var res = await fetch(url, opts);
  if (!res.ok) throw new Error(`HTTP ${res.status}: ${url}`);
  return res.json();
}

function normTitle(s) {
  return String(s || "")
    .toLowerCase()
    .normalize("NFKD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/[^a-z0-9]+/g, " ")
    .trim();
}

function titleScore(queryTitles, candidateTitles) {
  var best = 0;
  for (var qt of queryTitles) {
    var qn = normTitle(qt);
    if (!qn) continue;
    var qWords = new Set(qn.split(" ").filter(Boolean));
    for (var ct of candidateTitles) {
      var cn = normTitle(ct);
      if (!cn) continue;
      if (qn === cn) return 1.0;
      if (cn.includes(qn) || qn.includes(cn)) {
        var ratio = Math.min(qn.length, cn.length) / Math.max(qn.length, cn.length);
        if (ratio * 0.92 > best) best = ratio * 0.92;
      }
      var cWords = new Set(cn.split(" ").filter(Boolean));
      var inter = 0;
      qWords.forEach(function (w) { if (cWords.has(w)) inter++; });
      var union = qWords.size + cWords.size - inter;
      var jaccard = union > 0 ? inter / union : 0;
      if (jaccard * 0.85 > best) best = jaccard * 0.85;
    }
  }
  return best;
}

async function resolveMetadata(tmdbId, mediaType) {
  var idStr = String(tmdbId || "").trim();
  var endpoint = mediaType === "movie" ? "movie" : "tv";
  var titles = [];
  var year = null;

  if (/^\d+$/.test(idStr)) {
    try {
      var data = await fetchJson(`https://api.tmdb.org/3/${endpoint}/${idStr}?api_key=${TMDB_API_KEY}`);
      if (data.title) titles.push(data.title);
      if (data.name) titles.push(data.name);
      if (data.original_title && !/[\u3000-\u9fff]/.test(data.original_title)) titles.push(data.original_title);
      if (data.original_name && !/[\u3000-\u9fff]/.test(data.original_name)) titles.push(data.original_name);
      var dStr = data.release_date || data.first_air_date || "";
      var ym = dStr.match(/\d{4}/);
      if (ym) year = Number(ym[0]);
    } catch (_) {}
  } else if (idStr.startsWith("tt")) {
    try {
      var cType = mediaType === "movie" ? "movie" : "series";
      var cm = await fetchJson(`${CINEMETA_URL}/${cType}/${idStr}.json`);
      if (cm && cm.meta) {
        if (cm.meta.name) titles.push(cm.meta.name);
        if (cm.meta.year) year = Number(String(cm.meta.year).slice(0, 4));
      }
    } catch (_) {}
  }

  return {
    titles: Array.from(new Set(titles.filter(Boolean))),
    year
  };
}

async function kaaSearch(query) {
  try {
    var data = await fetchJson(`${KAA_BASE}/api/fsearch`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ page: 1, query })
    });
    return Array.isArray(data && data.result) ? data.result : [];
  } catch (_) {
    return [];
  }
}

async function getStreams(tmdbId, mediaType = "tv", season = 1, episode = 1) {
  try {
    var meta = await resolveMetadata(tmdbId, mediaType);
    if (!meta.titles.length) return [];

    var queries = [];
    for (var t of meta.titles.slice(0, 3)) {
      var clean = t.replace(/[^\w\s]/g, " ").replace(/\s+/g, " ").trim();
      if (clean.length >= 2) queries.push(clean);
      var words = clean.split(" ");
      if (words.length > 3) queries.push(words.slice(0, 3).join(" "));
    }
    queries = Array.from(new Set(queries)).slice(0, 4);

    var candidates = new Map();
    await Promise.all(queries.map(async function (q) {
      var res = await kaaSearch(q);
      for (var r of res) {
        if (r && r.slug && !candidates.has(r.slug)) candidates.set(r.slug, r);
      }
    }));

    if (!candidates.size) return [];

    var best = null;
    var bestScore = 0;
    candidates.forEach(function (c) {
      var s = titleScore(meta.titles, [c.title_en, c.title, c.slug]);
      if (meta.year && c.year) {
        var diff = Math.abs(meta.year - Number(c.year));
        if (diff === 0) s *= 1.15;
        else if (diff > 2) s *= 0.7;
      }
      if (mediaType === "movie" && String(c.type || "").toLowerCase() !== "movie") s *= 0.4;
      if (mediaType !== "movie" && String(c.type || "").toLowerCase() === "movie") s *= 0.4;
      if (s > bestScore) {
        bestScore = s;
        best = c;
      }
    });

    if (!best || bestScore < 0.45) return [];

    var showInfo = await fetchJson(`${KAA_BASE}/api/show/${best.slug}`);
    var targetEp = Number(episode) || 1;
    var epSlug = null;

    if (String(showInfo && showInfo.type || "").toLowerCase() === "movie" || mediaType === "movie") {
      var wm = String(showInfo && showInfo.watch_uri || "").match(/\/(ep-\d+-[a-f0-9]+)$/i);
      if (wm) epSlug = wm[1];
    }

    if (!epSlug) {
      var locales = Array.isArray(showInfo && showInfo.locales) ? showInfo.locales : [];
      var lang = locales.includes("ja-JP") ? "ja-JP" : (locales[0] || "ja-JP");
      var epPage = await fetchJson(`${KAA_BASE}/api/show/${best.slug}/episodes?ep=${targetEp}&lang=${encodeURIComponent(lang)}`);
      var eps = Array.isArray(epPage && epPage.result) ? epPage.result : [];
      var found = eps.find(function (e) { return Number(e.episode_number) === targetEp; });
      if (!found && Array.isArray(epPage && epPage.pages)) {
        for (var pg of epPage.pages) {
          if (Array.isArray(pg.eps) && pg.eps.includes(targetEp)) {
            var p2 = await fetchJson(`${KAA_BASE}/api/show/${best.slug}/episodes?ep=${pg.eps[0]}&lang=${encodeURIComponent(lang)}`);
            found = (p2 && p2.result || []).find(function (e) { return Number(e.episode_number) === targetEp; });
            if (found) break;
          }
        }
      }
      if (found && found.slug) epSlug = `ep-${found.episode_number}-${found.slug}`;
    }

    if (!epSlug) return [];

    var epData = await fetchJson(`${KAA_BASE}/api/show/${best.slug}/episode/${epSlug}`);
    var servers = Array.isArray(epData && epData.servers) ? epData.servers : [];
    if (!servers.length) return [];

    var streams = [];
    var seenUrls = new Set();
    var displayTitle = best.title_en || best.title || meta.titles[0];

    for (var srv of servers) {
      if (!srv || !srv.src) continue;
      if (/[?&]type=dash\b/i.test(String(srv.src))) continue;
      var idMatch = String(srv.src).match(/[?&]id=([^&]+)/);
      if (!idMatch) continue;
      var streamUrl = `${KAA_HLS_BASE}/${idMatch[1]}/master.m3u8`;
      if (seenUrls.has(streamUrl)) continue;
      seenUrls.add(streamUrl);

      var srvName = srv.name || srv.shortName || "KickAssAnime";
      var card = formatCholeCard({
        title: `${displayTitle}${mediaType !== "movie" ? ` S${String(season || 1).padStart(2, "0")}E${String(targetEp).padStart(2, "0")}` : ""}`,
        server: srvName,
        quality: "1080p",
        type: "m3u8",
        rawText: srv.src
      });
      var hdrs = { Referer: "https://krussdomi.com/" };
      streams.push({
        name: card.name,
        description: card.description,
        title: card.name,
        url: streamUrl,
        quality: card.quality,
        type: "m3u8",
        headers: hdrs,
        behaviorHints: {
          notWebReady: false,
          proxyHeaders: { request: hdrs }
        },
        provider: "kickassanime"
      });
    }

    return streams;
  } catch (err) {
    console.error("[KickAssAnime] Error:", err && err.message ? err.message : err);
    return [];
  }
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
  var __CB_CFG = {"id":"kickassanime","display":"KickAssAnime","origin":"https://kaa.al","referer":"https://kaa.al/","anime":true,"french":false,"defaultLang":"Japanese + English Sub"};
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

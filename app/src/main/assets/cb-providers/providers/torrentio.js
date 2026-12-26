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
var TMDB_API_KEY = "1865f43a0549ca50d341dd9ab8b29f49";
var TORRENTIO_API = "https://torrentio.strem.fun";
var PROVIDER_NAME = "Torrentio";
var HEADERS = {
  "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
  "Accept": "application/json"
};
var TRACKERS = [
  "udp://tracker.opentrackr.org:1337/announce",
  "udp://open.stealth.si:80/announce",
  "udp://tracker.torrent.eu.org:451/announce",
  "udp://tracker.bittor.pw:1337/announce"
];
function getDebridSettings() {
  var provider = "none";
  var key = "";
  try {
    var settings = null;
    if (typeof global !== "undefined" && global.SCRAPER_SETTINGS) {
      settings = global.SCRAPER_SETTINGS;
    } else if (typeof window !== "undefined" && window.SCRAPER_SETTINGS) {
      settings = window.SCRAPER_SETTINGS;
    }
    if (settings) {
      if (settings.debridProvider) {
        provider = String(settings.debridProvider).toLowerCase().trim();
      }
      if (settings.debridKey) {
        key = String(settings.debridKey).trim();
      }
    }
  } catch (err) {
    console.error("[Torrentio] Error reading settings context:", err);
  }
  return { provider, key };
}
function buildMagnet(infoHash) {
  if (!infoHash)
    return "";
  var tr = TRACKERS.map(function(t) {
    return "&tr=" + encodeURIComponent(t);
  }).join("");
  return "magnet:?xt=urn:btih:" + infoHash + tr;
}
function getDebridPathSegment() {
  var debrid = getDebridSettings();
  if (!debrid.provider || debrid.provider === "none" || !debrid.key)
    return "";
  return debrid.provider + "=" + debrid.key;
}
function getStreams(tmdbId, mediaType, season, episode) {
  return __async(this, null, function* () {
    if (mediaType === void 0) {
      mediaType = "movie";
    }
    if (season === void 0) {
      season = null;
    }
    if (episode === void 0) {
      episode = null;
    }
    var isSeries = mediaType === "tv" || mediaType === "series";
    var title = "Unknown Title";
    var year = "2026";
    var imdbId = typeof tmdbId === "string" && tmdbId.startsWith("tt") ? tmdbId : null;
    try {
      var tmdbUrl = "https://api.tmdb.org/3/" + (isSeries ? "tv" : "movie") + "/" + tmdbId + "?api_key=" + TMDB_API_KEY + "&append_to_response=external_ids";
      var tmdbRes = yield fetch(tmdbUrl).then(function(r) {
        return r.json();
      }).catch(function() {
        return null;
      });
      if (tmdbRes) {
        if (!imdbId) {
          imdbId = tmdbRes.external_ids && tmdbRes.external_ids.imdb_id || tmdbRes.imdb_id || tmdbId;
        }
        title = tmdbRes.title || tmdbRes.name || "Unknown Title";
        var dateStr = tmdbRes.release_date || tmdbRes.first_air_date || "";
        if (dateStr)
          year = dateStr.split("-")[0];
      }
    } catch (e) {
    }
    if (!imdbId)
      imdbId = tmdbId;
    var debridSegment = getDebridPathSegment();
    var debridPath = debridSegment ? debridSegment + "/" : "";
    var streamType = isSeries ? "series" : "movie";
    var streamId = isSeries ? imdbId + ":" + (season || 1) + ":" + (episode || 1) : imdbId;
    var torrentioUrl = TORRENTIO_API + "/" + debridPath + "stream/" + streamType + "/" + streamId + ".json";
    var torrentioData = yield fetch(torrentioUrl, { headers: HEADERS }).then(function(r) {
      return r.json();
    }).catch(function() {
      return null;
    });
    if (!torrentioData || !Array.isArray(torrentioData.streams) || torrentioData.streams.length === 0) {
      return [];
    }
    var results = [];
    var streamsList = torrentioData.streams.slice(0, 15);
    for (var i = 0; i < streamsList.length; i++) {
      var stream = streamsList[i];
      if (!stream)
        continue;
      var rawTitle = (stream.title || "").replace(/\n/g, " ");
      var textUpper = rawTitle.toUpperCase();
      var seederMatch = rawTitle.match(/👤\s*(\d+)/);
      var seeders = seederMatch ? seederMatch[1] : "0";
      var size = "";
      var sizeMatch = rawTitle.match(/([0-9.]+ ?[GM]B)/i);
      if (sizeMatch)
        size = sizeMatch[1].toUpperCase();
      var quality = "1080p";
      var qualityIcon = "\u{1F48E}";
      if (textUpper.includes("2160P") || textUpper.includes("4K")) {
        quality = "2160p";
        qualityIcon = "\u{1F525}";
      } else if (textUpper.includes("1080P")) {
        quality = "1080p";
        qualityIcon = "\u{1F48E}";
      } else if (textUpper.includes("720P")) {
        quality = "720p";
        qualityIcon = "\u26A1";
      } else if (textUpper.includes("480P")) {
        quality = "480p";
        qualityIcon = "\u{1F4F1}";
      }
      var lang = "English";
      if (textUpper.includes("DUAL") || textUpper.includes("DUAL-AUDIO")) {
        lang = "Dual-Audio";
      } else if (textUpper.includes("MULTI") || textUpper.includes("MULTI-AUDIO") || textUpper.includes("MULTIAUDIO")) {
        lang = "Multi-Audio";
      } else if (textUpper.includes("HINDI")) {
        lang = "Hindi";
      } else if (textUpper.includes("TAMIL")) {
        lang = "Tamil";
      } else if (textUpper.includes("TELUGU")) {
        lang = "Telugu";
      }
      var tags = [];
      if (textUpper.includes("DV") || textUpper.includes("DOLBY VISION")) {
        tags.push("DV");
      }
      if (textUpper.includes("HDR10+")) {
        tags.push("HDR10+");
      } else if (textUpper.includes("HDR10")) {
        tags.push("HDR10");
      } else if (textUpper.includes("HDR")) {
        tags.push("HDR");
      }
      if (textUpper.includes("HEVC") || textUpper.includes("X265") || textUpper.includes("H.265")) {
        tags.push("HEVC");
      }
      tags.push(lang);
      var tagsLine = tags.join(" \u2022 ");
      var sourceGroup = PROVIDER_NAME;
      var bracketMatch = rawTitle.match(/\[(.*?)\]/);
      if (bracketMatch && bracketMatch[1]) {
        var bContent = bracketMatch[1].trim();
        if (!/\d+P|HEVC|H264|WEB|BLURAY/i.test(bContent)) {
          sourceGroup = bContent;
        }
      }
      if (sourceGroup === PROVIDER_NAME) {
        if (textUpper.includes("RARBG"))
          sourceGroup = "RARBG";
        else if (textUpper.includes("YTS"))
          sourceGroup = "YTS";
        else if (textUpper.includes("THEPIRATEBAY") || textUpper.includes("TPB"))
          sourceGroup = "ThePirateBay";
        else if (textUpper.includes("1337X"))
          sourceGroup = "1337x";
        else if (textUpper.includes("EZTV"))
          sourceGroup = "EZTV";
        else if (textUpper.includes("TGX"))
          sourceGroup = "TGX";
      }
      var streamUrl = stream.url || (stream.infoHash ? buildMagnet(stream.infoHash) : "");
      var rawFilename = (stream.title || "").split("\n")[0].trim() || title + ".mkv";
      var seasonEp = isSeries && season && episode ? " \u2022 S" + String(season).padStart(2, "0") + "E" + String(episode).padStart(2, "0") : "";
      var resBadge = quality === "2160p" ? "4K UHD" : quality === "1080p" ? "1080p FHD" : quality === "720p" ? "720p HD" : "480p SD";
      var specTags = [resBadge].concat(tags.filter(function(t) {
        return t !== lang;
      })).filter(Boolean);
      var line1 = "\u{1F3AC} " + title + (year ? " (" + year + ")" : "") + seasonEp + (specTags.length ? " [" + specTags.join(" \u2022 ") + "]" : "");
      var line2 = "\u{1F4C4} " + rawFilename;
      var av = tags.filter(function(t) {
        return /dv|hdr|atmos|dts|dd/i.test(t);
      });
      var line3 = av.length ? "\u{1F48E} " + av.join(" \u2022 ") : "";
      var langTag = lang === "Dual-Audio" ? "\u{1F310} Dual-Audio" : lang === "Multi-Audio" ? "\u{1F310} Multi-Audio" : lang === "English" ? "\u{1F310} \u{1F1EC}\u{1F1E7} English" : "\u{1F310} " + lang;
      var line4 = langTag;
      var metaParts = [];
      if (size)
        metaParts.push("\u{1F4E6} " + size);
      if (seeders && seeders !== "0")
        metaParts.push("\u{1F465} " + seeders + " Seeders");
      if (sourceGroup)
        metaParts.push("\u{1F3F7}\uFE0F " + sourceGroup);
      metaParts.push("\u{1F517} " + PROVIDER_NAME);
      var line5 = metaParts.join(" \u2022 ");
      var cardTitle = [line1, line2, line3, line4, line5].filter(Boolean).join(" ");
      results.push({
        name: cardTitle,
        description: cardTitle,
        title: cardTitle,
        quality: quality === "2160p" ? "4k" : quality,
        size: size || "P2P",
        provider: "torrentio",
        url: streamUrl
      });
    }
    return results;
  });
}
function onSettings() {
  return [
    { type: "header", label: "Debrid Provider Configuration" },
    {
      type: "select",
      key: "debridProvider",
      label: "Debrid Provider",
      options: [
        { label: "None", value: "none" },
        { label: "RealDebrid", value: "realdebrid" },
        { label: "Premiumize", value: "premiumize" },
        { label: "AllDebrid", value: "alldebrid" },
        { label: "DebridLink", value: "debridlink" },
        { label: "EasyDebrid", value: "easydebrid" },
        { label: "Offcloud", value: "offcloud" },
        { label: "TorBox", value: "torbox" },
        { label: "Put.io", value: "putio" }
      ],
      default: "none"
    },
    {
      type: "text",
      isPassword: true,
      key: "debridKey",
      label: "API Key / Token",
      placeholder: "Enter your Debrid API key",
      description: "API Key or Access Token for your selected Debrid service."
    }
  ];
}
if (typeof module !== "undefined" && module.exports) {
  module.exports = { getStreams, onSettings };
}
if (typeof globalThis !== "undefined") {
  globalThis.getStreams = getStreams;
  globalThis.onSettings = onSettings;
}
if (typeof global !== "undefined") {
  global.getStreams = getStreams;
  global.onSettings = onSettings;
}

/* === CB-PROVIDERS QUALITY/LANGUAGE/EXOPLAYER STANDARDIZER v2.7.0 === */
(function () {
  var __CB_CFG = {"id":"torrentio","display":"Torrentio","origin":"https://torrentio.strem.fun","referer":"https://torrentio.strem.fun/","anime":false,"french":false,"defaultLang":"English"};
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

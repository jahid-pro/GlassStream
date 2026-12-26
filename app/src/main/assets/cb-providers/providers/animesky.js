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
const cheerio = require("cheerio-without-node-native");
const BASE_URL = "https://animesky.app";
const TMDB_API_KEYS = [
  "1865f43a0549ca50d341dd9ab8b29f49",
  "439c478a771f35c05022f9feabcca01c",
  "e49339e830e014e414c2b9a71b2d4f82"
];
const TMDB_BASE_URL = "https://api.tmdb.org/3";
const DEFAULT_HEADERS = {
  "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
  "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
  "Accept-Language": "en-US,en;q=0.9",
  "Referer": `${BASE_URL}/`
};
function normalizeTitle(str) {
  if (!str)
    return "";
  return str.toLowerCase().replace(/[^\w\s]/gi, " ").replace(/\s+/g, " ").trim();
}
function titleSimilarity(s1, s2) {
  const n1 = normalizeTitle(s1);
  const n2 = normalizeTitle(s2);
  if (!n1 || !n2)
    return 0;
  if (n1 === n2)
    return 1;
  if (n1.includes(n2) || n2.includes(n1))
    return 0.85;
  const w1 = new Set(n1.split(" ").filter(Boolean));
  const w2 = new Set(n2.split(" ").filter(Boolean));
  let intersection = 0;
  for (const w of w1) {
    if (w2.has(w))
      intersection++;
  }
  const union = (/* @__PURE__ */ new Set([...w1, ...w2])).size;
  return union > 0 ? intersection / union : 0;
}
function formatCholeCard(opt) {
  var raw = [opt.filename || "", opt.rawText || "", opt.server || "", opt.quality || "", opt.size || "", opt.title || ""].join(" ");
  var text = raw.trim();
  var res = "";
  var qCheck = opt.quality ? String(opt.quality).trim() : "";
  if (/\b(?:2160p|4k|uhd)\b/i.test(qCheck))
    res = "4K UHD";
  else if (/\b(?:1080p|fhd)\b/i.test(qCheck))
    res = "1080p FHD";
  else if (/\b(?:720p|hd)\b/i.test(qCheck))
    res = "720p HD";
  else if (/\b(?:480p|sd)\b/i.test(qCheck))
    res = "480p";
  else if (/\b(?:2160p|4k|uhd)\b/i.test(text))
    res = "4K UHD";
  else if (/\b(?:1080p|fhd)\b/i.test(text))
    res = "1080p FHD";
  else if (/\b(?:720p|hd)\b/i.test(text))
    res = "720p HD";
  else if (/\b(?:480p|sd)\b/i.test(text))
    res = "480p";
  else
    res = qCheck ? qCheck.toUpperCase() : "1080p FHD";
  var source = "WEB-DL";
  var codecs = ["HEVC"];
  var hdr = [];
  var audio = ["AAC"];
  var uniqueLangs = [];
  if (opt.defaultLang)
    uniqueLangs.push(opt.defaultLang);
  var filename = (opt.filename || "").trim();
  if (!filename || filename === opt.title) {
    var baseTitle = (opt.title || "Video").replace(/[^a-zA-Z0-9]+/g, ".");
    var yr = opt.year ? "." + opt.year : "";
    var se = opt.season && opt.episode ? ".S" + String(opt.season).padStart(2, "0") + "E" + String(opt.episode).padStart(2, "0") : "";
    var r = res ? "." + res.replace(/\s+/g, ".") : "";
    var g = opt.server ? "-" + opt.server.replace(/[\s\-_]+/g, "") : "-" + (opt.provider || "AnimeSky");
    filename = baseTitle + yr + se + r + ".WEB-DL" + g + ".mp4";
  }
  var specTags = [res, source].concat(codecs).filter(Boolean);
  var seasonEp = opt.season && opt.episode ? " \u2022 S" + String(opt.season).padStart(2, "0") + "E" + String(opt.episode).padStart(2, "0") : "";
  var line1 = "\u{1F3AC} " + (opt.title || "Unknown") + (opt.year ? " (" + opt.year + ")" : "") + seasonEp + (specTags.length ? " [" + specTags.join(" \u2022 ") + "]" : "");
  var line2 = "\u{1F4C4} " + filename;
  var av = hdr.concat(audio);
  var line3 = av.length ? "\u{1F48E} " + av.join(" \u2022 ") : "";
  var line4 = uniqueLangs.length ? "\u{1F310} " + uniqueLangs.join(" \u2022 ") : "";
  var meta = [];
  if (opt.size)
    meta.push("\u{1F4E6} " + opt.size);
  if (opt.server)
    meta.push("\u{1F3F7}\uFE0F " + opt.server);
  meta.push("\u{1F517} " + (opt.provider || "AnimeSky"));
  var line5 = meta.join(" \u2022 ");
  var body = [line1, line2, line3, line4, line5].filter(Boolean).join(" ");
  var qualitySlug = "1080p";
  if (res.indexOf("4K") !== -1 || res.indexOf("2160") !== -1)
    qualitySlug = "4k";
  else if (res.indexOf("1080") !== -1)
    qualitySlug = "1080p";
  else if (res.indexOf("720") !== -1)
    qualitySlug = "720p";
  else if (res.indexOf("480") !== -1)
    qualitySlug = "480p";
  return {
    name: body,
    description: body,
    title: body,
    quality: qualitySlug,
    size: opt.size || ""
  };
}
function getTMDBDetails(tmdbId, mediaType) {
  return __async(this, null, function* () {
    const isSeries = mediaType === "tv" || mediaType === "series";
    const endpoint = isSeries ? "tv" : "movie";
    const isImdb = typeof tmdbId === "string" && tmdbId.startsWith("tt");
    if (isImdb) {
      try {
        const cRes = yield fetch(`https://v3-cinemeta.strem.io/meta/${isSeries ? "series" : "movie"}/${tmdbId}.json`);
        if (cRes.ok) {
          const cData = yield cRes.json();
          if (cData && cData.meta && cData.meta.name) {
            return {
              title: cData.meta.name,
              originalTitle: cData.meta.name,
              year: cData.meta.year || ""
            };
          }
        }
      } catch (_) {
      }
    }
    for (const apiKey of TMDB_API_KEYS) {
      const rawUrl = `https://api.tmdb.org/3/${endpoint}/${tmdbId}?api_key=${apiKey}`;
      try {
        const res = yield fetch(rawUrl, {
          headers: { "Accept": "application/json", "User-Agent": "Mozilla/5.0" }
        });
        if (res.ok) {
          const data = yield res.json();
          const title = data.name || data.title || "";
          if (title) {
            return {
              title,
              originalTitle: data.original_name || data.original_title || title,
              year: (data.first_air_date || data.release_date || "").split("-")[0]
            };
          }
        }
      } catch (_) {
      }
    }
    return { title: "", originalTitle: "", year: "" };
  });
}
function decodeAbyssSources(url) {
  return __async(this, null, function* () {
    try {
      const cleanUrl = url.replace("https://short.icu", "https://player.abyssplayer.com");
      const reqHeaders = {
        "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36",
        "Origin": "https://playhydrax.com",
        "Referer": "https://playhydrax.com/"
      };
      const res = yield fetch(cleanUrl, { headers: reqHeaders });
      if (!res.ok)
        return [];
      const html = yield res.text();
      const match = html.match(/const\s+datas\s*=\s*"([^"]*)"/);
      if (!match || !match[1])
        return [];
      const decRes = yield fetch("https://enc-dec.app/api/dec-abyss", {
        method: "POST",
        headers: Object.assign({}, reqHeaders, { "Content-Type": "application/json" }),
        body: JSON.stringify({ text: match[1] })
      });
      if (!decRes.ok)
        return [];
      const decData = yield decRes.json();
      return decData && decData.result && decData.result.sources || [];
    } catch (_) {
      return [];
    }
  });
}
function getStreams(tmdbId, mediaType = "tv", season = 1, episode = 1) {
  return __async(this, null, function* () {
    try {
      const mediaInfo = yield getTMDBDetails(tmdbId, mediaType);
      if (!mediaInfo.title)
        return [];
      const isSeries = mediaType === "tv" || mediaType === "series";
      const s = parseInt(season) || 1;
      const e = parseInt(episode) || 1;
      const searchUrl = `${BASE_URL}/?s=${encodeURIComponent(mediaInfo.title)}`;
      const searchRes = yield fetch(searchUrl, { headers: DEFAULT_HEADERS });
      if (!searchRes.ok)
        return [];
      const searchHtml = yield searchRes.text();
      const $ = cheerio.load(searchHtml);
      const candidates = [];
      $("article").each((i, el) => {
        const itemTitle = $(el).find("h2.entry-title, .entry-title").text().trim();
        const itemHref = $(el).find("a").attr("href");
        if (itemHref && (itemHref.includes("/series/") || itemHref.includes("/movies/"))) {
          const sim = Math.max(
            titleSimilarity(mediaInfo.title, itemTitle),
            mediaInfo.originalTitle ? titleSimilarity(mediaInfo.originalTitle, itemTitle) : 0
          );
          candidates.push({ title: itemTitle, url: itemHref, isSeries: itemHref.includes("/series/"), sim });
        }
      });
      if (candidates.length === 0)
        return [];
      candidates.sort((a, b) => b.sim - a.sim);
      const matched = candidates[0];
      let targetUrl = matched.url;
      if (isSeries && matched.isSeries) {
        const seriesRes = yield fetch(matched.url, { headers: DEFAULT_HEADERS });
        if (seriesRes.ok) {
          const seriesHtml = yield seriesRes.text();
          const $s = cheerio.load(seriesHtml);
          const epPattern = new RegExp(`[\\b/-]${s}x${e}[\\b/]`, "i");
          let epLink = null;
          $s('a[href*="/episode/"]').each((i, el) => {
            const h = $s(el).attr("href");
            if (h && epPattern.test(h)) {
              epLink = h;
            }
          });
          if (!epLink) {
            const slugMatch = matched.url.match(/\/series\/([^\/]+)/);
            if (slugMatch) {
              epLink = `${BASE_URL}/episode/${slugMatch[1]}-${s}x${e}/`;
            }
          }
          if (epLink)
            targetUrl = epLink;
        }
      }
      const pageRes = yield fetch(targetUrl, { headers: DEFAULT_HEADERS });
      if (!pageRes.ok)
        return [];
      const pageHtml = yield pageRes.text();
      const $p = cheerio.load(pageHtml);
      const finalStreams = [];
      const seen = /* @__PURE__ */ new Set();
      const playerIframes = [];
      $p('iframe[src*="plyr.php"], iframe[data-src*="plyr.php"]').each((i, el) => {
        playerIframes.push($p(el).attr("src") || $p(el).attr("data-src"));
      });
      for (const pUrl of playerIframes) {
        const dataMatch = pUrl.match(/data=([^&"']+)/);
        if (dataMatch) {
          try {
            const rawB64 = decodeURIComponent(dataMatch[1]);
            let decodedStr = "";
            if (typeof atob === "function") {
              try {
                decodedStr = atob(rawB64);
              } catch (_) {
              }
            }
            if (!decodedStr && typeof Buffer !== "undefined") {
              try {
                decodedStr = Buffer.from(rawB64, "base64").toString("utf-8");
              } catch (_) {
              }
            }
            const list = JSON.parse(decodedStr);
            const decodedBatches = yield Promise.all(
              list.map((item) =>
                decodeAbyssSources(item.link).then((decSources) => ({
                  lang: item.language,
                  decSources: Array.isArray(decSources) ? decSources : []
                }))
              )
            );
            for (const batch of decodedBatches) {
              const lang = batch.lang;
              for (const ds of batch.decSources) {
                if (ds.url && !seen.has(ds.url)) {
                  seen.add(ds.url);
                  const sizeStr = ds.size ? ds.size / (1024 * 1024) > 1024 ? (ds.size / (1024 * 1024 * 1024)).toFixed(2) + " GB" : (ds.size / (1024 * 1024)).toFixed(0) + " MB" : "";
                  const langEmoji = lang === "Hindi" ? "\u{1F1EE}\u{1F1F3} Hindi" : lang === "Tamil" ? "\u{1F1EE}\u{1F1F3} Tamil" : lang === "Telugu" ? "\u{1F1EE}\u{1F1F3} Telugu" : lang === "Malayalam" ? "\u{1F1EE}\u{1F1F3} Malayalam" : lang === "English" ? "\u{1F1EC}\u{1F1E7} English" : lang === "Japanese" ? "\u{1F1EF}\u{1F1F5} Japanese" : lang;
                  const card = formatCholeCard({
                    provider: "AnimeSky",
                    title: mediaInfo.title,
                    year: mediaInfo.year,
                    season: isSeries ? s : null,
                    episode: isSeries ? e : null,
                    server: "Abyss Fast",
                    quality: ds.type || "1080p",
                    size: sizeStr,
                    defaultLang: langEmoji
                  });
                  finalStreams.push({
                    name: card.title,
                    title: card.title,
                    quality: card.quality,
                    size: card.size,
                    url: ds.url,
                    headers: {
                      "Referer": "https://playhydrax.com/",
                      "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36"
                    },
                    behaviorHints: {
                      proxyHeaders: {
                        request: {
                          "Referer": "https://playhydrax.com/",
                          "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36"
                        }
                      }
                    },
                    type: ds.url.includes(".m3u8") ? "m3u8" : "mp4",
                    provider: "animesky"
                  });
                }
              }
            }
          } catch (_) {
          }
        }
      }
      return finalStreams;
    } catch (err) {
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
  var __CB_CFG = {"id":"animesky","display":"AnimeSky","origin":"https://animesky.app","referer":"https://animesky.app/","anime":true,"french":false,"defaultLang":"Japanese + English Sub"};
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

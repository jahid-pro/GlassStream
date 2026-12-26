/* AnimeSalt Nuvio Provider - Upgraded Strict Matching, All Languages/Qualities & ExoPlayer Playback */
(function() {
  "use strict";

  const PROVIDER_ID = "animesalt";
  const PROVIDER_NAME = "AnimeSalt";
  const BASE_URL = "https://animesalt.cx";
  const TMDB_API_KEYS = [
    "1865f43a0549ca50d341dd9ab8b29f49",
    "439c478a771f35c05022f9feabcca01c",
    "e49339e830e014e414c2b9a71b2d4f82"
  ];
  const TMDB_BASE_URL = "https://api.tmdb.org/3";
  const USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36";
  const DEFAULT_HEADERS = {
    "User-Agent": USER_AGENT,
    "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
    "Accept-Language": "en-US,en;q=0.9",
    "Referer": BASE_URL + "/"
  };

  const _rawCheerio = require("cheerio-without-node-native");
  const cheerio = (_rawCheerio && _rawCheerio.default && typeof _rawCheerio.default.load === "function")
    ? _rawCheerio.default
    : _rawCheerio;

  // --- Shared Quality, Language, Matching & ExoPlayer Helpers ---
  const QUALITY_RANK = { "4K": 2160, "1440p": 1440, "1080p": 1080, "720p": 720, "480p": 480, "360p": 360, "240p": 240, "CAM": 100, "Auto": 1 };
  const LANG_MAP = {
    hin: "Hindi", hindi: "Hindi",
    tam: "Tamil", tamil: "Tamil",
    tel: "Telugu", telugu: "Telugu",
    mal: "Malayalam", malayalam: "Malayalam",
    kan: "Kannada", kannada: "Kannada",
    ben: "Bengali", bengali: "Bengali", bangla: "Bengali",
    mar: "Marathi", marathi: "Marathi",
    eng: "English", english: "English",
    jpn: "Japanese", jap: "Japanese", japanese: "Japanese",
    kor: "Korean", korean: "Korean",
    chi: "Chinese", chinese: "Chinese",
    spa: "Spanish", spanish: "Spanish",
    fra: "French", fre: "French", french: "French",
    deu: "German", ger: "German", german: "German",
    ita: "Italian", italian: "Italian",
    por: "Portuguese", portuguese: "Portuguese",
    rus: "Russian", russian: "Russian",
    ara: "Arabic", arabic: "Arabic"
  };

  function detectQualityInfo(explicitQuality, rawText, url) {
    const combined = [explicitQuality || "", rawText || "", url || ""].join(" ");
    function pickRes(text) {
      if (!text) return "";
      if (/\b(?:2160p?|4k|uhd)\b/i.test(text) || /(?:^|[^\d])2160(?:[^\d]|$)/.test(text)) return "4K";
      if (/\b(?:1440p?|2k|qhd)\b/i.test(text) || /(?:^|[^\d])1440(?:[^\d]|$)/.test(text)) return "1440p";
      if (/\b(?:1080p?|fhd)\b/i.test(text) || /(?:^|[^\d])1080(?:[^\d]|$)/.test(text)) return "1080p";
      if (/\b(?:720p?|hd)\b/i.test(text) || /(?:^|[^\d])720(?:[^\d]|$)/.test(text)) return "720p";
      if (/\b(?:480p?|sd)\b/i.test(text) || /(?:^|[^\d])480(?:[^\d]|$)/.test(text)) return "480p";
      if (/\b360p?\b/i.test(text) || /(?:^|[^\d])360(?:[^\d]|$)/.test(text)) return "360p";
      if (/\b240p?\b/i.test(text) || /(?:^|[^\d])240(?:[^\d]|$)/.test(text)) return "240p";
      if (/\b(?:hdcam|camrip|cam|hdtc|hdts|ts|tc)\b/i.test(text)) return "CAM";
      return "";
    }
    const quality = pickRes(String(explicitQuality || "")) || pickRes(combined) || "Auto";
    let hdr = "";
    if (/\b(?:dolby[\s._-]*vision|dv)\b/i.test(combined)) hdr = "DV";
    else if (/\bhdr10\+/i.test(combined)) hdr = "HDR10+";
    else if (/\bhdr10?\b/i.test(combined)) hdr = "HDR";
    return { quality, hdr, rank: QUALITY_RANK[quality] || 1 };
  }

  function detectLanguagesInfo(langHint, extraText) {
    const found = [];
    const hintStr = String(langHint || "").trim();
    if (LANG_MAP[hintStr.toLowerCase()]) found.push(LANG_MAP[hintStr.toLowerCase()]);
    const combined = [hintStr, extraText || ""].join(" ");
    for (const key of Object.keys(LANG_MAP)) {
      if (key.length < 3) continue;
      if (new RegExp("\\b" + key + "\\b", "i").test(combined)) {
        const canonical = LANG_MAP[key];
        if (!found.includes(canonical)) found.push(canonical);
      }
    }
    const isMulti = /\bmulti[\s._-]*(?:audio|lang)?\b/i.test(combined);
    const isDubbed = /\bdub(?:bed)?\b/i.test(combined);
    let label = "";
    let list = found.slice();
    if (isMulti && found.length <= 1) {
      label = "Multi Audio";
      if (!list.length) list = ["Multi Audio"];
    } else if (found.length >= 3) {
      label = "Multi Audio";
    } else if (found.length === 2) {
      label = found[0] + " + " + found[1];
    } else if (found.length === 1) {
      label = isDubbed && found[0] !== "Japanese" ? (found[0] + " Dubbed") : found[0];
    } else {
      label = "Japanese";
      list = ["Japanese"];
    }
    return { label, list };
  }

  function isDirectPlayableUrl(url) {
    if (!url || typeof url !== "string") return false;
    const u = url.trim();
    if (!/^https?:\/\//i.test(u)) return false;
    const lower = u.toLowerCase();
    if (/\.(?:zip|rar|7z|tar|gz|iso|torrent)(?:$|\?|#)/i.test(lower)) return false;
    if (/^(?:magnet:|tg:)/i.test(lower)) return false;
    if (lower.includes("t.me/") || lower.includes("/slowdown") || lower.includes("captcha") || lower.includes("youtube.com/") || lower.includes("youtu.be/")) return false;
    return true;
  }

  function normalizeTitleTokens(str) {
    return String(str || "")
      .replace(/\[[^\]]*\]/g, " ")
      .replace(/\([^)]*\)/g, " ")
      .replace(/['\u2019]/g, "")
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, " ")
      .trim()
      .split(/\s+/)
      .filter(Boolean);
  }

  function matchAnimeTitle(candidate, expected) {
    const cTokens = normalizeTitleTokens(candidate);
    const eTokens = normalizeTitleTokens(expected);
    if (!cTokens.length || !eTokens.length) return 0;
    const stripArt = (t) => (t.length > 1 && /^(?:the|a|an)$/.test(t[0])) ? t.slice(1) : t;
    if (cTokens.join(" ") === eTokens.join(" ")) return 1;
    if (stripArt(cTokens).join(" ") === stripArt(eTokens).join(" ")) return 0.96;
    const noise = new Set(["hindi", "tamil", "telugu", "english", "dub", "dubbed", "sub", "subbed", "dual", "multi", "audio", "season", "anime"]);
    const cFilt = cTokens.filter((w) => !noise.has(w)).join(" ");
    const eFilt = eTokens.filter((w) => !noise.has(w)).join(" ");
    if (cFilt && eFilt && cFilt === eFilt) return 0.92;
    return 0;
  }

  function formatSize(bytes) {
    if (!bytes || typeof bytes !== "number" || bytes <= 0) return "";
    if (bytes >= 1024 ** 3) return (bytes / (1024 ** 3)).toFixed(2) + " GB";
    return (bytes / (1024 ** 2)).toFixed(0) + " MB";
  }

  function safeDecodeBase64(b64) {
    if (typeof atob === "function") {
      try { return atob(b64); } catch (_) {}
    }
    if (typeof Buffer !== "undefined") {
      try { return Buffer.from(b64, "base64").toString("utf8"); } catch (_) {}
    }
    return "";
  }

  async function fetchWithTimeout(url, options, timeoutMs) {
    const ms = timeoutMs || 7000;
    let timer = null;
    const controller = typeof AbortController !== "undefined" ? new AbortController() : null;
    const reqOpts = Object.assign({}, options || {});
    if (controller) reqOpts.signal = controller.signal;
    const timeoutPromise = new Promise((_, reject) => {
      timer = setTimeout(() => {
        try { if (controller) controller.abort(); } catch (_) {}
        reject(new Error("Request timed out"));
      }, ms);
    });
    try {
      return await Promise.race([fetch(url, reqOpts), timeoutPromise]);
    } finally {
      if (timer) clearTimeout(timer);
    }
  }

  async function getTMDBDetails(tmdbId, mediaType) {
    const isSeries = mediaType === "tv" || mediaType === "series" || mediaType === "anime";
    const endpoint = isSeries ? "tv" : "movie";
    if (typeof tmdbId === "string" && tmdbId.startsWith("tt")) {
      try {
        const cRes = await fetchWithTimeout("https://v3-cinemeta.strem.io/meta/" + (isSeries ? "series" : "movie") + "/" + tmdbId + ".json", {}, 5000);
        if (cRes.ok) {
          const cData = await cRes.json();
          if (cData && cData.meta && cData.meta.name) {
            return { title: cData.meta.name, originalTitle: cData.meta.name, year: cData.meta.year || "" };
          }
        }
      } catch (_) {}
    }
    for (const apiKey of TMDB_API_KEYS) {
      try {
        const res = await fetchWithTimeout(TMDB_BASE_URL + "/" + endpoint + "/" + tmdbId + "?api_key=" + apiKey, {
          headers: { "Accept": "application/json", "User-Agent": USER_AGENT }
        }, 5500);
        if (res.ok) {
          const data = await res.json();
          const title = data.name || data.title || "";
          if (title) {
            return {
              title,
              originalTitle: data.original_name || data.original_title || "",
              year: (data.first_air_date || data.release_date || "").split("-")[0]
            };
          }
        }
      } catch (_) {}
    }
    return { title: "", originalTitle: "", year: "" };
  }

  async function decodeAbyssSources(url) {
    try {
      const cleanUrl = url.replace("https://short.icu", "https://player.abyssplayer.com");
      const reqHeaders = { "User-Agent": USER_AGENT, "Origin": "https://playhydrax.com", "Referer": "https://playhydrax.com/" };
      const res = await fetchWithTimeout(cleanUrl, { headers: reqHeaders }, 6500);
      if (!res.ok) return [];
      const html = await res.text();
      const match = html.match(/const\s+datas\s*=\s*"([^"]*)"/);
      if (!match || !match[1]) return [];
      const decRes = await fetchWithTimeout("https://enc-dec.app/api/dec-abyss", {
        method: "POST",
        headers: Object.assign({}, reqHeaders, { "Content-Type": "application/json" }),
        body: JSON.stringify({ text: match[1] })
      }, 6500);
      if (!decRes.ok) return [];
      const decData = await decRes.json();
      return (decData && decData.result && Array.isArray(decData.result.sources)) ? decData.result.sources : [];
    } catch (_) {
      return [];
    }
  }

  async function getStreams(tmdbId, mediaType, season, episode, userConfig = {}) {
    try {
      void userConfig;
      const isSeries = mediaType === "tv" || mediaType === "series" || mediaType === "anime";
      const s = isSeries ? (parseInt(season, 10) || 1) : null;
      const e = isSeries ? (parseInt(episode, 10) || 1) : null;

      const mediaInfo = await getTMDBDetails(tmdbId, isSeries ? "tv" : "movie");
      if (!mediaInfo.title) return [];

      const searchRes = await fetchWithTimeout(BASE_URL + "/?s=" + encodeURIComponent(mediaInfo.title), { headers: DEFAULT_HEADERS }, 7000);
      if (!searchRes.ok) return [];
      const $ = cheerio.load(await searchRes.text());
      const candidates = [];
      $("article").each((_, el) => {
        const itemTitle = $(el).find("h2.entry-title, .entry-title").text().trim();
        const itemHref = $(el).find("a").attr("href");
        if (itemHref && (itemHref.includes("/series/") || itemHref.includes("/movies/"))) {
          const score = Math.max(
            matchAnimeTitle(itemTitle, mediaInfo.title),
            mediaInfo.originalTitle ? matchAnimeTitle(itemTitle, mediaInfo.originalTitle) : 0
          );
          if (score >= 0.9) candidates.push({ title: itemTitle, url: itemHref, isSeries: itemHref.includes("/series/"), score });
        }
      });
      if (!candidates.length) return [];
      candidates.sort((a, b) => {
        const typeMatchA = isSeries ? a.isSeries : !a.isSeries;
        const typeMatchB = isSeries ? b.isSeries : !b.isSeries;
        if (typeMatchA !== typeMatchB) return typeMatchB ? 1 : -1;
        return b.score - a.score;
      });
      const matched = candidates[0];
      let targetUrl = matched.url;

      if (isSeries && matched.isSeries) {
        const seriesRes = await fetchWithTimeout(matched.url, { headers: DEFAULT_HEADERS }, 7000);
        if (seriesRes.ok) {
          const $s = cheerio.load(await seriesRes.text());
          const epPattern = new RegExp("[\\b/\\-]" + s + "x" + e + "[\\b/\\-]", "i");
          let epLink = null;
          $s('a[href*="/episode/"]').each((_, el) => {
            const h = $s(el).attr("href");
            if (h && epPattern.test(h)) epLink = h;
          });
          if (!epLink) {
            const slugMatch = matched.url.match(/\/series\/([^/]+)/);
            if (slugMatch) epLink = BASE_URL + "/episode/" + slugMatch[1] + "-" + s + "x" + e + "/";
          }
          if (epLink) targetUrl = epLink;
        }
      }

      const pageRes = await fetchWithTimeout(targetUrl, { headers: DEFAULT_HEADERS }, 7000);
      if (!pageRes.ok) return [];
      const $p = cheerio.load(await pageRes.text());
      const playerIframes = [];
      $p('iframe[src*="player.php"], iframe[data-src*="player.php"]').each((_, el) => {
        const src = $p(el).attr("src") || $p(el).attr("data-src");
        if (src) playerIframes.push(src);
      });

      const finalStreams = [];
      const seen = new Set();
      const abyssHeaders = { "Referer": "https://playhydrax.com/", "User-Agent": USER_AGENT };
      const safeTitle = mediaInfo.title.trim();
      const safeYear = mediaInfo.year ? String(mediaInfo.year).trim().slice(0, 4) : "";
      const seTag = isSeries ? ("S" + String(s).padStart(2, "0") + "E" + String(e).padStart(2, "0")) : "";
      const slugTitle = safeTitle.replace(/[^a-zA-Z0-9]+/g, ".").replace(/^\.+|\.+$/g, "") || "Anime";

      for (const pUrl of playerIframes) {
        const dataMatch = pUrl.match(/data=([^&"']+)/);
        if (!dataMatch) continue;
        try {
          const list = JSON.parse(safeDecodeBase64(decodeURIComponent(dataMatch[1])));
          if (!Array.isArray(list)) continue;
          const batches = await Promise.all(list.map((item) =>
            decodeAbyssSources(item.link).then((decSources) => ({
              lang: item.language || "",
              decSources: Array.isArray(decSources) ? decSources : []
            }))
          ));
          for (const batch of batches) {
            for (const ds of batch.decSources) {
              if (!ds || !isDirectPlayableUrl(ds.url) || seen.has(ds.url)) continue;
              seen.add(ds.url);
              const qInfo = detectQualityInfo(ds.label || ds.res || ds.type || "", "", ds.url);
              const lInfo = detectLanguagesInfo(batch.lang, "");
              const cleanTitle = (qInfo.hdr ? (qInfo.quality + " " + qInfo.hdr) : qInfo.quality) + " | " + lInfo.label;
              const sizeStr = formatSize(ds.size);
              const streamType = ds.url.toLowerCase().includes(".m3u8") ? "m3u8" : ds.url.toLowerCase().includes(".mpd") ? "dash" : "mp4";
              const langSlug = lInfo.label.replace(/[^a-zA-Z0-9]+/g, ".");
              const filename = slugTitle + (safeYear ? "." + safeYear : "") + (seTag ? "." + seTag : "") + "." + qInfo.quality + (langSlug ? "." + langSlug : "") + ".mp4";
              const nameLine = "\u{1F3AC} " + safeTitle + (safeYear ? " (" + safeYear + ")" : "") + (seTag ? " \u2022 " + seTag : "") + " \u{1F4C4} " + filename;
              const descParts = [safeTitle + (safeYear ? " (" + safeYear + ")" : "") + (seTag ? " \u2022 " + seTag : ""), cleanTitle];
              if (sizeStr) descParts.push(sizeStr);
              descParts.push("\u{1F3F7}\uFE0F Abyss " + lInfo.label);

              finalStreams.push({
                name: nameLine,
                title: cleanTitle,
                description: descParts.join(" \u2022 "),
                url: ds.url,
                quality: qInfo.quality,
                language: lInfo.label,
                languages: lInfo.list,
                server: "Abyss " + lInfo.label,
                provider: PROVIDER_ID,
                size: sizeStr,
                type: streamType,
                headers: abyssHeaders,
                behaviorHints: { proxyHeaders: { request: abyssHeaders } },
                subtitles: []
              });
            }
          }
        } catch (_) {}
      }

      finalStreams.sort((a, b) => (QUALITY_RANK[b.quality] || 0) - (QUALITY_RANK[a.quality] || 0));
      return finalStreams;
    } catch (err) {
      console.error("[AnimeSalt] Error:", err && err.message);
      return [];
    }
  }

  if (typeof module !== "undefined" && module.exports) module.exports = { getStreams };
  if (typeof globalThis !== "undefined") globalThis.getStreams = getStreams;
  if (typeof global !== "undefined") global.getStreams = getStreams;
})();

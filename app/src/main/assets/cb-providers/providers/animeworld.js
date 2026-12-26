/* AnimeWorld Nuvio Provider - Upgraded Strict Matching, All Languages/Qualities & ExoPlayer Playback */
(function() {
  "use strict";

  const PROVIDER_ID = "animeworld";
  const PROVIDER_NAME = "AnimeWorld";
  const BASE_URL = "https://watchanimeworld.one";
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
    if (LANG_MAP[hintStr.toLowerCase()]) {
      found.push(LANG_MAP[hintStr.toLowerCase()]);
    }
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
    if (lower.includes("t.me/") || lower.includes("/slowdown") || lower.includes("captcha") || lower.includes("youtube.com/") || lower.includes("youtu.be/") || lower.includes("short.icu")) return false;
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
    const cClean = cTokens.join(" ");
    const eClean = eTokens.join(" ");
    if (cClean === eClean) return 1;
    if (stripArt(cTokens).join(" ") === stripArt(eTokens).join(" ")) return 0.96;
    // Allow exact token match stripping common anime suffixes like "dub", "hindi", "sub"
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
    const isSeries = mediaType === "tv" || mediaType === "series";
    const endpoint = isSeries ? "tv" : "movie";
    for (const apiKey of TMDB_API_KEYS) {
      try {
        const res = await fetchWithTimeout(TMDB_BASE_URL + "/" + endpoint + "/" + tmdbId + "?api_key=" + apiKey, { headers: { "Accept": "application/json" } }, 5500);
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

  function buildStreamObject(opts) {
    const qInfo = detectQualityInfo(opts.quality, opts.rawText, opts.url);
    const lInfo = detectLanguagesInfo(opts.langHint, opts.rawText);
    const cleanTitle = (qInfo.hdr ? (qInfo.quality + " " + qInfo.hdr) : qInfo.quality) + " | " + lInfo.label;
    const safeTitle = String(opts.title || "Anime").trim() || "Anime";
    const safeYear = opts.year ? String(opts.year).trim().slice(0, 4) : "";
    const seTag = opts.season && opts.episode ? ("S" + String(opts.season).padStart(2, "0") + "E" + String(opts.episode).padStart(2, "0")) : "";
    const slugTitle = safeTitle.replace(/[^a-zA-Z0-9]+/g, ".").replace(/^\.+|\.+$/g, "") || "Anime";
    const langSlug = lInfo.label.replace(/[^a-zA-Z0-9]+/g, ".");
    const streamType = opts.url.toLowerCase().includes(".m3u8") ? "m3u8" : opts.url.toLowerCase().includes(".mpd") ? "dash" : "mp4";
    const filename = slugTitle + (safeYear ? "." + safeYear : "") + (seTag ? "." + seTag : "") + "." + qInfo.quality + (langSlug ? "." + langSlug : "") + ".mp4";
    const nameLine = "\u{1F3AC} " + safeTitle + (safeYear ? " (" + safeYear + ")" : "") + (seTag ? " \u2022 " + seTag : "") + " \u{1F4C4} " + filename;
    const sizeStr = opts.size || "";
    const serverStr = opts.server || PROVIDER_NAME;
    const descParts = [safeTitle + (safeYear ? " (" + safeYear + ")" : "") + (seTag ? " \u2022 " + seTag : ""), cleanTitle];
    if (sizeStr) descParts.push(sizeStr);
    descParts.push("\u{1F3F7}\uFE0F " + serverStr);
    return {
      name: nameLine,
      title: cleanTitle,
      description: descParts.join(" \u2022 "),
      url: opts.url,
      quality: qInfo.quality,
      language: lInfo.label,
      languages: lInfo.list,
      server: serverStr,
      provider: PROVIDER_ID,
      size: sizeStr,
      type: streamType,
      headers: opts.headers,
      behaviorHints: { proxyHeaders: { request: opts.headers } },
      subtitles: []
    };
  }

  async function getStreams(tmdbId, mediaType, season, episode, userConfig = {}) {
    try {
      void userConfig;
      const isSeries = mediaType === "tv" || mediaType === "series" || mediaType === "anime";
      const s = isSeries ? (parseInt(season, 10) || 1) : null;
      const e = isSeries ? (parseInt(episode, 10) || 1) : null;

      const mediaInfo = await getTMDBDetails(tmdbId, isSeries ? "tv" : "movie");
      if (!mediaInfo.title) return [];

      const sRes = await fetchWithTimeout(BASE_URL + "/?s=" + encodeURIComponent(mediaInfo.title), { headers: DEFAULT_HEADERS }, 7000);
      if (!sRes.ok) return [];
      const $s = cheerio.load(await sRes.text());
      const candidates = [];
      $s("article, .result-item, div.item, .search-post").each((_, el) => {
        const a = $s(el).find("a").first();
        const title = $s(el).find(".title, h2, h3, .entry-title").text().trim() || a.attr("title") || a.text().trim();
        const href = a.attr("href");
        if (href && (href.includes("/series/") || href.includes("/movies/"))) {
          const score = Math.max(
            matchAnimeTitle(title, mediaInfo.title),
            mediaInfo.originalTitle ? matchAnimeTitle(title, mediaInfo.originalTitle) : 0
          );
          if (score >= 0.9) candidates.push({ title, href, score, isMovieLink: href.includes("/movies/") });
        }
      });
      if (!candidates.length) return [];
      candidates.sort((a, b) => {
        const typeMatchA = isSeries ? !a.isMovieLink : a.isMovieLink;
        const typeMatchB = isSeries ? !b.isMovieLink : b.isMovieLink;
        if (typeMatchA !== typeMatchB) return typeMatchB ? 1 : -1;
        return b.score - a.score;
      });
      const best = candidates[0];
      let targetPageUrl = best.href;

      if (isSeries) {
        const seriesRes = await fetchWithTimeout(best.href, { headers: DEFAULT_HEADERS }, 7000);
        if (!seriesRes.ok) return [];
        const $p = cheerio.load(await seriesRes.text());
        const epLinks = [];
        $p('a[href*="/episode/"]').each((_, el) => {
          const href = $p(el).attr("href");
          if (href) epLinks.push({ href, text: $p(el).text().trim() });
        });
        const epRegexes = [
          new RegExp("\\b" + s + "x0?" + e + "\\b", "i"),
          new RegExp("\\bs0?" + s + "[-_e]0?" + e + "\\b", "i"),
          new RegExp("season[-_\\s]*" + s + "[-_\\s]*episode[-_\\s]*" + e + "\\b", "i")
        ];
        let matchedEp = null;
        for (const reg of epRegexes) {
          matchedEp = epLinks.find((l) => reg.test(l.href) || reg.test(l.text));
          if (matchedEp) break;
        }
        if (!matchedEp) return []; // Strict episode match — never guess wrong episode by reverse index!
        targetPageUrl = matchedEp.href;
      }

      const pageRes = await fetchWithTimeout(targetPageUrl, { headers: DEFAULT_HEADERS }, 7000);
      if (!pageRes.ok) return [];
      const pageHtml = await pageRes.text();
      const $ep = cheerio.load(pageHtml);
      const streamSources = [];

      const iframes = $ep("iframe").map((_, el) => $ep(el).attr("src") || $ep(el).attr("data-src")).get().filter(Boolean);
      for (let ifr of iframes) {
        if (ifr.startsWith("/")) ifr = BASE_URL + ifr;
        if (ifr.includes("dub-player")) {
          try {
            const dpRes = await fetchWithTimeout(ifr, { headers: Object.assign({}, DEFAULT_HEADERS, { "Referer": targetPageUrl }) }, 6000);
            const dpText = await dpRes.text();
            const cfgMatch = dpText.match(/var\s+CONFIG\s*=\s*({[\s\S]*?});/);
            if (cfgMatch) {
              const config = JSON.parse(cfgMatch[1]);
              const prefix = config.prefix || "https://player.abyssplayer.com/";
              const ready = config.ready || {};
              for (const [lKey, fileCode] of Object.entries(ready)) {
                if (fileCode) {
                  const langName = LANG_MAP[lKey.toLowerCase()] || lKey.toUpperCase();
                  streamSources.push({ url: prefix + fileCode, server: "Abyss " + langName, lang: langName, isAbyss: true });
                }
              }
            }
          } catch (_) {}
        } else if (ifr.includes("zephyrix.org")) {
          streamSources.push({ url: ifr, server: "Zephyrix", lang: "Multi Audio", isZephyrix: true });
        }
      }

      const player1Match = pageHtml.match(/player1\.php\?data=([a-zA-Z0-9+=/]+)/);
      if (player1Match) {
        try {
          const list = JSON.parse(safeDecodeBase64(player1Match[1]));
          if (Array.isArray(list)) {
            for (const item of list) {
              if (item && item.link) {
                const langLabel = item.language || "";
                streamSources.push({
                  url: item.link,
                  server: langLabel ? ("Server " + langLabel) : "Cloud Player",
                  lang: langLabel,
                  isAbyss: item.link.includes("short.icu") || item.link.includes("abyssplayer")
                });
              }
            }
          }
        } catch (_) {}
      }

      if (!streamSources.length) return [];
      const finalStreams = [];
      const seen = new Set();

      await Promise.all(streamSources.map(async (src) => {
        if (src.isZephyrix) {
          try {
            const hashMatch = src.url.match(/\/video\/([a-zA-Z0-9]+)/);
            if (!hashMatch) return;
            const hash = hashMatch[1];
            const zRes = await fetchWithTimeout("https://play.zephyrix.org/player/index.php?data=" + hash + "&do=getVideo", {
              method: "POST",
              headers: {
                "User-Agent": USER_AGENT,
                "X-Requested-With": "XMLHttpRequest",
                "Content-Type": "application/x-www-form-urlencoded",
                "Referer": src.url
              },
              body: "hash=" + hash + "&r=" + encodeURIComponent(BASE_URL + "/")
            }, 6000);
            if (!zRes.ok) return;
            const zData = await zRes.json();
            const zUrl = zData && (zData.securedLink || zData.videoSource);
            if (isDirectPlayableUrl(zUrl) && !seen.has(zUrl)) {
              seen.add(zUrl);
              finalStreams.push(buildStreamObject({
                title: mediaInfo.title,
                year: mediaInfo.year,
                season: s,
                episode: e,
                url: zUrl,
                quality: (zData.quality || zData.label || ""),
                langHint: src.lang,
                rawText: src.server,
                server: src.server,
                headers: { "Referer": "https://play.zephyrix.org/", "User-Agent": USER_AGENT }
              }));
            }
          } catch (_) {}
        } else if (src.isAbyss) {
          const decSources = await decodeAbyssSources(src.url);
          for (const ds of decSources) {
            if (ds && isDirectPlayableUrl(ds.url) && !seen.has(ds.url)) {
              seen.add(ds.url);
              finalStreams.push(buildStreamObject({
                title: mediaInfo.title,
                year: mediaInfo.year,
                season: s,
                episode: e,
                url: ds.url,
                quality: ds.label || ds.res || ds.type || "",
                langHint: src.lang,
                rawText: [src.server, ds.label, ds.type].filter(Boolean).join(" "),
                size: formatSize(ds.size),
                server: src.server,
                headers: { "Referer": "https://playhydrax.com/", "User-Agent": USER_AGENT }
              }));
            }
          }
        }
      }));

      finalStreams.sort((a, b) => (QUALITY_RANK[b.quality] || 0) - (QUALITY_RANK[a.quality] || 0));
      return finalStreams;
    } catch (err) {
      console.error("[AnimeWorld] Error:", err && err.message);
      return [];
    }
  }

  if (typeof module !== "undefined" && module.exports) module.exports = { getStreams };
  if (typeof globalThis !== "undefined") globalThis.getStreams = getStreams;
  if (typeof global !== "undefined") global.getStreams = getStreams;
})();

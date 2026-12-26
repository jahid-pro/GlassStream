/* Castle Nuvio Provider - Upgraded Multi-Quality, Multi-Language & Strict Matching */
(function() {
  "use strict";

  const PROVIDER_ID = "castle";
  const PROVIDER_NAME = "Castle";
  const TMDB_API_KEY = "1865f43a0549ca50d341dd9ab8b29f49";
  const TMDB_BASE_URL = "https://api.tmdb.org/3";
  const CASTLE_BASE = "https://api.hlowb.com";
  const PKG = "com.external.castle";
  const CHANNEL = "IndiaA";
  const CLIENT = "1";
  const LANG = "en-US";
  const API_HEADERS = {
    "User-Agent": "okhttp/4.9.3",
    "Accept": "application/json",
    "Accept-Language": "en-US,en;q=0.9",
    "Connection": "Keep-Alive",
    "Referer": CASTLE_BASE
  };
  const PLAYBACK_HEADERS = {
    "User-Agent": "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Mobile Safari/537.36",
    "Accept": "video/webm,video/ogg,video/*;q=0.9,application/ogg;q=0.7,audio/*;q=0.6,*/*;q=0.5",
    "Accept-Language": "en-US,en;q=0.9",
    "Accept-Encoding": "identity",
    "Connection": "keep-alive",
    "Referer": CASTLE_BASE + "/"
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
    { name: "Japanese", re: /\b(?:japanese|jpn|jap)\b/i },
    { name: "Korean", re: /\b(?:korean|kor)\b/i },
    { name: "Chinese", re: /\b(?:chinese|mandarin|cantonese|chi|zho)\b/i },
    { name: "Spanish", re: /\b(?:spanish|espanol|latino|spa|esp)\b/i },
    { name: "French", re: /\b(?:french|francais|fra|fre|vff|vf|vostfr)\b/i },
    { name: "German", re: /\b(?:german|deutsch|deu|ger)\b/i },
    { name: "Italian", re: /\b(?:italian|italiano|ita)\b/i },
    { name: "Portuguese", re: /\b(?:portuguese|portugues|por)\b/i },
    { name: "Russian", re: /\b(?:russian|rus)\b/i },
    { name: "Arabic", re: /\b(?:arabic|ara)\b/i },
    { name: "Turkish", re: /\b(?:turkish|tur)\b/i },
    { name: "Indonesian", re: /\b(?:indonesian|indo|ind)\b/i },
    { name: "Vietnamese", re: /\b(?:vietnamese|vie)\b/i },
    { name: "Thai", re: /\b(?:thai|tha)\b/i }
  ];
  const ISO_MAP = {
    hi: "Hindi", en: "English", ta: "Tamil", te: "Telugu", ml: "Malayalam",
    kn: "Kannada", bn: "Bengali", mr: "Marathi", pa: "Punjabi", gu: "Gujarati",
    ur: "Urdu", ja: "Japanese", ko: "Korean", zh: "Chinese", es: "Spanish",
    fr: "French", de: "German", it: "Italian", pt: "Portuguese", ru: "Russian",
    ar: "Arabic", tr: "Turkish", id: "Indonesian", vi: "Vietnamese", th: "Thai"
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
      const iso = ISO_MAP[part.trim().toLowerCase()];
      if (iso && !found.includes(iso)) found.push(iso);
    }
    for (const rule of LANG_RULES) {
      if (rule.re.test(fullText) && !found.includes(rule.name)) found.push(rule.name);
    }
    const isMulti = /\bmulti[\s._-]*(?:audio|lang)?\b/i.test(fullText);
    const isDual = /\bdual[\s._-]*audio\b/i.test(fullText);
    const isDubbed = /\b(?:dubbed|dub)\b/i.test(fullText);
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
      label = isDubbed ? (found[0] + " Dubbed") : found[0];
    } else if (isDual) {
      label = "Dual Audio";
      list = ["Dual Audio"];
    } else {
      label = "Original Audio";
      list = ["Original Audio"];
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
      .toLowerCase()
      .replace(/\[[^\]]*\]/g, " ")
      .replace(/\([^)]*\)/g, " ")
      .replace(/['\u2019]/g, "")
      .replace(/[^a-z0-9]+/g, " ")
      .trim()
      .split(/\s+/)
      .filter(Boolean);
  }

  function matchCastleTitle(candidateTitle, expectedTitle, candidateYear, expectedYear, mediaType) {
    const cTokens = normalizeTitleTokens(candidateTitle);
    const eTokens = normalizeTitleTokens(expectedTitle);
    if (!cTokens.length || !eTokens.length) return 0;
    const stripArt = (t) => (t.length > 1 && /^(?:the|a|an)$/.test(t[0])) ? t.slice(1) : t;
    const cClean = cTokens.join(" ");
    const eClean = eTokens.join(" ");
    const cNoArt = stripArt(cTokens).join(" ");
    const eNoArt = stripArt(eTokens).join(" ");
    let score = 0;
    if (cClean === eClean) score = 100;
    else if (cNoArt === eNoArt) score = 95;
    else {
      const stripLang = new Set(["hindi", "english", "tamil", "telugu", "malayalam", "kannada", "bengali", "dub", "dubbed", "dual", "multi", "audio", "season", "hd", "4k", "uhd", "movie"]);
      const cf = cTokens.filter((w) => !stripLang.has(w)).join(" ");
      const ef = eTokens.filter((w) => !stripLang.has(w)).join(" ");
      if (cf && ef && (cf === ef || stripArt(cf.split(" ")).join(" ") === eNoArt)) score = 88;
      else return 0;
    }
    const ey = parseInt(String(expectedYear || ""), 10);
    const cy = parseInt(String(candidateYear || ""), 10);
    if (!isNaN(ey) && ey > 1900 && !isNaN(cy) && cy > 1900) {
      if (cy === ey) score += 35;
      else if (mediaType === "tv" && cy >= ey && cy <= ey + 12) score += 20;
      else if (Math.abs(cy - ey) <= 1) score += 25;
      else score -= 45;
    }
    return score;
  }

  function formatSize(sizeValue) {
    if (typeof sizeValue !== "number" || sizeValue <= 0) return "";
    if (sizeValue >= 1e9) return (sizeValue / 1e9).toFixed(2) + " GB";
    return (sizeValue / 1e6).toFixed(0) + " MB";
  }

  function buildStreamObject(opts) {
    const qInfo = detectQualityInfo(opts.quality, opts.rawText, opts.url);
    const lInfo = detectLanguagesInfo(opts.languageHint || "", opts.rawText || "");
    const cleanTitle = (qInfo.hdr ? (qInfo.quality + " " + qInfo.hdr) : qInfo.quality) + " | " + lInfo.label;
    const safeTitle = String(opts.title || "Video").trim() || "Video";
    const safeYear = opts.year ? String(opts.year).trim().slice(0, 4) : "";
    const isSeries = opts.season > 0 && opts.episode > 0;
    const seTag = isSeries ? ("S" + String(opts.season).padStart(2, "0") + "E" + String(opts.episode).padStart(2, "0")) : "";
    const slugTitle = safeTitle.replace(/[^a-zA-Z0-9]+/g, ".").replace(/^\.+|\.+$/g, "") || "Video";
    const langSlug = lInfo.label.replace(/[^a-zA-Z0-9]+/g, ".");
    const streamType = opts.url.toLowerCase().includes(".m3u8") ? "m3u8" : opts.url.toLowerCase().includes(".mpd") ? "dash" : opts.url.toLowerCase().includes(".mkv") ? "mkv" : "mp4";
    const filename = slugTitle + (safeYear ? "." + safeYear : "") + (seTag ? "." + seTag : "") + "." + qInfo.quality + (langSlug ? "." + langSlug : "") + "." + (streamType === "mkv" ? "mkv" : "mp4");
    const nameLine = "\u{1F3AC} " + safeTitle + (safeYear ? " (" + safeYear + ")" : "") + (seTag ? " \u2022 " + seTag : "") + " \u{1F4C4} " + filename;
    const sizeStr = opts.size || "";
    const serverStr = opts.server || "Castle CDN";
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
      headers: PLAYBACK_HEADERS,
      behaviorHints: { proxyHeaders: { request: PLAYBACK_HEADERS } },
      subtitles: Array.isArray(opts.subtitles) ? opts.subtitles : []
    };
  }

  async function fetchWithTimeout(url, options, timeoutMs) {
    const ms = timeoutMs || 8000;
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

  async function makeRequest(url, options) {
    const opts = options || {};
    const res = await fetchWithTimeout(url, {
      method: opts.method || "GET",
      headers: Object.assign({}, API_HEADERS, opts.headers || {}),
      body: opts.body
    }, 8000);
    if (!res.ok) throw new Error("HTTP " + res.status);
    return res;
  }

  async function extractCipherFromResponse(response) {
    const trimmed = (await response.text()).trim();
    if (!trimmed) throw new Error("Empty response");
    try {
      const json = JSON.parse(trimmed);
      if (json && typeof json.data === "string") return json.data.trim();
    } catch (_) {}
    return trimmed;
  }

  function extractDataBlock(obj) {
    return (obj && obj.data && typeof obj.data === "object") ? obj.data : (obj || {});
  }

  async function getTMDBDetails(tmdbId, mediaType) {
    const isSeries = mediaType === "tv" || mediaType === "series";
    const endpoint = isSeries ? "tv" : "movie";
    const url = TMDB_BASE_URL + "/" + endpoint + "/" + tmdbId + "?api_key=" + TMDB_API_KEY + "&append_to_response=external_ids";
    const response = await fetchWithTimeout(url, { headers: { "Accept": "application/json" } }, 6000);
    if (!response.ok) throw new Error("TMDB error " + response.status);
    const data = await response.json();
    const title = isSeries ? (data.name || data.original_name) : (data.title || data.original_title);
    const releaseDate = isSeries ? data.first_air_date : data.release_date;
    const year = releaseDate ? parseInt(releaseDate.split("-")[0], 10) : null;
    return { title, originalTitle: data.original_title || data.original_name || "", year, tmdbId };
  }

  async function decryptCastle(encryptedB64, securityKeyB64) {
    let CryptoJSLib = (typeof global !== "undefined" && global.CryptoJS) ? global.CryptoJS : null;
    if (!CryptoJSLib) {
      try { CryptoJSLib = require("crypto-js"); } catch (_) {}
    }
    if (CryptoJSLib) {
      const CASTLE_SUFFIX = "T!BgJB";
      const securityKeyWords = CryptoJSLib.enc.Base64.parse(securityKeyB64);
      const suffixWords = CryptoJSLib.enc.Utf8.parse(CASTLE_SUFFIX);
      const keyMaterial = securityKeyWords.concat(suffixWords);
      let finalKey;
      if (keyMaterial.sigBytes < 16) {
        const padding = CryptoJSLib.lib.WordArray.create(new Array(16 - keyMaterial.sigBytes).fill(0), 16 - keyMaterial.sigBytes);
        finalKey = keyMaterial.concat(padding);
      } else if (keyMaterial.sigBytes > 16) {
        finalKey = CryptoJSLib.lib.WordArray.create(keyMaterial.words.slice(0, 4), 16);
      } else {
        finalKey = keyMaterial;
      }
      const decrypted = CryptoJSLib.AES.decrypt(encryptedB64, finalKey, {
        iv: finalKey,
        mode: CryptoJSLib.mode.CBC,
        padding: CryptoJSLib.pad.Pkcs7
      });
      const result = decrypted.toString(CryptoJSLib.enc.Utf8);
      if (result) return result;
    }
    if (typeof require === "function") {
      const nodeCrypto = require("crypto");
      const keyBuf = Buffer.concat([Buffer.from(securityKeyB64, "base64"), Buffer.from("T!BgJB", "utf8")]);
      const finalKeyBuf = Buffer.alloc(16, 0);
      keyBuf.copy(finalKeyBuf, 0, 0, Math.min(16, keyBuf.length));
      const decipher = nodeCrypto.createDecipheriv("aes-128-cbc", finalKeyBuf, finalKeyBuf);
      let plain = decipher.update(encryptedB64, "base64", "utf8");
      plain += decipher.final("utf8");
      if (plain) return plain;
    }
    throw new Error("Decryption failed");
  }

  async function getSecurityKey() {
    const url = CASTLE_BASE + "/v0.1/system/getSecurityKey/1?channel=" + CHANNEL + "&clientType=" + CLIENT + "&lang=" + LANG;
    const response = await makeRequest(url);
    const data = await response.json();
    if (data.code !== 200 || !data.data) throw new Error("Security key API error");
    return data.data;
  }

  async function searchCastle(securityKey, keyword, page, size) {
    const query = "channel=" + CHANNEL + "&clientType=" + CLIENT + "&keyword=" + encodeURIComponent(keyword) + "&lang=" + LANG + "&mode=1&packageName=" + PKG + "&page=" + (page || 1) + "&size=" + (size || 30);
    const url = CASTLE_BASE + "/film-api/v1.1.0/movie/searchByKeyword?" + query;
    const response = await makeRequest(url);
    const cipher = await extractCipherFromResponse(response);
    return JSON.parse(await decryptCastle(cipher, securityKey));
  }

  async function getDetails(securityKey, movieId) {
    const url = CASTLE_BASE + "/film-api/v1.9.9/movie?channel=" + CHANNEL + "&clientType=" + CLIENT + "&lang=" + LANG + "&movieId=" + movieId + "&packageName=" + PKG;
    const response = await makeRequest(url);
    const cipher = await extractCipherFromResponse(response);
    return JSON.parse(await decryptCastle(cipher, securityKey));
  }

  async function fetchVideoApi(securityKey, movieId, episodeId, languageId, resolution) {
    const url = CASTLE_BASE + "/film-api/v2.0.1/movie/getVideo2?clientType=" + CLIENT + "&packageName=" + PKG + "&channel=" + CHANNEL + "&lang=" + LANG;
    const body = {
      mode: "1",
      appMarket: "GuanWang",
      clientType: CLIENT,
      woolUser: "false",
      apkSignKey: "ED0955EB04E67A1D9F3305B95454FED485261475",
      androidVersion: "13",
      movieId: String(movieId),
      episodeId: String(episodeId),
      isNewUser: "true",
      resolution: String(resolution),
      packageName: PKG
    };
    if (languageId != null) body.languageId = String(languageId);
    const response = await makeRequest(url, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(body)
    });
    const cipher = await extractCipherFromResponse(response);
    return JSON.parse(await decryptCastle(cipher, securityKey));
  }

  async function findCastleMovieId(securityKey, tmdbInfo, mediaType) {
    const queries = tmdbInfo.year ? [tmdbInfo.title + " " + tmdbInfo.year, tmdbInfo.title] : [tmdbInfo.title];
    if (tmdbInfo.originalTitle && tmdbInfo.originalTitle !== tmdbInfo.title) queries.push(tmdbInfo.originalTitle);
    for (const q of queries) {
      try {
        const searchResult = await searchCastle(securityKey, q);
        const rows = (extractDataBlock(searchResult).rows) || [];
        let bestId = null;
        let bestScore = 0;
        for (const item of rows) {
          const itemTitle = item.title || item.name || "";
          const itemYear = item.publishYear || item.year || (item.releaseDate ? String(item.releaseDate).slice(0, 4) : null);
          const score = Math.max(
            matchCastleTitle(itemTitle, tmdbInfo.title, itemYear, tmdbInfo.year, mediaType),
            tmdbInfo.originalTitle ? matchCastleTitle(itemTitle, tmdbInfo.originalTitle, itemYear, tmdbInfo.year, mediaType) : 0
          );
          if (score > bestScore) {
            const id = item.id || item.redirectId || item.redirectIdStr;
            if (id) {
              bestScore = score;
              bestId = String(id);
            }
          }
        }
        if (bestId && bestScore >= 75) return bestId;
      } catch (_) {}
    }
    return null;
  }

  function resolutionToQuality(resolution) {
    return { 1: "480p", 2: "720p", 3: "1080p", 4: "4K" }[resolution] || "";
  }

  function processVideoResponse(videoData, mediaInfo, seasonNum, episodeNum, resolution, languageName, seenUrls) {
    const streams = [];
    const data = extractDataBlock(videoData);
    const subs = [];
    if (Array.isArray(data.subtitles)) {
      data.subtitles.forEach((sub) => {
        if (sub && sub.url) {
          subs.push({
            url: sub.url,
            lang: sub.abbreviate || "en",
            label: sub.title || sub.abbreviate || "Subtitle"
          });
        }
      });
    }
    const defaultQuality = resolutionToQuality(resolution);
    const serverTag = languageName ? ("Castle " + languageName) : "Castle CDN";

    if (Array.isArray(data.videos) && data.videos.length > 0) {
      for (const video of data.videos) {
        const vUrl = (video && video.url) || data.videoUrl;
        if (!isDirectPlayableUrl(vUrl) || seenUrls.has(vUrl)) continue;
        seenUrls.add(vUrl);
        const rawQual = video.resolutionDescription || video.resolution || defaultQuality;
        streams.push(buildStreamObject({
          title: mediaInfo.title,
          year: mediaInfo.year,
          season: seasonNum,
          episode: episodeNum,
          url: vUrl,
          quality: rawQual,
          languageHint: languageName,
          rawText: [video.resolutionDescription, languageName].filter(Boolean).join(" "),
          size: formatSize(video.size || data.size),
          server: serverTag,
          subtitles: subs
        }));
      }
    } else if (isDirectPlayableUrl(data.videoUrl) && !seenUrls.has(data.videoUrl)) {
      seenUrls.add(data.videoUrl);
      streams.push(buildStreamObject({
        title: mediaInfo.title,
        year: mediaInfo.year,
        season: seasonNum,
        episode: episodeNum,
        url: data.videoUrl,
        quality: defaultQuality,
        languageHint: languageName,
        rawText: [defaultQuality, languageName].filter(Boolean).join(" "),
        size: formatSize(data.size),
        server: serverTag,
        subtitles: subs
      }));
    }
    return streams;
  }

  async function getStreams(tmdbId, mediaType, seasonNum, episodeNum, userConfig) {
    try {
      void userConfig;
      const isSeries = mediaType === "tv" || mediaType === "series";
      const sNum = isSeries ? (parseInt(seasonNum, 10) || 1) : null;
      const eNum = isSeries ? (parseInt(episodeNum, 10) || 1) : null;

      const tmdbInfo = await getTMDBDetails(tmdbId, isSeries ? "tv" : "movie");
      if (!tmdbInfo || !tmdbInfo.title) return [];

      const securityKey = await getSecurityKey();
      const movieId = await findCastleMovieId(securityKey, tmdbInfo, isSeries ? "tv" : "movie");
      if (!movieId) return [];

      let details = await getDetails(securityKey, movieId);
      let currentMovieId = movieId;
      if (isSeries && sNum) {
        const seasons = extractDataBlock(details).seasons || [];
        const seasonObj = seasons.find((s) => Number(s.number) === sNum);
        if (seasonObj && seasonObj.movieId && String(seasonObj.movieId) !== String(movieId)) {
          details = await getDetails(securityKey, String(seasonObj.movieId));
          currentMovieId = String(seasonObj.movieId);
        }
      }

      const episodes = extractDataBlock(details).episodes || [];
      let episodeObj = null;
      if (isSeries && eNum) {
        episodeObj = episodes.find((e) => Number(e.number) === eNum) || null;
      } else if (episodes.length > 0) {
        episodeObj = episodes[0];
      }
      if (!episodeObj || !episodeObj.id) return [];

      const episodeId = String(episodeObj.id);
      const tracks = Array.isArray(episodeObj.tracks) ? episodeObj.tracks : [];
      // Request ALL available resolutions instead of hardcoding resolution=2 (720p only!)
      const resolutions = [4, 3, 2, 1];
      const allStreams = [];
      const seenUrls = new Set();

      const indivTracks = tracks.filter((t) => t && t.existIndividualVideo && t.languageId);
      if (indivTracks.length > 0) {
        for (const track of indivTracks) {
          const langName = track.languageName || track.abbreviate || "";
          await Promise.all(resolutions.map(async (resCode) => {
            try {
              const videoData = await fetchVideoApi(securityKey, currentMovieId, episodeId, track.languageId, resCode);
              const found = processVideoResponse(videoData, tmdbInfo, sNum, eNum, resCode, langName, seenUrls);
              if (found.length) allStreams.push(...found);
            } catch (_) {}
          }));
        }
      }

      // Always also query shared multi-audio v2 endpoint across resolutions so we don't miss tracks/qualities
      const fallbackLangLabel = tracks.length > 1
        ? tracks.map((t) => t.languageName || t.abbreviate || "").filter(Boolean).join(" + ")
        : (tracks[0] ? (tracks[0].languageName || tracks[0].abbreviate || "") : "");
      if (allStreams.length === 0 || indivTracks.length === 0) {
        await Promise.all(resolutions.map(async (resCode) => {
          try {
            const videoData = await fetchVideoApi(securityKey, currentMovieId, episodeId, null, resCode);
            const found = processVideoResponse(videoData, tmdbInfo, sNum, eNum, resCode, fallbackLangLabel, seenUrls);
            if (found.length) allStreams.push(...found);
          } catch (_) {}
        }));
      }

      allStreams.sort((a, b) => (QUALITY_RANK[b.quality] || 0) - (QUALITY_RANK[a.quality] || 0));
      return allStreams;
    } catch (err) {
      console.error("[Castle] Error:", err && err.message);
      return [];
    }
  }

  if (typeof module !== "undefined" && module.exports) module.exports = { getStreams };
  if (typeof globalThis !== "undefined") globalThis.getStreams = getStreams;
  if (typeof global !== "undefined") global.getStreams = getStreams;
})();

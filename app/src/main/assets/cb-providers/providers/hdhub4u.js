/* HDHub4u Nuvio Provider - Upgraded Quality/Language Tracking, Vidstack Fix, Strict Matching & Full Failover */
(function() {
  "use strict";

  const PROVIDER_ID = "hdhub4u";
  const PROVIDER_NAME = "HDHub4u";
  const TMDB_API_KEY = "1865f43a0549ca50d341dd9ab8b29f49";
  const TMDB_BASE_URL = "https://api.tmdb.org/3";
  let MAIN_URL = "https://new17.hdhub4u.cl";
  const DOMAINS_URL = "https://cdn.jsdelivr.net/gh/phisher98/TVVVV@main/domains.json";
  const DOMAIN_CACHE_TTL = 4 * 60 * 60 * 1000;
  let domainCacheTimestamp = 0;
  const USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36";
  const HEADERS = { "User-Agent": USER_AGENT, "Cookie": "xla=s4t", "Referer": MAIN_URL + "/" };

  const _cheerioRaw = require("cheerio-without-node-native");
  const cheerio = (_cheerioRaw && _cheerioRaw.default && typeof _cheerioRaw.default.load === "function")
    ? _cheerioRaw.default
    : _cheerioRaw;

  function loadCryptoJS() {
    if (typeof global !== "undefined" && global.CryptoJS) return global.CryptoJS;
    try { return require("crypto-js"); } catch (_) {}
    return null;
  }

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
    const fullText = Array.prototype.slice.call(arguments).filter(Boolean).join(" ").replace(/4khdhub|hdhub4u/gi, "");
    const found = [];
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
    if (
      lower.includes("t.me/") ||
      lower.includes("telegram.") ||
      lower.includes("gpdl") ||
      lower.includes("pixel.hubcloud.ist") ||
      lower.includes("pixeldrain.dev") ||
      lower.includes("gamerxyt.com") ||
      lower.includes("/slowdown") ||
      lower.includes("captcha") ||
      lower.includes("youtube.com/") ||
      lower.includes("youtu.be/")
    ) return false;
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

  function extractReleaseTitleTokens(str) {
    const head = String(str || "").split(/\b(?:season\s*\d+|s\d{1,2}(?:e\d{1,3})?|\d{3,4}p|4k|uhd|fhd|web-?dl|webrip|bluray|hdrip|hdcam|cam|19\d{2}|20\d{2})\b/i)[0];
    return normalizeTitleTokens(head);
  }

  function findBestTitleMatch(mediaInfo, searchResults, mediaType, season) {
    if (!searchResults || !searchResults.length) return null;
    const stripArt = (t) => (t.length > 1 && /^(?:the|a|an)$/.test(t[0])) ? t.slice(1) : t;
    const targetTokens = normalizeTitleTokens(mediaInfo.title);
    const targetNoArt = stripArt(targetTokens).join(" ");
    const origNoArt = mediaInfo.originalTitle ? stripArt(normalizeTitleTokens(mediaInfo.originalTitle)).join(" ") : "";

    let bestMatch = null;
    let bestScore = 0;

    for (const result of searchResults) {
      const rHead = extractReleaseTitleTokens(result.title);
      const rNoArt = stripArt(rHead).join(" ");
      if (!rNoArt) continue;
      let score = 0;
      if (rHead.join(" ") === targetTokens.join(" ")) score = 100;
      else if (rNoArt === targetNoArt || (origNoArt && rNoArt === origNoArt)) score = 95;
      else continue; // Strict match: never accept unrelated/partial short titles

      if (mediaInfo.year && result.year) {
        if (result.year === mediaInfo.year) score += 25;
        else if (mediaType === "tv" && result.year >= mediaInfo.year && result.year <= mediaInfo.year + 12) score += 15;
        else if (Math.abs(result.year - mediaInfo.year) <= 1) score += 15;
        else score -= 60;
      }

      if (mediaType === "tv" && season) {
        const lower = result.title.toLowerCase();
        const sPad = String(season).padStart(2, "0");
        const seasonRange = lower.match(/season\s*(\d+)\s*[-–to]+\s*(\d+)/i);
        const singleSeason = lower.match(/\b(?:season\s*(\d+)|s(\d{1,2}))\b/i);
        if (seasonRange) {
          const fromS = parseInt(seasonRange[1], 10);
          const toS = parseInt(seasonRange[2], 10);
          if (season >= fromS && season <= toS) score += 35;
          else score -= 80;
        } else if (singleSeason) {
          const foundS = parseInt(singleSeason[1] || singleSeason[2], 10);
          if (foundS === Number(season)) score += 45;
          else score -= 80;
        } else if (lower.includes("season " + season) || lower.includes("s" + sPad)) {
          score += 40;
        }
      }

      if (score > bestScore && score >= 70) {
        bestScore = score;
        bestMatch = result;
      }
    }
    return bestMatch;
  }

  function formatBytes(bytes) {
    if (!bytes || bytes <= 0) return "";
    if (bytes >= 1024 ** 3) return (bytes / (1024 ** 3)).toFixed(2) + " GB";
    if (bytes >= 1024 ** 2) return (bytes / (1024 ** 2)).toFixed(0) + " MB";
    return (bytes / 1024).toFixed(0) + " KB";
  }

  function extractTechTags(rawText) {
    const text = String(rawText || "");
    const tags = [];
    if (/\b(?:hevc|x265|h\.?265)\b/i.test(text)) tags.push("HEVC");
    else if (/\b(?:x264|h\.?264|avc)\b/i.test(text)) tags.push("x264");
    if (/\b(?:bluray|bdrip|brrip)\b/i.test(text)) tags.push("BluRay");
    else if (/\b(?:web-?dl|webrip)\b/i.test(text)) tags.push("WEB-DL");
    if (/\b(?:dolby[\s._-]*atmos|atmos)\b/i.test(text)) tags.push("Atmos");
    else if (/\b(?:ddp|dd\+|eac3)\b/i.test(text)) tags.push("DDP5.1");
    else if (/\b(?:ac3|dd5\.1)\b/i.test(text)) tags.push("DD5.1");
    else if (/\baac\b/i.test(text)) tags.push("AAC");
    return tags;
  }

  function buildStreamObject(opts) {
    const rawMeta = [opts.filename, opts.rawText, opts.server].filter(Boolean).join(" ");
    const qInfo = detectQualityInfo(opts.quality, rawMeta, opts.url);
    const lInfo = detectLanguagesInfo(opts.filename, opts.rawText);
    const cleanTitle = (qInfo.hdr ? (qInfo.quality + " " + qInfo.hdr) : qInfo.quality) + " | " + lInfo.label;
    const safeTitle = String(opts.title || "Video").trim() || "Video";
    const safeYear = opts.year ? String(opts.year).trim().slice(0, 4) : "";
    const isSeries = opts.season > 0 && opts.episode > 0;
    const seTag = isSeries ? ("S" + String(opts.season).padStart(2, "0") + "E" + String(opts.episode).padStart(2, "0")) : "";
    const slugTitle = safeTitle.replace(/[^a-zA-Z0-9]+/g, ".").replace(/^\.+|\.+$/g, "") || "Video";
    const langSlug = lInfo.label.replace(/[^a-zA-Z0-9]+/g, ".");
    const streamType = opts.url.toLowerCase().includes(".m3u8") ? "m3u8" : opts.url.toLowerCase().includes(".mpd") ? "dash" : opts.url.toLowerCase().includes(".mp4") ? "mp4" : "mkv";
    const filename = slugTitle + (safeYear ? "." + safeYear : "") + (seTag ? "." + seTag : "") + "." + qInfo.quality + (langSlug ? "." + langSlug : "") + "." + (streamType === "mp4" ? "mp4" : "mkv");
    const nameLine = "\u{1F3AC} " + safeTitle + (safeYear ? " (" + safeYear + ")" : "") + (seTag ? " \u2022 " + seTag : "") + " \u{1F4C4} " + filename;
    const sizeStr = opts.size || "";
    const serverStr = opts.server || "HubCloud";
    const extras = extractTechTags(rawMeta);
    const descParts = [safeTitle + (safeYear ? " (" + safeYear + ")" : "") + (seTag ? " \u2022 " + seTag : ""), cleanTitle];
    if (extras.length) descParts.push(extras.join(" \u2022 "));
    if (sizeStr) descParts.push(sizeStr);
    descParts.push("\u{1F3F7}\uFE0F " + serverStr);
    const headers = Object.assign({ "User-Agent": USER_AGENT }, opts.headers || {});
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
      headers: headers,
      behaviorHints: { proxyHeaders: { request: headers } },
      subtitles: Array.isArray(opts.subtitles) ? opts.subtitles : []
    };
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

  function rot13(value) {
    return String(value || "").replace(/[a-zA-Z]/g, (c) => String.fromCharCode((c <= "Z" ? 90 : 122) >= (c = c.charCodeAt(0) + 13) ? c : c - 26));
  }

  const B64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/=";
  function safeAtob(value) {
    if (!value) return "";
    const input = String(value).replace(/=+$/, "");
    let output = "";
    for (let bc = 0, bs = 0, buffer, idx = 0; (buffer = input.charAt(idx++)); ) {
      buffer = B64_CHARS.indexOf(buffer);
      if (~buffer) {
        bs = bc % 4 ? bs * 64 + buffer : buffer;
        if (bc++ % 4) output += String.fromCharCode(255 & (bs >> ((-2 * bc) & 6)));
      }
    }
    return output;
  }

  function hexToBase64(hexStr) {
    const clean = String(hexStr || "").replace(/[^0-9a-f]/gi, "");
    let bin = "";
    for (let i = 0; i < clean.length; i += 2) {
      bin += String.fromCharCode(parseInt(clean.substr(i, 2), 16));
    }
    return typeof btoa === "function" ? btoa(bin) : Buffer.from(bin, "binary").toString("base64");
  }

  function updateMainUrl(url) {
    MAIN_URL = url;
    HEADERS.Referer = url + "/";
  }

  async function fetchAndUpdateDomain() {
    const now = Date.now();
    if (now - domainCacheTimestamp < DOMAIN_CACHE_TTL) return;
    try {
      const response = await fetchWithTimeout(DOMAINS_URL, { headers: { "User-Agent": USER_AGENT } }, 4000);
      if (response.ok) {
        const data = await response.json();
        if (data && data.HDHUB4u && data.HDHUB4u !== MAIN_URL) {
          updateMainUrl(data.HDHUB4u);
        }
        domainCacheTimestamp = now;
      }
    } catch (_) {}
  }

  async function getTMDBDetails(tmdbId, mediaType) {
    const isSeries = mediaType === "tv" || mediaType === "series";
    const endpoint = isSeries ? "tv" : "movie";
    const res = await fetchWithTimeout(TMDB_BASE_URL + "/" + endpoint + "/" + tmdbId + "?api_key=" + TMDB_API_KEY + "&append_to_response=external_ids", {
      headers: { "User-Agent": USER_AGENT, "Accept": "application/json" }
    }, 6000);
    if (!res.ok) throw new Error("TMDB error " + res.status);
    const data = await res.json();
    const title = isSeries ? (data.name || data.original_name) : (data.title || data.original_title);
    const dateStr = isSeries ? data.first_air_date : data.release_date;
    return {
      title,
      originalTitle: data.original_title || data.original_name || "",
      year: dateStr ? parseInt(dateStr.split("-")[0], 10) : null,
      imdbId: (data.external_ids && data.external_ids.imdb_id) || null
    };
  }

  async function getRedirectLinks(url, depth) {
    if ((depth || 0) > 3) return null;
    try {
      const response = await fetchWithTimeout(url, { headers: HEADERS }, 5500);
      if (!response.ok) return null;
      const doc = await response.text();
      const regex = /s\s*\(\s*['"]o['"]\s*,\s*['"]([A-Za-z0-9+/=]+)['"]|ck\s*\(\s*['"]_wp_http_\d+['"]\s*,\s*['"]([^'"]+)['"]/g;
      let combinedString = "";
      let match;
      while ((match = regex.exec(doc)) !== null) {
        combinedString += match[1] || match[2] || "";
      }
      if (!combinedString) {
        const redirectMatch = doc.match(/window\.location\.href\s*=\s*['"]([^'"]+)['"]/);
        if (redirectMatch && redirectMatch[1] && redirectMatch[1] !== url) {
          return await getRedirectLinks(redirectMatch[1], (depth || 0) + 1);
        }
        return null;
      }
      const jsonObject = JSON.parse(safeAtob(rot13(safeAtob(safeAtob(combinedString)))));
      const encodedUrl = safeAtob(jsonObject.o || "").trim();
      if (encodedUrl && /^https?:\/\//i.test(encodedUrl)) return encodedUrl;
      const data = safeAtob(jsonObject.data || "").trim();
      const wpHttp = (jsonObject.blog_url || "").trim();
      if (wpHttp && data) {
        const directRes = await fetchWithTimeout(wpHttp + "?re=" + data, { headers: HEADERS }, 5500);
        const html = await directRes.text();
        const $ = cheerio.load(html);
        const txt = ($("body").text() || html).trim();
        if (/^https?:\/\//i.test(txt)) return txt;
      }
      return null;
    } catch (_) {
      return null;
    }
  }

  async function vidStackExtractor(url) {
    try {
      const CryptoJSLib = loadCryptoJS();
      if (!CryptoJSLib || !CryptoJSLib.AES) return [];
      const hash = url.split("#").pop().split("/").pop();
      const baseUrl = new URL(url).origin;
      const apiUrl = baseUrl + "/api/v1/video?id=" + hash;
      const response = await fetchWithTimeout(apiUrl, {
        headers: Object.assign({}, HEADERS, { "Referer": url })
      }, 6000);
      if (!response.ok) return [];
      const encoded = (await response.text()).trim();
      const cipherInput = (CryptoJSLib.enc && CryptoJSLib.enc.Hex)
        ? { ciphertext: CryptoJSLib.enc.Hex.parse(encoded) }
        : hexToBase64(encoded);
      const key = CryptoJSLib.enc.Utf8.parse("kiemtienmua911ca");
      const ivs = ["1234567890oiuytr", "0123456789abcdef"];
      for (const ivStr of ivs) {
        try {
          const iv = CryptoJSLib.enc.Utf8.parse(ivStr);
          const decrypted = CryptoJSLib.AES.decrypt(cipherInput, key, {
            iv: iv,
            mode: CryptoJSLib.mode.CBC,
            padding: CryptoJSLib.pad.Pkcs7
          });
          const decryptedText = decrypted.toString(CryptoJSLib.enc.Utf8);
          if (decryptedText && decryptedText.includes("source")) {
            const m3u8Match = decryptedText.match(/"source":"(.*?)"/);
            const m3u8 = m3u8Match ? m3u8Match[1].replace(/\\/g, "") : "";
            const subtitles = [];
            const subSection = decryptedText.match(/"subtitle":\{(.*?)\}/);
            if (subSection && subSection[1]) {
              const subRe = /"([^"]+)":\s*"([^"]+)"/g;
              let sm;
              while ((sm = subRe.exec(subSection[1])) !== null) {
                const subPath = sm[2].split("#")[0].replace(/\\/g, "");
                if (subPath) {
                  subtitles.push({
                    lang: sm[1],
                    label: sm[1],
                    url: subPath.startsWith("http") ? subPath : (baseUrl + subPath)
                  });
                }
              }
            }
            if (m3u8 && isDirectPlayableUrl(m3u8)) {
              // Keep HTTPS and fix Origin (was url.split("/").pop()!)
              return [{
                source: "Vidstack HLS",
                quality: "",
                url: m3u8,
                headers: { "Referer": url, "Origin": baseUrl, "User-Agent": USER_AGENT },
                subtitles: subtitles
              }];
            }
          }
        } catch (_) {}
      }
      return [];
    } catch (_) {
      return [];
    }
  }

  async function pixelDrainExtractor(link) {
    try {
      const urlObj = new URL(link);
      const baseUrl = urlObj.protocol + "//" + urlObj.hostname;
      const m = link.match(/(?:file|u)\/([A-Za-z0-9_-]+)/);
      const fileId = (m && m[1]) || link.split("/").pop();
      if (!fileId) return [];
      const finalUrl = link.includes("/api/file/") ? link : (baseUrl + "/api/file/" + fileId);
      return [{ source: "Pixeldrain", quality: "", url: finalUrl, headers: { "User-Agent": USER_AGENT, "Referer": baseUrl + "/" } }];
    } catch (_) {
      return [];
    }
  }

  async function streamTapeExtractor(link) {
    try {
      const url = new URL(link);
      url.hostname = "streamtape.com";
      const res = await fetchWithTimeout(url.toString(), { headers: HEADERS }, 5500);
      if (!res.ok) return [];
      const data = await res.text();
      let videoSrc = null;
      const lineMatch = data.match(/document\.getElementById\('videolink'\)\.innerHTML\s*=\s*(.*?);/);
      if (lineMatch && lineMatch[1]) {
        const innerMatch = lineMatch[1].match(/'(\/\/streamtape\.com\/get_video[^']+)'/);
        if (innerMatch) videoSrc = innerMatch[1];
      }
      if (!videoSrc) {
        const fallback = data.match(/'(\/\/streamtape\.com\/get_video[^']+)'/);
        if (fallback) videoSrc = fallback[1];
      }
      return videoSrc ? [{ source: "StreamTape", quality: "", url: "https:" + videoSrc, headers: { "User-Agent": USER_AGENT, "Referer": "https://streamtape.com/" } }] : [];
    } catch (_) {
      return [];
    }
  }

  async function hubCloudExtractor(url, referer) {
    try {
      let currentUrl = url.replace(/hubcloud\.(ink|dad|cx|lol|top|rocks|site|buzz|ist)/gi, "hubcloud.mov");
      const pageRes = await fetchWithTimeout(currentUrl, { headers: Object.assign({}, HEADERS, { "Referer": referer }) }, 6500);
      if (!pageRes.ok) return [];
      let pageData = await pageRes.text();
      let finalUrl = currentUrl;
      if (!currentUrl.includes("hubcloud.php")) {
        const $first = cheerio.load(pageData);
        let nextHref = $first("#download").attr("href") || "";
        if (!nextHref) {
          const m = pageData.match(/var\s+url\s*=\s*['"]([^'"]+)['"]/i);
          if (m) nextHref = m[1];
        }
        if (nextHref) {
          if (!nextHref.startsWith("http")) {
            const uObj = new URL(currentUrl);
            nextHref = uObj.protocol + "//" + uObj.hostname + "/" + nextHref.replace(/^\//, "");
          }
          finalUrl = nextHref;
          const secondRes = await fetchWithTimeout(finalUrl, { headers: Object.assign({}, HEADERS, { "Referer": currentUrl }) }, 6500);
          if (secondRes.ok) pageData = await secondRes.text();
        }
      }
      const $ = cheerio.load(pageData);
      const sizeText = $("i#size").text().trim() || $("#size").text().trim();
      const header = $("div.card-header").text().trim() || $("title").text().trim();
      const sizeMatch = sizeText.match(/([\d.]+)\s*(GB|MB|KB)/i);
      const sizeBytes = sizeMatch ? parseFloat(sizeMatch[1]) * ({ GB: 1024 ** 3, MB: 1024 ** 2, KB: 1024 }[sizeMatch[2].toUpperCase()] || 1) : 0;

      const links = [];
      const elements = $("a.btn, a").get();
      for (const el of elements) {
        const link = $(el).attr("href");
        const text = ($(el).text() || "").toLowerCase();
        if (!link || link.startsWith("#")) continue;
        if (link.includes("pixeldrain.com/u/")) {
          const res = await pixelDrainExtractor(link);
          res.forEach((r) => links.push(Object.assign({}, r, { size: sizeBytes, fileName: header })));
          continue;
        }
        if (!isDirectPlayableUrl(link)) continue;
        const reqHeaders = { "User-Agent": USER_AGENT, "Referer": finalUrl };
        if (link.includes("r2.dev") || link.includes("cloudflarestorage")) {
          links.push({ source: "HubCloud R2", quality: "", url: link, size: sizeBytes, fileName: header, headers: reqHeaders });
        } else if (text.includes("fslv2")) {
          links.push({ source: "HubCloud FSLv2", quality: "", url: link, size: sizeBytes, fileName: header, headers: reqHeaders });
        } else if (text.includes("fsl") || text.includes("download file")) {
          links.push({ source: "HubCloud FSL", quality: "", url: link, size: sizeBytes, fileName: header, headers: reqHeaders });
        } else if (text.includes("s3 server")) {
          links.push({ source: "HubCloud S3", quality: "", url: link, size: sizeBytes, fileName: header, headers: reqHeaders });
        } else if (text.includes("mega server")) {
          links.push({ source: "HubCloud Mega", quality: "", url: link, size: sizeBytes, fileName: header, headers: reqHeaders });
        } else if (text.includes("zipdisk") || link.includes("workers.dev")) {
          links.push({ source: "ZipDisk", quality: "", url: link, size: sizeBytes, fileName: header, headers: reqHeaders });
        } else if (text.includes("buzzserver")) {
          try {
            const buzzResp = await fetchWithTimeout(link + "/download", { method: "GET", headers: Object.assign({}, HEADERS, { "Referer": link }), redirect: "manual" }, 5000);
            const dlink = buzzResp.headers.get("hx-redirect") || buzzResp.headers.get("HX-Redirect") || ((buzzResp.url && buzzResp.url !== link + "/download") ? buzzResp.url : "");
            if (dlink && isDirectPlayableUrl(dlink)) {
              links.push({ source: "HubCloud Buzz", quality: "", url: dlink, size: sizeBytes, fileName: header, headers: reqHeaders });
            }
          } catch (_) {}
        } else if (/\.(?:mkv|mp4|m3u8|mpd)(?:$|\?)/i.test(link)) {
          links.push({ source: "HubCloud Direct", quality: "", url: link, size: sizeBytes, fileName: header, headers: reqHeaders });
        }
      }
      return links;
    } catch (_) {
      return [];
    }
  }

  async function hubCdnExtractor(url, referer) {
    try {
      const response = await fetchWithTimeout(url, { headers: Object.assign({}, HEADERS, { "Referer": referer }) }, 6000);
      if (!response.ok) return [];
      const data = await response.text();
      const reurlMatch = data.match(/reurl\s*=\s*["']([^"']+)["']/);
      const tryDecode = (val) => {
        if (!val) return "";
        if (val.includes("?r=")) {
          const decoded = safeAtob(val.split("?r=").pop());
          return decoded.includes("link=") ? decoded.substring(decoded.lastIndexOf("link=") + 5) : decoded;
        }
        if (val.includes("link=")) return val.split("link=").pop();
        return val;
      };
      if (reurlMatch && reurlMatch[1]) {
        const candidate = tryDecode(reurlMatch[1]);
        if (isDirectPlayableUrl(candidate)) {
          return [{ source: "HubCdn", quality: "", url: candidate, headers: { "User-Agent": USER_AGENT, "Referer": url } }];
        }
      }
      const encodedMatch = data.match(/r=([A-Za-z0-9+/=]+)/);
      if (encodedMatch && encodedMatch[1]) {
        const decoded = safeAtob(encodedMatch[1]);
        const link = decoded.includes("link=") ? decoded.substring(decoded.lastIndexOf("link=") + 5) : decoded;
        if (isDirectPlayableUrl(link)) {
          return [{ source: "HubCdn", quality: "", url: link, headers: { "User-Agent": USER_AGENT, "Referer": url } }];
        }
      }
      return [];
    } catch (_) {
      return [];
    }
  }

  async function hbLinksExtractor(url) {
    try {
      const res = await fetchWithTimeout(url, { headers: Object.assign({}, HEADERS, { "Referer": url }) }, 6000);
      if (!res.ok) return [];
      const $ = cheerio.load(await res.text());
      const links = $("h3 a, h5 a, div.entry-content p a").map((_, el) => $(el).attr("href")).get().filter(Boolean);
      const results = await Promise.all(links.map((l) => loadExtractor(l, url)));
      return results.flat().map((item) => Object.assign({}, item, { source: item.source + " HbLinks" }));
    } catch (_) {
      return [];
    }
  }

  async function loadExtractor(url, referer, depth) {
    if (!url || (depth || 0) > 3) return [];
    try {
      const hostname = new URL(url).hostname.toLowerCase();
      const isRedirect = url.includes("?id=") || hostname.includes("techyboy4u") || hostname.includes("gadgetsweb.xyz") || hostname.includes("cryptoinsights.site") || hostname.includes("bloggingvector") || hostname.includes("ampproject.org");
      if (isRedirect) {
        const finalLink = await getRedirectLinks(url, (depth || 0) + 1);
        if (finalLink && finalLink !== url) return await loadExtractor(finalLink, url, (depth || 0) + 1);
        return [];
      }
      if (hostname.includes("hubcloud")) return await hubCloudExtractor(url, referer || MAIN_URL);
      if (hostname.includes("hubcdn")) return await hubCdnExtractor(url, referer || MAIN_URL);
      if (hostname.includes("hblinks") || hostname.includes("hubstream.dad")) return await hbLinksExtractor(url);
      if (hostname.includes("hubstream") || hostname.includes("vidstack")) return await vidStackExtractor(url);
      if (hostname.includes("pixeldrain")) return await pixelDrainExtractor(url);
      if (hostname.includes("streamtape")) return await streamTapeExtractor(url);
      if (hostname.includes("hubdrive")) {
        const res = await fetchWithTimeout(url, { headers: Object.assign({}, HEADERS, { "Referer": referer || MAIN_URL }) }, 5500);
        if (res.ok) {
          const $ = cheerio.load(await res.text());
          const href = $(".btn.btn-primary.btn-user.btn-success1.m-1").attr("href") || $("a").get().map((a) => $(a).attr("href")).find((h) => h && h.includes("hubcloud"));
          if (href) return await loadExtractor(href, url, (depth || 0) + 1);
        }
      }
      return [];
    } catch (_) {
      return [];
    }
  }

  async function search(query) {
    const today = new Date().toISOString().split("T")[0];
    const searchUrl = "https://search.pingora.fyi/collections/post/documents/search?q=" + encodeURIComponent(query) + "&query_by=post_title,category,stars,director,imdb_id&query_by_weights=4,2,2,2,4&sort_by=sort_by_date:desc&limit=20&highlight_fields=none&use_cache=true&page=1&analytics_tag=" + today;
    const response = await fetchWithTimeout(searchUrl, { headers: Object.assign({}, HEADERS, { "Referer": "https://new7.hdhub4u.cl/search.html" }) }, 6500);
    if (!response.ok) return [];
    const data = await response.json();
    if (!data || !Array.isArray(data.hits)) return [];
    return data.hits.map((hit) => {
      const doc = hit.document || {};
      const title = doc.post_title || "";
      const yearMatch = title.match(/\((\d{4})\)|\b((?:19|20)\d{2})\b/);
      const year = yearMatch ? parseInt(yearMatch[1] || yearMatch[2], 10) : null;
      let url = doc.permalink || "";
      if (url) {
        try {
          if (url.startsWith("http")) {
            const parsed = new URL(url);
            url = MAIN_URL + parsed.pathname + parsed.search;
          } else {
            url = MAIN_URL + (url.startsWith("/") ? "" : "/") + url;
          }
        } catch (_) {
          url = MAIN_URL + "/" + url.replace(/^\/+/, "");
        }
      }
      return { title, url, year };
    }).filter((r) => r.title && r.url);
  }

  async function getDownloadLinks(mediaUrl, targetEpisode) {
    if (mediaUrl.includes("hdhub4u.")) {
      try {
        const urlObj = new URL(mediaUrl);
        urlObj.hostname = new URL(MAIN_URL).hostname;
        mediaUrl = urlObj.toString();
      } catch (_) {}
    }
    const response = await fetchWithTimeout(mediaUrl, { headers: Object.assign({}, HEADERS, { "Referer": MAIN_URL + "/" }) }, 7500);
    if (!response.ok) return [];
    const $ = cheerio.load(await response.text());
    const typeRaw = $("h1.page-title span").text().toLowerCase();
    const isMovie = typeRaw.includes("movie") || (!targetEpisode && !$("h3, h4").text().match(/episode\s*\d+/i));
    const qualRe = /(?:240|360|480|720|1080|1440|2160|4k|uhd|cam|hdtc|hdts)/i;

    if (isMovie) {
      const initialLinks = new Set();
      $("h3 a, h4 a").each((_, el) => {
        if (qualRe.test($(el).text())) {
          const h = $(el).attr("href");
          if (h) initialLinks.add(h);
        }
      });
      $(".page-body > div a").each((_, el) => {
        const h = $(el).attr("href") || "";
        if (h.includes("hdstream4u") || h.includes("hubstream")) initialLinks.add(h);
      });
      const results = await Promise.all(Array.from(initialLinks).map((u) => loadExtractor(u, mediaUrl)));
      return results.flat();
    }

    // TV Series: collect ONLY requested episode links + multi-episode packs matching requested episode
    const episodeLinksMap = new Map();
    const directLinkBlocks = [];
    $("h3, h4").each((_, element) => {
      const $el = $(element);
      const text = $el.text();
      const anchors = $el.find("a");
      const links = anchors.map((_i, a) => $(a).attr("href")).get().filter(Boolean);
      const isDirectBlock = anchors.get().some((a) => qualRe.test($(a).text()));
      if (isDirectBlock) {
        directLinkBlocks.push(...links);
        return;
      }
      const epMatch = text.match(/(?:EPiSODE\s*(\d+)|E(\d{1,3}))/i);
      if (epMatch) {
        const epNum = parseInt(epMatch[1] || epMatch[2], 10);
        if (!episodeLinksMap.has(epNum)) episodeLinksMap.set(epNum, []);
        episodeLinksMap.get(epNum).push(...links);
        let nextEl = $el.next();
        while (nextEl.length && (!nextEl.get(0) || nextEl.get(0).tagName.toLowerCase() !== "hr")) {
          const siblingLinks = nextEl.find("a[href]").map((_i, a) => $(a).attr("href")).get().filter(Boolean);
          episodeLinksMap.get(epNum).push(...siblingLinks);
          nextEl = nextEl.next();
        }
      }
    });

    if (directLinkBlocks.length > 0) {
      await Promise.all(directLinkBlocks.map(async (blockUrl) => {
        try {
          const resolvedUrl = await getRedirectLinks(blockUrl, 0);
          if (!resolvedUrl) return;
          const blockRes = await fetchWithTimeout(resolvedUrl, { headers: HEADERS }, 6000);
          if (!blockRes.ok) return;
          const $$ = cheerio.load(await blockRes.text());
          $$("h5 a, h4 a, h3 a").each((_, el) => {
            const linkText = $$(el).text();
            const linkHref = $$(el).attr("href");
            const epMatch = linkText.match(/Episode\s*(\d+)/i);
            if (epMatch && linkHref) {
              const epNum = parseInt(epMatch[1], 10);
              if (!episodeLinksMap.has(epNum)) episodeLinksMap.set(epNum, []);
              episodeLinksMap.get(epNum).push(linkHref);
            }
          });
        } catch (_) {}
      }));
    }

    const targets = targetEpisode != null ? (episodeLinksMap.get(Number(targetEpisode)) || []) : [];
    const uniqueTargets = Array.from(new Set(targets));
    const results = await Promise.all(uniqueTargets.map((u) => loadExtractor(u, mediaUrl)));
    return results.flat().map((item) => Object.assign({}, item, { episode: Number(targetEpisode) }));
  }

  async function getStreams(tmdbId, mediaType, season, episode, userConfig = {}) {
    try {
      void userConfig;
      const isSeries = mediaType === "tv" || mediaType === "series";
      const sNum = isSeries ? (parseInt(season, 10) || 1) : null;
      const eNum = isSeries ? (parseInt(episode, 10) || 1) : null;

      await fetchAndUpdateDomain();
      const mediaInfo = await getTMDBDetails(tmdbId, isSeries ? "tv" : "movie");
      if (!mediaInfo || !mediaInfo.title) return [];

      const searchQuery = isSeries && sNum ? (mediaInfo.title + " Season " + sNum) : mediaInfo.title;
      let searchResults = await search(searchQuery);
      let bestMatch = findBestTitleMatch(mediaInfo, searchResults, isSeries ? "tv" : "movie", sNum);
      if (!bestMatch && isSeries) {
        searchResults = await search(mediaInfo.title);
        bestMatch = findBestTitleMatch(mediaInfo, searchResults, "tv", sNum);
      }
      // Remove unsafe searchResults[0] fallback!
      if (!bestMatch) return [];

      const finalLinks = await getDownloadLinks(bestMatch.url, isSeries ? eNum : null);
      const seen = new Set();
      const streams = [];
      for (const link of finalLinks) {
        if (!link || !isDirectPlayableUrl(link.url) || seen.has(link.url)) continue;
        seen.add(link.url);
        streams.push(buildStreamObject({
          title: mediaInfo.title,
          year: mediaInfo.year,
          season: sNum,
          episode: eNum,
          filename: link.fileName || bestMatch.title || "",
          rawText: [bestMatch.title, link.fileName, link.source].filter(Boolean).join(" "),
          server: link.source,
          quality: link.quality ? String(link.quality) : "",
          size: formatBytes(link.size || 0),
          url: link.url,
          headers: link.headers,
          subtitles: link.subtitles
        }));
      }

      streams.sort((a, b) => (QUALITY_RANK[b.quality] || 0) - (QUALITY_RANK[a.quality] || 0));
      return streams;
    } catch (err) {
      console.error("[HDHub4u] Error:", err && err.message);
      return [];
    }
  }

  if (typeof module !== "undefined" && module.exports) module.exports = { getStreams };
  if (typeof globalThis !== "undefined") globalThis.getStreams = getStreams;
  if (typeof global !== "undefined") global.getStreams = getStreams;
})();

/* 4KHDHub Nuvio Provider - Upgraded Quality/Language Tracking, DOMParser-Safe Selectors & Strict Matching */
(function() {
  "use strict";

  const PROVIDER_ID = "4khdhub";
  const PROVIDER_NAME = "4KHDHub";
  const BASE_URL = "https://4khdhub.one";
  const TMDB_API_KEY = "1865f43a0549ca50d341dd9ab8b29f49";
  const USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36";
  const DOMAINS_URL = "https://cdn.jsdelivr.net/gh/phisher98/TVVVV@main/domains.json";
  const domainCache = { url: BASE_URL, ts: 0 };

  const _rawCheerio = require("cheerio-without-node-native");
  const cheerio = (_rawCheerio && _rawCheerio.default && typeof _rawCheerio.default.load === "function")
    ? _rawCheerio.default
    : _rawCheerio;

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
    const fullText = Array.prototype.slice.call(arguments).filter(Boolean).join(" ")
      .replace(/4khdhub|hdhub4u/gi, "");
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
      lower.includes("mega.nz") ||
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

  function isStrictTitleMatch(candidateTitle, expectedTitle) {
    const cTokens = normalizeTitleTokens(candidateTitle);
    const eTokens = normalizeTitleTokens(expectedTitle);
    if (!cTokens.length || !eTokens.length) return false;
    const stripArt = (t) => (t.length > 1 && /^(?:the|a|an)$/.test(t[0])) ? t.slice(1) : t;
    const cClean = cTokens.join(" ");
    const eClean = eTokens.join(" ");
    if (cClean === eClean) return true;
    if (stripArt(cTokens).join(" ") === stripArt(eTokens).join(" ")) return true;
    // Allow tiny typo ONLY on longer titles (>= 8 chars)
    if (eClean.length >= 8 && Math.abs(cClean.length - eClean.length) <= 2) {
      const dist = levenshteinDistance(cClean, eClean);
      return (dist / Math.max(cClean.length, eClean.length)) <= 0.14;
    }
    return false;
  }

  function levenshteinDistance(s, t) {
    if (s === t) return 0;
    const n = s.length, m = t.length;
    if (!n) return m;
    if (!m) return n;
    const d = [];
    for (let i = 0; i <= n; i++) { d[i] = [i]; }
    for (let j = 0; j <= m; j++) { d[0][j] = j; }
    for (let i = 1; i <= n; i++) {
      for (let j = 1; j <= m; j++) {
        d[i][j] = Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + (s[i - 1] === t[j - 1] ? 0 : 1));
      }
    }
    return d[n][m];
  }

  function parseBytes(val) {
    if (typeof val === "number") return val;
    if (!val) return 0;
    const match = String(val).match(/([0-9]+(?:\.[0-9]+)?)\s*([KMGT]B)/i);
    if (!match) return 0;
    const num = parseFloat(match[1]);
    const unit = match[2].toUpperCase();
    const mul = { KB: 1024, MB: 1024 ** 2, GB: 1024 ** 3, TB: 1024 ** 4 }[unit] || 1;
    return num * mul;
  }

  function formatBytes(val) {
    if (!val || val <= 0) return "";
    if (val >= 1024 ** 3) return (val / (1024 ** 3)).toFixed(2) + " GB";
    if (val >= 1024 ** 2) return (val / (1024 ** 2)).toFixed(0) + " MB";
    return (val / 1024).toFixed(0) + " KB";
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
      behaviorHints: { proxyHeaders: { request: headers }, bingeGroup: PROVIDER_ID + "-" + serverStr.toLowerCase().replace(/[^a-z0-9]+/g, "-") },
      subtitles: []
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

  async function fetchLatestDomain() {
    const now = Date.now();
    if (now - domainCache.ts < 36e5) return domainCache.url;
    try {
      const response = await fetchWithTimeout(DOMAINS_URL, { headers: { "User-Agent": USER_AGENT } }, 4000);
      if (response.ok) {
        const data = await response.json();
        if (data && data["4khdhub"]) {
          domainCache.url = data["4khdhub"];
          domainCache.ts = now;
        }
      }
    } catch (_) {}
    return domainCache.url;
  }

  async function fetchText(url, options) {
    const opts = options || {};
    const retries = opts.retries !== undefined ? opts.retries : 1;
    const delay = opts.delay !== undefined ? opts.delay : 600;
    for (let i = 0; i <= retries; i++) {
      try {
        const res = await fetchWithTimeout(url, {
          headers: Object.assign({ "User-Agent": USER_AGENT }, opts.headers || {})
        }, opts.timeoutMs || 7000);
        if (res.ok) return await res.text();
      } catch (_) {}
      if (i < retries) await new Promise((r) => setTimeout(r, delay * Math.pow(2, i)));
    }
    return null;
  }

  async function getTmdbDetails(tmdbId, type) {
    const isSeries = type === "series" || type === "tv";
    const endpoint = isSeries ? "tv" : "movie";
    try {
      const res = await fetchWithTimeout("https://api.tmdb.org/3/" + endpoint + "/" + tmdbId + "?api_key=" + TMDB_API_KEY, { headers: { "Accept": "application/json" } }, 6000);
      if (!res.ok) return null;
      const data = await res.json();
      const title = isSeries ? (data.name || data.original_name) : (data.title || data.original_title);
      const dateStr = isSeries ? data.first_air_date : data.release_date;
      return {
        title,
        originalTitle: data.original_title || data.original_name || "",
        year: dateStr ? parseInt(dateStr.split("-")[0], 10) : 0
      };
    } catch (_) {
      return null;
    }
  }

  function safeAtob(input) {
    const chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/=";
    const str = String(input || "").replace(/=+$/, "");
    let output = "";
    for (let bc = 0, bs = 0, buffer, i = 0; (buffer = str.charAt(i++)); ) {
      buffer = chars.indexOf(buffer);
      if (~buffer) {
        bs = bc % 4 ? bs * 64 + buffer : buffer;
        if (bc++ % 4) output += String.fromCharCode(255 & (bs >> ((-2 * bc) & 6)));
      }
    }
    return output;
  }

  function rot13Cipher(str) {
    return String(str || "").replace(/[a-zA-Z]/g, (c) => String.fromCharCode((c <= "Z" ? 90 : 122) >= (c = c.charCodeAt(0) + 13) ? c : c - 26));
  }

  async function fetchPageUrl(name, originalName, year, isSeries) {
    const domain = await fetchLatestDomain();
    const queries = year ? [name + " " + year, name] : [name];
    if (originalName && originalName !== name) queries.push(originalName);
    const targetType = isSeries ? "series" : "movies";

    for (const q of queries) {
      const html = await fetchText(domain + "/?s=" + encodeURIComponent(q), { headers: { "Referer": domain + "/" } });
      if (!html) continue;
      const $ = cheerio.load(html);
      const matches = [];
      $(".movie-card").each((_, el) => {
        const formatText = $(el).find(".movie-card-format").text().toLowerCase();
        if (!formatText.includes(targetType)) return;
        const metaText = $(el).find(".movie-card-meta").text();
        const yearMatch = metaText.match(/\b((?:19|20)\d{2})\b/);
        const cardYear = yearMatch ? parseInt(yearMatch[1], 10) : 0;
        if (year > 0 && cardYear > 0) {
          const yearOk = isSeries ? (cardYear >= year && cardYear <= year + 12) : (Math.abs(cardYear - year) <= 1);
          if (!yearOk) return;
        }
        const cardTitle = $(el).find(".movie-card-title").text().replace(/\[.*?\]/g, "").trim();
        if (!isStrictTitleMatch(cardTitle, name) && !(originalName && isStrictTitleMatch(cardTitle, originalName))) return;
        let href = $(el).attr("href") || $(el).find("a").attr("href");
        if (href) {
          if (!href.startsWith("http")) href = domain + (href.startsWith("/") ? "" : "/") + href;
          matches.push(href);
        }
      });
      if (matches.length > 0) return matches[0];
    }
    return null;
  }

  async function resolveRedirectUrl(redirectUrl) {
    if (!redirectUrl) return "";
    if (redirectUrl.includes("hubcloud.") || redirectUrl.includes("hubdrive.")) return redirectUrl;
    const redirectHtml = await fetchText(redirectUrl, { timeoutMs: 6000 });
    if (!redirectHtml) return redirectUrl;
    try {
      const match = redirectHtml.match(/'o','(.*?)'/);
      if (!match) return redirectUrl;
      const decoded = JSON.parse(safeAtob(rot13Cipher(safeAtob(safeAtob(match[1])))));
      if (decoded && decoded.o) return safeAtob(decoded.o);
    } catch (_) {}
    return redirectUrl;
  }

  async function extractSourceResults($, el) {
    const localHtml = $(el).html() || "";
    const sizeMatch = localHtml.match(/([\d.]+\s*[GM]B)/i);
    const titleText = $(el).find(".file-title, .episode-file-title").text().trim() || $(el).text().trim();
    const meta = {
      bytes: sizeMatch ? parseBytes(sizeMatch[1]) : 0,
      title: titleText
    };
    const anchors = $(el).find("a").get();
    const hubCloudAnchor = anchors.find((a) => {
      const text = $(a).text() || "";
      const href = $(a).attr("href") || "";
      return /hubcloud/i.test(text) || /hubcloud[./]/i.test(href);
    });
    if (hubCloudAnchor) {
      const resolved = await resolveRedirectUrl($(hubCloudAnchor).attr("href"));
      if (resolved) return { url: resolved, meta };
    }
    const hubDriveAnchor = anchors.find((a) => {
      const text = $(a).text() || "";
      const href = $(a).attr("href") || "";
      return /hubdrive/i.test(text) || /hubdrive[./]/i.test(href);
    });
    if (hubDriveAnchor) {
      const resolvedDrive = await resolveRedirectUrl($(hubDriveAnchor).attr("href"));
      if (resolvedDrive) {
        const hdHtml = await fetchText(resolvedDrive, { timeoutMs: 6000 });
        if (hdHtml) {
          const $2 = cheerio.load(hdHtml);
          const inner = $2("a").get().find((a) => {
            const text = $2(a).text() || "";
            const href = $2(a).attr("href") || "";
            return /hubcloud/i.test(text) || /hubcloud[./]/i.test(href);
          });
          if (inner) return { url: $2(inner).attr("href"), meta };
        }
      }
    }
    return null;
  }

  async function extractHubCloud(hubCloudUrl, baseMeta) {
    if (!hubCloudUrl) return [];
    let currentUrl = hubCloudUrl.replace(/hubcloud\.(ink|dad|cx|lol|top|rocks|site|buzz)/gi, "hubcloud.ist");
    const redirectHtml = await fetchText(currentUrl, { headers: { "Referer": currentUrl }, timeoutMs: 6000 });
    if (!redirectHtml) return [];
    const redirectUrlMatch = redirectHtml.match(/var\s+url\s*=\s*['"]([^'"]+)['"]/i);
    let finalLinksUrl = redirectUrlMatch ? redirectUrlMatch[1] : currentUrl;
    if (redirectUrlMatch) {
      if (!finalLinksUrl.startsWith("http")) {
        const uObj = new URL(currentUrl);
        finalLinksUrl = uObj.protocol + "//" + uObj.hostname + "/" + finalLinksUrl.replace(/^\//, "");
      }
      finalLinksUrl = finalLinksUrl.replace(/hubcloud\.(ink|dad|cx|lol|top|rocks|site|buzz)/gi, "hubcloud.ist");
    }
    const linksHtml = redirectUrlMatch
      ? await fetchText(finalLinksUrl, { headers: { "Referer": currentUrl }, timeoutMs: 6000 })
      : redirectHtml;
    if (!linksHtml) return [];

    const $ = cheerio.load(linksHtml);
    const sizeText = $("#size").text().trim() || $("i#size").text().trim();
    const headerText = $("div.card-header").text().trim() || $("title").text().trim();
    const currentMeta = {
      bytes: parseBytes(sizeText) || baseMeta.bytes,
      title: headerText || baseMeta.title,
      rawText: [baseMeta.title, headerText].filter(Boolean).join(" ")
    };

    const results = [];
    const anchors = $("a").get();
    for (const el of anchors) {
      const text = ($(el).text() || "").trim();
      const lowerText = text.toLowerCase();
      let href = $(el).attr("href");
      if (!href || href.startsWith("#")) continue;
      if (href.includes("pixeldrain.com/u/")) {
        href = href.replace("pixeldrain.com/u/", "pixeldrain.com/api/file/");
      }
      if (!isDirectPlayableUrl(href)) continue;

      const reqHeaders = { "User-Agent": USER_AGENT, "Referer": finalLinksUrl };
      if (lowerText.includes("pixelserver") || href.includes("pixeldrain.com/api/file/")) {
        results.push({ source: "PixelServer", url: href, headers: reqHeaders, meta: currentMeta });
      } else if (href.includes("r2.dev") || href.includes("cloudflarestorage")) {
        results.push({ source: "HubCloud R2", url: href, headers: reqHeaders, meta: currentMeta });
      } else if (lowerText.includes("fslv2")) {
        results.push({ source: "HubCloud FSLv2", url: href, headers: reqHeaders, meta: currentMeta });
      } else if (lowerText.includes("fsl") || lowerText.includes("download file")) {
        results.push({ source: "HubCloud FSL", url: href, headers: reqHeaders, meta: currentMeta });
      } else if (lowerText.includes("s3 server")) {
        results.push({ source: "HubCloud S3", url: href, headers: reqHeaders, meta: currentMeta });
      } else if (lowerText.includes("mega server")) {
        results.push({ source: "HubCloud Mega", url: href, headers: reqHeaders, meta: currentMeta });
      } else if (lowerText.includes("zipdisk") || href.includes("workers.dev")) {
        results.push({ source: "ZipDisk", url: href, headers: reqHeaders, meta: currentMeta });
      } else if (lowerText.includes("buzzserver")) {
        try {
          const buzzResp = await fetchWithTimeout(href + "/download", {
            method: "GET",
            headers: Object.assign({ "User-Agent": USER_AGENT, "Referer": href }),
            redirect: "manual"
          }, 5000);
          const dlink = buzzResp.headers.get("hx-redirect") || buzzResp.headers.get("HX-Redirect") || ((buzzResp.url && buzzResp.url !== href + "/download") ? buzzResp.url : "");
          if (dlink && isDirectPlayableUrl(dlink)) {
            results.push({ source: "HubCloud Buzz", url: dlink, headers: reqHeaders, meta: currentMeta });
          }
        } catch (_) {}
      }
    }
    return results;
  }

  async function getStreams(tmdbId, type, season, episode, userConfig) {
    try {
      void userConfig;
      const tmdbDetails = await getTmdbDetails(tmdbId, type);
      if (!tmdbDetails || !tmdbDetails.title) return [];
      const { title, originalTitle, year } = tmdbDetails;
      const isSeries = type === "series" || type === "tv";
      const sNum = isSeries ? (parseInt(season, 10) || 1) : null;
      const eNum = isSeries ? (parseInt(episode, 10) || 1) : null;

      const pageUrl = await fetchPageUrl(title, originalTitle, year, isSeries);
      if (!pageUrl) return [];
      const html = await fetchText(pageUrl, { headers: { "Referer": domainCache.url + "/" } });
      if (!html) return [];

      const $ = cheerio.load(html);
      const itemsToProcess = [];
      if (isSeries && sNum && eNum) {
        const seasonStr = "S" + String(sNum).padStart(2, "0");
        const seasonAlt = "Season " + sNum;
        const epRegex = new RegExp("(?:Episode[\\s._-]*0?" + eNum + "\\b|S0?" + sNum + "E0?" + eNum + "\\b|\\bE0?" + eNum + "\\b)", "i");
        $(".episode-item").each((_, el) => {
          const epHeading = $(el).find(".episode-title").text();
          if (epHeading.includes(seasonStr) || new RegExp(seasonAlt + "\\b", "i").test(epHeading)) {
            $(el).find(".episode-download-item").each((_2, item) => {
              if (epRegex.test($(item).text())) itemsToProcess.push(item);
            });
          }
        });
      } else {
        $(".download-item").each((_, el) => itemsToProcess.push(el));
      }

      const batches = await Promise.all(itemsToProcess.map(async (item) => {
        try {
          const sourceResult = await extractSourceResults($, item);
          if (!sourceResult || !sourceResult.url) return [];
          const links = await extractHubCloud(sourceResult.url, sourceResult.meta);
          return links.map((link) => buildStreamObject({
            title,
            year,
            season: sNum,
            episode: eNum,
            filename: link.meta.title || sourceResult.meta.title || "",
            rawText: link.meta.rawText || sourceResult.meta.title || "",
            server: link.source,
            size: formatBytes(link.meta.bytes || 0),
            url: link.url,
            headers: link.headers
          }));
        } catch (_) {
          return [];
        }
      }));

      const seen = new Set();
      const flattened = [];
      for (const batch of batches) {
        for (const stream of batch) {
          if (stream && isDirectPlayableUrl(stream.url) && !seen.has(stream.url)) {
            seen.add(stream.url);
            flattened.push(stream);
          }
        }
      }

      flattened.sort((a, b) => (QUALITY_RANK[b.quality] || 0) - (QUALITY_RANK[a.quality] || 0));
      return flattened;
    } catch (e) {
      console.error("[4KHDHub] Error:", e && e.message);
      return [];
    }
  }

  if (typeof module !== "undefined" && module.exports) module.exports = { getStreams };
  if (typeof globalThis !== "undefined") globalThis.getStreams = getStreams;
  if (typeof global !== "undefined") global.getStreams = getStreams;
})();

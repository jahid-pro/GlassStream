/* VegaMovies Nuvio Provider - Upgraded All-Qualities, TV Episode Matching & Strict Title Filter */
(function() {
  "use strict";

  const PROVIDER_ID = "vegamovies";
  const PROVIDER_NAME = "VegaMovies";
  const TMDB_API_KEY = "1865f43a0549ca50d341dd9ab8b29f49";
  const TMDB_BASE_URL = "https://api.tmdb.org/3";
  const DOMAINS_URL = "https://cdn.jsdelivr.net/gh/phisher98/TVVVV@main/domains.json";
  let MAIN_URL = "https://vegamoviez.cv";
  const DOMAIN_CACHE_TTL = 4 * 60 * 60 * 1000;
  let domainCacheTimestamp = 0;
  const USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36";
  const HEADERS = { "User-Agent": USER_AGENT, "Referer": MAIN_URL + "/" };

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
    const fullText = Array.prototype.slice.call(arguments).filter(Boolean).join(" ").replace(/vegamovies|4khdhub|hdhub4u/gi, "");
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

  function extractReleaseHeadTokens(str) {
    const cleaned = String(str || "").replace(/^download\s+/i, "");
    const head = cleaned.split(/\b(?:season\s*\d+|s\d{1,2}(?:e\d{1,3})?|\d{3,4}p|4k|uhd|fhd|web-?dl|webrip|bluray|hdrip|hdcam|cam|dual\s+audio|multi\s+audio|19\d{2}|20\d{2})\b/i)[0];
    return normalizeTitleTokens(head);
  }

  function findBestVegaMatch(results, mediaInfo, mediaType, season) {
    if (!results || !results.length) return null;
    const stripArt = (t) => (t.length > 1 && /^(?:the|a|an)$/.test(t[0])) ? t.slice(1) : t;
    const targetTokens = normalizeTitleTokens(mediaInfo.title);
    const targetNoArt = stripArt(targetTokens).join(" ");
    const origNoArt = mediaInfo.originalTitle ? stripArt(normalizeTitleTokens(mediaInfo.originalTitle)).join(" ") : "";

    let bestMatch = null;
    let bestScore = 0;

    for (const item of results) {
      const headTokens = extractReleaseHeadTokens(item.title);
      const headNoArt = stripArt(headTokens).join(" ");
      if (!headNoArt) continue;
      let score = 0;
      if (headTokens.join(" ") === targetTokens.join(" ")) score = 100;
      else if (headNoArt === targetNoArt || (origNoArt && headNoArt === origNoArt)) score = 95;
      else continue;

      const yearMatch = item.title.match(/\((\d{4})\)|\b((?:19|20)\d{2})\b/);
      const itemYear = yearMatch ? parseInt(yearMatch[1] || yearMatch[2], 10) : 0;
      if (mediaInfo.year && itemYear) {
        if (itemYear === mediaInfo.year) score += 25;
        else if (mediaType === "tv" && itemYear >= mediaInfo.year && itemYear <= mediaInfo.year + 12) score += 15;
        else if (Math.abs(itemYear - mediaInfo.year) <= 1) score += 15;
        else score -= 60;
      }

      if (mediaType === "tv" && season) {
        const lower = item.title.toLowerCase();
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
        }
      }
      if (score > bestScore && score >= 70) {
        bestScore = score;
        bestMatch = item;
      }
    }
    return bestMatch;
  }

  function extractSize(text) {
    const m = String(text || "").match(/\[?\b([0-9]+(?:\.[0-9]+)?)\s*([GM]B)\b\]?/i);
    return m ? (m[1] + " " + m[2].toUpperCase()) : "";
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
    const sizeStr = opts.size || extractSize(rawMeta);
    const serverStr = opts.server || "VegaMovies";
    const headers = Object.assign({ "User-Agent": USER_AGENT, "Referer": opts.referer || (MAIN_URL + "/") }, opts.headers || {});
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
      headers: headers,
      behaviorHints: { proxyHeaders: { request: headers } },
      subtitles: []
    };
  }

  async function fetchWithTimeout(url, options, timeoutMs) {
    const ms = timeoutMs || 6500;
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

  async function fetchAndUpdateDomain() {
    const now = Date.now();
    if (now - domainCacheTimestamp < DOMAIN_CACHE_TTL) return;
    try {
      const response = await fetchWithTimeout(DOMAINS_URL, { headers: { "User-Agent": USER_AGENT } }, 4000);
      if (response.ok) {
        const data = await response.json();
        if (data && data.vegamovies) {
          try {
            const probe = await fetchWithTimeout(data.vegamovies, { method: "HEAD", headers: { "User-Agent": USER_AGENT } }, 3000);
            if (probe.ok || probe.status < 400) MAIN_URL = data.vegamovies;
          } catch (_) {}
          HEADERS.Referer = MAIN_URL + "/";
          domainCacheTimestamp = now;
        }
      }
    } catch (_) {}
  }

  async function getTMDBDetails(tmdbId, mediaType) {
    const isSeries = mediaType === "tv" || mediaType === "series";
    const endpoint = isSeries ? "tv" : "movie";
    const url = TMDB_BASE_URL + "/" + endpoint + "/" + tmdbId + "?api_key=" + TMDB_API_KEY + "&append_to_response=external_ids";
    const response = await fetchWithTimeout(url, { headers: { "Accept": "application/json" } }, 6000);
    if (!response.ok) throw new Error("TMDB error " + response.status);
    const data = await response.json();
    const dateStr = isSeries ? data.first_air_date : data.release_date;
    return {
      title: isSeries ? (data.name || data.original_name) : (data.title || data.original_title),
      originalTitle: data.original_title || data.original_name || "",
      year: dateStr ? parseInt(dateStr.split("-")[0], 10) : null,
      imdbId: (data.external_ids && data.external_ids.imdb_id) || null
    };
  }

  async function searchVega(imdbId, title) {
    await fetchAndUpdateDomain();
    const queries = [];
    if (title) queries.push(title);
    if (imdbId && imdbId.startsWith("tt")) queries.push(imdbId);
    for (const q of queries) {
      try {
        const searchUrl = MAIN_URL + "/ts-search.php?q=" + encodeURIComponent(q) + "&page=1";
        const response = await fetchWithTimeout(searchUrl, {
          headers: Object.assign({}, HEADERS, { Referer: MAIN_URL + "/search.html?q=" + encodeURIComponent(q) })
        }, 6000);
        if (response.ok) {
          const data = await response.json();
          if (data && Array.isArray(data.hits) && data.hits.length > 0) {
            return data.hits.map((hit) => {
              const doc = hit.document || {};
              let pUrl = doc.permalink || "";
              if (pUrl && !pUrl.startsWith("http")) pUrl = MAIN_URL + (pUrl.startsWith("/") ? "" : "/") + pUrl;
              return { url: pUrl, title: doc.post_title || "" };
            }).filter((i) => i.url && i.title);
          }
        }
      } catch (_) {}
      try {
        const params = new URLSearchParams({ do: "search", subaction: "search", story: q });
        const res = await fetchWithTimeout(MAIN_URL + "/index.php?do=search", {
          method: "POST",
          headers: Object.assign({}, HEADERS, { "Content-Type": "application/x-www-form-urlencoded" }),
          body: params.toString()
        }, 6000);
        if (res.ok) {
          const html = await res.text();
          const matches = Array.from(html.matchAll(/<a\s+[^>]*href=["']([^"']+\.html)["'][^>]*title=["']([^"']+)["']/gi));
          if (matches.length > 0) {
            return matches.map((m) => ({
              url: m[1].startsWith("http") ? m[1] : (MAIN_URL + (m[1].startsWith("/") ? "" : "/") + m[1]),
              title: m[2]
            }));
          }
        }
      } catch (_) {}
    }
    return [];
  }

  async function resolveVegaLink(linkUrl, referer) {
    try {
      if (!linkUrl) return [];
      const out = [];
      if (linkUrl.includes("fast-dl") || linkUrl.includes("fastdl")) {
        const fr = await fetchWithTimeout(linkUrl, { headers: Object.assign({}, HEADERS, { Referer: referer }) }, 5500);
        if (fr.ok) {
          const fh = await fr.text();
          const dlBtnMatch = fh.match(/href=["'](dl\.php\?code=[^"']+)["']/i);
          if (dlBtnMatch) {
            const finalDlUrl = new URL(linkUrl).origin + "/dl/" + dlBtnMatch[1];
            const finalRes = await fetchWithTimeout(finalDlUrl, { headers: Object.assign({}, HEADERS, { Referer: linkUrl }), redirect: "manual" }, 5000);
            const loc = finalRes.headers.get("location");
            if (loc && isDirectPlayableUrl(loc)) out.push({ url: loc, server: "FastDL", referer: linkUrl });
          }
          const m = fh.match(/var\s+(?:reurl|url)\s*=\s*["']([^"']+)["']/i);
          if (m) {
            let direct = m[1];
            if (direct.includes("link=")) direct = direct.split("link=").pop();
            direct = direct.replace(/^\(/, "").replace(/\)$/, "").trim();
            try { direct = decodeURIComponent(direct); } catch (_) {}
            if (isDirectPlayableUrl(direct)) out.push({ url: direct, server: "FastDL Direct", referer: linkUrl });
          }
        }
      } else if (linkUrl.includes("pixeldrain.com/u/")) {
        const idMatch = linkUrl.match(/pixeldrain\.com\/u\/([a-zA-Z0-9_-]+)/);
        if (idMatch) out.push({ url: "https://pixeldrain.com/api/file/" + idMatch[1], server: "Pixeldrain", referer: "https://pixeldrain.com/" });
      } else if (linkUrl.includes("hubcloud")) {
        const currentUrl = linkUrl.replace(/hubcloud\.(ink|dad|cx|lol|top|rocks|site|buzz|ist)/gi, "hubcloud.mov");
        const hr = await fetchWithTimeout(currentUrl, { headers: Object.assign({}, HEADERS, { Referer: referer }) }, 5500);
        if (hr.ok) {
          const hh = await hr.text();
          const m = hh.match(/var\s+url\s*=\s*['"]([^'"]+)['"]/i) || hh.match(/id=["']download["'][^>]*href=["']([^"']+)["']/i);
          if (m) {
            let nUrl = m[1];
            if (!nUrl.startsWith("http")) {
              const uObj = new URL(currentUrl);
              nUrl = uObj.protocol + "//" + uObj.hostname + "/" + nUrl.replace(/^\//, "");
            }
            const r2 = await fetchWithTimeout(nUrl, { headers: Object.assign({}, HEADERS, { Referer: currentUrl }) }, 5500);
            if (r2.ok) {
              const h2 = await r2.text();
              const mirrors = Array.from(h2.matchAll(/href=["']([^"']*(?:r2\.dev|workers\.dev|googleusercontent\.com|pixeldrain\.com\/(?:u|api\/file)\/|cloudflarestorage)[^"']*)["']/gi)).map((x) => x[1]);
              for (let mu of mirrors) {
                if (mu.includes("pixeldrain.com/u/")) mu = mu.replace("pixeldrain.com/u/", "pixeldrain.com/api/file/");
                if (isDirectPlayableUrl(mu)) {
                  const srv = mu.includes("r2.dev") ? "HubCloud R2" : mu.includes("workers.dev") ? "ZipDisk" : mu.includes("pixeldrain") ? "PixelServer" : "HubCloud Direct";
                  out.push({ url: mu, server: srv, referer: nUrl });
                }
              }
            }
          }
        }
      } else if (/\.(?:mkv|mp4|m3u8|mpd)(?:$|\?)/i.test(linkUrl) && isDirectPlayableUrl(linkUrl)) {
        out.push({ url: linkUrl, server: "Direct CDN", referer: referer });
      }
      return out;
    } catch (_) {
      return [];
    }
  }

  function matchesTargetEpisode(text, season, episode) {
    if (!season || !episode) return true;
    const s = Number(season);
    const e = Number(episode);
    const seRe = new RegExp("\\bS0?" + s + "[\\s._-]*E0?" + e + "\\b", "i");
    const epRe = new RegExp("\\b(?:episode|ep)[\\s._-]*0?" + e + "\\b", "i");
    return seRe.test(text) || epRe.test(text);
  }

  async function getDownloadLinks(postUrl, postTitle, mediaInfo, mediaType, season, episode) {
    const response = await fetchWithTimeout(postUrl, { headers: HEADERS }, 7500);
    if (!response.ok) return [];
    const html = await response.text();
    const linkRegex = /href="([^"]*(?:nexdrive|hubcloud|fast-?dl|v-?cloud|pixeldrain|hubcdn)[^"]*)"/gi;
    const seenBlocks = new Set();
    const downloadBlocks = [];
    let match;
    while ((match = linkRegex.exec(html)) !== null) {
      const link = match[1];
      if (seenBlocks.has(link)) continue;
      seenBlocks.add(link);
      const preText = html.slice(Math.max(0, match.index - 900), match.index);
      const headings = Array.from(preText.matchAll(/<(?:h[1-6]|p)[^>]*>([\s\S]*?(?:240p|360p|480p|720p|1080p|1440p|2160p|4k|uhd|cam|hdtc)[\s\S]*?)<\/(?:h[1-6]|p)>/gi));
      let bestHeading = postTitle;
      if (headings.length > 0) {
        const rawH = headings[headings.length - 1][1].replace(/<[^>]+>/g, " ").replace(/&#x?[0-9a-f]+;|&[a-z]+;/gi, " ").trim();
        const lines = rawH.split(/\r?\n/).map((l) => l.trim()).filter(Boolean);
        bestHeading = lines.find((l) => /(?:240p|360p|480p|720p|1080p|1440p|2160p|4k|cam)/i.test(l)) || lines[lines.length - 1] || postTitle;
      }
      downloadBlocks.push({ url: link, heading: bestHeading });
    }

    // No artificial slice(0,3) or streams.length >= 4 cap — resolve ALL quality blocks in parallel batches!
    const streams = [];
    const seenUrls = new Set();
    const isSeries = mediaType === "tv" || mediaType === "series";

    const processBlock = async (block) => {
      const link = block.url;
      const blockTitle = block.heading;
      if (link.includes("nexdrive")) {
        try {
          const nexRes = await fetchWithTimeout(link, { headers: Object.assign({}, HEADERS, { Referer: postUrl }) }, 6000);
          if (!nexRes.ok) return;
          const nexHtml = await nexRes.text();
          const allLinks = Array.from(nexHtml.matchAll(/href="([^"]*(?:fast-?dl|v-?cloud|hubcloud|hubcdn|pixeldrain|googleusercontent)[^"]*)"[^>]*>([\s\S]*?)<\/a>/gi));
          const candidateLinks = isSeries && episode
            ? allLinks.filter((f) => {
                const label = f[2].replace(/<[^>]+>/g, " ").trim();
                return matchesTargetEpisode(label + " " + f[1], season, episode);
              })
            : allLinks;
          const targetLinks = candidateLinks.slice(0, 12);
          await Promise.all(targetLinks.map(async (f) => {
            const resolvedList = await resolveVegaLink(f[1], link);
            const labelClean = f[2].replace(/<[^>]+>/g, " ").replace(/&#x?[0-9a-f]+;|&[a-z]+;/gi, " ").replace(/\s+/g, " ").trim();
            for (const r of resolvedList) {
              if (!seenUrls.has(r.url)) {
                seenUrls.add(r.url);
                streams.push(buildStreamObject({
                  title: mediaInfo.title || postTitle,
                  year: mediaInfo.year,
                  season: isSeries ? season : null,
                  episode: isSeries ? episode : null,
                  filename: blockTitle,
                  rawText: [postTitle, blockTitle, labelClean].filter(Boolean).join(" "),
                  server: r.server || labelClean || "Vega Server",
                  url: r.url,
                  referer: r.referer
                }));
              }
            }
          }));
        } catch (_) {}
      } else {
        if (isSeries && episode && !matchesTargetEpisode(blockTitle + " " + link, season, episode)) return;
        const resolvedList = await resolveVegaLink(link, postUrl);
        for (const r of resolvedList) {
          if (!seenUrls.has(r.url)) {
            seenUrls.add(r.url);
            streams.push(buildStreamObject({
              title: mediaInfo.title || postTitle,
              year: mediaInfo.year,
              season: isSeries ? season : null,
              episode: isSeries ? episode : null,
              filename: blockTitle,
              rawText: [postTitle, blockTitle].filter(Boolean).join(" "),
              server: r.server || "Vega Direct",
              url: r.url,
              referer: r.referer
            }));
          }
        }
      }
    };

    const maxBlocks = Math.min(downloadBlocks.length, 10);
    await Promise.all(downloadBlocks.slice(0, maxBlocks).map(processBlock));
    return streams;
  }

  async function getStreams(tmdbId, mediaType, season, episode, userConfig = {}) {
    try {
      void userConfig;
      const isSeries = mediaType === "tv" || mediaType === "series";
      const sNum = isSeries ? (parseInt(season, 10) || 1) : null;
      const eNum = isSeries ? (parseInt(episode, 10) || 1) : null;
      let imdbId = (typeof tmdbId === "string" && tmdbId.startsWith("tt")) ? tmdbId : null;
      const mediaInfo = await getTMDBDetails(tmdbId, isSeries ? "tv" : "movie");
      if (!mediaInfo || !mediaInfo.title) return [];
      if (!imdbId && mediaInfo.imdbId) imdbId = mediaInfo.imdbId;

      const searchResults = await searchVega(imdbId, mediaInfo.title);
      if (!searchResults.length) return [];
      // Remove unsafe searchResults[0] fallback!
      const bestMatch = findBestVegaMatch(searchResults, mediaInfo, isSeries ? "tv" : "movie", sNum);
      if (!bestMatch) return [];

      const streams = await getDownloadLinks(bestMatch.url, bestMatch.title, mediaInfo, isSeries ? "tv" : "movie", sNum, eNum);
      streams.sort((a, b) => (QUALITY_RANK[b.quality] || 0) - (QUALITY_RANK[a.quality] || 0));
      return streams;
    } catch (e) {
      console.error("[VegaMovies] Error:", e && e.message);
      return [];
    }
  }

  if (typeof module !== "undefined" && module.exports) module.exports = { getStreams };
  if (typeof globalThis !== "undefined") globalThis.getStreams = getStreams;
  if (typeof global !== "undefined") global.getStreams = getStreams;
})();

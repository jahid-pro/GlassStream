/* DesiFlix Nuvio Provider - De-obfuscated & Upgraded Quality/Language Tracking + ExoPlayer Playback */
(function() {
  "use strict";

  const PROVIDER_ID = "desiflix";
  const PROVIDER_NAME = "DesiFlix";
  const DESIFLIX_BASE = "https://manifest.desitvhub.eu.org";
  const TMDB_API_KEY = "1865f43a0549ca50d341dd9ab8b29f49";
  const FETCH_TIMEOUT = 12000;
  const USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36";

  // --- Shared Quality, Language & ExoPlayer Helpers ---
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
    const fullText = Array.prototype.slice.call(arguments).filter(Boolean).join(" ").replace(/desiflix|4khdhub|hdhub4u/gi, "");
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
      label = "Hindi";
      list = ["Hindi"];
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
    if (lower.includes("t.me/") || lower.includes("/slowdown") || lower.includes("captcha") || lower.includes("youtube.com/") || lower.includes("youtu.be/") || lower.includes("/embed/")) return false;
    return true;
  }

  function extractSize(text) {
    const m = String(text || "").match(/\[?\b([0-9]+(?:\.[0-9]+)?)\s*([GM]B)\b\]?/i);
    return m ? (m[1] + " " + m[2].toUpperCase()) : "";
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

  async function fetchJson(url) {
    let timer = null;
    const controller = typeof AbortController !== "undefined" ? new AbortController() : null;
    try {
      const timeoutPromise = new Promise((_, reject) => {
        timer = setTimeout(() => {
          try { if (controller) controller.abort(); } catch (_) {}
          reject(new Error("Timeout after " + FETCH_TIMEOUT + "ms"));
        }, FETCH_TIMEOUT);
      });
      const opts = { headers: { "User-Agent": USER_AGENT, "Accept": "application/json" } };
      if (controller) opts.signal = controller.signal;
      const res = await Promise.race([fetch(url, opts), timeoutPromise]);
      if (res && res.ok) return await res.json();
    } catch (_) {}
    finally {
      if (timer) clearTimeout(timer);
    }
    return null;
  }

  async function getTMDBDetails(tmdbId, mediaType) {
    const isSeries = mediaType === "tv" || mediaType === "series";
    const endpoint = isSeries ? "tv" : "movie";
    const url = "https://api.tmdb.org/3/" + endpoint + "/" + tmdbId + "?api_key=" + TMDB_API_KEY + "&append_to_response=external_ids";
    const data = await fetchJson(url);
    if (!data) return { title: "", year: "", imdbId: null };
    return {
      title: (isSeries ? (data.name || data.original_name) : (data.title || data.original_title)) || "",
      year: (isSeries ? (data.first_air_date || "") : (data.release_date || "")).split("-")[0],
      imdbId: data.imdb_id || (data.external_ids && data.external_ids.imdb_id) || null
    };
  }

  function detectServerName(rawObj, fallback) {
    const blob = [rawObj.server, rawObj.name, rawObj.title].filter(Boolean).join(" ");
    const m = blob.match(/(?:HubCloud|G-Direct|V-Cloud|Driveseed|Pixeldrain|FSLv2|FSL|R2|Worker|Server\s*\d+)/i);
    return m ? m[0] : (fallback || PROVIDER_NAME);
  }

  async function getStreams(tmdbId, mediaType, season, episode, userConfig = {}) {
    try {
      void userConfig;
      const isSeries = mediaType === "tv" || mediaType === "series";
      const sNum = isSeries ? (parseInt(season, 10) || 1) : null;
      const eNum = isSeries ? (parseInt(episode, 10) || 1) : null;

      const mediaInfo = await getTMDBDetails(tmdbId, isSeries ? "tv" : "movie");
      const primaryId = mediaInfo.imdbId || String(tmdbId);

      const endpointPath = (id) => isSeries
        ? (DESIFLIX_BASE + "/stream/series/" + id + ":" + sNum + ":" + eNum + ".json")
        : (DESIFLIX_BASE + "/stream/movie/" + id + ".json");

      let data = await fetchJson(endpointPath(primaryId));
      if ((!data || !Array.isArray(data.streams) || data.streams.length === 0) && mediaInfo.imdbId && String(tmdbId) !== mediaInfo.imdbId) {
        data = await fetchJson(endpointPath(String(tmdbId)));
      }
      if (!data || !Array.isArray(data.streams) || data.streams.length === 0) return [];

      const safeTitle = (mediaInfo.title || "").trim();
      const safeYear = mediaInfo.year ? String(mediaInfo.year).trim().slice(0, 4) : "";
      const seTag = isSeries ? ("S" + String(sNum).padStart(2, "0") + "E" + String(eNum).padStart(2, "0")) : "";
      const results = [];
      const seenUrls = new Set();

      for (const s of data.streams) {
        if (!s) continue;
        let url = (s.url || s.externalUrl || "").trim();
        if (url.includes("pixeldrain.com/u/")) {
          url = url.replace("pixeldrain.com/u/", "pixeldrain.com/api/file/");
        }
        if (!isDirectPlayableUrl(url) || seenUrls.has(url)) continue;
        seenUrls.add(url);

        const rawMeta = [s.name, s.title, s.description, s.filename, s.fileName].filter(Boolean).join(" ");
        const qInfo = detectQualityInfo(s.quality || "", rawMeta, url);
        const lInfo = detectLanguagesInfo(s.language || "", rawMeta, url);
        const cleanTitle = (qInfo.hdr ? (qInfo.quality + " " + qInfo.hdr) : qInfo.quality) + " | " + lInfo.label;
        const sizeStr = extractSize(s.size || rawMeta);
        const serverStr = detectServerName(s, PROVIDER_NAME);
        const streamType = url.toLowerCase().includes(".m3u8") ? "m3u8" : url.toLowerCase().includes(".mpd") ? "dash" : url.toLowerCase().includes(".mp4") ? "mp4" : "mkv";

        const displayTitle = safeTitle || "Video";
        const slugTitle = displayTitle.replace(/[^a-zA-Z0-9]+/g, ".").replace(/^\.+|\.+$/g, "") || "Video";
        const langSlug = lInfo.label.replace(/[^a-zA-Z0-9]+/g, ".");
        const filename = slugTitle + (safeYear ? "." + safeYear : "") + (seTag ? "." + seTag : "") + "." + qInfo.quality + (langSlug ? "." + langSlug : "") + "." + (streamType === "mp4" ? "mp4" : "mkv");
        const nameLine = "\u{1F3AC} " + displayTitle + (safeYear ? " (" + safeYear + ")" : "") + (seTag ? " \u2022 " + seTag : "") + " \u{1F4C4} " + filename;
        const extras = extractTechTags(rawMeta);
        const descParts = [displayTitle + (safeYear ? " (" + safeYear + ")" : "") + (seTag ? " \u2022 " + seTag : ""), cleanTitle];
        if (extras.length) descParts.push(extras.join(" \u2022 "));
        if (sizeStr) descParts.push(sizeStr);
        descParts.push("\u{1F3F7}\uFE0F " + serverStr);

        const proxyHeaders = (s.behaviorHints && s.behaviorHints.proxyHeaders && s.behaviorHints.proxyHeaders.request) || {};
        const headers = Object.assign({ "User-Agent": USER_AGENT, "Referer": DESIFLIX_BASE + "/" }, proxyHeaders, s.headers || {});

        results.push({
          name: nameLine,
          title: cleanTitle,
          description: descParts.join(" \u2022 "),
          url: url,
          quality: qInfo.quality,
          language: lInfo.label,
          languages: lInfo.list,
          server: serverStr,
          provider: PROVIDER_ID,
          size: sizeStr,
          type: streamType,
          headers: headers,
          behaviorHints: { proxyHeaders: { request: headers } },
          subtitles: Array.isArray(s.subtitles) ? s.subtitles : []
        });
      }

      results.sort((a, b) => (QUALITY_RANK[b.quality] || 0) - (QUALITY_RANK[a.quality] || 0));
      return results;
    } catch (e) {
      console.error("[DesiFlix] Error:", e && e.message);
      return [];
    }
  }

  if (typeof module !== "undefined" && module.exports) module.exports = { getStreams };
  if (typeof globalThis !== "undefined") globalThis.getStreams = getStreams;
  if (typeof global !== "undefined") global.getStreams = getStreams;
})();

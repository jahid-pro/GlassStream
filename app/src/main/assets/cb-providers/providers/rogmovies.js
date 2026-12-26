var __defProp = Object.defineProperty;
var __defProps = Object.defineProperties;
var __getOwnPropDescs = Object.getOwnPropertyDescriptors;
var __getOwnPropSymbols = Object.getOwnPropertySymbols;
var __hasOwnProp = Object.prototype.hasOwnProperty;
var __propIsEnum = Object.prototype.propertyIsEnumerable;
var __defNormalProp = (obj, key, value) => key in obj ? __defProp(obj, key, { enumerable: true, configurable: true, writable: true, value }) : obj[key] = value;
var __spreadValues = (a, b) => {
  for (var prop in b || (b = {}))
    if (__hasOwnProp.call(b, prop))
      __defNormalProp(a, prop, b[prop]);
  if (__getOwnPropSymbols)
    for (var prop of __getOwnPropSymbols(b)) {
      if (__propIsEnum.call(b, prop))
        __defNormalProp(a, prop, b[prop]);
    }
  return a;
};
var __spreadProps = (a, b) => __defProps(a, __getOwnPropDescs(b));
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
var __defProp2 = Object.defineProperty;
var __defProps2 = Object.defineProperties;
var __getOwnPropDescs2 = Object.getOwnPropertyDescriptors;
var __getOwnPropSymbols2 = Object.getOwnPropertySymbols;
var __hasOwnProp2 = Object.prototype.hasOwnProperty;
var __propIsEnum2 = Object.prototype.propertyIsEnumerable;
var __defNormalProp2 = (obj, key, value) => key in obj ? __defProp2(obj, key, { enumerable: true, configurable: true, writable: true, value }) : obj[key] = value;
var __spreadValues2 = (a, b) => {
  for (var prop in b || (b = {}))
    if (__hasOwnProp2.call(b, prop))
      __defNormalProp2(a, prop, b[prop]);
  if (__getOwnPropSymbols2)
    for (var prop of __getOwnPropSymbols2(b)) {
      if (__propIsEnum2.call(b, prop))
        __defNormalProp2(a, prop, b[prop]);
    }
  return a;
};
var __spreadProps2 = (a, b) => __defProps2(a, __getOwnPropDescs2(b));
var __async2 = (__this, __arguments, generator) => {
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
if (typeof AbortSignal !== "undefined" && !AbortSignal.timeout) {
  AbortSignal.timeout = function(ms) {
    var controller = new AbortController();
    setTimeout(function() {
      try {
        controller.abort();
      } catch (_) {
      }
    }, ms);
    return controller.signal;
  };
}
var TMDB_API_KEY = "1865f43a0549ca50d341dd9ab8b29f49";
var TMDB_BASE_URL = "https://api.tmdb.org/3";
var DOMAINS_URL = "https://cdn.jsdelivr.net/gh/phisher98/TVVVV@main/domains.json";
var MAIN_URL = "https://rogmovies.boats";
var DOMAIN_CACHE_TTL = 4 * 60 * 60 * 1e3;
var domainCacheTimestamp = 0;
var HEADERS = {
  "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
  "Referer": `${MAIN_URL}/`
};
function fetchAndUpdateDomain() {
  return __async2(this, null, function* () {
    const now = Date.now();
    if (now - domainCacheTimestamp < DOMAIN_CACHE_TTL)
      return;
    try {
      const response = yield fetch(DOMAINS_URL, {
        method: "GET",
        headers: { "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64)" }
      });
      if (response.ok) {
        const data = yield response.json();
        if (data && data.rogmovies) {
          let candidate = data.rogmovies;
          try {
            const probe = yield fetch(candidate, { method: "HEAD", headers: { "User-Agent": "Mozilla/5.0" }, signal: AbortSignal.timeout(2500) });
            if (!probe.ok && probe.status >= 400)
              throw new Error("unreachable");
            MAIN_URL = candidate;
          } catch (_) {
            MAIN_URL = "https://rogmovies.boats";
          }
          HEADERS.Referer = `${MAIN_URL}/`;
          domainCacheTimestamp = now;
        }
      }
    } catch (_) {
    }
  });
}
function getTMDBDetails(tmdbId, mediaType) {
  return __async2(this, null, function* () {
    var _a, _b;
    if (typeof tmdbId === "string" && tmdbId.startsWith("tt")) {
      try {
        const findUrl = `${TMDB_BASE_URL}/find/${tmdbId}?api_key=${TMDB_API_KEY}&external_source=imdb_id`;
        const res = yield fetch(findUrl, { headers: { "Accept": "application/json" } });
        if (res.ok) {
          const findData = yield res.json();
          const results = mediaType === "tv" ? findData.tv_results : findData.movie_results;
          if (results && results.length > 0) {
            const item = results[0];
            return {
              title: mediaType === "tv" ? item.name : item.title,
              year: (_a = mediaType === "tv" ? item.first_air_date : item.release_date) == null ? void 0 : _a.split("-")[0]
            };
          }
        }
      } catch (e) {
      }
    }
    const endpoint = mediaType === "tv" ? "tv" : "movie";
    const url = `${TMDB_BASE_URL}/${endpoint}/${tmdbId}?api_key=${TMDB_API_KEY}`;
    const response = yield fetch(url, { method: "GET", headers: { "Accept": "application/json" } });
    if (!response.ok)
      throw new Error(`TMDB error: ${response.status}`);
    const data = yield response.json();
    return {
      title: mediaType === "tv" ? data.name : data.title,
      year: (_b = mediaType === "tv" ? data.first_air_date : data.release_date) == null ? void 0 : _b.split("-")[0]
    };
  });
}
function searchRog(imdbId, title) {
  return __async2(this, null, function* () {
    yield fetchAndUpdateDomain();
    const queriesToTry = [];
    if (title)
      queriesToTry.push(title);
    if (imdbId && imdbId.startsWith("tt"))
      queriesToTry.push(imdbId);
    for (const q of queriesToTry) {
      try {
        const searchUrl = `${MAIN_URL}/ts-search.php?q=${encodeURIComponent(q)}&page=1`;
        const response = yield fetch(searchUrl, {
          headers: __spreadProps(__spreadValues({}, HEADERS), {
            Referer: `${MAIN_URL}/search.html?q=${encodeURIComponent(q)}`
          })
        });
        if (response.ok) {
          const data = yield response.json();
          if (data && data.hits && data.hits.length > 0) {
            return data.hits.map((hit) => {
              const doc = hit.document || {};
              let pUrl = doc.permalink || "";
              if (pUrl && !pUrl.startsWith("http")) {
                pUrl = `${MAIN_URL}${pUrl.startsWith("/") ? "" : "/"}${pUrl}`;
              }
              return {
                url: pUrl,
                title: doc.post_title || ""
              };
            }).filter((item) => item.url && item.title);
          }
        }
      } catch (e) {
      }
      try {
        const params = new URLSearchParams();
        params.append("do", "search");
        params.append("subaction", "search");
        params.append("story", q);
        const searchUrl = `${MAIN_URL}/index.php?do=search`;
        const response = yield fetch(searchUrl, {
          method: "POST",
          headers: __spreadProps(__spreadValues({}, HEADERS), { "Content-Type": "application/x-www-form-urlencoded" }),
          body: params.toString()
        });
        if (!response.ok)
          continue;
        const html = yield response.text();
        const articleMatches = [...html.matchAll(/<a\s+[^>]*href=["']([^"']+\.html)["'][^>]*title=["']([^"']+)["']/gi)];
        if (articleMatches.length > 0) {
          const qWords = q.toLowerCase().replace(/[^a-z0-9 ]/g, " ").split(/\s+/).filter((w) => w.length > 2);
          const matched = articleMatches.filter((m) => {
            const t = (m[2] || "").toLowerCase();
            return qWords.some((w) => t.includes(w));
          });
          const chosen = matched.length > 0 ? matched : articleMatches;
          return chosen.map((m) => ({
            url: m[1].startsWith("http") ? m[1] : `${MAIN_URL}${m[1]}`,
            title: m[2]
          }));
        }
      } catch (e) {
      }
    }
    return [];
  });
}
function formatCholeCard(opt) {
  var raw = [opt.filename || "", opt.rawText || "", opt.server || "", opt.quality || "", opt.size || "", opt.title || ""].join(" ");
  var text = raw.trim();
  var cleanText = text.replace(/4khdhub/gi, "").replace(/hdhub4u/gi, "");
  var res = "";
  var qCheck = opt.quality ? String(opt.quality).trim() : "";
  if (/\b(?:2160p|4k|uhd)\b/i.test(qCheck) || /\b(?:2160p|4k|uhd)\b/i.test(cleanText))
    res = "4K UHD";
  else if (/\b(?:1080p|fhd)\b/i.test(qCheck) || /\b(?:1080p|fhd)\b/i.test(cleanText))
    res = "1080p FHD";
  else if (/\b(?:720p|hd)\b/i.test(qCheck) || /\b(?:720p|hd)\b/i.test(cleanText))
    res = "720p HD";
  else if (/\b(?:480p|sd)\b/i.test(qCheck) || /\b(?:480p|sd)\b/i.test(cleanText))
    res = "480p SD";
  else
    res = qCheck ? qCheck.toUpperCase() : "1080p FHD";
  var source = "WEB-DL";
  if (/\bremux\b/i.test(text))
    source = "REMUX";
  else if (/\b(?:bluray|bdrip|brrip)\b/i.test(text))
    source = "BluRay";
  else if (/\b(?:web-?dl|webrip|web)\b/i.test(text))
    source = "WEB-DL";
  else if (/\bhdtv\b/i.test(text))
    source = "HDTV";
  var codecs = [];
  if (/\b(?:hevc|x265|h\.?265)\b/i.test(text))
    codecs.push("HEVC");
  else if (/\b(?:x264|h\.?264|avc)\b/i.test(text))
    codecs.push("AVC");
  else
    codecs.push(res.includes("4K") ? "HEVC" : "AVC");
  var hdr = [];
  if (/\b(?:dolby\s*vision|dv)\b/i.test(text))
    hdr.push("Dolby Vision");
  if (/\bhdr10\+\b/i.test(text))
    hdr.push("HDR10+");
  else if (/\b(?:hdr10|hdr)\b/i.test(text))
    hdr.push("HDR");
  var audio = [];
  var hasAtmos = /\b(?:atmos|ddpa)\b/i.test(text);
  var hasTrueHD = /\btruehd\b/i.test(text);
  var hasDTSHD = /\bdts-?hd(?:\s*ma)?\b/i.test(text);
  var hasDTS = /\bdts\b/i.test(text);
  var hasDDP = /\b(?:ddp|dd\+|eac3)\b/i.test(text);
  var hasDD = /\b(?:dd|ac3)\b/i.test(text);
  var has71 = /7\.1/i.test(text);
  var has51 = /5\.1/i.test(text);
  if (hasAtmos)
    audio.push("Dolby Atmos" + (has71 ? " 7.1" : has51 ? " 5.1" : ""));
  else if (hasTrueHD)
    audio.push("TrueHD" + (has71 ? " 7.1" : has51 ? " 5.1" : ""));
  else if (hasDTSHD)
    audio.push("DTS-HD MA" + (has71 ? " 7.1" : has51 ? " 5.1" : ""));
  else if (hasDTS)
    audio.push("DTS" + (has51 ? " 5.1" : ""));
  else if (hasDDP)
    audio.push("DDP 5.1");
  else if (hasDD)
    audio.push("DD 5.1");
  else
    audio.push("AAC");
  var langs = [];
  if (/\b(?:hindi|hin)\b/i.test(text))
    langs.push("\u{1F1EE}\u{1F1F3} Hindi");
  if (/\b(?:tamil|tam)\b/i.test(text))
    langs.push("\u{1F1EE}\u{1F1F3} Tamil");
  if (/\b(?:telugu|tel)\b/i.test(text))
    langs.push("\u{1F1EE}\u{1F1F3} Telugu");
  if (/\b(?:english|eng)\b/i.test(text))
    langs.push("\u{1F1EC}\u{1F1E7} English");
  if (/\b(?:korean|kor)\b/i.test(text))
    langs.push("\u{1F1F0}\u{1F1F7} Korean");
  if (/\b(?:japanese|jap|jpn)\b/i.test(text))
    langs.push("\u{1F1EF}\u{1F1F5} Japanese");
  if (/\bdual[- ]?audio\b/i.test(text))
    langs.push("\u{1F310} Dual-Audio");
  if (/\bmulti[- ]?audio\b/i.test(text))
    langs.push("\u{1F310} Multi-Audio");
  if (langs.length === 0)
    langs.push(opt.defaultLang || "\u{1F310} Multi-Audio");
  var uniqueLangs = Array.from(new Set(langs));
  var sizeMatch = text.match(/(?:💾\s*|\[|\b)([0-9.]+\s*[GM]B)(?:\]|\b)/i);
  var rawSize = opt.size || (sizeMatch ? sizeMatch[1] : "");
  var size = rawSize ? rawSize.replace(/([0-9.]+)\s*([GM]B)/i, "$1 $2").toUpperCase() : "Direct";
  var server = opt.server || "RogMovies";
  var provider = opt.provider || "RogMovies";
  var baseTitle = (opt.title || "Video").replace(/[^a-zA-Z0-9]+/g, ".");
  var yr = opt.year ? "." + opt.year : "";
  var se = opt.season && opt.episode ? ".S" + String(opt.season).padStart(2, "0") + "E" + String(opt.episode).padStart(2, "0") : "";
  var r = res ? "." + res.replace(/\s+/g, ".") : "";
  var s = source ? "." + source : "";
  var c = codecs.length ? "." + codecs.join(".") : "";
  var a = audio.length ? "." + audio[0].replace(/[^a-zA-Z0-9]+/g, ".") : "";
  var g = "-" + provider;
  var filename = opt.filename && opt.filename.endsWith(".mkv") && !opt.filename.includes(" ") ? opt.filename : baseTitle + yr + se + r + s + c + a + g + ".mkv";
  var specTags = [res, source].concat(codecs).filter(Boolean);
  var seasonEp = opt.season && opt.episode ? " \u2022 S" + String(opt.season).padStart(2, "0") + "E" + String(opt.episode).padStart(2, "0") : "";
  var line1 = "\u{1F3AC} " + (opt.title || "Unknown") + (opt.year ? " (" + opt.year + ")" : "") + seasonEp + (specTags.length ? " [" + specTags.join(" \u2022 ") + "]" : "");
  var line2 = "\u{1F4C4} " + filename;
  var av = hdr.concat(audio);
  var line3 = av.length ? "\u{1F48E} " + av.join(" \u2022 ") : "";
  var line4 = uniqueLangs.length ? "\u{1F310} " + uniqueLangs.join(" \u2022 ") : "";
  var meta = [];
  if (size)
    meta.push("\u{1F4E6} " + size);
  if (opt.seeders !== void 0 && opt.seeders !== null && opt.seeders !== "")
    meta.push("\u{1F7E2} " + opt.seeders + " Seeders");
  if (server)
    meta.push("\u{1F3F7}\uFE0F " + server);
  meta.push("\u{1F517} " + provider);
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
    size: size || "Direct"
  };
}
function resolveVegaLink(linkUrl, referer) {
  return __async(this, null, function* () {
    try {
      if (linkUrl.includes("fast-dl") || linkUrl.includes("fastdl")) {
        const fr = yield fetch(linkUrl, {
          headers: __spreadProps(__spreadValues({}, HEADERS), { Referer: referer }),
          signal: typeof AbortSignal !== "undefined" && AbortSignal.timeout ? AbortSignal.timeout(5e3) : void 0
        });
        if (fr.ok) {
          const fh = yield fr.text();
          const dlBtnMatch = fh.match(/href=["'](dl\.php\?code=[^"']+)["']/i);
          if (dlBtnMatch) {
            const finalDlUrl = `${new URL(linkUrl).origin}/dl/${dlBtnMatch[1]}`;
            const finalRes = yield fetch(finalDlUrl, {
              headers: __spreadProps(__spreadValues({}, HEADERS), { Referer: linkUrl }),
              redirect: "manual"
            });
            const loc = finalRes.headers.get("location");
            if (loc && loc.startsWith("http")) {
              return loc;
            }
          }
          const m = fh.match(/var\s+(?:reurl|url)\s*=\s*["']([^"']+)["']/i);
          if (m) {
            let direct = m[1];
            if (direct.includes("link=")) {
              direct = direct.split("link=").pop();
            }
            direct = direct.replace(/^\(/, "").replace(/\)$/, "").trim();
            try {
              direct = decodeURIComponent(direct);
            } catch (_) {
            }
            if (direct.startsWith("http")) {
              return direct;
            }
          }
        }
      } else if (linkUrl.includes("pixeldrain.com/u/")) {
        const idMatch = linkUrl.match(/pixeldrain\.com\/u\/([a-zA-Z0-9_-]+)/);
        if (idMatch) {
          return `https://pixeldrain.com/api/file/${idMatch[1]}`;
        }
      } else if (linkUrl.includes("hubcloud")) {
        let currentUrl = linkUrl.replace(/hubcloud\.(ink|dad|cx|lol|top|rocks|site|buzz|ist)/gi, "hubcloud.mov");
        const hr = yield fetch(currentUrl, {
          headers: __spreadProps(__spreadValues({}, HEADERS), { Referer: referer }),
          signal: typeof AbortSignal !== "undefined" && AbortSignal.timeout ? AbortSignal.timeout(4e3) : void 0
        });
        if (hr.ok) {
          const hh = yield hr.text();
          const m = hh.match(/var\s+url\s*=\s*['"]([^'"]+)['']/i) || hh.match(/id=["']download["'][^>]*href=["']([^"']+)["']/i);
          if (m) {
            let nUrl = m[1];
            if (!nUrl.startsWith("http")) {
              const uObj = new URL(currentUrl);
              nUrl = `${uObj.protocol}//${uObj.hostname}/${nUrl.replace(/^\//, "")}`;
            }
            const r2 = yield fetch(nUrl, {
              headers: __spreadProps(__spreadValues({}, HEADERS), { Referer: currentUrl }),
              signal: typeof AbortSignal !== "undefined" && AbortSignal.timeout ? AbortSignal.timeout(4e3) : void 0
            });
            if (r2.ok) {
              const h2 = yield r2.text();
              const mDirect = [...h2.matchAll(/href=["']([^"']*(?:r2\.dev|workers\.dev|gpdl|pixeldrain)[^"']*)["']/gi)].map((x) => x[1]);
              if (mDirect.length > 0) {
                return mDirect[0];
              }
            }
          }
        }
      } else if (linkUrl.endsWith(".mkv") || linkUrl.endsWith(".mp4") || linkUrl.includes(".m3u8")) {
        return linkUrl;
      }
    } catch (_) {
    }
    return null;
  });
}
function getDownloadLinks(postUrl, postTitle, mediaInfo, mediaType, season, episode) {
  return __async(this, null, function* () {
    try {
      const response = yield fetch(postUrl, { headers: HEADERS });
      if (!response.ok)
        return [];
      const html = yield response.text();
      const linkRegex = /href="([^"]*(?:nexdrive|hubcloud|fast-dl|v-cloud|pixeldrain|drive)[^"]*)"/gi;
      let match;
      const downloadBlocks = [];
      while ((match = linkRegex.exec(html)) !== null) {
        const link = match[1];
        const preText = html.slice(Math.max(0, match.index - 800), match.index);
        const headings = [...preText.matchAll(/<(?:h[1-6]|p)[^>]*>([\s\S]*?(?:480p|720p|1080p|2160p|4k)[\s\S]*?)<\/(?:h[1-6]|p)>/gi)];
        let bestHeading = postTitle;
        if (headings.length > 0) {
          const rawH = headings[headings.length - 1][1].replace(/<[^>]+>/g, "").replace(/&#x?[0-9a-f]+;|&[a-z]+;/gi, "").trim();
          const lines = rawH.split(/\r?\n/).map((l) => l.trim()).filter(Boolean);
          const qualLine = lines.find((l) => /(?:480p|720p|1080p|2160p|4k)/i.test(l));
          bestHeading = qualLine || lines[lines.length - 1] || postTitle;
        }
        downloadBlocks.push({ url: link, heading: bestHeading });
      }
      const seen = /* @__PURE__ */ new Set();
      const uniqueBlocks = [];
      for (const b of downloadBlocks) {
        if (!seen.has(b.url)) {
          seen.add(b.url);
          uniqueBlocks.push(b);
        }
      }
      const streams = [];
      for (const block of uniqueBlocks.slice(0, 3)) {
        const link = block.url;
        const blockTitle = block.heading;
        const qMatch = blockTitle.match(/(2160p|4k|1080p|720p|480p)/i);
        const qStr = qMatch ? qMatch[1].toUpperCase() : "1080P";
        const sizeMatch = blockTitle.match(/\[([0-9.]+\s*(?:GB|MB))\]/i);
        const sizeStr = sizeMatch ? sizeMatch[1] : "";
        if (link.includes("nexdrive")) {
          try {
            const nexRes = yield fetch(link, { headers: __spreadProps(__spreadValues({}, HEADERS), { Referer: postUrl }) });
            if (!nexRes.ok)
              continue;
            const nexHtml = yield nexRes.text();
            const allLinks = [...nexHtml.matchAll(/href="([^"]*(?:fast-?dl|v-?cloud|filebee|dgdrive|hubcloud|pixeldrain)[^"]*)"[^>]*>([\s\S]*?)<\/a>/gi)];
            const finalLinks = allLinks.slice(0, 2);
            const resolvePromises = finalLinks.map((f) => __async(this, null, function* () {
              const rawTarget = f[1];
              const resolvedUrl = yield resolveVegaLink(rawTarget, link);
              if (!resolvedUrl)
                return null;
              const serverName = f[2].replace(/<[^>]+>/g, "").replace(/&#x?[0-9a-f]+;|&[a-z]+;/gi, "").replace(/\s+/g, " ").trim() || "Vega Server";
              const card = formatCholeCard({
                provider: "RogMovies",
                title: mediaInfo && mediaInfo.title || postTitle,
                year: mediaInfo && mediaInfo.year || "",
                season: mediaType === "tv" ? season : null,
                episode: mediaType === "tv" ? episode : null,
                filename: blockTitle,
                server: serverName,
                quality: qStr,
                size: sizeStr,
                url: resolvedUrl
              });
              return __spreadProps(__spreadValues({}, card), {
                url: resolvedUrl,
                provider: "rogmovies"
              });
            }));
            const resolvedResults = yield Promise.allSettled(resolvePromises);
            for (const r of resolvedResults) {
              if (r.status === "fulfilled" && r.value) {
                streams.push(r.value);
              }
            }
            if (streams.length >= 4)
              break;
          } catch (e) {
          }
        } else {
          const resolvedUrl = yield resolveVegaLink(link, postUrl);
          if (resolvedUrl) {
            const card = formatCholeCard({
              provider: "RogMovies",
              title: mediaInfo && mediaInfo.title || postTitle,
              year: mediaInfo && mediaInfo.year || "",
              season: mediaType === "tv" ? season : null,
              episode: mediaType === "tv" ? episode : null,
              filename: blockTitle,
              server: "Direct",
              quality: qStr,
              size: sizeStr,
              url: resolvedUrl
            });
            streams.push(__spreadProps(__spreadValues({}, card), {
              url: resolvedUrl,
              provider: "rogmovies"
            }));
          }
        }
      }
      return streams;
    } catch (e) {
      return [];
    }
  });
}
function getStreams(tmdbId, mediaType = "movie", season = null, episode = null) {
  return __async2(this, null, function* () {
    try {
      let imdbId = typeof tmdbId === "string" && tmdbId.startsWith("tt") ? tmdbId : null;
      let mediaInfo = { title: "", year: "" };
      try {
        mediaInfo = yield getTMDBDetails(tmdbId, mediaType);
      } catch (e) {
      }
      const searchResults = yield searchRog(imdbId, mediaInfo.title);
      if (!searchResults || searchResults.length === 0)
        return [];
      const bestMatch = searchResults[0];
      const streams = yield getDownloadLinks(bestMatch.url, bestMatch.title, mediaInfo, mediaType, season, episode);
      return streams.map((s) => Object.assign({}, s, { type: mediaType }));
    } catch (e) {
      console.error("[RogMovies] Error in getStreams:", e.message);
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
  var __CB_CFG = {"id":"rogmovies","display":"RogMovies","origin":"https://rogmovies.boats","referer":"https://rogmovies.boats/","anime":false,"french":false,"defaultLang":"Hindi + English"};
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

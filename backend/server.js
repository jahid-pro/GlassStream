require('dotenv').config();
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const express = require('express');
const cors = require('cors');
const CryptoJS = require('crypto-js');
const fetch = require('node-fetch');
const { SUPPORTED_PROVIDERS } = require('./providers/registry');

const app = express();
app.use(cors());
app.use(express.json());

const PORT = Number(process.env.PORT || 4000);
const REMOTE_API_AUTH = process.env.REMOTE_API_AUTH || '';
const PROVIDERS_DIR = path.resolve(__dirname, process.env.PROVIDERS_DIR || './providers');
const ALLOW_DEMO_FALLBACK = process.env.ALLOW_DEMO_FALLBACK === 'true';

function authenticate(req, res, next) {
  if (!REMOTE_API_AUTH || REMOTE_API_AUTH === 'MY_REMOTE_API_AUTH') {
    return next();
  }
  const authHeader = req.headers.authorization || '';
  const bearerToken = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : '';
  const apiKeyHeader = (req.headers['x-api-key'] || '').toString().trim();
  const queryToken = (req.query.auth || '').toString().trim();

  if (
    bearerToken === REMOTE_API_AUTH ||
    apiKeyHeader === REMOTE_API_AUTH ||
    queryToken === REMOTE_API_AUTH
  ) {
    return next();
  }
  return res.status(401).json({
    error: 'Unauthorized',
    message: 'Invalid or missing REMOTE_API_AUTH credential.'
  });
}

function normalizeStream(raw, providerId) {
  if (!raw || !raw.url) return null;
  const proxyReqHeaders =
    raw.behaviorHints &&
    raw.behaviorHints.proxyHeaders &&
    raw.behaviorHints.proxyHeaders.request
      ? raw.behaviorHints.proxyHeaders.request
      : {};
  const headers = { ...proxyReqHeaders, ...(raw.headers || {}) };
  const inferredType =
    raw.type ||
    (raw.url.includes('.m3u8')
      ? 'hls'
      : raw.url.includes('.mpd')
      ? 'dash'
      : 'mp4');

  return {
    provider: raw.provider || providerId,
    serverName: raw.serverName || raw.server || raw.name || `${providerId} Main`,
    url: raw.url,
    type: inferredType,
    quality: raw.quality || raw.label || 'Auto',
    headers,
    behaviorHints: raw.behaviorHints || (Object.keys(headers).length ? { proxyHeaders: { request: headers } } : undefined),
    subtitles: Array.isArray(raw.subtitles)
      ? raw.subtitles.map((s) => ({
          url: s.url,
          lang: s.lang || s.language || 'en',
          label: s.label || s.lang || 'English'
        }))
      : [],
    size: raw.size || null,
    downloadable:
      typeof raw.downloadable === 'boolean'
        ? raw.downloadable
        : inferredType === 'mp4'
  };
}

function runProviderModule(providerMeta, params) {
  const filePath = path.join(PROVIDERS_DIR, `${providerMeta.id}.js`);
  if (!fs.existsSync(filePath)) {
    return Promise.resolve({
      status: 'missingFile',
      streams: [],
      error: `Provider module ${providerMeta.id}.js not placed in providers/`
    });
  }

  const code = fs.readFileSync(filePath, 'utf8');
  const moduleObj = { exports: {} };
  const patchedFetch = (url, options = {}) => {
    const mergedHeaders = {
      'User-Agent':
        'Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36',
      ...(options.headers || {})
    };
    return fetch(url, { ...options, headers: mergedHeaders });
  };

  const sandbox = {
    module: moduleObj,
    exports: moduleObj.exports,
    require: (id) => {
      if (id === 'crypto-js') return CryptoJS;
      if (id === 'node-fetch') return patchedFetch;
      throw new Error(`Module '${id}' is blocked inside provider VM sandbox`);
    },
    fetch: patchedFetch,
    CryptoJS,
    URL,
    URLSearchParams,
    Buffer,
    console,
    setTimeout,
    clearTimeout,
    atob: (str) => Buffer.from(str, 'base64').toString('binary'),
    btoa: (str) => Buffer.from(str, 'binary').toString('base64')
  };

  try {
    vm.createContext(sandbox);
    vm.runInContext(code, sandbox, { filename: `${providerMeta.id}.js`, timeout: 8000 });
    const exported = sandbox.module.exports;
    const fn =
      typeof exported === 'function'
        ? exported
        : exported.getStreams || exported.default || exported.fetchStreams;

    if (typeof fn !== 'function') {
      return Promise.resolve({
        status: 'error',
        streams: [],
        error: `${providerMeta.id}.js does not export getStreams(tmdbId, type, season, episode)`
      });
    }

    return Promise.race([
      Promise.resolve(fn(params.tmdbId, params.type, params.season, params.episode)),
      new Promise((_, reject) => setTimeout(() => reject(new Error('Provider timeout (12s)')), 12000))
    ])
      .then((result) => {
        const list = Array.isArray(result) ? result : (result && result.streams) || [];
        const normalized = list.map((item) => normalizeStream(item, providerMeta.id)).filter(Boolean);
        return { status: 'ok', streams: normalized, count: normalized.length };
      })
      .catch((err) => ({
        status: 'error',
        streams: [],
        error: err.message || String(err)
      }));
  } catch (err) {
    return Promise.resolve({
      status: 'error',
      streams: [],
      error: err.message || String(err)
    });
  }
}

app.get('/health', (_req, res) => {
  const installed = SUPPORTED_PROVIDERS.filter((p) =>
    fs.existsSync(path.join(PROVIDERS_DIR, `${p.id}.js`))
  ).map((p) => p.id);

  res.json({
    ok: true,
    service: 'GlassStream Remote Provider API',
    authConfigured: Boolean(REMOTE_API_AUTH && REMOTE_API_AUTH !== 'MY_REMOTE_API_AUTH'),
    totalSupportedProviders: SUPPORTED_PROVIDERS.length,
    installedProvidersCount: installed.length,
    installedProviders: installed,
    timestamp: new Date().toISOString()
  });
});

app.get('/api/providers', authenticate, (_req, res) => {
  const providers = SUPPORTED_PROVIDERS.map((p) => {
    const fileExists = fs.existsSync(path.join(PROVIDERS_DIR, `${p.id}.js`));
    return {
      ...p,
      status: fileExists ? 'installed' : 'missingFile'
    };
  });
  res.json({ providers });
});

app.get('/api/streams', authenticate, async (req, res) => {
  const tmdbId = (req.query.tmdbId || '').toString().trim();
  const type = (req.query.type || 'movie').toString().trim() === 'tv' ? 'tv' : 'movie';
  const season = req.query.season ? Number(req.query.season) : undefined;
  const episode = req.query.episode ? Number(req.query.episode) : undefined;
  const requestedProviders = req.query.providers
    ? req.query.providers
        .toString()
        .split(',')
        .map((s) => s.trim())
        .filter(Boolean)
    : [];

  if (!tmdbId) {
    return res.status(400).json({ error: 'tmdbId query parameter is required' });
  }

  const targets = requestedProviders.length
    ? SUPPORTED_PROVIDERS.filter((p) => requestedProviders.includes(p.id))
    : SUPPORTED_PROVIDERS;

  const providerStatus = {};
  const allStreams = [];

  await Promise.all(
    targets.map(async (providerMeta) => {
      const outcome = await runProviderModule(providerMeta, { tmdbId, type, season, episode });
      providerStatus[providerMeta.id] = {
        status: outcome.status,
        count: outcome.streams.length,
        ...(outcome.error ? { error: outcome.error } : {})
      };
      allStreams.push(...outcome.streams);
    })
  );

  // Optional open-source test stream fallback when no .js modules are mounted yet
  if (allStreams.length === 0 && ALLOW_DEMO_FALLBACK) {
    const sampleHls = normalizeStream(
      {
        provider: 'hdplay4u',
        serverName: 'Cloud CDN (Adaptive HLS)',
        url: 'https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8',
        type: 'hls',
        quality: '1080p',
        headers: { Referer: 'https://glassstream.local/' },
        downloadable: false
      },
      'hdplay4u'
    );
    const sampleMp4 = normalizeStream(
      {
        provider: 'moviebox',
        serverName: 'Direct MP4 Mirror',
        url: 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4',
        type: 'mp4',
        quality: '720p',
        size: '158 MB',
        downloadable: true
      },
      'moviebox'
    );
    allStreams.push(sampleHls, sampleMp4);
  }

  res.json({
    tmdbId,
    type,
    season: season ?? null,
    episode: episode ?? null,
    count: allStreams.length,
    providerStatus,
    streams: allStreams
  });
});

app.listen(PORT, '0.0.0.0', () => {
  console.log(`GlassStream Remote Provider API listening on http://0.0.0.0:${PORT}`);
});

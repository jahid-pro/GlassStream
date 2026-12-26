/**
 * Canonical registry of supported CloudStream / cb-providers modules.
 * Drop any `<id>.js` provider file into `backend/providers/` to activate live scraping.
 */
const SUPPORTED_PROVIDERS = [
  { id: '4khdhub', name: '4KHDHub', categories: ['movie', 'tv'], tags: ['4K', 'HDR', 'HEVC'] },
  { id: 'animedekho', name: 'AnimeDekho', categories: ['tv', 'movie', 'anime'], tags: ['Hindi', 'Sub', 'Anime'] },
  { id: 'animesalt', name: 'AnimeSalt', categories: ['tv', 'movie', 'anime'], tags: ['Multi-Audio', 'Anime'] },
  { id: 'animeworld', name: 'AnimeWorld', categories: ['tv', 'movie', 'anime'], tags: ['Sub', 'Dub', 'Anime'] },
  { id: 'anizone', name: 'AniZone', categories: ['tv', 'anime'], tags: ['1080p', 'Sub'] },
  { id: 'castle', name: 'Castle', categories: ['movie', 'tv'], tags: ['HLS', 'Fast'] },
  { id: 'dahmermovies-4k', name: 'DahmerMovies 4K', categories: ['movie', 'tv'], tags: ['4K', 'Remux'] },
  { id: 'dahmermovies', name: 'DahmerMovies', categories: ['movie', 'tv'], tags: ['1080p', 'Direct'] },
  { id: 'desiflix', name: 'DesiFlix', categories: ['movie', 'tv'], tags: ['Hindi', 'South'] },
  { id: 'einthusan', name: 'Einthusan', categories: ['movie'], tags: ['Regional', 'HD'] },
  { id: 'hdhub4u', name: 'HDHub4U', categories: ['movie', 'tv'], tags: ['4K', '1080p', 'Dual'] },
  { id: 'hdplay4u', name: 'HDPlay4U', categories: ['movie', 'tv'], tags: ['HLS', 'Multi-Server'] },
  { id: 'kurage', name: 'Kurage', categories: ['tv', 'anime'], tags: ['Anime', 'HLS'] },
  { id: 'movieblast', name: 'MovieBlast', categories: ['movie', 'tv'], tags: ['1080p', 'MP4'] },
  { id: 'moviebox', name: 'MovieBox', categories: ['movie', 'tv'], tags: ['HLS', 'Subtitles'] },
  { id: 'moviesdrive', name: 'MoviesDrive', categories: ['movie', 'tv'], tags: ['GDrive', '4K'] },
  { id: 'moviesmod', name: 'MoviesMod', categories: ['movie', 'tv'], tags: ['1080p', 'Dual'] },
  { id: 'movix', name: 'Movix', categories: ['movie', 'tv'], tags: ['FR/EN', 'HLS'] },
  { id: 'persianstremio', name: 'PersianStremio', categories: ['movie', 'tv'], tags: ['FA/EN', 'HLS'] },
  { id: 'playimdb', name: 'PlayIMDb', categories: ['movie', 'tv'], tags: ['Embed', 'HLS'] },
  { id: 'purstream', name: 'PurStream', categories: ['movie', 'tv'], tags: ['FR', '1080p'] },
  { id: 'reanime', name: 'ReAnime', categories: ['tv', 'anime'], tags: ['Anime', '1080p'] },
  { id: 'redflix', name: 'RedFlix', categories: ['movie', 'tv'], tags: ['Multi-CDN', 'HLS'] },
  { id: 'topcartoons', name: 'TopCartoons', categories: ['tv', 'movie', 'cartoon'], tags: ['Cartoons', 'MP4'] },
  { id: 'torrentio', name: 'Torrentio', categories: ['movie', 'tv'], tags: ['4K', 'HDR'] },
  { id: 'uhdmovies', name: 'UHDMovies', categories: ['movie', 'tv'], tags: ['4K', 'DV', 'Atmos'] },
  { id: 'vegamovies', name: 'VegaMovies', categories: ['movie', 'tv'], tags: ['Dual Audio', '1080p'] },
  { id: 'vidnest', name: 'VidNest', categories: ['movie', 'tv'], tags: ['HLS', 'Fast'] },
  { id: 'vidrock', name: 'VidRock', categories: ['movie', 'tv'], tags: ['HLS', 'Multi-Res'] },
  { id: 'zinkmovies', name: 'ZinkMovies', categories: ['movie', 'tv'], tags: ['1080p', 'Direct'] }
];

module.exports = { SUPPORTED_PROVIDERS };

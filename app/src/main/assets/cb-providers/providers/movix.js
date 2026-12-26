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
var _0x2a35f6 = _0x2bf8;
(function(_0x29e659, _0x2ab58e) {
  var _0x357f73 = { _0x3ee5b3: 150, _0x3cb309: 189, _0x2aa0ae: 157, _0x5c703a: 136, _0x1eef60: 155, _0x3d748c: 135, _0x166d50: 166, _0x2df2be: 140 }, _0x5cb990 = _0x2bf8, _0x313054 = _0x29e659();
  while (!![]) {
    try {
      var _0x3dc1fe = parseInt(_0x5cb990(164)) / 1 + -parseInt(_0x5cb990(_0x357f73._0x3ee5b3)) / 2 + parseInt(_0x5cb990(_0x357f73._0x3cb309)) / 3 + -parseInt(_0x5cb990(_0x357f73._0x2aa0ae)) / 4 + parseInt(_0x5cb990(_0x357f73._0x5c703a)) / 5 * (-parseInt(_0x5cb990(_0x357f73._0x1eef60)) / 6) + -parseInt(_0x5cb990(_0x357f73._0x3d748c)) / 7 + -parseInt(_0x5cb990(_0x357f73._0x166d50)) / 8 * (-parseInt(_0x5cb990(_0x357f73._0x2df2be)) / 9);
      if (_0x3dc1fe === _0x2ab58e)
        break;
      else
        _0x313054["push"](_0x313054["shift"]());
    } catch (_0x2cb502) {
      _0x313054["push"](_0x313054["shift"]());
    }
  }
})(_0x157f, 268497);
var TMDB_KEY = _0x2a35f6(173), DOMAINS_URL = "https://raw.githubusercontent.com/wooodyhood/nuvio-repo/main/domains.json", MOVIX_FALLBACK = "cash", _cachedEndpoint = null;
function _0x157f() {
  var _0x19afc0 = ["Bw92AxG", "ovHryLPTrW", "nZiWCa", "CMvWBgfJzq", "Bw92Awu", "CMvMzxjLCG", "zxbPC29Kzv9YDw5FDgLTzq", "rhvHBc1bDwrPBW", "y2fZAa", "mta4mha", "Dw5KzwzPBMvK", "otu5mJe0EMDdEMfy", "8j+nVYa", "l2fWAs9JCgfZBwfSl3r2lW", "8j+hUVcFH7GG4OcIipcFH6VWN4E3", "r0vu", "mtjSCNLnC3C", "zMLYC3rFywLYx2rHDgu", "mtC0odC2ognSDNzkBa", "jMXHBMD1ywDLpwvUlvvt", "BMfTzq", "Dg9vChbLCKnHC2u", "DgHLBG", "ywXS", "C2XPy2u", "mtq5nti2AK1syNje", "BgfUzW", "nZKYndqZmKnTv1bwuG", "mta4ma", "Ahr0Chm6lY9TB3zPEc4", "ig1PBG", "zM9YrwfJAa", "zhvYyxrPB24", "yxbP", "zJnKnZu3odi0zJa4zweYy2zMndvLyJHMndDJytnHmwu", "Ahr0Chm6lY9HCgKUDgHLBw92AwvKyI5VCMCVmY8", "jMvWAxnVzgu9", "8j+hQ/cFH7C", "zMLSDgvY", "zxHWB3j0CW", "tw92AxG", "BgvUz3rO", "z2v0u3rYzwfTCW", "Btn1oa", "ic0G", "CMvSzwfZzv9KyxrL", "CgXHEwvY", "ChvZAa", "ihWG", "Aw5KzxHpzG", "mte2ntiYn0nSAu9ksG", "ANnVBG", "sc4YnJq", "BgLUA3m", "tw92AxGGFca", "EwvHCG", "BwfW", "Dg9mB3DLCKnHC2u", "p2fWAv9RzxK9", "C3bSAxq", "vK9tvezs", "CMvZB2X2zq", "y2f0y2G", "C291CMnLCW", "DgL0Bgu", "ihWG8j+oTsa", "l3n0CMvHBt9ZzwfZB249", "mJmZmtCYmu9dqw9owG", "mJuYmJvzs0voAvK", "l3n0CMvHBq", "DxjS"];
  _0x157f = function() {
    return _0x19afc0;
  };
  return _0x157f();
}
function getTmdbMetadata(_0x27aaad, _0x579339) {
  var _0x45457c = { _0x1c7d44: 143, _0x50f3c4: 158 }, _0x114a35 = { _0x38a933: 184, _0x5c8a8a: 169 }, _0x319e14 = _0x2a35f6, _0x22192c = _0x319e14(174) + (_0x579339 === "tv" ? "tv" : _0x319e14(_0x45457c._0x1c7d44)) + "/" + _0x27aaad + _0x319e14(126) + TMDB_KEY + _0x319e14(_0x45457c._0x50f3c4);
  return fetch(_0x22192c)["then"](function(_0x276b6d) {
    var _0x4d273b = _0x319e14;
    return _0x276b6d[_0x4d273b(190)]();
  })["then"](function(_0x3077cb) {
    var _0x4c713f = _0x319e14, _0x194fba = _0x3077cb[_0x4c713f(_0x114a35._0x38a933)] || _0x3077cb[_0x4c713f(156)] || "";
    return { "name": _0x3077cb[_0x4c713f(132)] || _0x3077cb["name"] || _0x4c713f(179), "year": _0x194fba ? _0x194fba[_0x4c713f(127)]("-")[0] : "", "duration": _0x579339 === _0x4c713f(143) && _0x3077cb["runtime"] ? _0x3077cb["runtime"] + " min" : _0x579339 === "tv" && _0x3077cb[_0x4c713f(145)] && _0x3077cb["episode_run_time"]["length"] > 0 ? _0x3077cb[_0x4c713f(145)][0] + _0x4c713f(_0x114a35._0x5c8a8a) : "" };
  })["catch"](function() {
    var _0x4ec38a = _0x319e14;
    return { "name": _0x4ec38a(179), "year": "", "duration": "" };
  });
}
function getEpisodeInfo(_0x394bd7, _0x8879af, _0x4021d4) {
  var _0x10fe55 = _0x2a35f6;
  if (!_0x394bd7 || !_0x8879af || !_0x4021d4)
    return Promise[_0x10fe55(129)](null);
  var _0x4de06e = "https://api.tmdb.org/3/tv/" + _0x394bd7 + "/season/" + _0x8879af + "/episode/" + _0x4021d4 + _0x10fe55(126) + TMDB_KEY + _0x10fe55(158);
  return fetch(_0x4de06e)["then"](function(_0x2ec0b3) {
    return _0x2ec0b3["json"]();
  })["then"](function(_0x3b5101) {
    return { "name": _0x3b5101["name"] || null, "duration": _0x3b5101["runtime"] ? _0x3b5101["runtime"] + " min" : null };
  })[_0x10fe55(130)](function() {
    return null;
  });
}
function buildTitle(_0x48dfca, _0x31f40c, _0x2fe997, _0x4e3592, _0xbff04c, _0x55b198, _0x5beac5, _0x533cb8, _0x2c55a6) {
  var _0x1a8d32 = { _0x242689: 142, _0x23ed36: 146, _0xef597: 153, _0x95a154: 151, _0x35ffa2: 159, _0x464df3: 187, _0x2c80ae: 159, _0x2a4eda: 194, _0x2d40ad: 188, _0x3d4541: 171, _0x7edcb0: 171, _0x2889ba: 171 }, _0x2f90bf = _0x2a35f6, _0x146172 = _0x31f40c[_0x2f90bf(196)]()[_0x2f90bf(_0x1a8d32._0x242689)](/p/g, "") + "p", _0x2dd22d = "\u26A1", _0x519a57 = "VF", _0x23f645 = _0x2f90bf(176), _0x4482f7 = (String(_0x2fe997) + " " + String(_0x31f40c) + " " + String(_0x55b198))["toUpperCase"]();
  if (_0x4482f7["indexOf"]("MULTI") !== -1 || _0x4482f7["indexOf"]("DUAL") !== -1)
    _0x519a57 = _0x2f90bf(_0x1a8d32._0x23ed36), _0x23f645 = _0x2f90bf(_0x1a8d32._0xef597);
  else
    _0x4482f7["indexOf"]("VOST") !== -1 && (_0x519a57 = "VOSTFR", _0x23f645 = _0x2f90bf(153));
  var _0x3edf99 = _0x2f90bf(_0x1a8d32._0x95a154);
  _0x5beac5 && _0x533cb8 ? _0x3edf99 += "S" + _0x5beac5 + " E" + _0x533cb8 + (_0x2c55a6 && _0x2c55a6[_0x2f90bf(_0x1a8d32._0x35ffa2)] ? _0x2f90bf(183) + _0x2c55a6[_0x2f90bf(159)] : "") + _0x2f90bf(_0x1a8d32._0x464df3) + _0x48dfca[_0x2f90bf(_0x1a8d32._0x2c80ae)] : _0x3edf99 += _0x48dfca[_0x2f90bf(_0x1a8d32._0x2c80ae)] + (_0x48dfca[_0x2f90bf(_0x1a8d32._0x2a4eda)] ? " - " + _0x48dfca[_0x2f90bf(_0x1a8d32._0x2a4eda)] : "");
  var _0x5da3b7 = _0x2dd22d + " " + _0x146172 + " | \u{1F4AC} " + _0x519a57 + _0x2f90bf(133) + _0x23f645, _0x39586b = (_0x4e3592 || "M3U8")["toUpperCase"](), _0x2f4914 = _0x2f90bf(191);
  (_0x4482f7["indexOf"]("HEVC") !== -1 || _0x4482f7[_0x2f90bf(_0x1a8d32._0x2d40ad)]("X265") !== -1 || _0x4482f7[_0x2f90bf(188)]("H265") !== -1) && (_0x2f4914 = "H.265");
  var _0x271807 = _0x2c55a6 && _0x2c55a6[_0x2f90bf(_0x1a8d32._0x3d4541)] ? _0x2c55a6[_0x2f90bf(_0x1a8d32._0x7edcb0)] : _0x48dfca[_0x2f90bf(_0x1a8d32._0x2889ba)], _0x242352 = _0x271807 ? " | " + _0x271807 : "", _0x3fd813 = "\u{1F4BF} " + _0x39586b + " \u2022 " + _0x2f4914 + " | \u{1F3A7} AAC" + _0x242352;
  return _0x3edf99 + " " + _0x5da3b7 + " " + _0x3fd813;
}
function _0x2bf8(_0x2113e7, _0x127d42) {
  _0x2113e7 = _0x2113e7 - 126;
  var _0x157f10 = _0x157f();
  var _0x2bf831 = _0x157f10[_0x2113e7];
  if (_0x2bf8["YgFTRO"] === void 0) {
    var _0x44f4ba = function(_0x43a286) {
      var _0x2a254b = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789+/=";
      var _0x27aaad = "", _0x579339 = "";
      for (var _0x22192c = 0, _0x276b6d, _0x3077cb, _0x194fba = 0; _0x3077cb = _0x43a286["charAt"](_0x194fba++); ~_0x3077cb && (_0x276b6d = _0x22192c % 4 ? _0x276b6d * 64 + _0x3077cb : _0x3077cb, _0x22192c++ % 4) ? _0x27aaad += String["fromCharCode"](255 & _0x276b6d >> (-2 * _0x22192c & 6)) : 0) {
        _0x3077cb = _0x2a254b["indexOf"](_0x3077cb);
      }
      for (var _0x394bd7 = 0, _0x8879af = _0x27aaad["length"]; _0x394bd7 < _0x8879af; _0x394bd7++) {
        _0x579339 += "%" + ("00" + _0x27aaad["charCodeAt"](_0x394bd7)["toString"](16))["slice"](-2);
      }
      return decodeURIComponent(_0x579339);
    };
    _0x2bf8["OBsBMX"] = _0x44f4ba, _0x2bf8["OMzWBM"] = {}, _0x2bf8["YgFTRO"] = !![];
  }
  var _0x25b185 = _0x157f10[0], _0xf86ad3 = _0x2113e7 + _0x25b185, _0x4ef7d2 = _0x2bf8["OMzWBM"][_0xf86ad3];
  return !_0x4ef7d2 ? (_0x2bf831 = _0x2bf8["OBsBMX"](_0x2bf831), _0x2bf8["OMzWBM"][_0xf86ad3] = _0x2bf831) : _0x2bf831 = _0x4ef7d2, _0x2bf831;
}
function detectApi() {
  var _0x1f944c = { _0x553cf6: 168 };
  if (_cachedEndpoint)
    return Promise["resolve"](_cachedEndpoint);
  return fetch(DOMAINS_URL)["then"](function(_0x4bec86) {
    return _0x4bec86["ok"] ? _0x4bec86["json"]() : Promise["reject"]();
  })["then"](function(_0x160061) {
    var _0x5bcbee = _0x2bf8, _0x5b2afa = _0x160061[_0x5bcbee(139)] || MOVIX_FALLBACK;
    return _cachedEndpoint = { "api": "https://api.movix." + _0x5b2afa, "referer": _0x5bcbee(_0x1f944c._0x553cf6) + _0x5b2afa + "/" }, _cachedEndpoint;
  })["catch"](function() {
    return _cachedEndpoint = { "api": "https://api.movix." + MOVIX_FALLBACK, "referer": "https://movix." + MOVIX_FALLBACK + "/" }, _cachedEndpoint;
  });
}
function resolveRedirect(_0x19f047, _0x5d8074) {
  var _0x42cd9a = { _0xdf0824: 154 }, _0x2826cb = { _0x22079c: 138 }, _0x288299 = _0x2a35f6;
  return fetch(_0x19f047, { "method": _0x288299(_0x42cd9a._0xdf0824), "redirect": "follow", "headers": { "User-Agent": "Mozilla/5.0", "Referer": _0x5d8074 } })["then"](function(_0x777d3d) {
    var _0x255d76 = _0x288299;
    return _0x777d3d[_0x255d76(_0x2826cb._0x22079c)] || _0x19f047;
  })[_0x288299(130)](function() {
    return _0x19f047;
  });
}
function resolveEmbed(_0x16b0f3, _0x4d4d48) {
  var _0xc8944f = { _0x5ec6f1: 161 }, _0x1570a7 = _0x2a35f6;
  return fetch(_0x16b0f3, { "method": "GET", "redirect": "follow", "headers": { "User-Agent": "Mozilla/5.0", "Referer": _0x4d4d48 } })[_0x1570a7(_0xc8944f._0x5ec6f1)](function(_0x5f5378) {
    return _0x5f5378["text"]();
  })["then"](function(_0x1a4b38) {
    var _0x357168 = _0x1570a7, _0x425b97 = [/file\s*:\s*["']([^"']+\.m3u8[^"']*)["']/i, /source\s+src=["']([^"']+\.m3u8[^"']*)["']/i, /["']([^"']*\.m3u8(?:\?[^"']*)?)["']/i];
    for (var _0x29f66c = 0; _0x29f66c < _0x425b97[_0x357168(180)]; _0x29f66c++) {
      var _0x3884f1 = _0x1a4b38["match"](_0x425b97[_0x29f66c]);
      if (_0x3884f1)
        return _0x3884f1[1]["startsWith"]("//") ? "https:" + _0x3884f1[1] : _0x3884f1[1];
    }
    return null;
  })[_0x1570a7(130)](function() {
    return null;
  });
}
function fetchPurstream(_0x40939b, _0x3e3fa5, _0x248b98, _0x398da9, _0x26a352, _0x55dab8) {
  var _0x4fc634 = { _0x1ef089: 175, _0x5d59f2: 137 }, _0x1fbd53 = _0x2a35f6, _0xdb4c55 = _0x398da9 === "tv" ? _0x40939b + "/api/purstream/tv/" + _0x248b98 + _0x1fbd53(134) + (_0x26a352 || 1) + _0x1fbd53(_0x4fc634._0x1ef089) + (_0x55dab8 || 1) : _0x40939b + "/api/purstream/movie/" + _0x248b98 + _0x1fbd53(_0x4fc634._0x5d59f2);
  return fetch(_0xdb4c55, { "headers": { "Referer": _0x3e3fa5 } })["then"](function(_0x43751f) {
    return _0x43751f["json"]();
  })["then"](function(_0x29bb94) {
    var _0x3df380 = _0x1fbd53;
    return _0x29bb94[_0x3df380(131)] || [];
  });
}
function fetchCpasmal(_0x5423f9, _0x101f58, _0x44ee3d, _0x307147, _0x4b17da, _0xb7422c) {
  var _0x2d9e61 = { _0x4b57c9: 152, _0x11af41: 161 }, _0x322756 = { _0xcb7dc2: 192 }, _0x2f6652 = _0x2a35f6, _0x2688f4 = _0x307147 === "tv" ? _0x5423f9 + _0x2f6652(_0x2d9e61._0x4b57c9) + _0x44ee3d + "/" + (_0x4b17da || 1) + "/" + (_0xb7422c || 1) : _0x5423f9 + "/api/cpasmal/movie/" + _0x44ee3d;
  return fetch(_0x2688f4, { "headers": { "Referer": _0x101f58 } })[_0x2f6652(161)](function(_0x2c9d6a) {
    var _0x45931b = _0x2f6652;
    return _0x2c9d6a[_0x45931b(190)]();
  })[_0x2f6652(_0x2d9e61._0x11af41)](function(_0x3eac4f) {
    var _0x154f44 = _0x2f6652, _0x5f404e = [];
    return ["vf", "vostfr"][_0x154f44(170)](function(_0x1185e3) {
      var _0xd1fa5 = { _0x2f95da: 186, _0x10d9f5: 179 }, _0x26f0dc = _0x154f44;
      _0x3eac4f[_0x26f0dc(192)] && _0x3eac4f[_0x26f0dc(_0x322756._0xcb7dc2)][_0x1185e3] && _0x3eac4f["links"][_0x1185e3]["forEach"](function(_0x45a1d3) {
        var _0xd182b7 = _0x26f0dc;
        _0x5f404e[_0xd182b7(_0xd1fa5._0x2f95da)]({ "url": _0x45a1d3[_0xd182b7(138)], "name": _0xd182b7(_0xd1fa5._0x10d9f5), "player": _0x45a1d3["server"], "lang": _0x1185e3 });
      });
    }), _0x5f404e;
  });
}
function tryFetchAll(_0x3941d5, _0xc17801, _0x5b6fe6, _0x1f472a, _0x485697, _0x534552, _0x274e75, _0x5d0def) {
  var _0x481c0c = { _0x2f8c72: 130 }, _0x8697ca = _0x2a35f6;
  return fetchPurstream(_0x3941d5, _0xc17801, _0x5b6fe6, _0x1f472a, _0x485697, _0x534552)[_0x8697ca(161)](function(_0x18b303) {
    var _0x4eb6aa = { _0xec5f91: 159 }, _0x2b561c = _0x8697ca;
    return Promise[_0x2b561c(162)](_0x18b303["map"](function(_0x1ade2a) {
      var _0x10482c = _0x2b561c;
      return resolveRedirect(_0x1ade2a[_0x10482c(138)], _0xc17801)["then"](function(_0x2dcf49) {
        var _0x8459a8 = _0x10482c, _0x3f5d84 = (_0x1ade2a["name"] || "")[_0x8459a8(188)](_0x8459a8(167)) !== -1 ? _0x8459a8(148) : _0x8459a8(141), _0x59bf78 = (_0x1ade2a[_0x8459a8(_0x4eb6aa._0xec5f91)] || "")["indexOf"]("VOST") !== -1 ? _0x8459a8(128) : (_0x1ade2a["name"] || "")["indexOf"]("VF") !== -1 ? "VF" : "Dual-Audio", _0x16424f = buildTitle(_0x274e75, _0x3f5d84, _0x59bf78, _0x1ade2a["format"] || _0x8459a8(182), null, null, _0x485697, _0x534552, _0x5d0def);
        return { "name": _0x8459a8(193) + _0x3f5d84["toLowerCase"]() + _0x8459a8(187) + _0x59bf78, "title": _0x16424f, "size": _0x16424f, "description": _0x16424f, "url": _0x2dcf49, "quality": "", "language": "", "format": _0x1ade2a["format"] || "m3u8", "headers": { "User-Agent": "Mozilla/5.0" } };
      });
    }));
  })[_0x8697ca(_0x481c0c._0x2f8c72)](function() {
    var _0xa52aa0 = { _0x198cc4: 161 };
    return fetchCpasmal(_0x3941d5, _0xc17801, _0x5b6fe6, _0x1f472a, _0x485697, _0x534552)["then"](function(_0x442c5e) {
      var _0x29de33 = { _0x4e7c46: 177 }, _0x357a8f = { _0x437d80: 128, _0x8d02d5: 182, _0x4f6f9c: 185 }, _0x33cfe9 = _0x2bf8;
      return Promise["all"](_0x442c5e[_0x33cfe9(163)](0, 5)[_0x33cfe9(195)](function(_0x9f0a2c) {
        return resolveEmbed(_0x9f0a2c["url"], _0xc17801)["then"](function(_0x413b29) {
          var _0x2a4415 = _0x2bf8;
          if (!_0x413b29)
            return null;
          var _0x2a772c = _0x9f0a2c["lang"] && _0x9f0a2c[_0x2a4415(165)][_0x2a4415(160)]() === "VOSTFR" ? _0x2a4415(_0x357a8f._0x437d80) : "VF", _0x5d7f53 = buildTitle(_0x274e75, "HD", _0x2a772c, _0x2a4415(_0x357a8f._0x8d02d5), "", _0x9f0a2c[_0x2a4415(_0x357a8f._0x4f6f9c)], _0x485697, _0x534552, _0x5d0def);
          return { "name": "Movix | hd | " + _0x2a772c, "title": _0x5d7f53, "size": _0x5d7f53, "description": _0x5d7f53, "url": _0x413b29, "quality": "", "language": "", "format": _0x2a4415(_0x357a8f._0x8d02d5), "headers": { "Referer": _0xc17801 } };
        });
      }))[_0x33cfe9(_0xa52aa0._0x198cc4)](function(_0xb72cb7) {
        var _0x56126c = _0x33cfe9;
        return _0xb72cb7[_0x56126c(_0x29de33._0x4e7c46)](function(_0x1aafeb) {
          return _0x1aafeb !== null;
        });
      });
    });
  });
}
function getStreams(_0x1cf2d2, _0x3e20a7, _0x4c17e8, _0x334912) {
  var _0x7cb5dd = { _0x1ef100: 172, _0x23a1e0: 144 }, _0x1cefbd = _0x2a35f6;
  return Promise["all"]([getTmdbMetadata(_0x1cf2d2, _0x3e20a7), _0x3e20a7 === "tv" ? getEpisodeInfo(_0x1cf2d2, _0x4c17e8, _0x334912) : Promise["resolve"](null), detectApi()])[_0x1cefbd(161)](function(_0xd591cb) {
    var _0x57d453 = _0x1cefbd, _0x5e17ed = _0xd591cb[0], _0x21195e = _0xd591cb[1], _0x592f09 = _0xd591cb[2];
    return tryFetchAll(_0x592f09[_0x57d453(_0x7cb5dd._0x1ef100)], _0x592f09[_0x57d453(_0x7cb5dd._0x23a1e0)], _0x1cf2d2, _0x3e20a7, _0x4c17e8, _0x334912, _0x5e17ed, _0x21195e);
  })["catch"](function() {
    return [];
  });
}
typeof module !== _0x2a35f6(149) && module[_0x2a35f6(178)] ? module["exports"] = { "getStreams": getStreams } : global[_0x2a35f6(181)] = getStreams;
(function() {
  var _origGetStreams = typeof module !== "undefined" && module.exports && module.exports.getStreams || (typeof getStreams === "function" ? getStreams : typeof global !== "undefined" ? global.getStreams : null);
  if (typeof _origGetStreams !== "function")
    return;
  var TMDB_API_KEY_WRAP = "1865f43a0549ca50d341dd9ab8b29f49";
  var PROVIDER_NAME = "Movix VF";
  var PROVIDER_ID = "movix";
  var DEFAULT_LANG = "\u{1F1EB}\u{1F1F7} French VF";
  function formatCholeCard(opt) {
    var raw = [opt.filename || "", opt.rawText || "", opt.server || "", opt.quality || "", opt.size || "", opt.title || ""].join(" ");
    var text = raw.trim();
    var cleanText = text.replace(/4khdhub/gi, "").replace(/hdhub4u/gi, "");
    var res = "";
    var qCheck = opt.quality ? String(opt.quality).trim() : "";
    if (/\b(?:2160p|4k|uhd)\b/i.test(qCheck))
      res = "4K UHD";
    else if (/\b(?:1080p|fhd)\b/i.test(qCheck))
      res = "1080p FHD";
    else if (/\b(?:720p|hd)\b/i.test(qCheck))
      res = "720p HD";
    else if (/\b(?:480p|sd)\b/i.test(qCheck))
      res = "480p";
    else if (/\b(?:2160p|4k|uhd)\b/i.test(cleanText))
      res = "4K UHD";
    else if (/\b(?:1080p|fhd)\b/i.test(cleanText))
      res = "1080p FHD";
    else if (/\b(?:720p|hd)\b/i.test(cleanText))
      res = "720p HD";
    else if (/\b(?:480p|sd)\b/i.test(cleanText))
      res = "480p";
    else
      res = qCheck ? qCheck.toUpperCase() : "1080p FHD";
    var source = "";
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
      codecs.push("x264");
    if (/\b10-?bit\b/i.test(text))
      codecs.push("10-bit");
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
    else if (/\baac\b/i.test(text))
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
    if (langs.length === 0 && opt.defaultLang) {
      langs.push(opt.defaultLang);
    }
    var uniqueLangs = Array.from(new Set(langs));
    var sizeMatch = text.match(/(?:💾\s*|\[|\b)([0-9.]+\s*[GM]B)(?:\]|\b)/i);
    var rawSize = opt.size && !opt.size.includes("\n") ? opt.size : sizeMatch ? sizeMatch[1] : "";
    var size = rawSize ? rawSize.replace(/([0-9.]+)\s*([GM]B)/i, "$1 $2").toUpperCase() : "";
    var server = opt.server || "";
    if (!server) {
      var grpMatch = text.match(/-([a-zA-Z0-9_]+)(?:\.[a-z]{3})?$/i);
      if (grpMatch && grpMatch[1].length > 2 && grpMatch[1].length < 15)
        server = grpMatch[1];
    }
    var nameParts = [];
    if (opt.latency)
      nameParts.push("\u{1F7E2} FAST (" + opt.latency + "ms)");
    nameParts.push(opt.provider || "Stream");
    if (server)
      nameParts.push("\u{1F3F7}\uFE0F " + server);
    if (res)
      nameParts.push(res);
    if (source)
      nameParts.push(source);
    if (codecs.length)
      nameParts.push(codecs.join(" "));
    if (hdr.length)
      nameParts.push(hdr.join(" "));
    if (audio.length)
      nameParts.push(audio[0]);
    if (uniqueLangs.length) {
      var dualTag = uniqueLangs.find(function(l) {
        return l.indexOf("Dual") !== -1 || l.indexOf("Multi") !== -1;
      });
      if (dualTag)
        nameParts.push(dualTag);
      else
        nameParts.push(uniqueLangs.slice(0, 2).join(" + "));
    }
    if (opt.seeders !== void 0 && opt.seeders !== null && opt.seeders !== "") {
      nameParts.push("\u{1F331} " + opt.seeders);
    }
    var nameLine = nameParts.join(" \u2022 ");
    var filename = (opt.filename || "").trim();
    if (!filename || filename === opt.title) {
      var baseTitle = (opt.title || "Video").replace(/[^a-zA-Z0-9]+/g, ".");
      var yr = opt.year ? "." + opt.year : "";
      var se = opt.season && opt.episode ? ".S" + String(opt.season).padStart(2, "0") + "E" + String(opt.episode).padStart(2, "0") : "";
      var r = res ? "." + res.replace(/\s+/g, ".") : "";
      var s = source ? "." + source : "";
      var c = codecs.length ? "." + codecs.join(".") : "";
      var a = audio.length ? "." + audio[0].replace(/[^a-zA-Z0-9]+/g, ".") : "";
      var g = server ? "-" + server.replace(/[\s\-_]+/g, "") : "-" + (opt.provider || "Release");
      filename = baseTitle + yr + se + r + s + c + a + g + ".mkv";
    }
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
    meta.push("\u{1F517} " + (opt.provider || "Stream"));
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
      size: size || ""
    };
  }
  function wrappedGetStreams(tmdbId, mediaType, season, episode) {
    return __async(this, null, function* () {
      var mediaInfo = { title: "", year: "" };
      try {
        var isSeries = mediaType === "tv" || mediaType === "series";
        var tmdbEndpoint = isSeries ? "tv" : "movie";
        var tmdbUrl = "https://api.tmdb.org/3/" + tmdbEndpoint + "/" + tmdbId + "?api_key=" + TMDB_API_KEY_WRAP;
        var tmdbRes = yield fetch(tmdbUrl, {
          headers: { "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36" }
        }).then(function(r) {
          return r.json();
        }).catch(function() {
          return null;
        });
        if (tmdbRes) {
          mediaInfo.title = tmdbRes.title || tmdbRes.name || "";
          var dateStr = tmdbRes.release_date || tmdbRes.first_air_date || "";
          mediaInfo.year = dateStr ? dateStr.split("-")[0] : "";
        }
      } catch (e) {
      }
      var rawStreams = [];
      try {
        rawStreams = yield _origGetStreams(tmdbId, mediaType, season, episode);
      } catch (e) {
        return [];
      }
      if (!Array.isArray(rawStreams) || rawStreams.length === 0)
        return [];
      return rawStreams.map(function(s) {
        if (!s)
          return null;
        var potentialFilename = "";
        if (s.fileName)
          potentialFilename = s.fileName;
        else if (s.filename)
          potentialFilename = s.filename;
        if (!potentialFilename && s.url) {
          try {
            var u = new URL(s.url);
            var uParam = u.searchParams.get("u") || u.searchParams.get("url");
            var targetPath = u.pathname;
            if (uParam) {
              try {
                var parsedTarget = new URL(uParam);
                targetPath = parsedTarget.pathname;
              } catch (e) {
                targetPath = uParam;
              }
            }
            var lastPart = decodeURIComponent(targetPath.split("/").pop() || "");
            if (lastPart && /\.(mkv|mp4|avi|mov|ts)$/i.test(lastPart)) {
              potentialFilename = lastPart;
            }
          } catch (e) {
          }
        }
        if (!potentialFilename && s.title) {
          var infoMatch = s.title.match(/ℹ️\s*([^\n|]+)/);
          if (infoMatch) {
            var rawName = infoMatch[1].trim();
            if (/\.(mkv|mp4|avi|mov)$/i.test(rawName))
              potentialFilename = rawName;
            else
              potentialFilename = rawName.replace(/\s+/g, ".") + ".mkv";
          } else if (/\.(mkv|mp4|avi|mov)$/i.test(s.title.trim())) {
            potentialFilename = s.title.replace(/^🎬\s*/, "").trim();
          } else if (!/[|📺🌐💾🎞️]/.test(s.title) && s.title.length > 8 && !s.title.includes("\n")) {
            potentialFilename = s.title.replace(/^🎬\s*/, "").trim();
          }
        }
        var detectedServer = s.server || "";
        if (!detectedServer && s.name) {
          var srvMatch = s.name.match(/(?:Server\s*\d+|G-Direct|V-Cloud|HubCloud|Driveseed|Worker|FSLv2)/i);
          if (srvMatch)
            detectedServer = srvMatch[0];
        }
        if (!detectedServer && s.title) {
          var titleSrvMatch = s.title.match(/(?:Server\s*\d+|📌\s*Server\s*\d+)/i);
          if (titleSrvMatch)
            detectedServer = titleSrvMatch[0].replace(/[📌\s]+/g, " ").trim();
        }
        var finalTitle = mediaInfo.title;
        if (!finalTitle && s.title) {
          var firstLine = s.title.split("\n")[0].replace(/^🎬\s*/, "").replace(/\s*-\s*\d{4}.*$/, "").replace(/\s*\(\d{4}\).*$/, "").trim();
          if (firstLine && !/unknown/i.test(firstLine))
            finalTitle = firstLine;
        }
        if (!finalTitle)
          finalTitle = "Video";
        var card = formatCholeCard({
          provider: PROVIDER_NAME,
          title: finalTitle,
          year: mediaInfo.year || "",
          season: mediaType === "tv" || mediaType === "series" ? season : null,
          episode: mediaType === "tv" || mediaType === "series" ? episode : null,
          filename: potentialFilename,
          server: detectedServer,
          quality: s.quality || "",
          size: s.size || "",
          rawText: (s.name || "") + " " + (s.title || ""),
          defaultLang: DEFAULT_LANG,
          url: s.url
        });
        var outObj = Object.assign({}, s, {
          name: card.name,
          title: card.title.replace(/[\r\n]+/g, " "),
          size: (card.size || "").replace(/[\r\n]+/g, " "),
          description: card.title.replace(/[\r\n]+/g, " "),
          quality: card.quality || s.quality,
          provider: PROVIDER_ID
        });
        if (s.headers && Object.keys(s.headers).length > 0) {
          outObj.behaviorHints = Object.assign({}, s.behaviorHints || {}, {
            proxyHeaders: { request: s.headers }
          });
        }
        return outObj;
      }).filter(Boolean);
    });
  }
  if (typeof module !== "undefined" && module.exports) {
    module.exports.getStreams = wrappedGetStreams;
    if (typeof onSettings !== "undefined")
      module.exports.onSettings = onSettings;
  }
  if (typeof globalThis !== "undefined")
    globalThis.getStreams = wrappedGetStreams;
  if (typeof global !== "undefined")
    global.getStreams = wrappedGetStreams;
})();

/* === CB-PROVIDERS QUALITY/LANGUAGE/EXOPLAYER STANDARDIZER v2.7.0 === */
(function () {
  var __CB_CFG = {"id":"movix-vf","display":"Movix VF","origin":"https://movix.cash","referer":"https://movix.cash/","anime":false,"french":true,"defaultLang":"French"};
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

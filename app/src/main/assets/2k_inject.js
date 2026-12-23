/*
 * KEYFORGE 2K 注入器 — CloudPhone2K WebView 版
 * 在 document-start 注入，Hook WebSocket，进云机后周期强制下发 setGear:"2K"。
 * 改档位只需改下方 GEAR / GEAR_NUM。
 */
(function () {
  if (window.__CP2K_BOOTED) return;
  window.__CP2K_BOOTED = true;

  var GEAR = "2K";        // "2K" | "1080P" | "720P" | "540P" | "auto"
  var GEAR_NUM = 3;       // UI 数字档 levelMap: 2K=3,1080=2,720=1,540=0
  var RESEND_MS = 3000;

  function phoneId() {
    try {
      var m = location.href.match(/[?&](phoneId|instanceId)=([^&#]+)/);
      return m ? m[2] : "__default__";
    } catch (e) { return "__default__"; }
  }

  function patchLocal() {
    try {
      var id = phoneId();
      var cfg = {};
      try { cfg = JSON.parse(localStorage.getItem("playerOptions") || "{}"); } catch (e) {}
      cfg.profileMap = cfg.profileMap || {};
      if (cfg.profileMap[id] !== GEAR_NUM) {
        cfg.profileMap[id] = GEAR_NUM;
        localStorage.setItem("playerOptions", JSON.stringify(cfg));
      }
    } catch (e) {}
  }
  patchLocal();
  setInterval(patchLocal, 4000);

  var sockets = [];
  var _WS = window.WebSocket;
  var _send = _WS.prototype.send;

  function isSignaling(u) {
    return /wss:\/\//i.test(u) && /wsscp\/|wscp\//i.test(u);
  }
  function sendGear(ws) {
    try {
      if (ws.readyState === 1) {
        _send.call(ws, JSON.stringify({ type: "setGear", gear: GEAR.toUpperCase() }));
      }
    } catch (e) {}
  }

  window.WebSocket = function (url, protocols) {
    var ws = protocols !== undefined ? new _WS(url, protocols) : new _WS(url);
    if (isSignaling(String(url))) {
      sockets.push(ws);
      ws.addEventListener("open", function () {
        sendGear(ws);
        ws.__cp2k = setInterval(function () { sendGear(ws); }, RESEND_MS);
      });
      ws.addEventListener("close", function () {
        clearInterval(ws.__cp2k);
        var i = sockets.indexOf(ws); if (i >= 0) sockets.splice(i, 1);
      });
    }
    return ws;
  };
  window.WebSocket.prototype = _WS.prototype;
  window.WebSocket.CONNECTING = 0; window.WebSocket.OPEN = 1;
  window.WebSocket.CLOSING = 2; window.WebSocket.CLOSED = 3;

  // 拦截 send，把页面自己发的 setGear 也强制成 2K（防止 UI 回退）
  _WS.prototype.send = function (data) {
    try {
      if (typeof data === "string" && data.indexOf("setGear") >= 0) {
        var d = JSON.parse(data);
        if (d && d.type === "setGear") { d.gear = GEAR.toUpperCase(); return _send.call(this, JSON.stringify(d)); }
      }
    } catch (e) {}
    return _send.apply(this, arguments);
  };

  function force2K() { for (var i = 0; i < sockets.length; i++) sendGear(sockets[i]); }
  setInterval(force2K, 6000);
  window.__cp2kForce = force2K;
})();

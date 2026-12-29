package app.webshell.runtime

import org.json.JSONObject

/** JavaScript injected into the page. */
object Scripts {
    /** window.AppDB: a real SQLite database stored on the phone. */
    const val DATABASE = """
(function () {
  if (window.AppDB || !window.AndroidApp) return;
  function call(sql, params) {
    return new Promise(function (resolve, reject) {
      var r = JSON.parse(window.AndroidApp.sql(String(sql), JSON.stringify(params || [])));
      if (r.error) reject(new Error(r.error)); else resolve(r);
    });
  }
  window.AppDB = {
    query: function (sql, params) { return call(sql, params).then(function (r) { return r.rows; }); },
    run: function (sql, params) { return call(sql, params).then(function (r) { return { changes: r.changes, lastId: r.lastId }; }); }
  };
  window.dispatchEvent(new Event('appdbready'));
})();
"""

    /** Gives pages the standard Web Notification API (WebView has none) and routes it to Android notifications. */
    fun polyfill(notificationsEnabled: Boolean) = """
(function () {
  if (window.__webapkReady || !window.AndroidApp) return;
  window.__webapkReady = true;
  var A = window.AndroidApp;
  var enabled = $notificationsEnabled;
  var state = !enabled ? 'denied' : (A.hasNotificationPermission() ? 'granted' : 'default');
  function WebApkNotification(title, options) {
    options = options || {};
    this.title = String(title); this.body = options.body || ''; this.tag = options.tag || '';
    this.onclick = this.onclose = this.onerror = this.onshow = null;
    try { if (enabled) A.notify(this.title, String(this.body), String(this.tag)); } catch (e) {}
    var self = this;
    setTimeout(function () { if (typeof self.onshow === 'function') self.onshow(); }, 0);
  }
  WebApkNotification.prototype.close = function () {};
  WebApkNotification.prototype.addEventListener = function () {};
  WebApkNotification.prototype.removeEventListener = function () {};
  Object.defineProperty(WebApkNotification, 'permission', { get: function () { return state; } });
  WebApkNotification.maxActions = 0;
  WebApkNotification.requestPermission = function (cb) {
    return new Promise(function (resolve) {
      window.__webapkNotifResult = function (p) { state = p; if (typeof cb === 'function') cb(p); resolve(p); };
      if (!enabled) { window.__webapkNotifResult('denied'); return; }
      A.requestNotificationPermission();
    });
  };
  window.Notification = WebApkNotification;
  // Web Share and printing are missing in Android WebView: hand them to the system
  if (!navigator.share) {
    navigator.share = function (d) { d = d || {}; A.share(String(d.title || ''), String(d.text || ''), String(d.url || '')); return Promise.resolve(); };
    navigator.canShare = function (d) { return !(d && d.files); };
  }
  window.print = function () { A.print(); };
  if (window.ServiceWorkerRegistration && ServiceWorkerRegistration.prototype) {
    ServiceWorkerRegistration.prototype.showNotification = function (title, options) {
      new WebApkNotification(title, options); return Promise.resolve();
    };
  }
  if (navigator.permissions && navigator.permissions.query) {
    var q = navigator.permissions.query.bind(navigator.permissions);
    navigator.permissions.query = function (d) {
      if (d && d.name === 'notifications') return Promise.resolve({ state: state === 'default' ? 'prompt' : state, onchange: null });
      return q(d);
    };
  }
})();
"""

    /** One rule per selector, so a single invalid selector does not disable the others. */
    fun hide(selectors: String): String =
        selectors.split('\n', ',').map { it.trim() }.filter { it.isNotEmpty() && !it.contains('{') && !it.contains('}') }
            .joinToString("\n") { "$it{display:none !important}" }

    fun injectCss(css: String) =
        "(function(){var s=document.createElement('style');s.textContent=${JSONObject.quote(css)};(document.head||document.documentElement).appendChild(s);})();"

    fun injectJs(js: String) = "(function(){try{\n$js\n}catch(e){console.error(e);}})();"

    /** Fetches a blob: URL inside the page and hands the bytes to the native side. */
    fun blobDownload(url: String, fileName: String, mime: String) = """
(function(){
  fetch(${JSONObject.quote(url)}).then(function(r){return r.blob();}).then(function(b){
    var fr = new FileReader();
    fr.onloadend = function(){
      var s = String(fr.result); var i = s.indexOf(',');
      AndroidApp.saveBase64(s.substring(i + 1), b.type || ${JSONObject.quote(mime)}, ${JSONObject.quote(fileName)});
    };
    fr.readAsDataURL(b);
  }).catch(function(){ AndroidApp.toast('Download failed'); });
})();
"""
}

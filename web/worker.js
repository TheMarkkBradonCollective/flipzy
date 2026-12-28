const html = `<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Flipzy — hand-drawn flipbook animation studio</title>
<meta name="description" content="Flipzy is a hand-drawn flipbook animation studio for book fold, flip and regular phones. Draw frame by frame, export MP4 and GIF on-device. No accounts, no ads.">
<style>
*{box-sizing:border-box}body{margin:0;font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;background:#101018;color:#f4f1e8;line-height:1.55}
main{max-width:720px;margin:0 auto;padding:48px 20px 64px}
.badge{display:inline-block;background:#ffd400;color:#111;font-weight:700;padding:4px 12px;border-radius:999px;font-size:13px;letter-spacing:.04em}
h1{font-size:56px;line-height:1;margin:18px 0 8px;letter-spacing:-.02em}
.tag{font-size:20px;color:#cfc9b8;margin:0 0 28px}
.btn{display:inline-block;background:#ffd400;color:#111;font-weight:800;text-decoration:none;padding:16px 26px;border-radius:14px;font-size:18px;margin:0 10px 12px 0}
.btn2{background:transparent;color:#ffd400;border:2px solid #ffd400}
ul{padding-left:20px}li{margin:8px 0}
.card{background:#1a1a28;border:1px solid #2c2c40;border-radius:16px;padding:20px 22px;margin:28px 0}
small{color:#9a9585}
</style></head><body><main>
<span class="badge">ANDROID · v0.1.0</span>
<h1>Flipzy</h1>
<p class="tag">Hand-drawn flipbook animation studio — made for book fold, flip and regular phones.</p>
<a class="btn" href="https://github.com/TheMarkkBradonCollective/flipzy/releases/tag/v0.1.0">Download the APK</a>
<a class="btn btn2" href="https://github.com/TheMarkkBradonCollective/flipzy">View on GitHub</a>
<div class="card"><strong>What it does</strong>
<ul>
<li>Draw frame by frame — pen, eraser, colours, onion skin, undo/redo</li>
<li>Frame list: add, duplicate, reorder, delete; adjustable frame rate, loop playback</li>
<li>Fold layout: top half stage, bottom half controls; wide 16:9 flipbooks</li>
<li>Flip &amp; regular phones: square 1:1 flipbooks by default</li>
<li>Export MP4 and GIF on-device, share anywhere — no watermarks</li>
<li>Local projects with autosave and a gallery</li>
<li>No accounts, no network, no ads, no data collection</li>
</ul></div>
<p><small>Install: enable “Install unknown apps” for your browser or file manager, open FLIPZY-ANDROID-0.1.0.apk, tap Install. Minimum Android 8.0. By The Markk Brandon Collective.</small></p>
</main></body></html>`;
export default {
  async fetch() {
    return new Response(html, { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "public, max-age=3600" } });
  }
};

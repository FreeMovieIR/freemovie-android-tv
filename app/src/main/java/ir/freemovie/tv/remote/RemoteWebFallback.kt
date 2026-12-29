package ir.freemovie.tv.remote

object RemoteWebFallback {
    fun buildHtml(tvName: String): String = """
<!doctype html>
<html lang="fa" dir="rtl">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"/>
<title>$tvName — ریموت</title>
<style>
  :root{--bg:#020617;--card:#1e293b;--border:#334155;--accent:#f59e0b;--accent2:#fbbf24;--text:#f1f5f9;--muted:#94a3b8}
  *{box-sizing:border-box;-webkit-tap-highlight-color:transparent}
  body{margin:0;background:var(--bg);color:var(--text);font-family:system-ui,-apple-system,sans-serif;padding:16px;min-height:100vh}
  .wrap{max-width:420px;margin:0 auto;display:flex;flex-direction:column;gap:14px}
  .card{background:var(--card);border:1px solid var(--border);border-radius:16px;padding:14px}
  h1{font-size:18px;margin:0 0 4px;color:var(--accent2)}
  .sub{font-size:12px;color:var(--muted)}
  input{width:100%;padding:12px;border-radius:12px;border:1px solid var(--border);background:#0f172a;color:var(--text);font-size:15px}
  button{border:none;border-radius:12px;background:#334155;color:var(--text);padding:12px 14px;font-size:14px;font-weight:600;cursor:pointer}
  button:active{transform:scale(.96)}
  .primary{background:var(--accent);color:#020617}
  .row{display:flex;gap:10px}
  .row>*{flex:1}
  .dpad{display:grid;grid-template-columns:repeat(3,1fr);gap:10px;max-width:260px;margin:8px auto}
  .dpad button{height:60px;border-radius:16px;font-size:16px}
  .hidden{display:none}
  .status{font-size:12px;color:var(--accent2);min-height:18px}
</style>
</head>
<body>
<div class="wrap">
  <div class="card">
    <h1>$tvName</h1>
    <div class="sub">ریموت تحت وب فیری مووی (شبکه محلی)</div>
    <div class="status" id="status"></div>
  </div>
  <div class="card" id="pairCard">
    <input id="pin" inputmode="numeric" maxlength="6" placeholder="کد ۶ رقمی روی تلویزیون"/>
    <button class="primary" style="width:100%;margin-top:10px" onclick="pair()">اتصال</button>
  </div>
  <div id="ctrl" class="hidden" style="display:flex;flex-direction:column;gap:14px">
    <div class="card">
      <div class="dpad">
        <div></div><button onclick="dpad('up')">▲</button><div></div>
        <button onclick="dpad('right')">▶</button><button class="primary" onclick="dpad('ok')">OK</button><button onclick="dpad('left')">◀</button>
        <div></div><button onclick="dpad('down')">▼</button><div></div>
      </div>
      <div class="row" style="margin-top:10px">
        <button onclick="dpad('back')">بازگشت</button>
        <button onclick="nav('home')">خانه</button>
        <button onclick="nav('search')">جستجو</button>
      </div>
    </div>
    <div class="card">
      <div class="row">
        <button onclick="pb('seek_by',-30000)">−۳۰s</button>
        <button onclick="pb('seek_by',-10000)">−۱۰s</button>
        <button class="primary" onclick="pb('toggle')">پخش/توقف</button>
        <button onclick="pb('seek_by',10000)">+۱۰s</button>
        <button onclick="pb('seek_by',30000)">+۳۰s</button>
      </div>
      <div class="row" style="margin-top:10px">
        <button onclick="pb('volume_down')">صدا −</button>
        <button onclick="pb('mute_toggle')">بی‌صدا</button>
        <button onclick="pb('volume_up')">صدا +</button>
      </div>
    </div>
    <div class="card">
      <div class="row">
        <input id="txt" placeholder="جستجو روی تلویزیون..."/>
        <button class="primary" style="flex:0 0 84px" onclick="sendText()">ارسال</button>
      </div>
    </div>
  </div>
</div>
<script>
let token = localStorage.getItem('fm_remote_token') || '';
const st = document.getElementById('status');
function showCtrl(ok){
  document.getElementById('pairCard').classList.toggle('hidden', ok);
  document.getElementById('ctrl').classList.toggle('hidden', !ok);
}
async function api(path, body){
  const r = await fetch(path, {method: body ? 'POST' : 'GET', headers: {'Content-Type':'application/json','X-FM-Token':token}, body: body ? JSON.stringify(body) : undefined});
  if(r.status === 401){ token=''; localStorage.removeItem('fm_remote_token'); showCtrl(false); st.textContent='نیاز به اتصال مجدد'; return null; }
  return r.json();
}
async function pair(){
  const pin = document.getElementById('pin').value.trim();
  const r = await fetch('/api/v1/pair',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({pin,deviceName:'مرورگر'})});
  const d = await r.json();
  if(d.ok && d.token){ token=d.token; localStorage.setItem('fm_remote_token',token); showCtrl(true); st.textContent='متصل شد'; }
  else { st.textContent='کد نادرست است'; }
}
const dpad = key => api('/api/v1/dpad',{key});
const nav = route => api('/api/v1/navigate',{route});
const pb = (action,valueMs) => api('/api/v1/playback',{action,valueMs});
const sendText = () => { const text=document.getElementById('txt').value; if(text) api('/api/v1/text',{text,submit:true}); };
if(token) api('/api/v1/state').then(d => showCtrl(!!(d && d.ok)));
</script>
</body>
</html>
""".trimIndent()
}

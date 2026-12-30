package ir.freemovie.tv.remote

object RemoteWebFallback {
    fun buildHtml(tvName: String): String = """
<!doctype html>
<html lang="fa" dir="rtl">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"/>
<meta name="theme-color" content="#020617"/>
<title>$tvName — ریموت فیری مووی</title>
<style>
  @font-face{font-family:'Vazirmatn';src:url('/fonts/vazirmatn-regular.ttf') format('truetype');font-weight:400;font-style:normal;font-display:swap}
  @font-face{font-family:'Vazirmatn';src:url('/fonts/vazirmatn-medium.ttf') format('truetype');font-weight:500;font-style:normal;font-display:swap}
  @font-face{font-family:'Vazirmatn';src:url('/fonts/vazirmatn-semibold.ttf') format('truetype');font-weight:600;font-style:normal;font-display:swap}
  @font-face{font-family:'Vazirmatn';src:url('/fonts/vazirmatn-bold.ttf') format('truetype');font-weight:700;font-style:normal;font-display:swap}
  :root{
    --bg:#020617;--surface:#0f172a;--card:#1e293b;--border:#334155;
    --accent:#f59e0b;--accent2:#fbbf24;--text:#f1f5f9;--muted:#94a3b8;--ok:#22c55e;--err:#ef4444
  }
  *{box-sizing:border-box;-webkit-tap-highlight-color:transparent;font-family:'Vazirmatn',sans-serif}
  html,body{margin:0;padding:0;background:radial-gradient(circle at top,#1e293b 0%,#020617 55%);color:var(--text);min-height:100vh;font-family:'Vazirmatn',sans-serif}
  body{padding:14px 14px 28px}
  .wrap{max-width:440px;margin:0 auto;display:flex;flex-direction:column;gap:12px}
  .card{background:rgba(30,41,59,.88);backdrop-filter:blur(12px);border:1px solid rgba(148,163,184,.18);border-radius:18px;padding:14px;box-shadow:0 12px 32px rgba(2,6,23,.45)}
  .header{display:flex;align-items:center;justify-content:space-between;gap:10px}
  h1{font-size:17px;font-weight:700;margin:0;color:var(--accent2)}
  .sub{font-size:12px;color:var(--muted);margin-top:2px}
  .badge{display:inline-flex;align-items:center;gap:6px;font-size:11px;font-weight:600;padding:4px 10px;border-radius:999px;background:rgba(15,23,42,.8);border:1px solid var(--border);color:var(--muted)}
  .dot{width:7px;height:7px;border-radius:50%;background:var(--muted)}
  .badge.on{color:#bbf7d0;border-color:rgba(34,197,94,.4)}
  .badge.on .dot{background:var(--ok);box-shadow:0 0 8px var(--ok)}
  .now{margin-top:10px;padding-top:10px;border-top:1px solid rgba(148,163,184,.14);font-size:12px;color:var(--text);display:flex;justify-content:space-between;align-items:center;gap:8px}
  .now span{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
  .now .tag{flex-shrink:0;font-size:11px;color:var(--accent2);font-weight:600}
  input,button,select,textarea{font-family:'Vazirmatn',sans-serif}
  input{width:100%;padding:12px 14px;border-radius:12px;border:1px solid var(--border);background:var(--surface);color:var(--text);font-size:15px;outline:none}
  input:focus{border-color:var(--accent)}
  button{border:1px solid rgba(148,163,184,.14);border-radius:13px;background:#263348;color:var(--text);padding:11px 12px;font-size:13px;font-weight:600;cursor:pointer;transition:transform .08s,background .15s,border-color .15s}
  button:active{transform:scale(.95);background:#334155}
  .primary{background:linear-gradient(135deg,var(--accent2),var(--accent));color:#020617;border-color:transparent;font-weight:700}
  .ghost{background:transparent;border-color:var(--border);color:var(--muted);padding:6px 10px;font-size:11px}
  .tabs{display:grid;grid-template-columns:repeat(4,1fr);gap:6px;background:rgba(15,23,42,.85);padding:5px;border-radius:14px;border:1px solid rgba(148,163,184,.14)}
  .tab{padding:8px 4px;font-size:12px;background:transparent;border:none;color:var(--muted);border-radius:10px}
  .tab.active{background:var(--accent);color:#020617;font-weight:700}
  .row{display:flex;gap:8px}
  .row>*{flex:1}
  .grid2{display:grid;grid-template-columns:repeat(2,1fr);gap:8px}
  .grid3{display:grid;grid-template-columns:repeat(3,1fr);gap:8px}
  .dpad{display:grid;grid-template-columns:repeat(3,1fr);gap:10px;max-width:250px;margin:6px auto 12px}
  .dpad button{height:64px;border-radius:18px;font-size:18px;display:flex;align-items:center;justify-content:center}
  .dpad .ok{border-radius:50%;font-size:15px}
  .slider-wrap{display:flex;align-items:center;gap:10px;margin:6px 0 10px}
  input[type=range]{flex:1;padding:0;height:6px;accent-color:var(--accent);background:var(--surface);border:none}
  .label{font-size:12px;color:var(--muted);margin-bottom:8px;font-weight:500}
  .hidden{display:none!important}
  .status{font-size:12px;color:var(--accent2);min-height:16px;margin-top:6px}
</style>
</head>
<body>
<div class="wrap">
  <div class="card">
    <div class="header">
      <div>
        <h1>$tvName</h1>
        <div class="sub">ریموت هوشمند تحت وب فیری مووی</div>
      </div>
      <div class="badge" id="badge"><span class="dot"></span><span id="badgeTxt">آفلاین</span></div>
    </div>
    <div class="now hidden" id="nowBar">
      <span id="nowTitle">در حال پخش...</span>
      <span class="tag" id="nowVol"></span>
    </div>
    <div class="status" id="status"></div>
  </div>

  <div class="card" id="pairCard">
    <div class="label">کد ۶ رقمی نمایش‌داده‌شده روی تلویزیون را وارد کنید</div>
    <input id="pin" inputmode="numeric" maxlength="6" placeholder="مثلاً ۱۲۳۴۵۶" autocomplete="one-time-code"/>
    <button class="primary" style="width:100%;margin-top:10px;padding:13px" onclick="pair()">اتصال به تلویزیون</button>
  </div>

  <div id="ctrl" class="hidden" style="display:flex;flex-direction:column;gap:12px">
    <div class="tabs">
      <button class="tab active" data-tab="remote" onclick="setTab('remote')">ریموت</button>
      <button class="tab" data-tab="media" onclick="setTab('media')">صدا و پخش</button>
      <button class="tab" data-tab="nav" onclick="setTab('nav')">ناوبری</button>
      <button class="tab" data-tab="search" onclick="setTab('search')">جستجو</button>
    </div>

    <div class="card tab-panel" id="tab-remote">
      <div class="dpad">
        <div></div><button onclick="dpad('up')" aria-label="بالا">▲</button><div></div>
        <button onclick="dpad('right')" aria-label="راست">▶</button>
        <button class="primary ok" onclick="dpad('ok')">تأیید</button>
        <button onclick="dpad('left')" aria-label="چپ">◀</button>
        <div></div><button onclick="dpad('down')" aria-label="پایین">▼</button><div></div>
      </div>
      <div class="row">
        <button onclick="dpad('back')">بازگشت</button>
        <button onclick="nav('home')">خانه</button>
        <button onclick="dpad('menu')">منو</button>
      </div>
      <div class="row" style="margin-top:8px">
        <button onclick="pb('seek_by',-10000)">−۱۰ ثانیه</button>
        <button class="primary" onclick="pb('toggle')">پخش / توقف</button>
        <button onclick="pb('seek_by',10000)">+۱۰ ثانیه</button>
      </div>
    </div>

    <div class="card tab-panel hidden" id="tab-media">
      <div class="label">میزان صدا (<span id="volPct">—</span>)</div>
      <div class="slider-wrap">
        <button onclick="pb('volume_down')" style="flex:0 0 46px">−</button>
        <input id="volSlider" type="range" min="0" max="100" value="50" oninput="volPreview(this.value)" onchange="setVol(this.value)"/>
        <button onclick="pb('volume_up')" style="flex:0 0 46px">+</button>
      </div>
      <div class="row" style="margin-bottom:12px">
        <button onclick="pb('mute_toggle')">بی‌صدا / باصدا</button>
        <button onclick="pb('toggle')">پخش / توقف</button>
      </div>
      <div class="label">جلو و عقب بردن سریع</div>
      <div class="grid2" style="margin-bottom:12px">
        <button onclick="pb('seek_by',-30000)">−۳۰ ثانیه</button>
        <button onclick="pb('seek_by',30000)">+۳۰ ثانیه</button>
        <button onclick="pb('seek_by',-60000)">−۱ دقیقه</button>
        <button onclick="pb('seek_by',60000)">+۱ دقیقه</button>
      </div>
      <div class="label">سرعت پخش</div>
      <div class="grid3">
        <button onclick="pb('speed',null,75)">0.75x</button>
        <button onclick="pb('speed',null,100)">1x</button>
        <button onclick="pb('speed',null,125)">1.25x</button>
        <button onclick="pb('speed',null,150)">1.5x</button>
        <button onclick="pb('speed',null,200)">2x</button>
        <button class="ghost" onclick="disconnect()">قطع اتصال</button>
      </div>
    </div>

    <div class="card tab-panel hidden" id="tab-nav">
      <div class="label">پرش سریع به بخش‌های تلویزیون</div>
      <div class="grid2">
        <button onclick="nav('home')">خانه</button>
        <button onclick="nav('search')">جستجو</button>
        <button onclick="nav('library')">کتابخانه</button>
        <button onclick="nav('downloads')">دانلودها</button>
        <button onclick="nav('roulette')">رولت فیلم</button>
        <button onclick="nav('passport')">پاسپورت سینما</button>
        <button onclick="nav('settings')" style="grid-column:span 2">تنظیمات</button>
      </div>
    </div>

    <div class="card tab-panel hidden" id="tab-search">
      <div class="label">تایپ و جستجوی سریع روی تلویزیون</div>
      <div class="row">
        <input id="txt" placeholder="نام فیلم یا سریال..."/>
        <button class="primary" style="flex:0 0 88px" onclick="sendText()">ارسال</button>
      </div>
      <div class="row" style="margin-top:8px">
        <button onclick="nav('search')">بازکردن صفحه جستجو</button>
        <button onclick="dpad('ok')">تأیید</button>
      </div>
    </div>
  </div>
</div>
<script>
let token = localStorage.getItem('fm_remote_token') || '';
let pollTimer = null;
const st = document.getElementById('status');
const badge = document.getElementById('badge');
const badgeTxt = document.getElementById('badgeTxt');
const nowBar = document.getElementById('nowBar');
const nowTitle = document.getElementById('nowTitle');
const nowVol = document.getElementById('nowVol');
const volSlider = document.getElementById('volSlider');
const volPct = document.getElementById('volPct');

function haptic(){ try { navigator.vibrate && navigator.vibrate(12); } catch(e){} }
function setStatus(msg){ st.textContent = msg || ''; }
function setTab(name){
  haptic();
  document.querySelectorAll('.tab').forEach(b => b.classList.toggle('active', b.dataset.tab === name));
  document.querySelectorAll('.tab-panel').forEach(p => p.classList.toggle('hidden', p.id !== 'tab-' + name));
}
function showCtrl(ok){
  document.getElementById('pairCard').classList.toggle('hidden', ok);
  document.getElementById('ctrl').classList.toggle('hidden', !ok);
  badge.classList.toggle('on', ok);
  badgeTxt.textContent = ok ? 'متصل' : 'آفلاین';
  nowBar.classList.toggle('hidden', !ok);
  if(ok && !pollTimer) pollTimer = setInterval(refreshState, 4000);
  if(!ok && pollTimer){ clearInterval(pollTimer); pollTimer = null; }
}
async function api(path, body){
  haptic();
  const r = await fetch(path, {
    method: body ? 'POST' : 'GET',
    headers: {'Content-Type':'application/json','X-FM-Token':token},
    body: body ? JSON.stringify(body) : undefined
  });
  if(r.status === 401){
    token=''; localStorage.removeItem('fm_remote_token'); showCtrl(false); setStatus('نیاز به اتصال مجدد'); return null;
  }
  return r.json();
}
async function refreshState(){
  if(!token) return;
  try {
    const r = await fetch('/api/v1/state', {headers:{'X-FM-Token':token}});
    if(r.status === 401){ showCtrl(false); return; }
    const d = await r.json();
    if(d && d.ok){
      const pct = d.maxVolume ? Math.round((d.volume / d.maxVolume) * 100) : 0;
      volSlider.value = pct;
      volPct.textContent = d.isMuted ? 'بی‌صدا' : (pct + '%');
      nowVol.textContent = d.isMuted ? 'بی‌صدا' : ('صدا ' + pct + '%');
      nowTitle.textContent = (d.nowPlaying && d.nowPlaying.title) ? d.nowPlaying.title : ('مسیر فعلی: ' + (d.route || 'home'));
    }
  } catch(e){}
}
async function pair(){
  const pin = document.getElementById('pin').value.trim();
  if(!pin){ setStatus('لطفاً کد ۶ رقمی را وارد کنید'); return; }
  try {
    const r = await fetch('/api/v1/pair',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({pin,deviceName:'مرورگر'})});
    const d = await r.json();
    if(d.ok && d.token){
      token=d.token; localStorage.setItem('fm_remote_token',token);
      showCtrl(true); setStatus('با موفقیت متصل شد'); refreshState();
    } else { setStatus('کد نادرست است'); }
  } catch(e){ setStatus('خطا در اتصال به تلویزیون'); }
}
function disconnect(){
  token=''; localStorage.removeItem('fm_remote_token'); showCtrl(false); setStatus('اتصال قطع شد');
}
const dpad = key => api('/api/v1/dpad',{key});
const nav = route => api('/api/v1/navigate',{route});
const pb = (action, valueMs, valueInt) => api('/api/v1/playback',{action, valueMs: valueMs || undefined, valueInt: valueInt || undefined});
const volPreview = v => { volPct.textContent = v + '%'; };
const setVol = v => pb('volume_set', null, parseInt(v, 10));
const sendText = () => {
  const el = document.getElementById('txt');
  const text = el.value.trim();
  if(text){ api('/api/v1/text',{text, submit:true}); setStatus('ارسال شد: ' + text); }
};
if(token) refreshState().then(() => showCtrl(!!token));
</script>
</body>
</html>
""".trimIndent()
}

import json
import os

import lib

HERE = os.path.dirname(os.path.abspath(__file__))

TEMPLATE = '''<!doctype html>
<html lang="ko">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>가치북 화면 시안</title>
__FONT__
<style>
* { box-sizing: border-box; }
body { margin: 0; height: 100vh; display: flex; font: 14px/20px Pretendard, "Noto Sans KR", "Malgun Gothic", sans-serif; color: #1f1d24; background: #eeedf1; }
aside { width: 300px; flex: none; display: flex; flex-direction: column; background: #ffffff; border-right: 1px solid #e4e2e9; }
.top { padding: 16px; border-bottom: 1px solid #e4e2e9; }
h1 { margin: 0 0 12px; font-size: 16px; line-height: 24px; }
label { display: block; margin-bottom: 4px; font-size: 12px; line-height: 16px; color: #6b6776; }
input { width: 100%; height: 36px; padding: 0 12px; border: 1px solid #8e8a99; border-radius: 8px; font: inherit; }
nav { flex: 1; overflow-y: auto; padding: 8px; }
nav h2 { margin: 12px 8px 4px; font-size: 12px; line-height: 16px; color: #6b6776; }
nav a { display: block; padding: 8px; border-radius: 8px; color: #1f1d24; text-decoration: none; }
nav a:hover { background: #f6f5f8; }
nav a[aria-current] { background: #ffe8e3; color: #a82a14; font-weight: 700; }
:focus-visible { outline: 2px solid #d93a1e; outline-offset: 2px; }
#none { padding: 8px; color: #6b6776; }
main { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.bar { min-height: 56px; padding: 8px 16px; display: flex; align-items: center; gap: 8px; background: #ffffff; border-bottom: 1px solid #e4e2e9; }
.bar b { flex: 1; min-width: 0; }
.bar button { height: 36px; padding: 0 14px; border: 1px solid #8e8a99; border-radius: 8px; background: #ffffff; color: #1f1d24; font: inherit; font-weight: 700; cursor: pointer; }
.bar button:disabled { border-color: transparent; background: #f6f5f8; color: #a9a5b3; cursor: default; }
#stage { flex: 1; overflow-x: hidden; overflow-y: scroll; padding: 24px; }
#box { margin: 0 auto; overflow: hidden; background: #ffffff; box-shadow: 0 2px 8px rgba(0,0,0,0.12); }
#frame { display: block; border: 0; transform-origin: 0 0; }
@media (max-width: 767px) {
  body { flex-direction: column; }
  aside { width: 100%; height: 40vh; border-right: 0; border-bottom: 1px solid #e4e2e9; }
  #stage { padding: 12px; }
}
</style>
</head>
<body>
<aside>
<div class="top"><h1>가치북 화면 시안</h1><label for="q">화면 찾기</label><input id="q" type="search" placeholder="예: 로그인, A-08"></div>
<nav id="nav" aria-label="화면 목록"></nav>
</aside>
<main>
<div class="bar"><b id="title" aria-live="polite"></b><span id="pos"></span><button id="prev" type="button">이전</button><button id="next" type="button">다음</button></div>
<div id="stage"><div id="box"><iframe id="frame" title="화면 시안"></iframe></div></div>
</main>
<script>
const CSS = __CSS__;
const FONT = __FONT_JSON__;
const PAGES = __PAGES__;
const $ = (id) => document.getElementById(id);
const all = PAGES.flatMap((p) => p.screens);
let current = null;

// 시안의 링크는 빈 주소라 누르면 묶음 파일이 프레임 안에 다시 열리는 것을 방지
const GUARD = '<script>document.addEventListener("click", (e) => { if (e.target.closest("a")) e.preventDefault(); });<\\/script>';

function drawList() {
  const q = $('q').value.trim().toLowerCase();
  $('nav').replaceChildren();
  for (const p of PAGES) {
    const hits = p.screens.filter((s) => (p.name + ' ' + s.title).toLowerCase().includes(q));
    if (!hits.length) continue;
    const h = document.createElement('h2');
    h.textContent = p.name + ' (' + hits.length + ')';
    $('nav').append(h);
    for (const s of hits) {
      const a = document.createElement('a');
      a.href = '#' + s.id;
      a.textContent = s.title;
      if (s === current) a.setAttribute('aria-current', 'page');
      $('nav').append(a);
    }
  }
  if (!$('nav').children.length) {
    const none = document.createElement('div');
    none.id = 'none';
    none.textContent = '맞는 화면이 없어요.';
    $('nav').append(none);
  }
}

function fit() {
  const pad = parseFloat(getComputedStyle($('stage')).paddingLeft) * 2;
  const scale = Math.min(1, ($('stage').clientWidth - pad) / current.w);
  $('frame').style.width = current.w + 'px';
  $('frame').style.height = current.h + 'px';
  $('frame').style.transform = 'scale(' + scale + ')';
  $('box').style.width = current.w * scale + 'px';
  $('box').style.height = current.h * scale + 'px';
}

function show() {
  const next = all.find((s) => s.id === decodeURIComponent(location.hash.slice(1))) || all[0];
  if (next === current) return;
  current = next;
  const i = all.indexOf(current);
  $('title').textContent = current.title;
  $('pos').textContent = (i + 1) + ' / ' + all.length;
  $('prev').disabled = i === 0;
  $('next').disabled = i === all.length - 1;
  $('frame').title = current.title;
  $('frame').srcdoc = '<!doctype html><html lang="ko"><head><meta charset="utf-8">' + FONT + '<style>body{margin:0;overflow:hidden}' + CSS + '</style></head><body>' + current.html + GUARD + '</body></html>';
  $('stage').scrollTo(0, 0);
  fit();
  drawList();
  const on = $('nav').querySelector('[aria-current]');
  if (on) on.scrollIntoView({ block: 'nearest' });
}

function move(step) {
  const s = all[all.indexOf(current) + step];
  if (s) location.hash = s.id;
}

$('q').addEventListener('input', drawList);
$('prev').addEventListener('click', () => move(-1));
$('next').addEventListener('click', () => move(1));
addEventListener('hashchange', show);
addEventListener('resize', fit);
show();
</script>
</body>
</html>
'''


def script_json(value):
    # 화면 HTML 안의 닫는 태그가 바깥 script를 끝내지 않도록 이스케이프
    return json.dumps(value, ensure_ascii=False).replace("</", "<\\/")


def write(pages):
    css = ""
    for name in ("gb.css", "web.css"):
        with open(os.path.join(HERE, name), encoding="utf-8") as f:
            css += f.read()
    data = [{"name": pname, "screens": [{"id": sid, "title": title, "w": w, "h": h, "html": root}
                                        for sid, title, w, h, root in items]}
            for _, pname, items, _ in pages]
    out = (TEMPLATE.replace("__FONT_JSON__", script_json(lib.FONT)).replace("__FONT__", lib.FONT)
           .replace("__CSS__", script_json(css)).replace("__PAGES__", script_json(data)))
    path = os.path.join(HERE, "index.html")
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(out)
    return path

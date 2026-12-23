import html, json

CSS_URL = "__CSS_URL__"
FONT = '<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Noto+Sans+KR:wght@400;700&amp;display=swap">'

# 단순한 선 아이콘 (아이콘 세트 미정이라 자리 표시용)
ICONS = {
    "bell": '<path d="M6 9a6 6 0 1 1 12 0c0 5 2 6 2 6H4s2-1 2-6"/><path d="M10 19a2 2 0 0 0 4 0"/>',
    "back": '<path d="M15 5l-7 7 7 7"/>',
    "search": '<circle cx="11" cy="11" r="6.5"/><path d="M16 16l4.5 4.5"/>',
    "home": '<path d="M4 11l8-7 8 7v9H4z"/><path d="M10 20v-5h4v5"/>',
    "calendar": '<rect x="4" y="5.5" width="16" height="15" rx="2.5"/><path d="M4 10h16M9 3.5v4M15 3.5v4"/>',
    "user": '<circle cx="12" cy="8.5" r="3.8"/><path d="M4.5 20c1.2-4 4.2-5.5 7.5-5.5s6.3 1.5 7.5 5.5"/>',
    "share": '<path d="M12 4v11M7.5 8.5L12 4l4.5 4.5"/><path d="M5 13v6h14v-6"/>',
    "pin": '<path d="M12 21s-6.5-5.6-6.5-11a6.5 6.5 0 0 1 13 0c0 5.4-6.5 11-6.5 11z"/><circle cx="12" cy="10" r="2.4"/>',
    "clock": '<circle cx="12" cy="12" r="8"/><path d="M12 7.5V12l3 2"/>',
    "chev": '<path d="M9 5l7 7-7 7"/>',
    "down": '<path d="M6 9l6 6 6-6"/>',
    "close": '<path d="M6 6l12 12M18 6L6 18"/>',
    "check": '<path d="M5 12.5l4.5 4.5L19 7.5"/>',
    "alert": '<circle cx="12" cy="12" r="8.5"/><path d="M12 7.5v5.5M12 16.2v.3"/>',
    "info": '<circle cx="12" cy="12" r="8.5"/><path d="M12 11v5.5M12 7.8v.3"/>',
    "plus": '<path d="M12 5v14M5 12h14"/>',
    "minus": '<path d="M5 12h14"/>',
    "image": '<rect x="3.5" y="5" width="17" height="14" rx="2.5"/><circle cx="9" cy="10" r="1.8"/><path d="M4 17l5-4.5 4 3.5 3-2.5 4.5 4"/>',
    "lock": '<rect x="5" y="10.5" width="14" height="10" rx="2"/><path d="M8.5 10.5V8a3.5 3.5 0 0 1 7 0v2.5"/>',
    "inbox": '<path d="M4 13l2.5-7.5h11L20 13v6H4z"/><path d="M4 13h4.5l1 2h5l1-2H20"/>',
    "doc": '<path d="M7 3.5h7l4 4v13H7z"/><path d="M14 3.5v4h4M9.5 12h6M9.5 15.5h6"/>',
    "people": '<circle cx="9" cy="9" r="3.2"/><path d="M3.5 19c.8-3.3 3-4.6 5.5-4.6s4.7 1.3 5.5 4.6"/><circle cx="16.5" cy="8" r="2.6"/><path d="M16 13.3c2.3 0 3.9 1.2 4.5 4"/>',
    "download": '<path d="M12 4v11M7.5 10.5L12 15l4.5-4.5"/><path d="M5 19h14"/>',
    "grip": '<circle cx="9" cy="7" r="1"/><circle cx="15" cy="7" r="1"/><circle cx="9" cy="12" r="1"/><circle cx="15" cy="12" r="1"/><circle cx="9" cy="17" r="1"/><circle cx="15" cy="17" r="1"/>',
    "edit": '<path d="M5 19l1-4L15.5 5.5l3 3L9 18z"/><path d="M13.5 7.5l3 3"/>',
    # 카테고리 자리 표시 아이콘
    "cat-pot": '<path d="M7 9h10l-1.2 9.5a2 2 0 0 1-2 1.5h-3.6a2 2 0 0 1-2-1.5z"/><path d="M8.5 9c0-2 1.5-3.5 3.5-3.5S15.5 7 15.5 9"/>',
    "cat-cook": '<path d="M5 12h14v3a5 5 0 0 1-5 5h-4a5 5 0 0 1-5-5z"/><path d="M3 12h18M9 8c0-1.5 1-2 1-3.5M13 8c0-1.5 1-2 1-3.5"/>',
    "cat-art": '<circle cx="12" cy="12" r="8"/><circle cx="9" cy="9.5" r="1.2"/><circle cx="14.5" cy="8.8" r="1.2"/><circle cx="15.5" cy="13.5" r="1.2"/><path d="M11 16.5a2 2 0 0 0 2-2"/>',
    "cat-music": '<path d="M9 17V6l10-2v11"/><circle cx="7" cy="17" r="2.2"/><circle cx="17" cy="15" r="2.2"/>',
    "cat-sport": '<circle cx="12" cy="12" r="8"/><path d="M4 12h16M12 4c2.5 2.3 3.5 5 3.5 8s-1 5.7-3.5 8M12 4C9.5 6.3 8.5 9 8.5 12s1 5.7 3.5 8"/>',
    "cat-plant": '<path d="M12 20v-8"/><path d="M12 12c0-4 3-6.5 7-6.5 0 4-3 6.5-7 6.5zM12 14c0-3-2.3-5-5.5-5 0 3 2.3 5 5.5 5z"/>',
    "cat-photo": '<rect x="3.5" y="7" width="17" height="12" rx="2.5"/><circle cx="12" cy="13" r="3.3"/><path d="M8.5 7l1.5-2.5h4L15.5 7"/>',
    "cat-book": '<path d="M4 5.5h6a2 2 0 0 1 2 2v12a2 2 0 0 0-2-2H4z"/><path d="M20 5.5h-6a2 2 0 0 0-2 2v12a2 2 0 0 1 2-2h6z"/>',
}


def ico(name, cls="ico", label=None):
    aria = 'role="img" aria-label="%s"' % label if label else 'aria-hidden="true"'
    return ('<svg class="%s" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" '
            'stroke-linecap="round" stroke-linejoin="round" %s>%s</svg>') % (cls, aria, ICONS[name])


def esc(s):
    return html.escape(s, quote=True)


def page(title, root, w, h, extra_css=None):
    extra = f'\n<link rel="stylesheet" href="{extra_css}">' if extra_css else ""
    props = json.dumps({"$preview": {"width": w, "height": h}}, ensure_ascii=False)
    return f'''<!doctype html>
<html lang="ko">
<head>
<meta charset="utf-8">
<title>{esc(title)}</title>
<script src="./support.js"></script>
<link rel="stylesheet" href="{CSS_URL}">{extra}
</head>
<body>
<x-dc>
<helmet>
{FONT}
<style>
body{{margin:0}}
a{{color:#d93a1e}}a:hover{{color:#b82f16}}
</style>
</helmet>
{root}
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{props}'>
class Component extends DCLogic {{
renderVals() {{
return {{}};
}}
}}
</script>
</body>
</html>
'''


# ---------- 손님 휴대폰 화면 ----------
TABS = [("home", "홈", "home"), ("search", "검색", "search"), ("my", "내 예약", "calendar"), ("me", "내 정보", "user")]


def tabbar(on):
    items = "".join(
        f'<a href="#" class="{"on" if k == on else ""}">{ico(i)}<span>{t}</span></a>' for k, t, i in TABS)
    return f'<nav class="tabbar" aria-label="하단 탭">{items}</nav>'


def bell(n=None):
    cnt = f'<span class="badge-count">{n}</span>' if n else ""
    return f'<button class="iconbtn" aria-label="알림함">{ico("bell")}{cnt}</button>'


def appbar_tab(title, n=3, extra=""):
    return f'<header class="appbar"><h1>{title}</h1><div style="display:flex;align-items:center;gap:8px">{extra}{bell(n)}</div></header>'


def appbar_sub(title, right=""):
    return (f'<header class="appbar"><div class="left"><button class="iconbtn" aria-label="뒤로 가기" style="margin-right:0">{ico("back")}</button>'
            f'<h1>{title}</h1></div><div style="display:flex;align-items:center">{right}</div></header>')


def phone(h, header, body, tab=None, bottom=None, dark=False, overlay=""):
    bt = f'<div class="bottom-fixed">{bottom}</div>' if bottom else ""
    tb = tabbar(tab) if tab else ""
    cls = "gb phone dark" if dark else "gb phone"
    return (f'<div class="{cls}" style="width: 390px; height: {h}px;">{header}'
            f'<main class="content">{body}</main>{bt}{tb}{overlay}</div>')


def photo(cat, h=150, radius=0, icon=None, label="대표 사진"):
    ic = ICONS_FOR_CAT.get(cat, "image") if icon is None else icon
    return (f'<div class="photo" style="height: {h}px; background: var(--cat{CAT_NUM[cat]}); border-radius: {radius}px;" '
            f'role="img" aria-label="{label} 자리">{ico(ic, "ph-ico")}</div>')


CAT_NUM = {"공예": 1, "요리": 2, "원예": 3, "미술": 4, "음악": 5, "운동": 6, "사진": 1, "책": 2}
ICONS_FOR_CAT = {"공예": "cat-pot", "요리": "cat-cook", "원예": "cat-plant", "미술": "cat-art", "음악": "cat-music",
                 "운동": "cat-sport", "사진": "cat-photo", "책": "cat-book"}

PROGRAMS = [
    {"cat": "공예", "title": "주말 도자기 원데이 클래스", "host": "흙과손", "area": "서울 마포구", "when": "1월 9일 (토) 오후 2:00", "price": "45,000원", "seats": "잔여 3석", "level": "입문"},
    {"cat": "요리", "title": "핸드드립 커피 입문", "host": "브루잉랩", "area": "서울 성동구", "when": "1월 10일 (일) 오전 11:00", "price": "32,000원", "seats": "잔여 6석", "level": "입문"},
    {"cat": "원예", "title": "겨울 리스 만들기", "host": "초록틈", "area": "경기 성남시 분당구", "when": "1월 16일 (토) 오후 3:00", "price": "38,000원", "seats": "잔여 2석", "level": "초급"},
    {"cat": "미술", "title": "4주 완성 수채화 기초반", "host": "물빛화실", "area": "서울 종로구", "when": "1월 13일 (수) 오후 7:00 외 3회", "price": "120,000원", "seats": "잔여 5석", "level": "초급"},
    {"cat": "음악", "title": "우쿨렐레 첫걸음", "host": "소리공방", "area": "서울 강남구", "when": "1월 17일 (일) 오후 1:00", "price": "무료", "seats": "잔여 8석", "level": "입문"},
]


def pcard(p, w=None):
    st = f' style="width: {w}px; flex: none;"' if w else ""
    return (f'<article class="card pcard"{st}>{photo(p["cat"], 150)}<div class="body">'
            f'<span class="cap muted">{p["cat"]} · {p["area"]}</span>'
            f'<h3 class="h-sub">{p["title"]}</h3>'
            f'<span class="cap muted num">{p["when"]}</span>'
            f'<span class="price">{p["price"]}</span></div></article>')


def prow(p, extra=""):
    return (f'<article class="prow"><div class="thumb" style="background: var(--cat{CAT_NUM[p["cat"]]}); display:flex;align-items:center;justify-content:center" role="img" aria-label="대표 사진 자리">{ico(ICONS_FOR_CAT[p["cat"]], "ph-ico")}</div>'
            f'<div style="display:flex;flex-direction:column;gap:2px;min-width:0;flex:1">'
            f'<span class="cap muted">{p["cat"]} · {p["area"]}</span>'
            f'<h3 class="h-sub" style="font-size:16px">{p["title"]}</h3>'
            f'<span class="cap muted num">{p["when"]} · {p["seats"]}</span>'
            f'<span class="price">{p["price"]}</span>{extra}</div></article>')


def field(label, value="", state="", hint="", err="", ph=False, typ=""):
    cls = "input" + (" ph" if ph else "") + (" " + state if state else "")
    e = f'<span class="err">{ico("alert", "ico-sm")}{err}</span>' if err else ""
    hnt = f'<span class="hint">{hint}</span>' if hint else ""
    return f'<div class="field"><span class="label">{label}</span><div class="{cls}">{value}</div>{e}{hnt}</div>'


# ---------- 업무 화면 ----------
HOST_MENU = [("H-02", "첫 화면", None), ("H-03", "프로그램", None), ("H-07", "예약", "4"), ("H-10", "공지", None), ("H-11", "알림함", "2"), ("H-09", "호스트 프로필", None)]

ADMIN_MENU = [
    (None, [("A-02", "대시보드")]),
    ("백오피스", [("A-04", "입점 신청"), ("A-06", "호스트"), ("A-08", "회원"), ("A-10", "프로그램"), ("A-12", "예약")]),
    ("CMS", [("A-14", "카테고리"), ("A-15", "배너"), ("A-17", "추천 프로그램"), ("A-18", "공지"), ("A-20", "약관"), ("A-25", "가격 구간")]),
    ("시스템", [("A-23", "운영자 계정"), ("A-26", "운영 기록")]),
]


def host_desk(active, title, body, crumb="", actions=""):
    def cnt(c):
        return '<span class="cnt">%s</span>' % c if c else ""
    side = "".join(
        f'<a href="#" class="{"on" if sid == active else ""}"><span>{t}</span>{cnt(c)}</a>'
        for sid, t, c in HOST_MENU)
    top = ('<header class="topbar"><div class="brand"><span class="mark" aria-hidden="true"></span>가치북 호스트 센터</div>'
           f'<div class="right"><span class="muted">흙과손</span>{bell(2)}<a href="#" class="btn text sm">손님 화면으로</a></div></header>')
    return desk(top, f'<nav class="side" aria-label="호스트 센터 메뉴">{side}</nav>', title, body, crumb, actions)


def admin_desk(active, title, body, crumb="", actions=""):
    parts = []
    for grp, items in ADMIN_MENU:
        if grp:
            parts.append(f'<div class="grp">{grp}</div>')
        for sid, t in items:
            parts.append(f'<a href="#" class="{"on" if sid == active else ""}"><span>{t}</span></a>')
    top = ('<header class="topbar"><div class="brand"><span class="mark" aria-hidden="true"></span>가치북 관리자 콘솔</div>'
           '<div class="right"><span><b>박운영</b> <span class="muted">최고 관리자</span></span><a href="#" class="btn text sm">내 계정</a><a href="#" class="btn secondary sm">로그아웃</a></div></header>')
    return desk(top, f'<nav class="side" aria-label="관리자 콘솔 메뉴">{"".join(parts)}</nav>', title, body, crumb, actions)


def desk(top, side, title, body, crumb, actions):
    cr = f'<div class="crumb">{crumb}</div>' if crumb else ""
    return (f'<div class="gb desk">{top}<div class="deskbody">{side}<main class="main">'
            f'<div class="pagehead"><div>{cr}<h1>{title}</h1></div><div class="btnrow">{actions}</div></div>'
            f'{body}</main></div></div>')


def filt(label, value, ph=False, wide=False):
    return (f'<div class="f"><span class="label">{label}</span><div class="dinput{" ph" if ph else ""}{" wide" if wide else ""}">'
            f'<span>{value}</span>{ico("down", "ico-sm")}</div></div>')


def search_f(label, value, ph=True):
    return (f'<div class="f"><span class="label">{label}</span><div class="dinput wide{" ph" if ph else ""}">'
            f'<span>{value}</span>{ico("search", "ico-sm")}</div></div>')


def table(head, rows, right=(), pager=True, total=""):
    th = "".join(f'<th class="{"r" if i in right else ""}">{h}</th>' for i, h in enumerate(head))
    trs = "".join("<tr>" + "".join(f'<td class="{"r" if i in right else ""}">{c}</td>' for i, c in enumerate(r)) + "</tr>" for r in rows)
    pg = (f'<div class="pager"><span>{total}</span><div class="pages"><span class="on">1</span><span>2</span><span>3</span>'
          f'<span>{ico("chev", "ico-sm")}</span></div></div>') if pager else ""
    return f'<div class="tablebox"><table class="tbl"><thead><tr>{th}</tr></thead><tbody>{trs}</tbody></table>{pg}</div>'


def applied(chips, summary):
    cs = "".join(f'<span class="chip sm on">{c} {ico("close", "ico-sm")}</span>' for c in chips)
    return (f'<div class="applied"><div class="chips">{cs}<a href="#" class="btn text xs">조건 초기화</a></div>'
            f'<span class="muted">{summary}</span></div>')


ST = {"신청됨": "req", "확정됨": "conf", "완료": "done", "거절됨": "closed", "손님 취소": "closed", "호스트 취소": "closed", "노쇼": "closed"}


def st(name):
    return f'<span class="st {ST.get(name, "closed")}">{name}</span>'


def tag(t):
    return f'<span class="tag">{t}</span>'

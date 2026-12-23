from lib import *
import screens_c as C

P = PROGRAMS
S = []  # (id, title, w, h, root)
W = 1280
# 넓은 화면에서 잰 높이 (프레임 h)
H = {"CW-01": 2420, "CW-02": 1180, "CW-02b": 800, "CW-03": 1610, "CW-04": 800, "CW-04r": 810, "CW-05": 800, "CW-05e": 800, "CW-06": 1160, "CW-06c": 1160, "CW-07": 800, "CW-08": 1300, "CW-09": 800, "CW-10": 800, "CW-11": 1270, "CW-11g": 830, "CW-12": 800, "CW-13": 800, "CW-14": 1050, "CW-14s": 800, "CW-15": 810, "CW-16": 800, "CW-01d": 2420, "CW-11h": 1270, "CW-14a": 840}


def add(id_, title, root_fn):
    h = H.get(id_, 1000)
    S.append((id_, title, W, h, root_fn(h)))


NAV = [("home", "홈"), ("search", "검색"), ("my", "내 예약"), ("me", "내 정보")]


def web(active, body, dark=False, overlay="", login=True, search=True):
    nav = "".join(f'<a href="#" class="{"on" if k == active else ""}">{t}</a>' for k, t in NAV)
    s = (f'<a href="#" class="input ph wsearch">{ico("search", "ico-sm")}<span>어떤 체험을 찾고 있나요?</span></a>' if search else "")
    right = (s + bell(3)) if login else (s + '<a href="#" class="btn text sm">회원가입</a><a href="#" class="btn primary sm">로그인</a>')
    top = (f'<header class="wtop"><div class="in"><a href="#" class="logo">가치북</a>'
           f'<nav class="wnav" aria-label="주 메뉴">{nav}</nav><div class="right">{right}</div></div></header>')
    foot = ('<footer class="wfoot"><div class="in"><a href="#">공지사항</a><a href="#">이용약관</a><a href="#" class="b">개인정보처리방침</a>'
            '<a href="#">호스트 입점 신청</a><span style="margin-left:auto">가치북</span></div></footer>')
    cls = "gb web dark" if dark else "gb web"

    def root(h):
        return f'<div class="{cls}" style="min-height: {h}px;">{top}<main class="wmain">{body}</main>{foot}{overlay}</div>'
    return root


def wcard(p):
    return (f'<article class="card pcard">{photo(p["cat"], 220)}<div class="body">'
            f'<span class="cap muted">{p["cat"]} · {p["area"]}</span>'
            f'<h3 class="h-sub">{p["title"]}</h3>'
            f'<span class="cap muted num">{p["when"]} · {p["seats"]}</span>'
            f'<span class="price">{p["price"]}</span></div></article>')


def head(title, sub=""):
    s = f'<p class="muted">{sub}</p>' if sub else ""
    return f'<div style="display:flex;flex-direction:column;gap:8px"><h1 class="wtitle">{title}</h1>{s}</div>'


EXTRA = {"cat": "사진", "title": "필름 카메라 골목 출사", "host": "한컷", "area": "서울 중구", "when": "1월 11일 (월) 오전 10:00", "price": "28,000원", "seats": "잔여 5석", "level": "입문"}


# CW-01 홈
def home(dark=False):
    cats = "".join(
        f'<a href="#" style="display:flex;flex-direction:column;align-items:center;gap:8px;color:var(--text)">'
        f'<span style="width:64px;height:64px;border-radius:18px;background:var(--cat{(i % 6) + 1});display:flex;align-items:center;justify-content:center">{ico(ic)}</span>'
        f'<span class="cap">{n}</span></a>' for i, (n, ic) in enumerate(C.CATS))
    # 010 FR-001: 배너는 가로 2:1 한 장을 웹·앱에 함께 씀
    banner = ('<a href="#" style="display:flex;flex-direction:column;justify-content:space-between;aspect-ratio:2 / 1;border-radius:18px;padding:32px;'
              'background:var(--brand-fill);color:#1f1d24;position:relative;overflow:hidden" aria-label="배너: 겨울 공예 기획전">'
              '<span style="position:absolute;right:-40px;top:-40px;width:240px;height:240px;border-radius:50%;background:var(--accent)" aria-hidden="true"></span>'
              '<span style="position:absolute;right:120px;bottom:-60px;width:160px;height:160px;border-radius:50%;background:rgba(255,255,255,0.35)" aria-hidden="true"></span>'
              '<span class="micro" style="position:relative">기획전</span>'
              '<span style="position:relative;font-size:24px;line-height:32px;font-weight:700">손으로 만드는 겨울<br>공예 클래스 모음</span>'
              '<span class="micro" style="position:relative;align-self:flex-end;background:rgba(31,29,36,0.75);color:#ffffff;padding:2px 8px;border-radius:9999px">1 / 3</span></a>')
    recos = "".join(wcard(p) for p in (P[:5] + [EXTRA])[:6])
    soon = "".join(prow(p) for p in [P[0], P[1], EXTRA, P[3], P[2]])
    body = (f'<div class="wcols"><div class="a">{banner}</div><div class="b"><h2 class="h-title">카테고리</h2>'
            f'<div class="g4" style="gap:20px 12px">{cats}</div></div></div>'
            f'<section class="section"><div class="section-head"><h2 class="h-title">추천 프로그램</h2></div><div class="g2">{recos}</div></section>'
            f'<section class="section"><div class="section-head"><h2 class="h-title">곧 열리는 프로그램</h2><a href="#" class="cap b">전체 보기</a></div>'
            f'<div class="list">{soon}</div></section>')
    return web("home", body, dark=dark)


add("CW-01", "C-01 홈 · 웹", home())

# CW-02 목록·검색
chips = ('<div class="chips">'
         f'<span class="chip on">공예 {ico("close", "ico-sm")}</span><span class="chip">날짜 {ico("down", "ico-sm")}</span>'
         f'<span class="chip on">서울 {ico("close", "ico-sm")}</span><span class="chip">난이도 {ico("down", "ico-sm")}</span>'
         f'<span class="chip">가격대 {ico("down", "ico-sm")}</span><span class="chip on">예약 가능만</span></div>')
cards2 = [P[0], dict(P[0], title="물레로 빚는 나만의 컵", host="손끝공방", area="서울 용산구", when="1월 10일 (일) 오후 4:00", price="52,000원", seats="잔여 4석"),
          dict(P[0], title="달항아리 미니어처 만들기", host="흙과손", area="서울 마포구", when="1월 17일 (일) 오후 2:00", price="58,000원", seats="잔여 2석"),
          dict(P[0], title="그릇 굽기 2주 과정", host="가마터", area="서울 은평구", when="1월 20일 (수) 오후 7:00 외 1회", price="98,000원", seats="잔여 6석")]
cw02 = (f'<div class="input focus" style="max-width:560px">{ico("search", "ico-sm")}<span>도자기</span></div>' + chips + C.summary +
        f'<div class="g2">{"".join(wcard(p) for p in cards2)}</div>')
add("CW-02", "C-02 프로그램 목록·검색 · 웹", web("search", cw02, search=False))

recent = "".join(f'<div class="li" style="min-height:48px;padding:4px 16px"><span>{w}</span><button class="iconbtn" aria-label="{w} 지우기">{ico("close", "ico-sm")}</button></div>'
                 for w in ["도자기", "커피 원데이", "성수 클래스", "리스"])
cw02b = (f'<div style="max-width:560px;display:flex;flex-direction:column;gap:8px"><div class="input focus">{ico("search", "ico-sm")}<span class="muted">프로그램, 호스트 검색</span></div>'
         f'<div class="card" style="box-shadow:var(--shadow-float);border-radius:12px"><div class="section-head" style="padding:12px 16px 4px"><h2 class="h-sub">최근 검색어</h2><a href="#" class="cap b">모두 지우기</a></div>'
         f'<div class="list">{recent}</div></div></div>')
add("CW-02b", "C-02 검색창 · 최근 검색어 · 웹", web("search", cw02b, search=False))

# CW-03 상세
cw03 = ('<div class="wcols"><div class="a">' + photo("공예", 420, 18) +
        '<div style="display:flex;flex-direction:column;gap:8px">'
        f'<div style="display:flex;gap:6px">{tag("공예")}{tag("입문")}{tag("단회형")}</div>'
        '<h1 class="wtitle">주말 도자기 원데이 클래스</h1>'
        '<a href="#" style="display:flex;align-items:center;gap:8px;color:var(--text)"><span style="width:28px;height:28px;border-radius:50%;background:var(--cat1)" aria-hidden="true"></span><span class="b">흙과손</span><span class="cap muted">호스트</span></a></div>'
        '<dl class="kv"><dt>소요 시간</dt><dd>회차당 120분</dd><dt>장소</dt><dd>서울 마포구 와우산로 00, 2층</dd><dt>확정 방식</dt><dd>호스트 승인 (신청 후 48시간 안에 확정)</dd><dt>1회 최대</dt><dd>4명</dd></dl>'
        '<section class="section"><h2 class="h-title">소개</h2><p>물레 없이 손으로 빚는 핀칭 기법으로 접시와 컵을 만들어요. 처음 흙을 만지는 분도 따라 할 수 있도록 단계별로 안내해 드려요.</p></section>'
        '<section class="section"><h2 class="h-sub">포함 사항</h2><p class="muted">흙, 유약, 소성(작품은 3주 뒤 택배 발송)</p></section>'
        '<section class="section"><h2 class="h-sub">준비물</h2><p class="muted">앞치마, 짧은 손톱</p></section>'
        '<section class="section"><h2 class="h-title">장소</h2>'
        f'<div class="map" style="height:240px" role="img" aria-label="지도 자리"><span style="position:absolute;left:50%;top:50%;transform:translate(-50%,-100%);color:var(--brand)">{ico("pin")}</span></div>'
        '<span class="cap muted">서울 마포구 와우산로 00, 2층</span></section></div>'
        '<div class="b"><div class="wbox"><span class="price" style="font-size:20px;line-height:28px">45,000원 <span class="cap muted" style="font-weight:400">1인</span></span>'
        f'<h2 class="h-sub">일정 선택</h2><div class="list">{C.sched}</div>'
        '<a href="#" class="btn primary block">예약 신청</a><span class="hint">대금은 현장에서 호스트에게 직접 내요.</span></div></div></div>')
add("CW-03", "C-03 프로그램 상세 · 웹", web("search", cw03))

# CW-04 예약 신청
cw04 = (head("예약 신청") + '<div class="wcols"><div class="a">'
        '<section class="section"><h2 class="h-sub">일정</h2><div class="card" style="padding:16px;box-shadow:none;display:flex;justify-content:space-between;align-items:center">'
        '<span class="num">1월 9일 (토) 오후 2:00</span><a href="#" class="cap b">바꾸기</a></div></section>'
        '<section class="section"><div class="section-head"><h2 class="h-sub">인원</h2><span class="cap muted">1회 최대 4명 · 잔여 3석</span></div>'
        '<div class="stepper" style="max-width:240px"><span class="sbtn" aria-label="한 명 빼기">−</span><span class="h-title num">2명</span><span class="sbtn" aria-label="한 명 더하기">+</span></div></section>'
        '<section class="section"><h2 class="h-sub">예약 확정</h2><p class="muted">이 프로그램은 호스트가 확인한 뒤 확정돼요. 신청 후 48시간 안에 확정되지 않으면 자동으로 거절돼요.</p></section>'
        '<section class="section"><h2 class="h-sub">예약자</h2><dl class="kv"><dt>이름</dt><dd>김가치</dd><dt>연락처</dt><dd class="num">010-1234-5678</dd></dl>'
        '<span class="hint">호스트에게는 이름과 연락처만 보여요.</span></section></div>'
        '<div class="b"><div class="wbox">'
        '<div style="display:flex;gap:12px;align-items:center">'
        f'<div style="width:64px;height:64px;border-radius:12px;background:var(--cat1);display:flex;align-items:center;justify-content:center;flex:none" role="img" aria-label="대표 사진 자리">{ico("cat-pot", "ph-ico")}</div>'
        '<div><span class="cap muted">흙과손</span><h2 class="h-sub">주말 도자기 원데이 클래스</h2></div></div>'
        '<div style="display:flex;justify-content:space-between;align-items:baseline"><span class="muted num">45,000원 × 2명</span><span class="price" style="font-size:20px;line-height:28px">90,000원</span></div>'
        f'<div class="notice info">{ico("info", "ico-sm")}<span class="t">대금은 현장에서 호스트에게 직접 내요. 가치북에서는 결제하지 않아요.</span></div>'
        '<a href="#" class="btn primary block">2명 예약 신청</a></div></div></div>')
add("CW-04", "C-04 예약 신청 · 웹", web("search", cw04))

cw04r = ('<div class="narrow">' + C.c04r +
         '<div class="btnrow" style="justify-content:center"><a href="#" class="btn secondary">다른 프로그램 둘러보기</a><a href="#" class="btn primary">내 예약 보기</a></div></div>')
add("CW-04r", "C-04 예약 신청 결과 · 웹", web("search", cw04r))

# CW-05 내 예약
TABS5 = '<div class="tabs" style="max-width:480px">{}</div>'
cw05 = (head("내 예약") + TABS5.format('<span class="on">예정</span><span>지난</span><span>취소·거절</span>') +
        '<div class="g2">' + C.bk(P[0], "신청됨", "1월 9일 (토) 오후 2:00", "B-260109-0042", "2명") +
        C.bk(P[1], "확정됨", "1월 10일 (일) 오전 11:00", "B-260110-0007", "1명") +
        C.bk(P[3], "확정됨", "1월 13일 (수) 오후 7:00 외 3회", "B-260113-0015", "1명") + '</div>')
# ui-design 7장: 넓은 화면의 짧은 안내는 오른쪽 위
toast = (f'<div class="wtoast" role="status"><span style="color:var(--info)">{ico("bell", "ico-sm")}</span>'
         '<span style="flex:1">핸드드립 커피 입문 예약이 확정됐어요.</span></div>')
add("CW-05", "C-05 내 예약 목록 · 웹", web("my", cw05, overlay=toast))

cw05e = (head("내 예약") + TABS5.format('<span>예정</span><span>지난</span><span class="on">취소·거절</span>') +
         f'<div class="empty" style="padding-top:64px">{ico("calendar", "eico")}<h2 class="h-sub">취소되거나 거절된 예약이 없어요</h2>'
         '<p class="cap muted">예정된 예약은 예정 탭에서 볼 수 있어요.</p><a href="#" class="btn secondary">프로그램 둘러보기</a></div>')
add("CW-05e", "C-05 내 예약 목록 · 빈 목록 · 웹", web("my", cw05e))

# CW-06 내 예약 상세
c06_head = (f'<div style="display:flex;gap:12px;align-items:center">{st("확정됨")}<span class="cap muted num">예약 번호 B-260110-0007</span></div>'
            '<h1 class="wtitle">핸드드립 커피 입문</h1>'
            '<dl class="kv"><dt>일정</dt><dd class="num">1월 10일 (일) 오전 11:00</dd><dt>인원</dt><dd>1명</dd><dt>예상 금액</dt><dd class="price">32,000원</dd><dt>대금</dt><dd>현장에서 호스트에게 직접</dd></dl>')
cw06 = ('<div class="wcols"><div class="a"><div style="display:flex;flex-direction:column;gap:12px">' + c06_head + '</div>'
        '<section class="section"><h2 class="h-sub">호스트 안내</h2>'
        '<div class="notice"><span class="t">1월 8일 · 주차가 어려워요. 성수역 3번 출구에서 걸어서 5분이에요. 10분 일찍 와 주세요.</span></div></section>'
        '<section class="section"><h2 class="h-sub">장소</h2>'
        f'<div class="map" style="height:220px" role="img" aria-label="지도 자리"><span style="position:absolute;left:50%;top:50%;transform:translate(-50%,-100%);color:var(--brand)">{ico("pin")}</span></div>'
        '<span class="cap muted">서울 성동구 성수이로 00, 1층</span></section>'
        '<section class="section"><h2 class="h-sub">진행 내역</h2><div class="timeline">'
        '<div class="ev"><span class="dot" style="margin-top:7px"></span><div><span class="b">확정됨</span><br><span class="cap muted num">12월 21일 (월) 오전 10:12 · 호스트</span></div></div>'
        '<div class="ev"><span class="dot" style="margin-top:7px;background:var(--border)"></span><div><span>인원 변경 2명 → 1명</span><br><span class="cap muted num">12월 21일 (월) 오후 1:05 · 나</span></div></div>'
        '<div class="ev"><span class="dot" style="margin-top:7px;background:var(--border)"></span><div><span>신청됨 · 2명</span><br><span class="cap muted num">12월 20일 (일) 오후 9:40 · 나</span></div></div>'
        '</div></section></div>'
        '<div class="b"><div class="wbox"><h2 class="h-sub">호스트</h2><dl class="kv"><dt>활동명</dt><dd>브루잉랩</dd><dt>연락처</dt><dd class="num">010-9876-5432</dd></dl>'
        '<span class="hint">확정된 예약에만 호스트 연락처가 보여요.</span><div class="divider"></div>'
        '<div class="btnrow" style="flex-wrap:nowrap"><a href="#" class="btn secondary" style="flex:1">인원 줄이기</a><a href="#" class="btn secondary" style="flex:1;color:var(--danger)">예약 취소</a></div>'
        '<span class="hint">확정된 예약은 첫 회차 시작 24시간 전(1월 9일 (토) 오전 11:00)까지 취소할 수 있어요.</span></div></div></div>')
add("CW-06", "C-06 내 예약 상세 · 웹", web("my", cw06))

# ui-design 8장 확인 창: 넓은 화면은 폭 400px, 버튼은 오른쪽에 닫기와 처리 버튼
modal = ('<div class="modal-wrap"><div class="modal" role="dialog" aria-label="예약을 취소할까요?">'
         '<h2 class="h-title">예약을 취소할까요?</h2><p class="muted">취소하면 되돌릴 수 없어요. 같은 일정을 다시 예약하려면 새로 신청해야 해요.</p>'
         '<div class="acts"><a href="#" class="btn secondary sm">닫기</a><a href="#" class="btn danger sm">예약 취소</a></div></div></div>')
add("CW-06c", "C-06 내 예약 상세 · 취소 확인 창 · 웹", web("my", cw06, overlay=modal))


def boxed(inner):
    return f'<div class="narrow" style="padding-top:24px"><div class="wbox" style="padding:32px;gap:20px">{inner}</div></div>'


add("CW-07", "C-07 로그인 · 웹", web("me", boxed(C.c07), login=False))
add("CW-08", "C-08 회원가입 · 웹", web("me", boxed('<h1 class="wtitle">회원가입</h1>' + C.c08 +
                                                  '<span class="hint">필수 항목에 모두 동의해야 가입할 수 있어요.</span><button class="btn primary block disabled" disabled>가입하기</button>'), login=False))
add("CW-09", "C-09 비밀번호 재설정 요청 · 웹", web("me", boxed('<h1 class="wtitle">비밀번호 재설정</h1>' + C.c09), login=False))
add("CW-10", "C-10 새 비밀번호 설정 · 웹", web("me", boxed('<h1 class="wtitle">새 비밀번호</h1>' + C.c10 + '<a href="#" class="btn primary block">비밀번호 바꾸기</a>'), login=False))

add("CW-11", "C-11 내 정보 · 웹", web("me", f'<div class="mid">{head("내 정보")}{C.c11}</div>'))
add("CW-11g", "C-11 내 정보 · 로그인 전 · 웹", web("me", f'<div class="mid">{head("내 정보")}{C.c11g}</div>', login=False))
add("CW-12", "C-12 공지 목록 · 웹", web("", f'<div class="mid">{head("공지사항")}{C.c12}</div>'))
add("CW-13", "C-13 공지 상세 · 웹", web("", f'<div class="mid"><a href="#" class="btn text sm" style="align-self:flex-start;padding:0">{ico("back", "ico-sm")}공지 목록</a>{C.c13}</div>'))
add("CW-14", "C-14 입점 신청·상태 · 웹", web("me", f'<div class="mid">{head("호스트 입점 신청", "입점이 승인되면 호스트 센터에서 프로그램을 열 수 있어요.")}{C.c14}'
                                                 '<div class="btnrow" style="justify-content:flex-end"><a href="#" class="btn primary">다시 신청하기</a></div></div>'))
add("CW-14s", "C-14 입점 신청·상태 · 심사 중 · 웹", web("me", f'<div class="mid">{head("호스트 입점 신청")}{C.c14s}</div>'))
add("CW-15", "C-15 약관 보기 · 웹", web("", f'<div class="mid">{C.c15}</div>'))
add("CW-16", "C-16 알림함 · 웹", web("", f'<div class="mid">{head("알림함")}{C.c16}</div>'))
add("CW-01d", "C-01 홈 · 다크 · 웹", home(dark=True))

add("CW-11h", "C-11 내 정보 · 호스트 · 웹", web("me", f'<div class="mid">{head("내 정보")}{C.c11h}</div>'))
add("CW-14a", "C-14 입점 신청·상태 · 승인 · 웹", web("me", f'<div class="mid">{head("호스트 입점 신청")}{C.c14a}'
                                                       '<div class="btnrow" style="justify-content:center"><a href="#" class="btn primary">호스트 센터로 가기</a></div></div>'))

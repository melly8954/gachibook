from lib import *

P = PROGRAMS
S = []  # (id, title, w, h, root)


def add(id_, title, h, root):
    S.append((id_, title, 390, h, root))


CATS = [("공예", "cat-pot"), ("요리", "cat-cook"), ("원예", "cat-plant"), ("미술", "cat-art"),
        ("음악", "cat-music"), ("운동", "cat-sport"), ("사진", "cat-photo"), ("책", "cat-book")]


def home(dark=False):
    cats = "".join(
        f'<a href="#" style="display:flex;flex-direction:column;align-items:center;gap:6px;color:var(--text)">'
        f'<span style="width:56px;height:56px;border-radius:18px;background:var(--cat{(i % 6) + 1});display:flex;align-items:center;justify-content:center">{ico(ic)}</span>'
        f'<span class="cap">{n}</span></a>' for i, (n, ic) in enumerate(CATS))
    banner = ('<a href="#" style="display:flex;flex-direction:column;justify-content:space-between;height:160px;border-radius:18px;padding:20px;'
              'background:var(--brand-fill);color:#1f1d24;position:relative;overflow:hidden" aria-label="배너: 겨울 공예 기획전">'
              '<span style="position:absolute;right:-24px;top:-24px;width:140px;height:140px;border-radius:50%;background:var(--accent)" aria-hidden="true"></span>'
              '<span style="position:absolute;right:56px;bottom:-36px;width:96px;height:96px;border-radius:50%;background:rgba(255,255,255,0.35)" aria-hidden="true"></span>'
              '<span class="micro" style="position:relative">기획전</span>'
              '<span style="position:relative;font-size:22px;line-height:30px;font-weight:700">손으로 만드는 겨울<br>공예 클래스 모음</span>'
              '<span class="micro" style="position:relative;align-self:flex-end;background:rgba(31,29,36,0.75);color:#ffffff;padding:2px 8px;border-radius:9999px">1 / 3</span></a>')
    extra = {"cat": "사진", "title": "필름 카메라 골목 출사", "host": "한컷", "area": "서울 중구", "when": "1월 11일 (월) 오전 10:00", "price": "28,000원", "seats": "잔여 5석", "level": "입문"}
    # 010 C-01: 추천은 세로 2열, 운영자가 정한 순서로 최대 6개
    recos = "".join(pcard(p) for p in (P[:5] + [extra])[:6])
    # 010 C-01: 곧 열리는 프로그램은 가까운 일정순 세로 목록 5개
    soon = "".join(prow(p) for p in [P[0], P[1], extra, P[3], P[2]])
    search = (f'<a href="#" class="input ph" style="color:var(--muted)">{ico("search", "ico-sm")}<span>어떤 체험을 찾고 있나요?</span></a>')
    body = (search + banner +
            f'<section class="section"><div style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:16px 8px">{cats}</div></section>'
            f'<section class="section"><div class="section-head"><h2 class="h-title">추천 프로그램</h2></div>'
            f'<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px">{recos}</div></section>'
            f'<section class="section"><div class="section-head"><h2 class="h-title">곧 열리는 프로그램</h2><a href="#" class="cap b">전체 보기</a></div>'
            f'<div class="list">{soon}</div></section>')
    header = '<header class="appbar"><h1 style="color:var(--brand)">가치북</h1>' + bell(3) + '</header>'
    return phone(2220, header, body, tab="home", dark=dark)


add("C-01", "C-01 홈", 2220, home())

# C-02
chips = ('<div class="chips scroll" style="margin-right:-16px">'
         f'<span class="chip on">공예 {ico("close", "ico-sm")}</span><span class="chip">날짜 {ico("down", "ico-sm")}</span>'
         f'<span class="chip on">서울 {ico("close", "ico-sm")}</span><span class="chip">난이도 {ico("down", "ico-sm")}</span>'
         f'<span class="chip">가격대 {ico("down", "ico-sm")}</span><span class="chip on">예약 가능만</span></div>')
summary = ('<div style="display:flex;justify-content:space-between;align-items:center">'
           '<span class="cap"><b>24건</b> <span class="muted">· 가까운 일정순</span></span>'
           f'<div style="display:flex;gap:4px;align-items:center"><a href="#" class="btn text xs">정렬 {ico("down", "ico-sm")}</a><a href="#" class="btn text xs">조건 초기화</a></div></div>')
c02 = (f'<div class="input focus">{ico("search", "ico-sm")}<span>도자기</span></div>' + chips + summary +
       f'<div style="display:flex;flex-direction:column;gap:16px">{pcard(P[0])}{pcard(dict(P[0], title="물레로 빚는 나만의 컵", host="손끝공방", area="서울 용산구", when="1월 10일 (일) 오후 4:00", price="52,000원"))}</div>')
add("C-02", "C-02 프로그램 목록·검색", 1010, phone(1010, appbar_tab("검색"), c02, tab="search"))

# C-02 최근 검색어 상태
recent = "".join(f'<div class="li" style="min-height:48px"><span>{w}</span><button class="iconbtn" aria-label="{w} 지우기">{ico("close", "ico-sm")}</button></div>'
                 for w in ["도자기", "커피 원데이", "성수 클래스", "리스"])
c02b = (f'<div class="input focus">{ico("search", "ico-sm")}<span class="muted">프로그램, 호스트 검색</span></div>'
        f'<section class="section"><div class="section-head"><h2 class="h-sub">최근 검색어</h2><a href="#" class="cap b">모두 지우기</a></div>'
        f'<div class="list">{recent}</div></section>')
add("C-02b", "C-02 검색창 · 최근 검색어", 844, phone(844, appbar_tab("검색"), c02b, tab="search"))

# C-03 상세
sched = "".join(
    f'<label class="li" style="gap:12px"><span class="radio{" on" if i == 0 else ""}"></span>'
    f'<span style="flex:1"><span class="num">{w}</span><br><span class="cap muted">{s}</span></span></label>'
    for i, (w, s) in enumerate([("1월 9일 (토) 오후 2:00", "잔여 3석 · 1월 9일 오전 11:00 마감"),
                                ("1월 16일 (토) 오후 2:00", "잔여 8석"),
                                ("1월 23일 (토) 오후 2:00", "마감")]))
c03 = (photo("공예", 260, 0) +
       '<div style="display:flex;flex-direction:column;gap:8px">'
       f'<div style="display:flex;gap:6px">{tag("공예")}{tag("입문")}{tag("단회형")}</div>'
       '<h2 class="h-display">주말 도자기 원데이 클래스</h2>'
       '<a href="#" style="display:flex;align-items:center;gap:8px;color:var(--text)"><span style="width:28px;height:28px;border-radius:50%;background:var(--cat1)" aria-hidden="true"></span><span class="b">흙과손</span><span class="cap muted">호스트</span></a>'
       '<span class="price" style="font-size:20px;line-height:28px">45,000원 <span class="cap muted" style="font-weight:400">1인</span></span></div>'
       '<dl class="kv">'
       f'<dt>소요 시간</dt><dd>회차당 120분</dd><dt>장소</dt><dd>서울 마포구 와우산로 00, 2층</dd><dt>확정 방식</dt><dd>호스트 승인 (신청 후 48시간 안에 확정)</dd><dt>1회 최대</dt><dd>4명</dd></dl>'
       '<div class="divider"></div>'
       f'<section class="section"><h2 class="h-title">일정 선택</h2><div class="list">{sched}</div></section>'
       '<div class="divider"></div>'
       '<section class="section"><h2 class="h-title">소개</h2><p>물레 없이 손으로 빚는 핀칭 기법으로 접시와 컵을 만들어요. 처음 흙을 만지는 분도 따라 할 수 있도록 단계별로 안내해 드려요.</p></section>'
       '<section class="section"><h2 class="h-sub">포함 사항</h2><p class="muted">흙, 유약, 소성(작품은 3주 뒤 택배 발송)</p></section>'
       '<section class="section"><h2 class="h-sub">준비물</h2><p class="muted">앞치마, 짧은 손톱</p></section>'
       '<section class="section"><h2 class="h-title">장소</h2>'
       f'<div class="map" role="img" aria-label="지도 자리"><span style="position:absolute;left:50%;top:50%;transform:translate(-50%,-100%);color:var(--brand)">{ico("pin")}</span></div>'
       '<span class="cap muted">서울 마포구 와우산로 00, 2층 · 상세 주소는 예약 확정 후에도 같아요</span></section>')
c03_bottom = ('<div style="display:flex;justify-content:space-between;align-items:center"><span class="cap muted">1월 9일 (토) 오후 2:00 · 잔여 3석</span><span class="price">45,000원</span></div>'
              '<a href="#" class="btn primary block">예약 신청</a>')
add("C-03", "C-03 프로그램 상세", 1840,
    phone(1840, appbar_sub("", f'<button class="iconbtn" aria-label="공유">{ico("share")}</button>'), c03, bottom=c03_bottom))

# C-04 예약 신청
c04 = ('<div style="display:flex;gap:12px;align-items:center">'
       f'<div style="width:64px;height:64px;border-radius:12px;background:var(--cat1);display:flex;align-items:center;justify-content:center" role="img" aria-label="대표 사진 자리">{ico("cat-pot", "ph-ico")}</div>'
       '<div><span class="cap muted">흙과손</span><h2 class="h-sub">주말 도자기 원데이 클래스</h2></div></div>'
       '<section class="section"><h2 class="h-sub">일정</h2><div class="card" style="padding:16px;box-shadow:none;display:flex;justify-content:space-between;align-items:center">'
       '<span class="num">1월 9일 (토) 오후 2:00</span><a href="#" class="cap b">바꾸기</a></div></section>'
       '<section class="section"><div class="section-head"><h2 class="h-sub">인원</h2><span class="cap muted">1회 최대 4명 · 잔여 3석</span></div>'
       '<div class="stepper"><span class="sbtn" aria-label="한 명 빼기">−</span><span class="h-title num">2명</span><span class="sbtn" aria-label="한 명 더하기">+</span></div></section>'
       '<section class="section"><h2 class="h-sub">예상 금액</h2>'
       '<div style="display:flex;justify-content:space-between;align-items:baseline"><span class="muted num">45,000원 × 2명</span><span class="price" style="font-size:20px;line-height:28px">90,000원</span></div>'
       f'<div class="notice info">{ico("info", "ico-sm")}<span class="t">대금은 현장에서 호스트에게 직접 내요. 가치북에서는 결제하지 않아요.</span></div></section>'
       '<section class="section"><h2 class="h-sub">예약 확정</h2><p class="muted">이 프로그램은 호스트가 확인한 뒤 확정돼요. 신청 후 48시간 안에 확정되지 않으면 자동으로 거절돼요.</p></section>'
       '<section class="section"><h2 class="h-sub">예약자</h2><dl class="kv"><dt>이름</dt><dd>김가치</dd><dt>연락처</dt><dd class="num">010-1234-5678</dd></dl>'
       '<span class="hint">호스트에게는 이름과 연락처만 보여요.</span></section>')
add("C-04", "C-04 예약 신청", 1020,
    phone(1020, appbar_sub("예약 신청"), c04, bottom='<a href="#" class="btn primary block">2명 예약 신청</a>'))

c04r = ('<div class="empty" style="padding-top:56px">'
        f'<span style="width:72px;height:72px;border-radius:50%;background:var(--conf-bg);color:var(--conf);display:flex;align-items:center;justify-content:center">{ico("check")}</span>'
        '<h2 class="h-display">예약을 신청했어요</h2><p class="muted">호스트가 확인하면 알려 드릴게요.<br>1월 11일 (월) 오후 3:20까지 확정되지 않으면 자동으로 거절돼요.</p></div>'
        '<div class="card" style="padding:16px;box-shadow:none;display:flex;flex-direction:column;gap:10px">'
        f'<div style="display:flex;justify-content:space-between">{st("신청됨")}<span class="cap muted num">예약 번호 B-260109-0042</span></div>'
        '<h3 class="h-sub">주말 도자기 원데이 클래스</h3><dl class="kv"><dt>일정</dt><dd class="num">1월 9일 (토) 오후 2:00</dd><dt>인원</dt><dd>2명</dd><dt>예상 금액</dt><dd class="price">90,000원</dd></dl></div>')
add("C-04r", "C-04 예약 신청 결과", 844,
    phone(844, appbar_sub("예약 신청"), c04r, bottom='<a href="#" class="btn primary block">내 예약 보기</a><a href="#" class="btn text block">다른 프로그램 둘러보기</a>'))

TOAST = ('<div style="position:absolute;left:16px;right:16px;bottom:76px;display:flex;align-items:center;gap:12px;padding:12px 16px;background:var(--card);border:1px solid var(--divider);border-radius:12px;box-shadow:var(--shadow-float)" role="status">'
         f'<span style="color:var(--info)">{ico("bell", "ico-sm")}</span><span style="flex:1">핸드드립 커피 입문 예약이 확정됐어요.</span></div>')

# C-05 내 예약 목록
def bk(p, status, when, num, people):
    return (f'<a href="#" class="card" style="padding:16px;display:flex;flex-direction:column;gap:8px;color:var(--text);box-shadow:none">'
            f'<div style="display:flex;justify-content:space-between;align-items:center">{st(status)}<span class="cap muted num">{num}</span></div>'
            f'<h3 class="h-sub">{p["title"]}</h3><span class="cap muted num">{when} · {people}</span></a>')


c05 = ('<div class="tabs" style="margin:-16px -16px 0"><span class="on">예정</span><span>지난</span><span>취소·거절</span></div>' +
       bk(P[0], "신청됨", "1월 9일 (토) 오후 2:00", "B-260109-0042", "2명") +
       bk(P[1], "확정됨", "1월 10일 (일) 오전 11:00", "B-260110-0007", "1명") +
       bk(P[3], "확정됨", "1월 13일 (수) 오후 7:00 외 3회", "B-260113-0015", "1명"))
add("C-05", "C-05 내 예약 목록", 844, phone(844, appbar_tab("내 예약"), c05, tab="my", overlay=TOAST))

c05e = ('<div class="tabs" style="margin:-16px -16px 0"><span>예정</span><span>지난</span><span class="on">취소·거절</span></div>'
        f'<div class="empty" style="padding-top:96px">{ico("calendar", "eico")}<h2 class="h-sub">취소되거나 거절된 예약이 없어요</h2>'
        '<p class="cap muted">예정된 예약은 예정 탭에서 볼 수 있어요.</p><a href="#" class="btn secondary">프로그램 둘러보기</a></div>')
add("C-05e", "C-05 내 예약 목록 · 빈 목록", 844, phone(844, appbar_tab("내 예약"), c05e, tab="my"))

# C-06 내 예약 상세
c06 = (f'<div style="display:flex;justify-content:space-between;align-items:center">{st("확정됨")}<span class="cap muted num">예약 번호 B-260110-0007</span></div>'
       '<h2 class="h-display">핸드드립 커피 입문</h2>'
       '<dl class="kv"><dt>일정</dt><dd class="num">1월 10일 (일) 오전 11:00</dd><dt>인원</dt><dd>1명</dd><dt>예상 금액</dt><dd class="price">32,000원</dd><dt>대금</dt><dd>현장에서 호스트에게 직접</dd></dl>'
       '<section class="section"><h2 class="h-sub">호스트 안내</h2>'
       '<div class="notice"><span class="t">1월 8일 · 주차가 어려워요. 성수역 3번 출구에서 걸어서 5분이에요. 10분 일찍 와 주세요.</span></div></section>'
       '<section class="section"><h2 class="h-sub">호스트</h2><dl class="kv"><dt>활동명</dt><dd>브루잉랩</dd><dt>연락처</dt><dd class="num">010-9876-5432</dd></dl>'
       '<span class="hint">확정된 예약에만 호스트 연락처가 보여요.</span></section>'
       '<section class="section"><h2 class="h-sub">장소</h2>'
       f'<div class="map" role="img" aria-label="지도 자리"><span style="position:absolute;left:50%;top:50%;transform:translate(-50%,-100%);color:var(--brand)">{ico("pin")}</span></div>'
       '<span class="cap muted">서울 성동구 성수이로 00, 1층</span></section>'
       '<section class="section"><h2 class="h-sub">진행 내역</h2><div class="timeline">'
       '<div class="ev"><span class="dot" style="margin-top:7px"></span><div><span class="b">확정됨</span><br><span class="cap muted num">12월 21일 (월) 오전 10:12 · 호스트</span></div></div>'
       '<div class="ev"><span class="dot" style="margin-top:7px;background:var(--border)"></span><div><span>신청됨 · 2명</span><br><span class="cap muted num">12월 20일 (일) 오후 9:40 · 나</span></div></div>'
       '<div class="ev"><span class="dot" style="margin-top:7px;background:var(--border)"></span><div><span>인원 변경 2명 → 1명</span><br><span class="cap muted num">12월 21일 (월) 오후 1:05 · 나</span></div></div>'
       '</div></section>'
       '<span class="hint">확정된 예약은 첫 회차 시작 24시간 전(1월 9일 (토) 오전 11:00)까지 취소할 수 있어요.</span>')
c06_top = (f'<div style="display:flex;justify-content:space-between;align-items:center">{st("확정됨")}<span class="cap muted num">예약 번호 B-260110-0007</span></div>'
           '<h2 class="h-display">핸드드립 커피 입문</h2>'
           '<dl class="kv"><dt>일정</dt><dd class="num">1월 10일 (일) 오전 11:00</dd><dt>인원</dt><dd>1명</dd><dt>예상 금액</dt><dd class="price">32,000원</dd></dl>')
add("C-06", "C-06 내 예약 상세", 1440,
    phone(1440, appbar_sub("예약 상세"), c06,
          bottom='<div class="btnrow" style="flex-wrap:nowrap"><a href="#" class="btn secondary" style="flex:1">인원 줄이기</a><a href="#" class="btn secondary" style="flex:1;color:var(--danger)">예약 취소</a></div>'))

modal = ('<div class="modal-wrap"><div class="modal" role="dialog" aria-label="예약을 취소할까요?">'
         '<h2 class="h-title">예약을 취소할까요?</h2><p class="muted">취소하면 되돌릴 수 없어요. 같은 일정을 다시 예약하려면 새로 신청해야 해요.</p>'
         '<div style="display:flex;flex-direction:column;gap:8px;margin-top:8px"><a href="#" class="btn danger block">예약 취소</a><a href="#" class="btn secondary block">닫기</a></div></div></div>')
add("C-06c", "C-06 내 예약 상세 · 취소 확인 창", 844,
    phone(844, appbar_sub("예약 상세"), c06_top, overlay=modal))

# C-07 로그인
c07 = ('<div style="padding:24px 0 8px"><h2 class="h-display" style="color:var(--brand)">가치북</h2><p class="muted">같이 찾고, 가치 있게 예약해요</p></div>' +
       field("이메일", "gachi@example.com") +
       field("비밀번호", "••••••••", state="error", err="이메일 또는 비밀번호가 맞지 않아요. 다시 입력해 주세요.") +
       '<a href="#" class="btn primary block">로그인</a>'
       '<div style="display:flex;justify-content:center;gap:8px;align-items:center"><a href="#" class="btn text sm">비밀번호 재설정</a><span class="muted" aria-hidden="true">|</span><a href="#" class="btn text sm">회원가입</a></div>')
add("C-07", "C-07 로그인", 844, phone(844, appbar_sub("로그인"), c07))

# C-08 회원가입
c08 = ('<div class="field"><span class="label">이메일</span><div style="display:flex;gap:8px"><div class="input">gachi@example.com</div><a href="#" class="btn secondary" style="flex:none">코드 다시 받기</a></div>'
       '<span class="hint">인증 코드를 보냈어요. 메일함을 확인해 주세요.</span></div>' +
       field("인증 코드", "4 8 2 1 0 7", state="focus", hint="남은 시간 08:42") +
       field("비밀번호", "••••••••••", hint="영문, 숫자, 특수문자를 모두 포함해 8자 이상") +
       field("비밀번호 확인", "••••••••••") +
       field("이름", "김가치") +
       field("연락처", "010-1234-5678") +
       '<section class="section" style="gap:0">'
       f'<label class="check"><span class="box on">{ico("check", "ico-sm")}</span><span>만 14세 이상이에요 <span class="muted">(필수)</span></span></label>'
       f'<label class="check"><span class="box on">{ico("check", "ico-sm")}</span><span style="flex:1">이용약관 동의 <span class="muted">(필수)</span></span><a href="#" class="cap b">보기</a></label>'
       f'<label class="check"><span class="box">{""}</span><span style="flex:1">개인정보 수집·이용 동의 <span class="muted">(필수)</span></span><a href="#" class="cap b">보기</a></label>'
       '</section>')
add("C-08", "C-08 회원가입", 1180,
    phone(1180, appbar_sub("회원가입"), c08, bottom='<span class="hint">필수 항목에 모두 동의해야 가입할 수 있어요.</span><button class="btn primary block disabled" disabled>가입하기</button>'))

# C-09
c09 = ('<p class="muted">가입한 이메일로 비밀번호를 다시 정하는 링크를 보내 드려요.</p>' + field("이메일", "gachi@example.com", state="focus") +
       '<a href="#" class="btn primary block">재설정 링크 받기</a>'
       f'<div class="notice info">{ico("info", "ico-sm")}<span class="t">가입한 이메일이면 링크가 담긴 메일이 가요. 메일이 오지 않으면 스팸함도 확인해 주세요.</span></div>')
add("C-09", "C-09 비밀번호 재설정 요청", 844, phone(844, appbar_sub("비밀번호 재설정"), c09))

# C-10
c10 = ('<p class="muted">새 비밀번호를 정해 주세요. 바꾸면 모든 기기에서 로그아웃돼요.</p>' +
       field("새 비밀번호", "••••••••••", hint="영문, 숫자, 특수문자를 모두 포함해 8자 이상") +
       field("새 비밀번호 확인", "••••••••", state="error", err="비밀번호가 서로 달라요. 다시 입력해 주세요."))
add("C-10", "C-10 새 비밀번호 설정", 844, phone(844, appbar_sub("새 비밀번호"), c10, bottom='<a href="#" class="btn primary block">비밀번호 바꾸기</a>'))

# C-11 내 정보
def row(label, right="", sub=""):
    s = f'<br><span class="cap muted">{sub}</span>' if sub else ""
    return f'<a href="#" class="li" style="color:var(--text)"><span>{label}{s}</span><span style="display:flex;align-items:center;gap:4px" class="muted">{right}{ico("chev", "ico-sm")}</span></a>'


def trow(label, on, sub=""):
    s = f'<br><span class="cap muted">{sub}</span>' if sub else ""
    return f'<div class="li"><span>{label}{s}</span><span class="toggle{" on" if on else ""}" role="switch" aria-checked="{"true" if on else "false"}" aria-label="{label}"></span></div>'


c11 = ('<div style="display:flex;align-items:center;gap:12px"><span style="width:56px;height:56px;border-radius:50%;background:var(--cat4);display:flex;align-items:center;justify-content:center">' + ico("user") + '</span>'
       '<div><h2 class="h-title">김가치</h2><span class="cap muted">gachi@example.com</span></div></div>'
       '<section class="section" style="gap:0"><h2 class="h-sub" style="padding-bottom:4px">계정</h2>' + row("이름·연락처 바꾸기") + row("비밀번호 바꾸기") + '</section>'
       '<section class="section" style="gap:0"><h2 class="h-sub" style="padding-bottom:4px">알림</h2>' +
       trow("회차 전날 안내 푸시", True, "꺼도 알림함에는 쌓여요") +
       '<div class="li"><span>브라우저 알림<br><span class="cap muted">웹에서만 보여요</span></span><a href="#" class="btn secondary xs">브라우저 알림 켜기</a></div></section>'
       '<section class="section"><h2 class="h-sub">화면 모드</h2><div class="seg" role="radiogroup" aria-label="화면 모드"><span>라이트</span><span>다크</span><span class="on">시스템</span></div></section>'
       '<section class="section" style="gap:0"><h2 class="h-sub" style="padding-bottom:4px">호스트</h2>' + row("호스트 입점 신청", "", "웹에서 신청할 수 있어요") + '</section>'
       '<section class="section" style="gap:0"><h2 class="h-sub" style="padding-bottom:4px">안내</h2>' + row("공지사항") + row("이용약관") + row("개인정보처리방침") + '</section>'
       '<div class="btnrow" style="justify-content:space-between"><a href="#" class="btn text sm" style="color:var(--muted)">로그아웃</a><a href="#" class="btn text sm" style="color:var(--muted)">회원 탈퇴</a></div>')
add("C-11", "C-11 내 정보", 1360, phone(1360, appbar_tab("내 정보"), c11, tab="me"))

c11g = ('<div class="empty" style="padding:24px 0 8px;align-items:flex-start;text-align:left"><h2 class="h-title">로그인하고 예약을 관리해 보세요</h2>'
        '<p class="muted">로그인하면 예약, 알림, 내 정보를 볼 수 있어요.</p><div class="btnrow" style="width:100%;flex-wrap:nowrap"><a href="#" class="btn primary" style="flex:1">로그인</a><a href="#" class="btn secondary" style="flex:1">회원가입</a></div></div>'
        '<section class="section"><h2 class="h-sub">화면 모드</h2><div class="seg" role="radiogroup" aria-label="화면 모드"><span class="on">라이트</span><span>다크</span><span>시스템</span></div><span class="hint">이 기기에만 적용돼요.</span></section>'
        '<section class="section" style="gap:0"><h2 class="h-sub" style="padding-bottom:4px">안내</h2>' + row("공지사항") + row("이용약관") + row("개인정보처리방침") + '</section>')
add("C-11g", "C-11 내 정보 · 로그인 전", 844, phone(844, appbar_tab("내 정보", n=None), c11g, tab="me"))

# C-12 공지 목록
def nrow(t, d, pin=False):
    p = '<span class="st req" style="margin-right:6px">고정</span>' if pin else ""
    return f'<a href="#" class="li" style="color:var(--text);flex-direction:column;align-items:flex-start;gap:4px"><span>{p}{t}</span><span class="cap muted num">{d}</span></a>'


c12 = ('<div class="list">' + nrow("설 연휴 고객센터 운영 안내", "12월 18일", True) + nrow("개인정보처리방침 개정 안내 (1월 15일 시행)", "12월 15일", True) +
       nrow("겨울 공예 기획전이 열렸어요", "12월 10일") + nrow("예약 취소 기준을 다시 안내해 드려요", "11월 28일") + nrow("앱 알림 설정이 새로워졌어요", "11월 12일") +
       nrow("가치북 1차 오픈 안내", "11월 1일") + '</div>')
add("C-12", "C-12 공지 목록", 844, phone(844, appbar_sub("공지사항"), c12))

c13 = ('<div style="display:flex;flex-direction:column;gap:6px"><h2 class="h-title">개인정보처리방침 개정 안내 (1월 15일 시행)</h2><span class="cap muted num">2026년 12월 15일</span></div>'
       '<div style="height:1px;background:var(--divider)"></div>'
       '<p>가치북 개인정보처리방침이 2027년 1월 15일부터 바뀌어요. 주요 변경 내용은 다음과 같아요.</p>'
       '<p>1. 개인정보 보관 기간을 항목별로 나눠 안내해요.<br>2. 알림 발송에 쓰는 기기 정보 항목을 더했어요.</p>'
       '<p>바뀐 내용은 시행일 전까지 약관 보기에서 미리 볼 수 있어요.</p><a href="#" class="btn secondary">개인정보처리방침 보기</a>')
add("C-13", "C-13 공지 상세", 844, phone(844, appbar_sub("공지사항"), c13))

# C-14 입점 신청 (웹 전용)
c14 = (f'<div class="notice warn">{ico("alert", "ico-sm")}<span class="t"><b>지난 신청이 반려됐어요.</b><br>사유: 소개에 진행할 프로그램 내용을 적어 주세요. 고쳐서 다시 신청할 수 있어요.</span></div>'
       '<section class="section"><h2 class="h-sub">구분</h2><div class="seg"><span class="on">개인</span><span>사업자</span></div></section>' +
       field("활동명", "흙과손", hint="손님에게 보이는 이름이에요") +
       '<div class="field"><span class="label">소개</span><div class="input area">마포에서 5년째 도자기 공방을 운영하고 있어요. 처음 흙을 만지는 분을 위한 원데이 클래스를 열려고 해요.</div><span class="hint">58 / 1,000자</span></div>' +
       field("연락처", "010-2222-3333", hint="예약이 확정된 손님에게 보여요"))
add("C-14", "C-14 입점 신청·상태 (웹 전용)", 980, phone(980, appbar_sub("호스트 입점 신청"), c14, bottom='<a href="#" class="btn primary block">다시 신청하기</a>'))

c14s = ('<div class="empty" style="padding-top:48px">'
        f'<span style="width:72px;height:72px;border-radius:50%;background:var(--req-bg);color:var(--req);display:flex;align-items:center;justify-content:center">{ico("clock")}</span>'
        '<h2 class="h-display">심사 중이에요</h2><p class="muted">12월 20일 (일)에 신청했어요. 결과는 알림으로 알려 드릴게요.</p></div>'
        '<div class="card" style="padding:16px;box-shadow:none"><dl class="kv"><dt>구분</dt><dd>개인</dd><dt>활동명</dt><dd>흙과손</dd><dt>연락처</dt><dd class="num">010-2222-3333</dd></dl></div>')
add("C-14s", "C-14 입점 신청·상태 · 심사 중", 844, phone(844, appbar_sub("호스트 입점 신청"), c14s))

# C-15 약관 보기
c15 = ('<div class="chips scroll" style="margin-right:-16px"><span class="chip on">이용약관</span><span class="chip">개인정보 수집·이용 동의</span><span class="chip">개인정보처리방침</span></div>'
       '<div class="seg"><span class="on">현재 버전</span><span>시행 예정</span></div><span class="hint">2026년 11월 1일부터 시행 중이에요. 바뀐 약관은 2027년 1월 15일에 시행돼요.</span>'
       '<h2 class="h-title">가치북 이용약관</h2>'
       '<section class="section"><h3 class="h-sub">제1조 (목적)</h3><p class="muted">이 약관은 가치북이 제공하는 프로그램 탐색·예약 서비스의 이용 조건과 절차를 정합니다.</p></section>'
       '<section class="section"><h3 class="h-sub">제2조 (정의)</h3><p class="muted">"호스트"란 가치북의 입점 심사를 거쳐 프로그램을 운영하는 회원을 말합니다. "손님"이란 프로그램을 예약하는 회원을 말합니다.</p></section>'
       '<section class="section"><h3 class="h-sub">제3조 (대금)</h3><p class="muted">프로그램 대금은 현장에서 호스트에게 직접 지급하며, 가치북은 결제를 대행하지 않습니다.</p></section>'
       '<span class="hint">약관 본문은 자리 표시용 예시예요.</span>')
add("C-15", "C-15 약관 보기", 1000, phone(1000, appbar_sub("약관"), c15))

# C-16 알림함
def noti(t, d, unread=False):
    dot = '<span class="dot" style="margin-top:8px"></span>' if unread else '<span style="width:8px;flex:none"></span>'
    return f'<a href="#" class="li" style="color:var(--text);align-items:flex-start;justify-content:flex-start;gap:10px">{dot}<span style="flex:1">{t}<br><span class="cap muted num">{d}</span></span></a>'


c16 = ('<div style="display:flex;justify-content:space-between;align-items:center"><span class="cap muted">안 읽은 알림 3개</span><a href="#" class="btn text xs">모두 읽음</a></div><div class="list">' +
       noti("<b>핸드드립 커피 입문</b> 예약이 확정됐어요.", "오늘 오전 10:12", True) +
       noti("<b>브루잉랩</b>에서 안내 글을 보냈어요: 주차가 어려워요…", "1월 8일 오후 6:30", True) +
       noti("내일 <b>4주 완성 수채화 기초반</b> 1회차가 있어요.", "1월 12일 오후 7:00", True) +
       noti("<b>겨울 리스 만들기</b> 예약이 기한 내 미승인으로 거절됐어요.", "12월 18일") +
       noti("호스트 입점 신청이 반려됐어요. 사유를 확인해 주세요.", "12월 15일") +
       '</div><span class="hint" style="text-align:center">90일이 지난 알림은 사라져요.</span>')
add("C-16", "C-16 알림함", 844, phone(844, appbar_sub("알림함"), c16))

add("C-01d", "C-01 홈 · 다크", 2220, home(dark=True))

# 004 C-11: 웹에서 호스트에게 호스트 센터로 가는 수단 제공
HOST_ROW = ('<section class="section" style="gap:0"><h2 class="h-sub" style="padding-bottom:4px">호스트</h2>'
            '<a href="#" class="li" style="color:var(--text)"><span>호스트 센터로 가기<br><span class="cap muted">흙과손 · 넓은 화면(PC)에서 이용할 수 있어요</span></span>'
            f'<span class="muted">{ico("chev", "ico-sm")}</span></a></section>')
c11h = (c11.replace("김가치", "한도예").replace("gachi@example.com", "hando@example.com")
        .replace('<section class="section" style="gap:0"><h2 class="h-sub" style="padding-bottom:4px">호스트</h2>' + row("호스트 입점 신청", "", "웹에서 신청할 수 있어요") + '</section>', HOST_ROW))
assert HOST_ROW in c11h
add("C-11h", "C-11 내 정보 · 호스트", 1360, phone(1360, appbar_tab("내 정보"), c11h, tab="me"))

# 005 C-14: 승인이면 호스트 센터로 가는 수단
c14a = ('<div class="empty" style="padding-top:48px">'
        f'<span style="width:72px;height:72px;border-radius:50%;background:var(--conf-bg);color:var(--conf);display:flex;align-items:center;justify-content:center">{ico("check")}</span>'
        '<h2 class="h-display">입점이 승인됐어요</h2><p class="muted">12월 16일 (수)에 승인됐어요. 이제 호스트 센터에서 프로그램을 열 수 있어요.</p></div>'
        '<div class="card" style="padding:16px;box-shadow:none"><dl class="kv"><dt>구분</dt><dd>개인</dd><dt>활동명</dt><dd>흙과손</dd><dt>연락처</dt><dd class="num">010-2222-3333</dd></dl></div>'
        '<span class="hint">활동명과 프로필은 호스트 센터의 호스트 프로필에서 바꿀 수 있어요.</span>')
add("C-14a", "C-14 입점 신청·상태 · 승인", 844, phone(844, appbar_sub("호스트 입점 신청"), c14a, bottom='<a href="#" class="btn primary block">호스트 센터로 가기</a>'))

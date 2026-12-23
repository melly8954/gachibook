from lib import *

S = []
W = 1280


def add(id_, title, h, root):
    S.append((id_, title, W, h, root))


# H-01 로그인
h01 = ('<div class="gb" style="width:100%;min-height:800px;background:var(--soft);display:flex;align-items:center;justify-content:center;padding:48px 16px">'
       '<div class="panel" style="width:100%;max-width:420px;padding:32px;gap:20px">'
       '<div class="brand" style="display:flex;align-items:center;gap:8px;font-weight:700"><span style="width:28px;height:28px;border-radius:8px;background:var(--brand-fill)" aria-hidden="true"></span>가치북 호스트 센터</div>'
       '<div><h1 class="h-title">로그인</h1><p class="muted" style="margin-top:4px">가치북 회원 계정으로 로그인해요.</p></div>' +
       field("이메일", "host@example.com") + field("비밀번호", "••••••••••") +
       '<a href="#" class="btn primary block">로그인</a>'
       f'<div class="notice">{ico("info", "ico-sm")}<span class="t">아직 호스트가 아니라면 손님 웹의 <a href="#">호스트 입점 신청</a>에서 먼저 신청해 주세요.</span></div>'
       '</div></div>')
add("H-01", "H-01 로그인", 800, h01)

# H-02 첫 화면
h02 = ('<div class="grid2">'
       '<section class="panel" style="grid-column:1 / -1"><h2>요약</h2><div class="ph-box" style="height:160px">요약 영역 (1차는 자리만 두고 내용은 표시하지 않음)</div></section>'
       '<section class="panel"><div class="section-head"><h2>처리할 예약</h2><a href="#" class="cap b">예약으로</a></div>'
       '<div class="banner warn"><span class="t"><b>처리 대기 4건</b> · 1건은 오늘 오후 6:00에 기한이 끝나요</span><a href="#" class="btn secondary xs">보기</a></div></section>'
       '<section class="panel"><div class="section-head"><h2>최근 공지</h2><a href="#" class="cap b">전체 보기</a></div><div class="list">'
       '<div class="li" style="min-height:44px;padding:8px 0"><span><span class="st req" style="margin-right:6px">고정</span>호스트 정산 없이 현장 결제 안내</span><span class="cap muted num">12월 18일</span></div>'
       '<div class="li" style="min-height:44px;padding:8px 0;border-bottom:0"><span>설 연휴 운영 안내</span><span class="cap muted num">12월 15일</span></div></div></section></div>')
add("H-02", "H-02 첫 화면", 900, host_desk("H-02", "안녕하세요, 흙과손 님", h02, "호스트 센터"))

# H-03 프로그램 목록
def prog_title(t, cat):
    return (f'<div style="display:flex;align-items:center;gap:10px"><span style="width:44px;height:44px;border-radius:8px;background:var(--cat{CAT_NUM[cat]});display:inline-flex;align-items:center;justify-content:center;flex:none" role="img" aria-label="대표 사진 자리">{ico(ICONS_FOR_CAT[cat], "ico-sm")}</span>'
            f'<a href="#" class="b" style="color:var(--text)">{t}</a></div>')


def ps(t):
    m = {"공개": "conf", "작성 중": "closed", "비공개": "closed", "운영자 비공개": "req"}
    return f'<span class="st {m[t]}">{t}</span>'


acts = '<div class="btnrow" style="flex-wrap:nowrap"><a href="#" class="btn secondary xs">복제</a><a href="#" class="btn secondary xs">삭제</a></div>'
h03 = ('<div class="filters">' + filt("상태", "전체") + filt("유형", "전체") + search_f("검색", "프로그램 제목") + '</div>' +
       table(["프로그램", "상태", "유형", "확정 방식", "예정 일정", "1인당 가격", ""],
             [[prog_title("주말 도자기 원데이 클래스", "공예"), ps("공개"), "단회형", "호스트 승인", "3개", "45,000원", acts],
              [prog_title("물레로 빚는 나만의 컵", "공예"), ps("공개"), "단회형", "자동 확정", "2개", "52,000원", acts],
              [prog_title("4주 도자기 정규반", "공예"), ps("운영자 비공개"), "과정형", "호스트 승인", "0개", "180,000원", acts],
              [prog_title("가족 도자기 체험 (작성 중)", "공예"), ps("작성 중"), "단회형", "자동 확정", "-", "-", acts]],
             right=(4, 5), total="4건"))
add("H-03", "H-03 프로그램 목록", 900, host_desk("H-03", "프로그램", h03, "호스트 센터", '<a href="#" class="btn primary sm">프로그램 등록</a>'))

# H-04 프로그램 상세·등록·수정
def fg(label, ctrl, req=False, hint=""):
    h = f'<span class="hint">{hint}</span>' if hint else ""
    return f'<span class="label{" req" if req else ""}">{label}</span><div style="display:flex;flex-direction:column;gap:6px">{ctrl}{h}</div>'


def di(v, ph=False, extra=""):
    return f'<div class="dinput{" ph" if ph else ""}" {extra}><span>{v}</span></div>'


photos = "".join(
    f'<div style="width:96px;height:96px;border-radius:8px;background:var(--cat{n});display:flex;align-items:center;justify-content:center;position:relative" role="img" aria-label="사진 {i + 1}">'
    f'{ico("cat-pot", "ico")}{"<span class=\"st conf\" style=\"position:absolute;left:4px;top:4px\">대표</span>" if i == 0 else ""}</div>'
    for i, n in enumerate([1, 2, 3]))
photos += f'<div style="width:96px;height:96px;border-radius:8px;border:1px dashed var(--border);display:flex;flex-direction:column;align-items:center;justify-content:center;color:var(--muted)" class="cap">{ico("plus", "ico-sm")}3 / 10</div>'
h04 = (f'<div class="banner warn">{ico("alert", "ico-sm")}<span class="t" style="flex:1"><b>운영자가 비공개 처리한 프로그램이에요.</b> 사유: 사진에 다른 공방의 작품이 들어 있어요. 해제되면 다시 공개할 수 있어요.</span></div>'
       '<section class="panel"><h2>기본 정보</h2><div class="formgrid">' +
       fg("제목", di("4주 도자기 정규반"), True) +
       fg("카테고리", f'<div class="dinput" style="max-width:240px"><span>공예</span>{ico("down", "ico-sm")}</div>', True) +
       fg("유형", '<div class="seg" style="max-width:320px"><span>단회형</span><span class="on">과정형</span></div>', True, "일정이 생긴 뒤에는 바꿀 수 없어요") +
       fg("소개", '<div class="dinput area">매주 수요일 저녁, 4주 동안 컵·접시·화병을 차례로 만들어요.</div>', True) +
       fg("사진", f'<div style="display:flex;gap:8px;flex-wrap:wrap">{photos}</div>', True, "첫 번째 사진이 대표 사진이에요. 끌어서 순서를 바꿔요") +
       fg("장소", di("서울 마포구 와우산로 00, 2층"), True) +
       '</div></section>'
       '<section class="panel"><h2>가격과 예약</h2><div class="formgrid">' +
       fg("1인당 가격", '<div class="dinput" style="max-width:240px"><span class="num">180,000</span><span class="muted">원</span></div>', True, "0원이면 손님 화면에 무료로 보여요") +
       fg("1회 최대 인원", '<div class="dinput" style="max-width:240px"><span class="num">4</span><span class="muted">명</span></div>', True) +
       fg("예약 마감", '<div class="dinput" style="max-width:240px"><span>첫 회차 시작 <b class="num">3</b>시간 전</span></div>', True, "0~168시간. 바꾸면 모든 예정 일정에 바로 적용돼요") +
       fg("확정 방식", '<div class="seg" style="max-width:320px"><span>자동 확정</span><span class="on">호스트 승인</span></div>', True, "바꾸면 이후 들어오는 신청부터 적용돼요") +
       '</div></section>'
       '<section class="panel"><h2>상세</h2><div class="formgrid">' +
       fg("난이도", '<div class="seg" style="max-width:420px"><span>입문</span><span class="on">초급</span><span>중급</span><span>고급</span></div>', True) +
       fg("소요 시간", '<div class="dinput" style="max-width:240px"><span>회차당 <b class="num">150</b>분</span></div>', True) +
       fg("포함 사항", '<div class="dinput area" style="min-height:64px">흙, 유약, 소성 4회</div>') +
       fg("준비물", '<div class="dinput area" style="min-height:64px">앞치마</div>') +
       '</div></section>')
add("H-04", "H-04 프로그램 상세·등록·수정", 1560,
    host_desk("H-03", "4주 도자기 정규반", h04, "프로그램 › 상세",
              f'{ps("운영자 비공개")}<a href="#" class="btn secondary sm">일정 관리</a><a href="#" class="btn secondary sm">저장</a><button class="btn primary sm disabled" disabled>공개하기</button>'))

# H-05 일정 목록
sa = lambda *b: '<div class="btnrow" style="flex-wrap:nowrap">' + "".join(f'<a href="#" class="btn secondary xs">{x}</a>' for x in b) + '</div>'
h05 = ('<div class="filters">' + filt("프로그램", "주말 도자기 원데이 클래스", wide=True) + filt("기간", "예정 일정") + '</div>' +
       table(["첫 회차 일시", "정원", "자리 차지", "잔여", "예약 마감", "상태", ""],
             [['<span class="num">2027-01-09 (토) 14:00</span>', "8", "5", "3", "1월 9일 11:00", st("확정됨").replace("확정됨", "모집 중").replace("conf", "conf"), sa("정원 변경", "손님 안내", "일정 취소")],
              ['<span class="num">2027-01-16 (토) 14:00</span>', "8", "0", "8", "1월 16일 11:00", '<span class="st conf">모집 중</span>', sa("수정", "정원 변경", "삭제")],
              ['<span class="num">2027-01-23 (토) 14:00</span>', "6", "6", "0", "1월 23일 11:00", '<span class="st closed">마감</span>', sa("정원 변경", "손님 안내", "일정 취소")],
              ['<span class="num">2026-12-19 (토) 14:00</span>', "8", "7", "-", "-", '<span class="st done">지난 일정</span>', ""]],
             right=(1, 2, 3), total="4건") +
       '<p class="hint">예약을 한 번도 받지 않은 일정만 삭제할 수 있어요. 예약 기록이 있으면 취소만 할 수 있어요.</p>')
add("H-05", "H-05 일정 목록", 900, host_desk("H-03", "일정", h05, "프로그램 › 주말 도자기 원데이 클래스",
                                              '<a href="#" class="btn secondary sm">기존 일정 복사</a><a href="#" class="btn primary sm">일정 등록</a>'))

# H-05 손님 안내 창
modal_h = ('<div class="modal-wrap" style="position:absolute"><div class="modal" style="max-width:520px" role="dialog" aria-label="손님에게 안내 보내기">'
           '<h2 class="h-title" style="font-size:16px;line-height:24px">손님에게 안내 보내기</h2>'
           '<p class="muted">1월 9일 (토) 오후 2:00 일정에 예약한 손님 3명(신청됨·확정됨)에게 알림으로 보내요.</p>'
           '<div class="dinput area" style="min-height:120px">주차가 어려워요. 합정역 7번 출구에서 걸어서 8분이에요.</div><span class="hint" style="text-align:right">36 / 500자</span>'
           '<div class="btnrow" style="justify-content:flex-end"><a href="#" class="btn secondary sm">닫기</a><a href="#" class="btn primary sm">안내 보내기</a></div></div></div>')
add("H-05m", "H-05 일정 목록 · 손님 안내 창", 900,
    f'<div class="gb" style="position:relative;width:100%">{host_desk("H-03", "일정", h05, "프로그램 › 주말 도자기 원데이 클래스")}{modal_h}</div>')

# H-06 일정 등록·수정
def sess(n, d, t):
    return (f'<div style="display:flex;gap:8px;align-items:center"><span class="b" style="width:56px">{n}회차</span>'
            f'<div class="dinput" style="width:200px"><span class="num">{d}</span>{ico("calendar", "ico-sm")}</div>'
            f'<div class="dinput" style="width:140px"><span class="num">{t}</span>{ico("clock", "ico-sm")}</div>'
            f'<button class="iconbtn" style="margin:0" aria-label="{n}회차 지우기">{ico("close", "ico-sm")}</button></div>')


h06 = ('<section class="panel"><h2>회차</h2><p class="muted">과정형 프로그램이라 회차를 2개 이상 넣어요. 첫 회차는 지금부터 1년 안이어야 해요.</p>' +
       sess(1, "2027-01-13 (수)", "19:00") + sess(2, "2027-01-20 (수)", "19:00") + sess(3, "2027-01-27 (수)", "19:00") + sess(4, "2027-02-03 (수)", "19:00") +
       f'<a href="#" class="btn secondary sm" style="align-self:flex-start">{ico("plus", "ico-sm")}회차 추가</a></section>'
       '<section class="panel"><h2>정원</h2><div class="formgrid">' +
       fg("정원", '<div class="dinput" style="max-width:200px"><span class="num">10</span><span class="muted">명</span></div>', True, "1명 이상. 예약이 들어온 뒤에는 자리를 차지한 인원 이상으로만 줄일 수 있어요") +
       '</div></section>')
add("H-06", "H-06 일정 등록·수정", 900, host_desk("H-03", "일정 등록", h06, "프로그램 › 4주 도자기 정규반 › 일정",
                                                   '<a href="#" class="btn secondary sm">취소</a><a href="#" class="btn primary sm">등록</a>'))

# H-07 예약 목록
cb = lambda on=False: f'<span class="box{" on" if on else ""}" role="checkbox" aria-checked="{"true" if on else "false"}" aria-label="선택">{ico("check", "ico-sm") if on else ""}</span>'
h07 = ('<div class="banner warn"><span class="t"><b>처리 대기 4건</b> · 신청 48시간 안에 확정하지 않으면 자동으로 거절돼요.</span></div>'
       '<div class="filters">' + filt("프로그램", "전체", wide=True) + filt("일정", "전체") + filt("상태", "신청됨") + filt("기간", "첫 회차 일시 · 다음 30일") +
       search_f("검색", "예약 번호, 이름, 연락처") + '</div>' +
       applied(["상태: 신청됨"], "4건 · 신청 시각 빠른순") +
       table([cb(), "예약 번호", "프로그램 / 일정", "예약자", "연락처", "인원", "신청 시각", "처리 기한", "상태"],
             [[cb(True), '<a href="#" class="num">B-260109-0042</a>', "주말 도자기 원데이 클래스<br><span class=\"cap muted num\">1월 9일 (토) 14:00</span>", "김가치", '<span class="num">010-1234-5678</span>', "2", '<span class="num">12-20 15:20</span>', '<span class="b" style="color:var(--warning)">오늘 18:00</span>', st("신청됨")],
              [cb(True), '<a href="#" class="num">B-260109-0043</a>', "주말 도자기 원데이 클래스<br><span class=\"cap muted num\">1월 9일 (토) 14:00</span>", "이함께", '<span class="num">010-2345-6789</span>', "1", '<span class="num">12-21 09:02</span>', '<span class="num">12-23 09:02</span>', st("신청됨")],
              [cb(), '<a href="#" class="num">B-260116-0003</a>', "주말 도자기 원데이 클래스<br><span class=\"cap muted num\">1월 16일 (토) 14:00</span>", "박예약", '<span class="num">010-3456-7890</span>', "3", '<span class="num">12-21 11:40</span>', '<span class="num">12-23 11:40</span>', st("신청됨")],
              [cb(), '<a href="#" class="num">B-260113-0021</a>', "4주 도자기 정규반<br><span class=\"cap muted num\">1월 13일 (수) 19:00 외 3회</span>", "최가치", '<span class="num">010-4567-8901</span>', "1", '<span class="num">12-21 20:15</span>', '<span class="num">12-23 20:15</span>', st("신청됨")]],
             right=(5,), total="4건"))
add("H-07", "H-07 예약 목록", 900, host_desk("H-07", "예약", h07, "호스트 센터", '<a href="#" class="btn primary sm">선택한 2건 확정</a>'))

# H-08 예약 상세
h08 = ('<div class="grid2">'
       '<section class="panel"><h2>예약</h2><dl class="dkv">'
       f'<dt>상태</dt><dd>{st("신청됨")} <span class="cap" style="color:var(--warning);font-weight:700">처리 기한 오늘 18:00</span></dd>'
       '<dt>프로그램</dt><dd>주말 도자기 원데이 클래스</dd><dt>일정</dt><dd class="num">2027-01-09 (토) 14:00</dd><dt>인원</dt><dd>2명</dd><dt>예상 금액</dt><dd class="num">90,000원 (현장 결제)</dd></dl></section>'
       '<section class="panel"><h2>예약자</h2><dl class="dkv"><dt>이름</dt><dd>김가치</dd><dt>연락처</dt><dd class="num">010-1234-5678</dd></dl>'
       '<p class="hint">예약자의 이름과 연락처만 볼 수 있어요.</p></section>'
       '<section class="panel" style="grid-column:1 / -1"><h2>진행 내역</h2><div class="timeline">'
       '<div class="ev"><span class="num muted" style="width:140px">12-20 15:20</span><span>신청됨 · 2명 · 손님</span></div>'
       '</div></section></div>'
       '<p class="hint">완료된 예약은 마지막 회차 시작 뒤 72시간 안에 노쇼로 바꿀 수 있어요.</p>')
add("H-08", "H-08 예약 상세", 900, host_desk("H-07", "예약 B-260109-0042", h08, "예약 › 상세",
                                              '<a href="#" class="btn secondary sm" style="color:var(--danger)">호스트 취소</a><a href="#" class="btn secondary sm">거절</a><a href="#" class="btn primary sm">확정</a>'))

modal_r = ('<div class="modal-wrap" style="position:absolute"><div class="modal" style="max-width:480px" role="dialog" aria-label="예약을 거절할까요?">'
           '<h2 class="h-title" style="font-size:16px;line-height:24px">예약을 거절할까요?</h2><p class="muted">거절하면 되돌릴 수 없어요. 사유는 손님에게 보여요.</p>'
           '<div class="field"><span class="label">거절 사유</span><div class="dinput area" style="min-height:88px">해당 일정은 단체 예약으로 진행하게 됐어요. 다른 일정으로 신청해 주세요.</div></div>'
           '<div class="btnrow" style="justify-content:flex-end"><a href="#" class="btn secondary sm">닫기</a><a href="#" class="btn danger sm">예약 거절</a></div></div></div>')
add("H-08m", "H-08 예약 상세 · 거절 사유 창", 900,
    f'<div class="gb" style="position:relative;width:100%">{host_desk("H-07", "예약 B-260109-0042", h08, "예약 › 상세")}{modal_r}</div>')

# H-09 호스트 프로필
h09 = ('<section class="panel"><h2>프로필</h2><div class="formgrid">' +
       fg("프로필 사진", '<span style="width:80px;height:80px;border-radius:50%;background:var(--cat1);display:flex;align-items:center;justify-content:center" role="img" aria-label="프로필 사진 자리">' + ico("user") + '</span>') +
       fg("활동명", '<div style="display:flex;gap:8px;align-items:center"><div class="dinput ro" style="width:240px"><span>흙과손</span></div><span class="st req">변경 심사 중: 흙과손공방</span></div>', True, "활동명은 운영자가 승인해야 바뀌어요. 승인 전에는 기존 활동명이 보여요") +
       fg("소개", '<div class="dinput area">마포에서 5년째 도자기 공방을 운영하고 있어요.</div>', True) +
       fg("연락처", di("010-2222-3333"), True, "예약이 확정된 손님에게 보여요") +
       fg("구분", '<div class="seg" style="max-width:240px"><span class="on">개인</span><span>사업자</span></div>') +
       '</div></section>'
       '<section class="panel"><h2>알림</h2><div class="list">'
       '<div class="li"><span>처리 기한 임박 알림 푸시<br><span class="cap muted">꺼도 알림함에는 쌓여요</span></span><span class="toggle on" role="switch" aria-checked="true" aria-label="처리 기한 임박 알림 푸시"></span></div>'
       '<div class="li" style="border-bottom:0"><span>브라우저 알림</span><a href="#" class="btn secondary xs">브라우저 알림 켜기</a></div></div></section>'
       '<section class="panel"><h2>호스트 그만두기</h2><p class="muted">공개 프로그램과 활성 예약을 받은 일정이 없을 때 그만둘 수 있어요. 지금은 공개 프로그램 2개가 있어요.</p>'
       '<button class="btn secondary sm disabled" style="align-self:flex-start" disabled>호스트 그만두기</button></section>')
add("H-09", "H-09 호스트 프로필", 1090, host_desk("H-09", "호스트 프로필", h09, "호스트 센터", '<a href="#" class="btn primary sm">저장</a>'))

# H-10 공지
h10 = ('<div class="tablebox">'
       '<div style="padding:16px 20px;border-bottom:1px solid var(--divider)"><div class="li" style="border:0;padding:0;min-height:0"><span><span class="st req" style="margin-right:6px">고정</span><b>호스트 정산 없이 현장 결제 안내</b> <span class="tag" style="margin-left:4px">호스트 대상</span></span><span style="display:flex;gap:8px;align-items:center" class="muted num">12월 18일 {}</span></div>'
       '<p style="margin-top:12px">가치북은 결제를 대행하지 않아요. 손님은 현장에서 호스트에게 직접 대금을 내요. 영수증이 필요한 손님에게는 호스트가 직접 발급해 주세요.</p></div>'.format(ico("down", "ico-sm")) +
       ''.join(f'<div style="padding:16px 20px;border-bottom:1px solid var(--divider)" class="li"><span>{t} {"<span class=\"tag\" style=\"margin-left:4px\">호스트 대상</span>" if h else ""}</span><span class="muted num" style="display:flex;gap:8px;align-items:center">{d} {ico("chev", "ico-sm")}</span></div>'
               for t, d, h in [("설 연휴 운영 안내", "12월 15일", False), ("예약 처리 기한 48시간 안내", "12월 2일", True), ("가치북 1차 오픈 안내", "11월 1일", False)]) +
       '</div>')
add("H-10", "H-10 공지", 900, host_desk("H-10", "공지", h10, "호스트 센터"))

# H-11 알림함
h11 = ('<div class="tablebox" style="padding:0 20px">' +
       ''.join(f'<a href="#" class="li" style="color:var(--text);justify-content:flex-start;gap:12px">{"<span class=dot></span>".replace("class=dot", "class=\"dot\"") if u else "<span style=\"width:8px\"></span>"}<span style="flex:1">{t}</span><span class="cap muted num">{d}</span></a>'
               for t, d, u in [("<b>김가치</b> 님이 주말 도자기 원데이 클래스(1월 9일)를 신청했어요.", "12-20 15:20", True),
                               ("처리 기한이 임박한 예약이 1건 있어요. 오늘 18:00까지 처리해 주세요.", "12-22 09:00", True),
                               ("<b>4주 도자기 정규반</b>을 운영자가 비공개 처리했어요. 사유를 확인해 주세요.", "12-19 14:10", False),
                               ("<b>이함께</b> 님이 예약을 취소했어요.", "12-18 21:03", False),
                               ("활동명 변경 요청을 받았어요. 심사 결과를 알려 드릴게요.", "12-17 10:00", False)]) +
       '</div><p class="hint">90일이 지난 알림은 사라져요.</p>')
add("H-11", "H-11 알림함", 900, host_desk("H-11", "알림함", h11, "호스트 센터", '<a href="#" class="btn secondary sm">모두 읽음</a>'))

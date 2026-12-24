from lib import *

S = []
W = 1280


def add(id_, title, h, root):
    S.append((id_, title, W, h, root))


def fg(label, ctrl, req=False, hint=""):
    h = f'<span class="hint">{hint}</span>' if hint else ""
    return f'<span class="label{" req" if req else ""}">{label}</span><div style="display:flex;flex-direction:column;gap:6px">{ctrl}{h}</div>'


def di(v, ph=False, w=None, ro=False):
    st_ = f' style="max-width:{w}px"' if w else ""
    return f'<div class="dinput{" ph" if ph else ""}{" ro" if ro else ""}"{st_}><span>{v}</span></div>'


def sel(v, w=240):
    return f'<div class="dinput" style="max-width:{w}px"><span>{v}</span>{ico("down", "ico-sm")}</div>'


def link(t):
    return f'<a href="#" class="b">{t}</a>'


def s2(t, cls):
    return f'<span class="st {cls}">{t}</span>'


ACCESS = '<p class="hint">이 화면은 개인정보 원본을 보여 주므로 열 때마다 접근 기록이 남습니다.</p>'

# A-01 로그인
a01 = ('<div class="gb" style="width:100%;min-height:800px;background:var(--soft);display:flex;align-items:center;justify-content:center;gap:24px;padding:48px 16px;flex-wrap:wrap">'
       '<div class="panel" style="width:100%;max-width:400px;padding:32px;gap:20px">'
       '<div style="display:flex;align-items:center;gap:8px;font-weight:700"><span style="width:28px;height:28px;border-radius:8px;background:var(--brand-fill)" aria-hidden="true"></span>가치북 관리자 콘솔</div>'
       '<h1 class="h-title">로그인</h1>' + field("이메일", "ops@gachibook.example") + field("비밀번호", "••••••••••") +
       '<a href="#" class="btn primary block">다음</a><p class="hint">로그인 유지는 제공하지 않습니다. 일정 시간 쓰지 않으면 자동으로 로그아웃됩니다.</p></div>'
       '<div class="panel" style="width:100%;max-width:400px;padding:32px;gap:20px">'
       '<span class="cap muted">2단계 인증</span><h1 class="h-title">인증 앱 코드 입력</h1><p class="muted">인증 앱에 표시된 6자리 코드를 입력하십시오.</p>' +
       field("인증 코드", '<span class="num" style="letter-spacing:8px;font-size:20px">482 1__</span>', state="focus") +
       '<a href="#" class="btn primary block">로그인</a><p class="hint">인증 앱을 잃어버렸다면 최고 관리자에게 OTP 등록 초기화를 요청하십시오.</p></div></div>')
add("A-01", "A-01 로그인", 800, a01)

# A-02 대시보드
a02 = ('<section class="panel"><h2>대시보드</h2><div class="ph-box" style="height:360px">대시보드 영역 (1차는 자리만 두고 지표는 표시하지 않음)</div></section>')
add("A-02", "A-02 대시보드", 900, admin_desk("A-02", "대시보드", a02, "관리자 콘솔"))

# A-03 내 계정
a03 = ('<section class="panel"><h2>계정 정보</h2><dl class="dkv"><dt>이름</dt><dd>박운영</dd><dt>이메일</dt><dd>ops@gachibook.example</dd><dt>역할</dt><dd>최고 관리자</dd><dt>2단계 인증</dt><dd>' + s2("등록됨", "conf") + '</dd></dl></section>'
       '<section class="panel"><h2>비밀번호 변경</h2><div class="formgrid">' +
       fg("현재 비밀번호", di("••••••••••", w=320), True) + fg("새 비밀번호", di("••••••••••", w=320), True, "영문, 숫자, 특수문자를 모두 포함해 8자 이상") +
       fg("새 비밀번호 확인", di("••••••••••", w=320), True) + '</div><a href="#" class="btn primary sm" style="align-self:flex-start">비밀번호 변경</a></section>')
add("A-03", "A-03 내 계정", 900, admin_desk("", "내 계정", a03, "관리자 콘솔"))

# A-04 입점 신청 목록
a04 = ('<div class="filters">' + filt("종류", "전체") + filt("상태", "심사 대기") + filt("신청 기간", "최근 30일") + search_f("검색", "이름, 이메일, 활동명") + '</div>' +
       applied(["상태: 심사 대기"], "3건 · 신청 시각 빠른순") +
       table(["신청 일시", "종류", "회원", "이메일", "구분", "활동명", "상태"],
             [['<span class="num">2026-12-20 10:12</span>', "입점", link("한도예"), "ha***@example.com", "개인", "흙과손", s2("심사 대기", "req")],
              ['<span class="num">2026-12-20 18:40</span>', "활동명 변경", link("한도예"), "ha***@example.com", "개인", "흙과손 → 흙과손공방", s2("심사 대기", "req")],
              ['<span class="num">2026-12-21 09:05</span>', "입점", link("오브루"), "br***@example.com", "사업자", "브루잉랩", s2("심사 대기", "req")]],
             total="3건"))
add("A-04", "A-04 입점 신청 목록", 900, admin_desk("A-04", "입점 신청", a04, "백오피스"))

# A-05 입점 신청 상세
a05 = ('<div class="grid2"><section class="panel"><h2>신청 내용</h2><dl class="dkv"><dt>종류</dt><dd>입점</dd><dt>상태</dt><dd>' + s2("심사 대기", "req") + '</dd>'
       '<dt>구분</dt><dd>개인</dd><dt>활동명</dt><dd>흙과손</dd><dt>소개</dt><dd>마포에서 5년째 도자기 공방을 운영하고 있습니다. 처음 흙을 만지는 분을 위한 원데이 클래스를 열려고 합니다.</dd>'
       '<dt>연락처</dt><dd class="num">010-2222-3333</dd></dl></section>'
       '<section class="panel"><h2>신청 회원</h2><dl class="dkv"><dt>이름</dt><dd>한도예</dd><dt>이메일</dt><dd>hando@example.com</dd><dt>가입일</dt><dd class="num">2026-11-03</dd></dl>'
       '<h2 style="margin-top:8px">이전 심사</h2><div class="timeline"><div class="ev"><span class="num muted" style="width:120px">2026-12-15</span><span>반려 · 소개에 진행할 프로그램 내용을 적어 주세요. (박운영)</span></div></div></section></div>' + ACCESS)
add("A-05", "A-05 입점 신청 상세", 900, admin_desk("A-04", "입점 신청 상세", a05, "백오피스 › 입점 신청",
                                                   '<a href="#" class="btn secondary sm">반려</a><a href="#" class="btn primary sm">승인</a>'))

# A-06 호스트 목록
a06 = ('<div class="filters">' + filt("상태", "전체") + filt("구분", "전체") + search_f("검색", "활동명, 이름, 이메일") + '</div>' +
       table(["활동명", "회원", "이메일", "구분", "상태", "공개 프로그램", "입점일"],
             [[link("흙과손"), "한도예", "ha***@example.com", "개인", s2("활동 중", "conf"), "2", '<span class="num">2026-12-16</span>'],
              [link("브루잉랩"), "오브루", "br***@example.com", "사업자", s2("활동 중", "conf"), "1", '<span class="num">2026-11-20</span>'],
              [link("물빛화실"), "서수채", "su***@example.com", "개인", s2("활동 정지", "closed"), "0", '<span class="num">2026-11-08</span>'],
              [link("초록틈"), "윤초록", "yu***@example.com", "개인", s2("활동 중", "conf"), "3", '<span class="num">2026-11-02</span>']],
             right=(5,), total="4건"))
add("A-06", "A-06 호스트 목록", 900, admin_desk("A-06", "호스트", a06, "백오피스"))

# A-07 호스트 상세
a07 = ('<div class="banner err"><span class="t"><b>활동 정지 중입니다.</b> 사유: 예약 손님 다수의 연락 두절 신고 (2026-12-18, 박운영)</span><a href="#" class="btn secondary xs">정지 해제</a></div>'
       '<div class="grid2"><section class="panel"><h2>호스트 정보</h2><dl class="dkv"><dt>활동명</dt><dd>물빛화실</dd><dt>구분</dt><dd>개인</dd><dt>연락처</dt><dd class="num">010-5555-6666</dd>'
       '<dt>소개</dt><dd>종로에서 수채화 소모임을 운영합니다.</dd></dl></section>'
       '<section class="panel"><h2>회원</h2><dl class="dkv"><dt>이름</dt><dd>서수채</dd><dt>이메일</dt><dd>suchae@example.com</dd><dt>입점일</dt><dd class="num">2026-11-08</dd></dl></section>'
       '<section class="panel" style="grid-column:1 / -1"><h2>활동명 변경 이력</h2><div class="timeline"><div class="ev"><span class="num muted" style="width:120px">2026-11-25</span><span>물빛 → 물빛화실 · 승인 (김콘텐)</span></div></div></section>'
       '<section class="panel" style="grid-column:1 / -1"><h2>프로그램</h2>' +
       table(["프로그램", "상태", "예정 일정"], [[link("4주 완성 수채화 기초반"), s2("비공개", "closed"), "1"], [link("야외 스케치 원데이"), s2("비공개", "closed"), "0"]], right=(2,), pager=False) +
       '<p class="hint">활동 정지로 공개 프로그램이 비공개로 바뀌었습니다.</p></section></div>' + ACCESS)
add("A-07", "A-07 호스트 상세", 960, admin_desk("A-06", "물빛화실", a07, "백오피스 › 호스트"))

# A-08 회원 목록
a08 = ('<div class="filters">' + search_f("이름·이메일", "검색어", ph=True) + filt("가입 기간", "전체") + filt("호스트 여부", "전체") + filt("상태", "전체") + '</div>' +
       '<p class="hint">이름·이메일로 검색하면 검색 내용이 접근 기록에 남습니다.</p>' +
       table(["회원 번호", "이름", "이메일", "연락처", "호스트", "상태", "가입일"],
             [['<span class="num">M-000128</span>', link("김가치"), "ga***@example.com", "010-****-5678", "-", s2("활성", "conf"), '<span class="num">2026-11-12</span>'],
              ['<span class="num">M-000131</span>', link("한도예"), "ha***@example.com", "010-****-3333", "호스트", s2("활성", "conf"), '<span class="num">2026-11-03</span>'],
              ['<span class="num">M-000140</span>', link("이함께"), "ho***@example.com", "010-****-6789", "-", s2("탈퇴 유예 · 01-20 삭제", "req"), '<span class="num">2026-11-20</span>'],
              ['<span class="num">M-000152</span>', link("박예약"), "pa***@example.com", "010-****-7890", "-", s2("활성", "conf"), '<span class="num">2026-12-01</span>']],
             total="1,204건"))
add("A-08", "A-08 회원 목록", 900, admin_desk("A-08", "회원", a08, "백오피스",
                                              f'<a href="#" class="btn secondary sm">{ico("download", "ico-sm")}가린 파일 내려받기</a><a href="#" class="btn secondary sm">원본 내려받기</a>'))

# A-09 회원 상세
a09 = ('<div class="grid2"><section class="panel"><h2>기본 정보</h2><dl class="dkv"><dt>회원 번호</dt><dd class="num">M-000128</dd><dt>이름</dt><dd>김가치</dd><dt>이메일</dt><dd>gachi@example.com</dd>'
       '<dt>연락처</dt><dd class="num">010-1234-5678</dd><dt>상태</dt><dd>' + s2("활성", "conf") + '</dd><dt>가입일</dt><dd class="num">2026-11-12</dd></dl></section>'
       '<section class="panel"><h2>입점 상태</h2><p class="muted">입점 신청 내역이 없습니다.</p></section>'
       '<section class="panel" style="grid-column:1 / -1"><h2>예약 이력</h2>' +
       table(["예약 번호", "프로그램", "첫 회차", "인원", "상태"],
             [[link("B-260109-0042"), "주말 도자기 원데이 클래스", '<span class="num">2027-01-09 14:00</span>', "2", st("신청됨")],
              [link("B-260110-0007"), "핸드드립 커피 입문", '<span class="num">2027-01-10 11:00</span>', "1", st("확정됨")],
              [link("B-261216-0011"), "겨울 리스 만들기", '<span class="num">2026-12-19 15:00</span>', "1", st("거절됨")]], right=(3,), pager=False) +
       '</section></div><p class="hint">1차에서는 회원 정보 변경·이용 정지를 제공하지 않습니다. 이 화면은 열 때마다 접근 기록이 남습니다.</p>')
add("A-09", "A-09 회원 상세", 900, admin_desk("A-08", "김가치", a09, "백오피스 › 회원"))

# A-10 프로그램 목록
a10 = ('<div class="filters">' + filt("호스트", "전체", wide=True) + filt("상태", "전체") + filt("기간", "등록일 · 최근 90일") + search_f("검색", "프로그램 제목") + '</div>' +
       table(["프로그램", "호스트", "카테고리", "상태", "운영자 비공개", "등록일"],
             [[link("주말 도자기 원데이 클래스"), "흙과손", "공예", s2("공개", "conf"), "-", '<span class="num">2026-12-17</span>'],
              [link("4주 도자기 정규반"), "흙과손", "공예", s2("비공개", "closed"), s2("비공개 처리", "req"), '<span class="num">2026-12-18</span>'],
              [link("핸드드립 커피 입문"), "브루잉랩", "요리", s2("공개", "conf"), "-", '<span class="num">2026-11-22</span>'],
              [link("겨울 리스 만들기"), "초록틈", "원예", s2("공개", "conf"), "-", '<span class="num">2026-11-05</span>']],
             total="86건"))
add("A-10", "A-10 프로그램 목록", 900, admin_desk("A-10", "프로그램", a10, "백오피스"))

# A-11 프로그램 상세
a11 = ('<div class="banner warn"><span class="t"><b>운영자 비공개 처리됨</b> · 사유: 사진에 다른 공방의 작품이 들어 있음 (2026-12-19, 박운영). 호스트는 다시 공개할 수 없습니다.</span></div>'
       '<div class="grid2"><section class="panel"><h2>프로그램</h2><dl class="dkv"><dt>제목</dt><dd>4주 도자기 정규반</dd><dt>호스트</dt><dd>흙과손</dd><dt>카테고리</dt><dd>공예</dd>'
       '<dt>유형</dt><dd>과정형</dd><dt>확정 방식</dt><dd>호스트 승인</dd><dt>1인당 가격</dt><dd class="num">180,000원</dd><dt>상태</dt><dd>' + s2("비공개", "closed") + '</dd></dl></section>'
       '<section class="panel"><h2>사진</h2><div style="display:flex;gap:8px">' +
       ''.join(f'<span style="width:96px;height:96px;border-radius:8px;background:var(--cat{n});display:flex;align-items:center;justify-content:center" role="img" aria-label="사진 자리">{ico("cat-pot")}</span>' for n in (1, 2, 3)) +
       '</div><h2>처리 이력</h2><div class="timeline"><div class="ev"><span class="num muted" style="width:120px">2026-12-19</span><span>비공개 처리 · 박운영</span></div></div></section></div>')
add("A-11", "A-11 프로그램 상세", 900, admin_desk("A-10", "4주 도자기 정규반", a11, "백오피스 › 프로그램", '<a href="#" class="btn primary sm">비공개 해제</a>'))

# A-12 예약 목록
a12 = ('<div class="filters">' + filt("호스트", "전체") + filt("프로그램", "전체", wide=True) + filt("상태", "전체") + filt("기간", "첫 회차 · 2027-01") + search_f("검색", "예약 번호, 예약자") + '</div>' +
       table(["예약 번호", "프로그램", "호스트", "예약자", "연락처", "첫 회차", "인원", "상태"],
             [[link("B-260109-0042"), "주말 도자기 원데이 클래스", "흙과손", "김가치", "010-****-5678", '<span class="num">01-09 14:00</span>', "2", st("신청됨")],
              [link("B-260110-0007"), "핸드드립 커피 입문", "브루잉랩", "김가치", "010-****-5678", '<span class="num">01-10 11:00</span>', "1", st("확정됨")],
              [link("B-260113-0015"), "4주 완성 수채화 기초반", "물빛화실", "박예약", "010-****-7890", '<span class="num">01-13 19:00</span>', "1", st("호스트 취소")],
              [link("B-260116-0003"), "주말 도자기 원데이 클래스", "흙과손", "박예약", "010-****-7890", '<span class="num">01-16 14:00</span>', "3", st("신청됨")]],
             right=(6,), total="312건"))
add("A-12", "A-12 예약 목록", 900, admin_desk("A-12", "예약", a12, "백오피스",
                                              f'<a href="#" class="btn secondary sm">{ico("download", "ico-sm")}가린 파일 내려받기</a><a href="#" class="btn secondary sm">원본 내려받기</a>'))

# A-13 예약 상세
a13 = ('<div class="grid2"><section class="panel"><h2>예약</h2><dl class="dkv"><dt>예약 번호</dt><dd class="num">B-260113-0015</dd><dt>상태</dt><dd>' + st("호스트 취소") + '</dd>'
       '<dt>프로그램</dt><dd>4주 완성 수채화 기초반</dd><dt>호스트</dt><dd>물빛화실</dd><dt>일정</dt><dd class="num">2027-01-13 19:00 외 3회</dd><dt>인원</dt><dd>1명</dd></dl></section>'
       '<section class="panel"><h2>예약자</h2><dl class="dkv"><dt>이름</dt><dd>박예약</dd><dt>이메일</dt><dd>park@example.com</dd><dt>연락처</dt><dd class="num">010-3456-7890</dd></dl></section>'
       '<section class="panel" style="grid-column:1 / -1"><h2>상태 이력</h2><div class="timeline">'
       '<div class="ev"><span class="num muted" style="width:140px">2026-12-18 17:00</span><span>호스트 취소 · 시스템 (호스트 활동 정지로 일정 취소)</span></div>'
       '<div class="ev"><span class="num muted" style="width:140px">2026-12-02 10:30</span><span>확정됨 · 호스트</span></div>'
       '<div class="ev"><span class="num muted" style="width:140px">2026-12-01 22:14</span><span>신청됨 · 1명 · 손님</span></div></div></section></div>' + ACCESS)
add("A-13", "A-13 예약 상세", 900, admin_desk("A-12", "예약 B-260113-0015", a13, "백오피스 › 예약"))

# A-14 카테고리 관리
def catrow(n, ic, name, shown, used, edit=False):
    nm = f'<div class="dinput" style="border:2px solid var(--brand);max-width:220px"><span>{name}</span></div>' if edit else f'<span>{name}</span>'
    return [f'<span class="drag" aria-label="끌어서 순서 바꾸기">{ico("grip", "ico-sm")}</span>',
            f'<span style="width:36px;height:36px;border-radius:12px;background:var(--cat{n});display:inline-flex;align-items:center;justify-content:center">{ico(ic, "ico-sm")}</span>',
            nm, f'<span class="toggle{" on" if shown else ""}" role="switch" aria-checked="{"true" if shown else "false"}" aria-label="{name} 표시"></span>', used,
            '<div class="btnrow" style="flex-wrap:nowrap">' + ('<a href="#" class="btn primary xs">저장</a><a href="#" class="btn secondary xs">취소</a>' if edit else '<a href="#" class="btn secondary xs">수정</a>') +
            (f'<button class="btn secondary xs disabled" disabled title="사용 중인 카테고리는 삭제할 수 없습니다">삭제</button>' if used != "0" else '<a href="#" class="btn secondary xs">삭제</a>') + '</div>']


a14 = (table(["순서", "아이콘", "이름", "표시", "사용 프로그램", ""],
             [catrow(1, "cat-pot", "공예", True, "24"), catrow(2, "cat-cook", "요리", True, "18", edit=True), catrow(3, "cat-plant", "원예", True, "9"),
              catrow(4, "cat-art", "미술", True, "15"), catrow(5, "cat-music", "음악", False, "0")], right=(4,), pager=False) +
       '<p class="hint">손님 화면의 카테고리 색은 표시 순서에 따라 정해집니다. 사용 중인 카테고리는 숨길 수 있지만 삭제할 수 없습니다.</p>')
add("A-14", "A-14 카테고리 관리", 900, admin_desk("A-14", "카테고리", a14, "CMS", f'<a href="#" class="btn primary sm">{ico("plus", "ico-sm")}카테고리 추가</a>'))

# A-15 배너 목록
def thumb(n):
    return f'<span style="width:96px;height:40px;border-radius:6px;background:var(--cat{n});display:inline-block" role="img" aria-label="배너 이미지 자리"></span>'


a15 = ('<div class="filters">' + filt("상태", "전체") + '</div>' +
       table(["순서", "이미지", "이미지 설명 문구", "연결 대상", "노출 기간", "상태"],
             [["1", thumb(1), "손으로 만드는 겨울 공예 클래스 모음", "카테고리 · 공예", '<span class="num">12-10 ~ 01-31</span>', s2("노출 중", "conf")],
              ["2", thumb(4), "개인정보처리방침 개정 안내", "공지", '<span class="num">12-15 ~ 01-15</span>', s2("노출 중", "conf")],
              ["3", thumb(2), "새해 첫 클래스 추천", "프로그램 · 핸드드립 커피 입문", '<span class="num">01-01 ~ 01-14</span>', s2("노출 예정", "req")],
              ["-", thumb(5), "가을 원예 특집", "없음", '<span class="num">10-01 ~ 11-30</span>', s2("종료", "closed")]],
             total="4건"))
add("A-15", "A-15 배너 목록", 900, admin_desk("A-15", "배너", a15, "CMS", '<a href="#" class="btn primary sm">배너 등록</a>'))

# A-16 배너 상세
a16 = ('<section class="panel"><div class="formgrid">' +
       fg("이미지", f'<div style="display:flex;gap:12px;align-items:center"><span style="width:320px;height:120px;border-radius:8px;background:var(--brand-fill);display:inline-flex;align-items:center;justify-content:center;color:#1f1d24" role="img" aria-label="배너 이미지 자리">{ico("image")}</span><a href="#" class="btn secondary sm">이미지 바꾸기</a></div>', True, "JPG·PNG·WEBP, 10MB 이하") +
       fg("이미지 설명 문구", di("손으로 만드는 겨울 공예 클래스 모음"), True, "화면 읽기 프로그램이 읽는 문구입니다") +
       fg("연결 대상", '<div style="display:flex;gap:8px">' + sel("카테고리", 180) + sel("공예", 240) + '</div>', True) +
       fg("노출 기간", '<div style="display:flex;gap:8px;align-items:center">' + di("2026-12-10 00:00", w=200) + '<span>~</span>' + di("2027-01-31 23:59", w=200) + '</div>', True) +
       fg("순서", di("1", w=120), True) + '</div></section>')
add("A-16", "A-16 배너 상세·등록·수정", 900, admin_desk("A-15", "배너 수정", a16, "CMS › 배너",
                                                         '<a href="#" class="btn secondary sm">삭제</a><a href="#" class="btn primary sm">저장</a>'))

# A-17 추천 프로그램
def rec(o, t, h, per, edit=False):
    pr = (f'<div style="display:flex;gap:6px;align-items:center">{di(per[0], w=130)}<span>~</span>{di(per[1], w=130)}</div>' if edit else f'<span class="num">{per[0]} ~ {per[1]}</span>')
    return [f'<span class="drag">{ico("grip", "ico-sm")}</span>', o, t, h, pr,
            '<div class="btnrow" style="flex-wrap:nowrap">' + ('<a href="#" class="btn primary xs">저장</a>' if edit else '<a href="#" class="btn secondary xs">수정</a>') + '<a href="#" class="btn secondary xs">빼기</a></div>']


a17 = (table(["", "순서", "프로그램", "호스트", "노출 기간", ""],
             [rec("1", "주말 도자기 원데이 클래스", "흙과손", ("2026-12-15", "2027-01-15")),
              rec("2", "핸드드립 커피 입문", "브루잉랩", ("2026-12-15", "2027-01-15"), edit=True),
              rec("3", "겨울 리스 만들기", "초록틈", ("2026-12-01", "2026-12-31"))], pager=False) +
       '<p class="hint">공개 상태이고 예약 가능한 일정이 있는 프로그램만 손님 첫 화면에 보입니다.</p>')
add("A-17", "A-17 추천 프로그램 관리", 900, admin_desk("A-17", "추천 프로그램", a17, "CMS", f'<a href="#" class="btn primary sm">{ico("plus", "ico-sm")}프로그램 추가</a>'))

# A-18 공지 목록
a18 = ('<div class="filters">' + filt("대상", "전체") + filt("상태", "전체") + search_f("검색", "제목") + '</div>' +
       table(["제목", "대상", "상단 고정", "상태", "게시일"],
             [[link("설 연휴 고객센터 운영 안내"), "전체", "고정", s2("게시", "conf"), '<span class="num">2026-12-18</span>'],
              [link("호스트 정산 없이 현장 결제 안내"), "호스트 대상", "고정", s2("게시", "conf"), '<span class="num">2026-12-18</span>'],
              [link("개인정보처리방침 개정 안내 (1월 15일 시행)"), "전체", "고정", s2("게시", "conf"), '<span class="num">2026-12-15</span>'],
              [link("12월 점검 안내"), "전체", "-", s2("숨김", "closed"), '<span class="num">2026-12-01</span>']],
             total="12건"))
add("A-18", "A-18 공지 목록", 900, admin_desk("A-18", "공지", a18, "CMS", '<a href="#" class="btn primary sm">공지 작성</a>'))

# A-19 공지 상세
a19 = ('<section class="panel"><div class="formgrid">' +
       fg("제목", di("개인정보처리방침 개정 안내 (1월 15일 시행)"), True) +
       fg("대상", '<div class="seg" style="max-width:280px"><span class="on">전체</span><span>호스트 대상</span></div>', True) +
       fg("상단 고정", '<span class="toggle on" role="switch" aria-checked="true" aria-label="상단 고정"></span>') +
       fg("본문", '<div style="border:1px solid var(--border);border-radius:8px;overflow:hidden"><div style="display:flex;gap:4px;padding:6px 8px;border-bottom:1px solid var(--divider);background:var(--soft)">'
          + "".join(f'<span class="btn text xs" style="color:var(--text)">{t}</span>' for t in ["굵게", "목록", "링크", "이미지"]) +
          '</div><div style="padding:12px;min-height:200px">가치북 개인정보처리방침이 2027년 1월 15일부터 바뀌어요. 주요 변경 내용은 다음과 같아요.<br><br>1. 개인정보 보관 기간을 항목별로 나눠 안내해요.<br>2. 알림 발송에 쓰는 기기 정보 항목을 더했어요.</div></div>', True, "본문 이미지는 사진 올리기 규칙(JPG·PNG·WEBP, 10MB 이하)을 따릅니다") +
       '</div></section>')
add("A-19", "A-19 공지 상세·등록·수정", 900, admin_desk("A-18", "공지 수정", a19, "CMS › 공지",
                                                        '<a href="#" class="btn secondary sm">숨김</a><a href="#" class="btn primary sm">저장</a>'))

# A-20 약관 버전 목록
a20 = ('<div class="tabs" style="background:var(--bg);border:1px solid var(--divider);border-radius:8px;overflow:hidden"><span class="on">이용약관</span><span>개인정보 수집·이용 동의문</span><span>개인정보처리방침</span></div>' +
       table(["버전", "시행일", "상태", "등록", ""],
             [[link("v3"), '<span class="num">2027-01-15</span>', s2("시행 예정", "req"), '<span class="num">2026-12-14</span> · 김콘텐', '<a href="#" class="btn secondary xs">삭제</a>'],
              [link("v2"), '<span class="num">2026-11-01</span>', s2("시행 중", "conf"), '<span class="num">2026-10-15</span> · 김콘텐', ""],
              [link("v1"), '<span class="num">2026-09-01</span>', s2("지난 버전", "closed"), '<span class="num">2026-08-20</span> · 박운영', ""]], pager=False) +
       '<p class="hint">시행된 버전은 고칠 수 없습니다. 시행 전 버전만 삭제할 수 있습니다.</p>')
add("A-20", "A-20 약관 버전 목록", 900, admin_desk("A-20", "약관", a20, "CMS", '<a href="#" class="btn primary sm">새 버전 등록</a>'))

# A-21 약관 버전 상세
a21 = ('<section class="panel"><dl class="dkv"><dt>종류</dt><dd>이용약관</dd><dt>버전</dt><dd>v2</dd><dt>시행일</dt><dd class="num">2026-11-01</dd><dt>상태</dt><dd>' + s2("시행 중", "conf") + '</dd></dl></section>'
       '<section class="panel"><h2>본문</h2><div style="display:flex;flex-direction:column;gap:12px"><p><b>제1조 (목적)</b><br>이 약관은 가치북이 제공하는 프로그램 탐색·예약 서비스의 이용 조건과 절차를 정합니다.</p>'
       '<p><b>제2조 (정의)</b><br>"호스트"란 가치북의 입점 심사를 거쳐 프로그램을 운영하는 회원을 말합니다.</p><p class="hint">본문은 자리 표시용 예시입니다.</p></div></section>')
add("A-21", "A-21 약관 버전 상세", 900, admin_desk("A-20", "이용약관 v2", a21, "CMS › 약관"))

# A-22 약관 새 버전 등록
a22 = ('<section class="panel"><div class="formgrid">' +
       fg("종류", sel("이용약관"), True) + fg("시행일", di("2027-02-01", w=200), True, "오늘 이후 날짜만 고를 수 있습니다") +
       fg("본문", '<div class="dinput area" style="min-height:320px">제1조 (목적)\n이 약관은 …</div>', True) + '</div></section>')
add("A-22", "A-22 약관 새 버전 등록", 900, admin_desk("A-20", "약관 새 버전 등록", a22, "CMS › 약관",
                                                       '<a href="#" class="btn secondary sm">취소</a><a href="#" class="btn primary sm">등록</a>'))

# A-23 운영자 계정 목록
a23 = ('<div class="filters">' + search_f("이름·이메일", "검색어", ph=True) + filt("역할", "전체") + filt("활성 여부", "전체") + '</div>' +
       table(["이름", "이메일", "역할", "상태", "2단계 인증", "마지막 로그인", "만든 날"],
             [[link("박운영"), "ops@gachibook.example", "최고 관리자", s2("활성", "conf"), s2("등록됨", "conf"), '<span class="num">2026-12-22 09:01</span>', '<span class="num">2026-11-01</span>'],
              [link("이백오"), "back@gachibook.example", "운영 담당", s2("활성", "conf"), s2("등록됨", "conf"), '<span class="num">2026-12-21 18:22</span>', '<span class="num">2026-11-01</span>'],
              [link("김콘텐"), "cms@gachibook.example", "운영 담당, 콘텐츠 담당", s2("활성", "conf"), s2("미등록", "req"), '<span class="num">2026-12-20 10:40</span>', '<span class="num">2026-11-01</span>'],
              [link("정퇴사"), "old@gachibook.example", "운영 담당", s2("비활성", "closed"), s2("등록됨", "conf"), '<span class="num">2026-11-30 17:05</span>', '<span class="num">2026-11-01</span>']], pager=False))
add("A-23", "A-23 운영자 계정 목록", 900, admin_desk("A-23", "운영자 계정", a23, "시스템", '<a href="#" class="btn primary sm">계정 만들기</a>'))

# A-24 운영자 계정 상세
a24 = ('<section class="panel"><h2>계정</h2><div class="formgrid">' +
       fg("이름", di("김콘텐", w=320), True) + fg("이메일", di("cms@gachibook.example", w=320, ro=True), True) +
       fg("역할", '<div style="display:flex;gap:20px"><label><input type="checkbox"> 최고 관리자</label><label><input type="checkbox" checked> 운영 담당</label><label><input type="checkbox" checked> 콘텐츠 담당</label></div>', True, "운영 담당과 콘텐츠 담당은 함께 고를 수 있습니다. 역할 변경은 다음 요청부터 적용됩니다") +
       '</div></section>'
       '<section class="panel"><h2>보안 조치</h2><div class="list">'
       '<div class="li"><span>비밀번호 초기화<br><span class="cap muted">임시 비밀번호는 24시간 동안만 쓸 수 있고, 로그인이 바로 끝납니다</span></span><a href="#" class="btn secondary xs">초기화</a></div>'
       '<div class="li"><span>2단계 인증 등록 초기화<br><span class="cap muted">현재: 미등록</span></span><button class="btn secondary xs disabled" disabled>초기화</button></div>'
       '<div class="li" style="border-bottom:0"><span>계정 비활성화<br><span class="cap muted">로그인이 바로 끝나고 다시 로그인할 수 없습니다</span></span><a href="#" class="btn secondary xs" style="color:var(--danger)">비활성화</a></div></div></section>')
add("A-24", "A-24 운영자 계정 상세·등록·수정", 900, admin_desk("A-23", "김콘텐", a24, "시스템 › 운영자 계정", '<a href="#" class="btn primary sm">저장</a>'))

# A-25 가격 구간
def pr(o, lo, hi, edit=False):
    if edit:
        return [f'<span class="drag">{ico("grip", "ico-sm")}</span>', o, di(lo, w=140), di(hi, w=140), '<div class="btnrow" style="flex-wrap:nowrap"><a href="#" class="btn primary xs">저장</a><a href="#" class="btn secondary xs">취소</a></div>']
    return [f'<span class="drag">{ico("grip", "ico-sm")}</span>', o, f'<span class="num">{lo}</span>', f'<span class="num">{hi}</span>', '<div class="btnrow" style="flex-wrap:nowrap"><a href="#" class="btn secondary xs">수정</a><a href="#" class="btn secondary xs">삭제</a></div>']


a25 = (table(["", "순서", "하한 (이상)", "상한 (미만)", ""],
             [pr("1", "0원", "10,000원"), pr("2", "10,000원", "30,000원"), pr("3", "30,000원", "50,000원", edit=True), pr("4", "50,000원", "-")], pager=False) +
       '<p class="hint">구간은 하한 이상 상한 미만입니다. 손님 검색의 가격대 필터에 이 순서대로 보입니다.</p>')
add("A-25", "A-25 가격 구간 관리", 900, admin_desk("A-25", "가격 구간", a25, "CMS", f'<a href="#" class="btn primary sm">{ico("plus", "ico-sm")}구간 추가</a>'))

# A-26 운영 기록
a26 = ('<div class="banner warn"><span class="t"><b>2026년 11월 기록의 점검 완료 표시가 없습니다.</b></span><a href="#" class="btn secondary xs">11월 점검 완료 표시</a></div>'
       '<div class="tabs" style="background:var(--bg);border:1px solid var(--divider);border-radius:8px;overflow:hidden"><span class="on">작업 기록</span><span>접근 기록</span><span>파기 기록</span></div>'
       '<div class="filters">' + filt("기간", "2026-12-01 ~ 2026-12-22") + filt("작업 종류", "전체") + filt("운영자", "전체") + '</div>'
       '<div class="tablebox"><table class="tbl"><thead><tr><th>시각</th><th>운영자</th><th>작업</th><th>대상</th><th>사유</th><th></th></tr></thead><tbody>'
       f'<tr><td class="nw num">2026-12-19 14:10</td><td>박운영</td><td>프로그램 비공개</td><td>4주 도자기 정규반</td><td>사진에 다른 공방의 작품이 들어 있음</td><td>{ico("down", "ico-sm")}</td></tr>'
       '<tr><td colspan="6" style="background:var(--soft)"><div class="grid2" style="gap:12px"><div><span class="cap muted b">바꾸기 전</span><pre style="margin:4px 0 0;font:13px/18px ui-monospace,monospace;white-space:pre-wrap">상태: 공개\n운영자 비공개: 아니오</pre></div>'
       '<div><span class="cap muted b">바꾼 후</span><pre style="margin:4px 0 0;font:13px/18px ui-monospace,monospace;white-space:pre-wrap">상태: 비공개\n운영자 비공개: 예</pre></div></div></td></tr>'
       f'<tr><td class="nw num">2026-12-18 17:00</td><td>박운영</td><td>호스트 활동 정지</td><td>물빛화실 (M-000117)</td><td>예약 손님 다수의 연락 두절 신고</td><td>{ico("chev", "ico-sm")}</td></tr>'
       f'<tr><td class="nw num">2026-12-16 10:12</td><td>이백오</td><td>입점 승인</td><td>흙과손 (M-000131)</td><td>-</td><td>{ico("chev", "ico-sm")}</td></tr>'
       f'<tr><td class="nw num">2026-12-14 09:30</td><td>박운영</td><td>운영자 비밀번호 초기화</td><td>김콘텐</td><td>비밀번호 분실</td><td>{ico("chev", "ico-sm")}</td></tr>'
       '</tbody></table></div><p class="hint">기록은 누구도 고치거나 지울 수 없고, 1년이 지나면 자동으로 지워집니다.</p>')
add("A-26", "A-26 운영 기록", 1000, admin_desk("A-26", "운영 기록", a26, "시스템"))

# 오류 화면 (손님 휴대폰 기준 + 관리 화면 1개)
E = []


def err_phone(eid, title, msg, ic, btns):
    body = (f'<div class="empty" style="padding-top:140px">{ico(ic, "eico")}<h2 class="h-display">{title}</h2><p class="muted">{msg}</p>'
            f'<div style="display:flex;flex-direction:column;gap:8px;width:100%;max-width:280px">{btns}</div></div>')
    return phone(844, appbar_sub(""), body)


E.append(("E-01", "E-01 찾을 수 없음", 390, 844, err_phone("E-01", "페이지를 찾을 수 없어요", "주소가 바뀌었거나 없는 페이지예요.", "search",
                                                         '<a href="#" class="btn primary block">홈으로</a><a href="#" class="btn secondary block">이전 화면</a>')))
E.append(("E-02", "E-02 권한 없음", 390, 844, err_phone("E-02", "볼 수 없는 화면이에요", "이 화면을 볼 권한이 없어요.", "lock",
                                                       '<a href="#" class="btn primary block">홈으로</a><a href="#" class="btn secondary block">이전 화면</a>')))
E.append(("E-03", "E-03 일시 오류", 390, 844, err_phone("E-03", "잠시 문제가 생겼어요", "잠시 뒤 다시 시도해 주세요.", "alert",
                                                       '<a href="#" class="btn primary block">다시 시도</a><a href="#" class="btn secondary block">홈으로</a>')))
e02a = ('<div class="panel" style="align-items:center;text-align:center;padding:64px 24px">' + ico("lock", "eico") +
        '<h2 class="h-title">권한이 없는 메뉴입니다</h2><p class="muted">이 메뉴는 최고 관리자만 쓸 수 있습니다. 필요하면 최고 관리자에게 역할 변경을 요청하십시오.</p>'
        '<div class="btnrow"><a href="#" class="btn secondary sm">이전 화면</a><a href="#" class="btn primary sm">대시보드로</a></div></div>')
E.append(("E-02a", "E-02 권한 없음 · 관리자 콘솔", 1280, 900, admin_desk("", "운영 기록", e02a, "시스템")))

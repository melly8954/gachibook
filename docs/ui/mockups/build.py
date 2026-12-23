import json, os, sys, datetime, shutil
import lib
import viewer

css_url = sys.argv[1] if len(sys.argv) > 1 else "../gb.css"
web_css = sys.argv[2] if len(sys.argv) > 2 else "../web.css"
lib.CSS_URL = css_url
import screens_c, screens_h, screens_a, screens_w  # noqa: E402  (CSS_URL를 먼저 정해야 함)

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "out")
P = os.path.join(OUT, "project")
if os.path.exists(OUT):
    shutil.rmtree(P, ignore_errors=True)
os.makedirs(P, exist_ok=True)

PAGES = [
    ("customer", "손님 앱·휴대폰 폭 웹", screens_c.S, 6),
    ("customer-web", "손님 웹 (넓은 화면)", screens_w.S, 3),
    ("host", "호스트 센터", screens_h.S, 3),
    ("admin", "관리자 콘솔", screens_a.S, 3),
    ("error", "오류 화면", screens_a.E, 4),
]
boards, order, notes = {}, [], {}
GAPX, GAPY = 80, 120
for pid, pname, items, per_row in PAGES:
    x = y = 0
    row_h = 0
    row_w = 0
    for i, (sid, title, w, h, root) in enumerate(items):
        if i and i % per_row == 0:
            y += row_h + GAPY + 60
            x = 0
            row_h = 0
        fn = "Main.dc.html" if sid == "C-01" else f"{sid}.dc.html"
        with open(os.path.join(P, fn), "w", encoding="utf-8", newline="\n") as f:
            f.write(lib.page(title, root, w, h, web_css if pid == "customer-web" else None))
        entry = {"x": x, "y": y, "w": w, "h": h, "title": title, "page": pid}
        if w > 400:
            entry["expand"] = "fill"
        boards[fn] = entry
        order.append(fn)
        x += w + GAPX
        row_w = max(row_w, x - GAPX)
        row_h = max(row_h, h)
    notes[f"title-{pid}"] = {"x": 0, "y": -300, "text": pname, "kind": "title1", "maxW": row_w, "page": pid}

now = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
canvas = {"v": 3, "createdOnFiles": {"v": 1, "at": now}, "title": "가치북 화면 시안 (전체)",
          "launch": {"view": "canvas", "page": "customer"},
          "pages": [{"id": pid, "name": pname} for pid, pname, _, _ in PAGES],
          "boards": boards, "order": order, "notes": notes,
          "designSystems": [{"title": "가치북 디자인 시스템 (초안)", "namespace": "gachibook",
                             "artifact": "https://claude.ai/artifact/Vc37XN18Nbaf4kNd6zpFgD", "version": None, "copiedAt": now}]}
with open(os.path.join(P, "canvas.json"), "w", encoding="utf-8", newline="\n") as f:
    json.dump(canvas, f, ensure_ascii=False, indent=1)
print("boards:", len(boards), {pid: len(items) for pid, _, items, _ in PAGES})
print("viewer:", viewer.write(PAGES))

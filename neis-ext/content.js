/* 교무수첩 「나이스 올리기용 복사」 목록을 나이스 일일출결관리(담임용) 화면에 넣는다.
   넣기 전에 무엇을 넣을지 보여 주고, 넣은 뒤에는 그 줄을 다시 읽어 맞는지 본다.
   나이스는 넥사크로라 안쪽 함수를 부를 수 없다. 사람처럼 눌러서 한다. */
(() => {
  if (window.top !== window) return;
  if (document.getElementById("nxAttPanel")) return;

  /* 글 읽기와 어느 칸을 누를지는 parse.js 에 있다(노드에서 시험한다) */
  const { parse, dateKey, plan } = globalThis.NXP;
  const KIND = /(결석|지각|조퇴|결과)/;

  /* ---------- 화면 더듬기 ---------- */
  const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));
  const txt = (el) => (el.textContent || "").trim();
  const seen = (el) => { const r = el.getBoundingClientRect(); return r.width > 2 && r.height > 2; };
  const shown = (el) => seen(el) && (!el.checkVisibility || el.checkVisibility({ checkOpacity: true, checkVisibilityCSS: true }));
  const inView = (el) => { const r = el.getBoundingClientRect(), x = r.left + r.width / 2, y = r.top + r.height / 2; return x >= 0 && y >= 0 && x < innerWidth && y < innerHeight; };
  const sleep = (ms) => new Promise(r => setTimeout(r, ms));

  async function until(fn, ms, what) {
    const end = Date.now() + ms;
    for (;;) {
      let v; try { v = fn(); } catch (_) { v = null; }
      if (v) return v;
      if (Date.now() > end) throw new Error(what + "을(를) 기다리다 멈췄습니다.");
      await sleep(120);
    }
  }

  function fire(el, type, x, y) {
    const o = { bubbles: true, cancelable: true, view: window, clientX: x, clientY: y, button: 0, buttons: 1 };
    try { el.dispatchEvent(new PointerEvent(type.replace("mouse", "pointer"), { ...o, pointerId: 1, isPrimary: true })); } catch (_) {}
    el.dispatchEvent(new MouseEvent(type, o));
  }
  /* 그 자리에서 맨 위에 있는 것. 우리 칸이 덮고 있으면 비켜서 본다 */
  function topAt(x, y) {
    const mine = document.getElementById("nxAttPanel");
    if (mine) mine.style.visibility = "hidden";
    try { return document.elementFromPoint(x, y); } finally { if (mine) mine.style.visibility = ""; }
  }
  function clickAt(x, y, what, spare) {
    const el = topAt(x, y) || spare;
    if (!el) throw new Error((what || "칸") + "을(를) 찾지 못했습니다.");
    fire(el, "mousemove", x, y); fire(el, "mousedown", x, y); fire(el, "mouseup", x, y);
    el.dispatchEvent(new MouseEvent("click", { bubbles: true, cancelable: true, view: window, clientX: x, clientY: y }));
    return el;
  }
  function clickEl(el, what) {
    if (!el) throw new Error((what || "단추") + "를 찾지 못했습니다.");
    if (!inView(el)) el.scrollIntoView({ block: "center", inline: "center" });
    const r = el.getBoundingClientRect();
    let leaf = el;                       // 굴려도 화면 밖이면(창이 작을 때) 그 단추에 바로 보낸다
    while (leaf.firstElementChild) leaf = leaf.firstElementChild;
    return clickAt(r.left + r.width / 2, r.top + r.height / 2, what, leaf);
  }

  /* 넥사크로 단추는 글자가 든 div 다. 화면에 보이는 것 중에서 고른다. */
  function button(label) {
    const all = $$('div[class*="cl-button"], button').filter(seen).filter(e => txt(e) === label);
    return all.length ? all[all.length - 1] : null;
  }
  /* 알림창의 「확인」. 화면에 다른 「확인」이나 닫힌 알림창이 남아 있을 수 있어, 그 글이 든 창 안에서만 찾는다.
     출결 표까지 품는 데로 올라가면 창이 아니라 화면 전체라 그만둔다. */
  function okOf(re) {
    const msgs = $$("div").filter(e => !e.querySelector("div") && re.test(txt(e)) && shown(e)).reverse();
    for (const m of msgs) {
      for (let p = m.parentElement; p && p !== document.body && !p.querySelector('div[class*="cl-grid-cell"]'); p = p.parentElement) {
        const b = $$('div[class*="cl-button"], button', p).filter(e => shown(e) && txt(e) === "확인").pop();
        if (b) return b;
      }
    }
    return null;
  }

  /* ---------- 표 읽기 ---------- */
  /* 같은 자리에 여러 겹이 깔려 있어 자리로 추린다. */
  function scanGrid() {
    const raw = $$('div[class*="cl-grid-cell"]').filter(seen).map(el => {
      const r = el.getBoundingClientRect();
      return { el, t: txt(el), x: Math.round(r.left), y: Math.round(r.top), w: r.width, h: r.height, cx: r.left + r.width / 2, cy: r.top + r.height / 2 };
    }).filter(c => c.w < 500);
    const once = new Map();
    for (const c of raw) if (!once.has(c.x + "|" + c.y)) once.set(c.x + "|" + c.y, c);
    const cells = [...once.values()];

    const rows = new Map();
    for (const c of cells) {
      let key = null;
      for (const k of rows.keys()) if (Math.abs(k - c.y) <= 6) { key = k; break; }
      if (key === null) { key = c.y; rows.set(key, []); }
      rows.get(key).push(c);
    }
    const ordered = [...rows.entries()].sort((a, b) => a[0] - b[0]).map(e => e[1].sort((a, b) => a.x - b.x));
    const headIdx = ordered.findIndex(r => r.some(c => c.t === "번호") && r.some(c => c.t === "성명"));
    if (headIdx < 0) throw new Error("출결 표를 찾지 못했습니다. 일일출결관리(담임용)에서 조회를 먼저 눌러 주세요.");

    const cols = [];
    for (const c of ordered[headIdx]) {
      let key = null;
      if (c.t === "번호" || c.t === "성명" || c.t === "마감" || c.t === "조회" || c.t === "종례" || c.t === "사유") key = c.t;
      else { const p = /^(\d+)교시/.exec(c.t); if (p) key = p[1] + "교시"; }
      if (key && !cols.some(x => x.key === key)) cols.push({ key, cx: c.cx });
    }
    const body = new Map();
    for (const r of ordered.slice(headIdx + 1)) {
      const first = r.find(c => /^\d+$/.test(c.t));
      if (!first) continue;
      body.set(+first.t, { cy: first.cy, cells: r });
    }
    return { cols, body };
  }

  const markCols = (g) => g.cols.filter(c => c.key === "조회" || c.key === "종례" || /교시$/.test(c.key)).map(c => c.key);

  function readRow(g, no) {
    const row = g.body.get(no);
    if (!row) return null;
    const at = (key) => {
      const col = g.cols.find(c => c.key === key);
      if (!col) return "";
      const hit = row.cells.reduce((best, c) => Math.abs(c.cx - col.cx) < Math.abs((best ? best.cx : 1e9) - col.cx) ? c : best, null);
      return hit && Math.abs(hit.cx - col.cx) < 40 ? hit.t : "";
    };
    return { done: at("마감"), marked: markCols(g).filter(k => at(k) === "/"), memo: at("사유") };
  }

  /* 번호가 안 보이면 번호 열을 눌러 순서를 뒤집는다(27번까지 한 화면에 들어온다) */
  async function needRow(no) {
    let g = scanGrid();
    if (g.body.has(no)) return g;
    const head = $$('div[class*="cl-grid-cell"]').filter(seen).find(e => txt(e) === "번호");
    for (let i = 0; i < 2 && head; i++) {
      clickEl(head, "번호 열 머리");
      await sleep(600);
      g = scanGrid();
      if (g.body.has(no)) return g;
    }
    throw new Error(no + "번 줄을 화면에서 찾지 못했습니다.");
  }

  /* ---------- 넣기 ---------- */
  function typeCombo() {
    const all = $$('div[class*="cl-combobox"]').filter(seen).filter(e => !/cl-combobox-/.test(e.className) && !e.closest(".cl-combobox-list"));
    return all.find(c => KIND.test(txt(c)) || txt(c) === "출석") || null;
  }

  /* 화면을 가린 알림창. 「확인」 하나뿐인 안내면 글을 적어 두고 닫고, 고를 것이 있는 창이면 멈춘다 */
  async function clearFront(el, log) {
    for (let n = 0; n < 3; n++) {
      const r = el.getBoundingClientRect(), top = topAt(r.left + r.width / 2, r.top + r.height / 2);
      if (!top || el.contains(top) || top.contains(el)) return;
      const ok = $$('div[class*="cl-button"], button').filter(e => shown(e) && txt(e) === "확인" && inView(e)).reverse().find(e => {
        const q = e.getBoundingClientRect(), t = topAt(q.left + q.width / 2, q.top + q.height / 2);
        return t && e.contains(t);
      });
      if (!ok) return;
      let win = ok;
      while (win.parentElement && win.parentElement !== document.body && !win.parentElement.querySelector('div[class*="cl-grid-cell"]')) win = win.parentElement;
      const say = txt(win).replace(/\s+/g, " ").replace(/확인$/, "").slice(0, 80);
      if ($$('div[class*="cl-button"], button', win).some(e => shown(e) && /^(취소|아니오)$/.test(txt(e)))) throw new Error("나이스가 묻는 창이 떠 있습니다. 직접 답하고 다시 해 주세요: " + say);
      log("나이스 알림을 닫았습니다: " + say, "warn");
      clickEl(ok, "알림 단추");
      await sleep(500);
    }
  }

  const flat = (el) => txt(el).replace(/\s+/g, "");
  const KINDS = /^(출석|(질병|미인정|출석인정|기타)(결석|지각|조퇴|결과))$/;
  /* 펼쳐진 목록의 낱말들. 표 안의 같은 글자(이미 넣은 줄)는 아니다 */
  function options(combo) {
    return $$("div, span, li, a, td, p, option").filter(e => KINDS.test(flat(e)) && seen(e) && !combo.contains(e) && !e.contains(combo) &&
      !e.closest('[class*="cl-grid"]') && !e.closest("#nxAttPanel") && ![...e.children].some(c => flat(c) === flat(e)));
  }
  const isOff = (el) => /disabled|readonly/i.test(el.className) || el.getAttribute("aria-disabled") === "true" || !!el.querySelector("input:disabled");

  async function setType(type, log) {
    let combo = typeCombo();
    if (!combo) throw new Error("출결 종류 고르개를 찾지 못했습니다.");
    if (txt(combo) === type) return;
    await clearFront(combo, log);
    /* 이미 펼쳐져 있으면 누르지 않는다(누르면 닫힌다) */
    const opened = () => { const v = options(combo).filter(shown); return v.length ? v : null; };
    const arrow = () => $$("*", combo).filter(e => seen(e) && /button|arrow|icon|btn/i.test(String(e.className))).pop();
    let list = opened();
    for (const target of [() => combo, arrow, () => combo, () => combo.querySelector("input")]) {
      if (list) break;
      const el = target();
      if (!el) continue;
      clickEl(el, "출결 종류 고르개");
      try { list = await until(opened, 1800, "종류 목록"); } catch (_) {}
    }
    if (!list) {
      notes = look(combo, type);
      throw new Error("출결 종류 목록이 열리지 않습니다. " + (isOff(combo) ? "고르개가 잠겨 있습니다. " : "") + "이 날짜가 이미 출결마감됐으면 고를 수 없으니 먼저 확인해 주세요.");
    }
    const item = await findItem(combo, type, list);
    if (item !== "done") {
      if (!item) { notes = look(combo, type); throw new Error("종류 목록에서 「" + type + "」을 찾지 못했습니다."); }
      clickEl(item, type);
    }
    await until(() => txt(typeCombo()) === type, 4000, "종류가 " + type + "으로 바뀌기").catch((err) => { notes = look(typeCombo() || combo, type); throw err; });
  }

  /* 나이스는 목록에서 보이는 열 줄만 만들어 둔다(2026-12-30 진단 글로 확인). 아래 것은 굴려야 생긴다.
     스크롤 칸, 휠, 아래 화살표 키를 차례로 써 보고, 정말 눌리는 자리에 나온 것만 돌려준다 */
  async function findItem(combo, type, list) {
    const pick = () => options(combo).filter(shown).filter(e => flat(e) === type).find(e => {
      const r = e.getBoundingClientRect(), t = topAt(r.left + r.width / 2, r.top + r.height / 2);
      return t && (e.contains(t) || (t.contains(e) && flat(t) === type));
    }) || null;
    let item = pick();
    if (item) return item;
    const pop = list[0].closest(".cl-popup, .cl-combobox-list") || list[0].parentElement.parentElement || list[0].parentElement;

    const boxes = [pop, ...$$("*", pop)].filter(e => e.scrollHeight - e.clientHeight > 4 && e.clientHeight > 20);
    for (const box of boxes) {
      const max = box.scrollHeight - box.clientHeight, step = Math.max(20, box.clientHeight / 3);
      for (let y = 0; y < max + step; y += step) {
        box.scrollTop = Math.min(y, max);
        await sleep(120);
        if ((item = pick())) return item;
        if (y > 0 && box.scrollTop === 0) break;      // 안 굴러가는 칸
      }
    }
    const last = () => options(combo).filter(shown).pop();
    for (let n = 0; n < 12; n++) {
      const el = last();
      if (!el) break;
      const r = el.getBoundingClientRect();
      el.dispatchEvent(new WheelEvent("wheel", { bubbles: true, cancelable: true, view: window, deltaY: 100, clientX: r.left + 5, clientY: r.top + 5 }));
      await sleep(120);
      if ((item = pick())) return item;
    }
    for (let n = 0; n < 24; n++) {
      const act = document.activeElement, to = act && combo.contains(act) ? act : combo;
      for (const t of ["keydown", "keyup"]) to.dispatchEvent(new KeyboardEvent(t, { key: "ArrowDown", code: "ArrowDown", keyCode: 40, which: 40, bubbles: true, cancelable: true }));
      await sleep(100);
      if ((item = pick())) return item;
      if (flat(typeCombo() || combo) === type && !last()) return "done";      // 키로 바로 골라진 때
    }
    return null;
  }

  /* 막혔을 때 보내 주실 진단 글. 학생 이름이 새지 않게 아는 낱말만 그대로 적고 나머지는 글자 수만 적는다 */
  let notes = "";
  const KNOWN = /^(출석|조회|저장|확인|취소|닫기|선택|전체|출결마감|마감취소|마감|(질병|미인정|출석인정|기타)?(결석|지각|조퇴|결과))$/;
  const safe = (t) => { const v = t.replace(/\s+/g, " ").trim(); return !v ? "" : KNOWN.test(v) ? v : "(" + v.length + "글자)"; };
  /* 멈춘 문구도 번호와 종류를 가리고 싣는다. 나이스 창의 글은 이름이 있을 수 있어 싣지 않는다 */
  const safeErr = (err) => {
    const m = String(err && err.message || err);
    return /묻는 창/.test(m) ? "나이스가 묻는 창" : m.replace(/\d+번/g, "몇 번").replace(/(질병|미인정|출석인정|기타)(결석|지각|조퇴|결과)/g, "종류");
  };
  /* 표가 창 안에 어떻게 놓였는지. 번호와 자리만 적고 이름과 사유는 적지 않는다 */
  function lookGrid() {
    const g = scanGrid(), rows = [...g.body.entries()], any = rows[0] && rows[0][1].cells[0].el, up = [];
    for (let p = any; p && p !== document.documentElement; p = p.parentElement) {
      const r = p.getBoundingClientRect();
      up.push(`  ${p.tagName}.${String(p.className)} [${[r.left, r.top, r.width, r.height].map(Math.round)}] 굴림 ${Math.round(p.scrollTop)}/${p.scrollHeight - p.clientHeight} ${getComputedStyle(p).overflowY}`);
    }
    return ["교무수첩 나이스 표 진단 " + chrome.runtime.getManifest().version, `창 ${innerWidth}x${innerHeight} 배율 ${devicePixelRatio}`,
      "열: " + g.cols.map(c => c.key + " " + Math.round(c.cx)).join(", "),
      "줄: " + rows.map(([no, v]) => no + "번 " + Math.round(v.cy)).join(", "), "바깥 칸:", ...up].join("\n");
  }
  function look(combo, type) {
    const line = (e) => { const r = e.getBoundingClientRect(); return `${e.tagName}.${String(e.className)} [${[r.left, r.top, r.width, r.height].map(Math.round)}] ${safe(txt(e))}`; };
    const r = combo.getBoundingClientRect(), top = topAt(r.left + r.width / 2, r.top + r.height / 2);
    return ["교무수첩 나이스 진단 " + chrome.runtime.getManifest().version, `창 ${innerWidth}x${innerHeight} 배율 ${devicePixelRatio}`,
      "찾던 종류: " + type, "고르개: " + line(combo), ...$$("*", combo).slice(0, 12).map(e => "  " + line(e)),
      "고르개 위: " + (top ? line(top) : "없음"),
      "모든 고르개:", ...$$('div[class*="cl-combobox"]').filter(seen).slice(0, 12).map(e => "  " + line(e)),
      "떠 있는 것:", ...$$('[class*="popup"], [class*="dialog"], [class*="list"], [class*="overlay"], [class*="modal"]').filter(e => shown(e) && !e.closest('[class*="cl-grid"]')).slice(-12).map(e => "  " + line(e)),
      "목록 속:", ...$$(".cl-combobox-list, .cl-combobox-list *").filter(e => !e.closest(".cl-combobox-item") || e.matches(".cl-combobox-item:last-child")).slice(0, 25).map(e => "  " + line(e) + ` 굴림 ${Math.round(e.scrollTop)}/${e.scrollHeight - e.clientHeight} ${getComputedStyle(e).overflowY}`),
      "종류 낱말:", ...$$("*").filter(e => !e.children.length && KINDS.test(flat(e)) && !e.closest('[class*="cl-grid"], #nxAttPanel')).slice(0, 20).map(e => "  " + line(e) + (shown(e) ? "" : " 숨음")),
    ].join("\n");
  }

  function reasonInput() {
    const combo = typeCombo();
    if (!combo) return null;
    const r = combo.getBoundingClientRect();
    return $$("input").filter(seen).filter(i => {
      const q = i.getBoundingClientRect();
      return q.left > r.right && Math.abs(q.top - r.top) < 20 && q.width > 80;
    }).sort((a, b) => a.getBoundingClientRect().left - b.getBoundingClientRect().left)[0] || null;
  }

  function setReason(text) {
    const box = reasonInput();
    if (!box) throw new Error("사유 칸을 찾지 못했습니다.");
    box.focus();
    box.select && box.select();
    let ok = false;
    try { ok = document.execCommand("insertText", false, text || ""); } catch (_) {}
    if (!ok) {
      const set = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value").set;
      set.call(box, text || "");
      box.dispatchEvent(new Event("input", { bubbles: true }));
    }
    /* change 를 보내고 커서를 떼어야 줄의 사유 칸까지 들어간다(2026-11-30 확인) */
    box.dispatchEvent(new Event("change", { bubbles: true }));
    box.blur();
  }

  async function save() {
    clickEl(button("저장"), "저장");
    clickEl(await until(() => okOf(/저장하시겠습니까/), 8000, "저장 확인 창"), "저장 확인 단추");
    try { clickEl(await until(() => okOf(/저장했|저장되|저장 ?완료/), 20000, "저장 완료 알림"), "저장 완료 단추"); }
    catch (err) { throw new Error(err.message + " 이 한 건은 이미 저장됐을 수 있습니다. 나이스에서 조회해 확인해 주세요."); }
    await sleep(800);
  }

  /* ---------- 날짜 ---------- */
  /* 일자 칸. 라벨 글자는 별표가 「필수입력」으로 들어 있어 "필수입력일자" 다. */
  function dateBox() {
    const boxes = $$("div.cl-dateinput").filter(seen);
    if (!boxes.length) return null;
    const lab = $$("div.cl-text").filter(seen).find(e => /일자$/.test(txt(e)) && txt(e).length < 10);
    if (!lab) return boxes[0];
    const r = lab.getBoundingClientRect();
    const mine = boxes.map(b => ({ b, q: b.getBoundingClientRect() }))
      .filter(o => o.q.left >= r.right - 10 && Math.abs(o.q.top - r.top) < 26)
      .sort((a, b) => a.q.left - b.q.left);
    return mine.length ? mine[0].b : boxes[0];
  }
  const dateField = () => { const b = dateBox(); return b ? b.querySelector("div.cl-dateinput-button") : null; };

  const asKey = (s) => { const m = /(\d{4})\.(\d{1,2})\.(\d{1,2})/.exec(s || ""); return m ? `${m[1]}-${String(+m[2]).padStart(2, "0")}-${String(+m[3]).padStart(2, "0")}` : ""; };
  function shownDate() {
    const b = dateBox(), i = b && b.querySelector("input");
    const fromBox = i && asKey(i.value);
    if (fromBox) return fromBox;
    return asKey($$("div").filter(seen).map(txt).find(t => /\d{4}\.\d{1,2}\.\d{1,2}\./.test(t)));
  }

  async function setDate(key) {
    if (shownDate() === key) return;
    const icon = dateField();
    if (!icon) throw new Error("일자 달력 단추를 찾지 못했습니다.");
    clickEl(icon, "달력");
    await sleep(500);
    const day = +key.slice(8);
    const nums = $$("div").filter(e => e.children.length === 0 && seen(e) && /^\d{1,2}$/.test(txt(e)))
      .map(e => ({ e, r: e.getBoundingClientRect() }))
      .filter(o => o.r.width < 40 && o.r.height < 32)
      .sort((a, b) => (a.r.top - b.r.top) || (a.r.left - b.r.left));
    const first = nums.findIndex(o => txt(o.e) === "1");
    if (first < 0 || !nums[first + day - 1]) throw new Error("달력에서 " + day + "일을 찾지 못했습니다.");
    clickEl(nums[first + day - 1].e, day + "일");
    await sleep(400);
  }

  async function search(key) {
    clickEl(button("조회"), "조회");
    await sleep(1200);
    const ok = okOf(/시간표를 확인/);
    if (ok) { clickEl(ok, "시간표 알림 단추"); await sleep(400); }
    await until(() => { try { return scanGrid().body.size > 0; } catch (_) { return false; } }, 15000, "표가 뜨기");
    const now = shownDate();
    if (key && now && now !== key) throw new Error("날짜가 " + key + " 로 안 바뀌었습니다(지금 " + now + ").");
  }

  /* 표에서 그 번호, 그 열의 자리 */
  function spot(no, key) {
    const g = scanGrid(), row = g.body.get(no), col = g.cols.find(c => c.key === key);
    if (!row || !col) return null;
    const cell = row.cells.reduce((a, b) => Math.abs(b.cx - col.cx) < Math.abs(a.cx - col.cx) ? b : a);
    return { x: col.cx, y: row.cy, el: cell.el };
  }
  /* 그 자리를 누르면 정말 그 줄이 눌리는가(표 밖으로 가려지지 않았는가) */
  function bare(c) {
    const t = c && topAt(c.x, c.y), k = t && t.closest('div[class*="cl-grid-cell"]');
    if (!k) return false;
    const r = k.getBoundingClientRect();
    return Math.abs(r.top + r.height / 2 - c.y) <= 6;
  }

  /* 나이스 표는 27줄을 다 만들어 두고 17줄쯤만 보여 준다(2026-12-31 진단 글로 확인).
     가려진 줄은 표의 스크롤바, 휠, 번호 순서 뒤집기, 화면 굴리기를 차례로 써서 보이게 한다.
     그래도 안 보이면 멈춘다. 안 보이는 칸을 억지로 누르면 다른 학생 줄이 눌릴 수 있다. */
  let trail = [];
  async function showRow(no) {
    await needRow(no);
    const ok = () => bare(spot(no, "조회"));
    if (ok()) return;
    const first = spot(no, "조회");
    if (!first) throw new Error(no + "번 줄을 읽지 못했습니다.");
    trail = [];
    const done = (how, y) => { trail.push(how + (y ? " 됨" : " 안 됨")); return y; };
    const root = first.el.closest(".cl-grid") || first.el.parentElement;
    /* 표 안에 있는데 못 누르면 알림창이 덮은 것일 수 있다 */
    const rr = root.getBoundingClientRect(), over = topAt(first.x, first.y);
    if (over && !root.contains(over) && first.y > rr.top && first.y < rr.bottom) { await clearFront(first.el, log); if (ok()) return; }

    const bars = $$("*", root).filter(e => e.clientHeight > 40 && e.scrollHeight - e.clientHeight > 4 && /auto|scroll/.test(getComputedStyle(e).overflowY));
    for (const bar of bars) {
      const max = bar.scrollHeight - bar.clientHeight, step = Math.max(30, bar.clientHeight / 3);
      for (let y = 0; y < max + step; y += step) {
        bar.scrollTop = Math.min(y, max);
        await sleep(200);
        if (ok()) { await sleep(200); if (ok()) { done("스크롤바", true); return; } }
      }
    }
    done("스크롤바 " + bars.length + "개", false);

    const box = root.getBoundingClientRect(), mid = box.top + box.height / 2;
    for (const dir of first.y > mid ? [1, -1] : [-1, 1]) {
      for (let n = 0; n < 12; n++) {
        const x = box.left + box.width / 2, el = topAt(x, mid);
        if (!el || !root.contains(el)) break;
        el.dispatchEvent(new WheelEvent("wheel", { bubbles: true, cancelable: true, view: window, deltaY: 100 * dir, clientX: x, clientY: mid }));
        await sleep(130);
        if (ok()) { await sleep(200); if (ok()) { done("휠", true); return; } }
      }
    }
    done("휠", false);

    for (let n = 0; n < 2; n++) {
      const head = $$('div[class*="cl-grid-cell"]').filter(seen).find(e => txt(e) === "번호");
      if (!head) break;
      clickEl(head, "번호 열 머리");
      await sleep(700);
      if (ok()) { done("번호 뒤집기", true); return; }
    }
    done("번호 뒤집기", false);

    const now = spot(no, "조회");
    if (now) { now.el.scrollIntoView({ block: "center", inline: "nearest" }); await sleep(600); }
    if (done("화면 굴리기", ok())) return;
    throw new Error(no + "번 줄이 표 아래에 가려져 누르지 못했습니다. Ctrl 과 - 를 눌러 표가 마지막 번호까지 보이게 줄이고 다시 해 주세요.");
  }

  async function clickCell(no, key) {
    await showRow(no);
    const c = spot(no, key);
    if (!bare(c)) throw new Error(no + "번 " + key + " 칸이 가려져 누르지 못했습니다.");
    clickAt(c.x, c.y, key + " 칸");
  }

  const matches = (got, e, want) => !!got && got.done === e.type && got.marked.length === want.length && want.every(k => got.marked.includes(k));

  /* 한 건 넣고 그 줄을 다시 읽어 맞는지 본다. 어긋나면 저장하지 않고 멈춘다. */
  async function putOne(e, log) {
    await showRow(e.no);
    const g0 = scanGrid();
    const cols = markCols(g0);
    const p = plan(e, cols);
    if (!p) throw new Error(e.no + "번 " + e.type + ": 교시를 이 날 시간표에서 찾지 못했습니다.");
    /* 이미 똑같이 들어 있으면 다시 누르지 않는다(또 누르면 지워질 수 있다) */
    const had = readRow(g0, e.no);
    if (matches(had, e, p.want)) {
      const other = (had.memo || "").replace(/\s/g, "") !== (e.memo || "").replace(/\s/g, "");
      log("이미 들어 있어 건너뜁니다: " + e.mon + "/" + e.day + " " + e.no + "번 " + (e.name || "") + " " + e.text + (other ? " (사유 글은 다를 수 있으니 확인해 주세요)" : ""), other ? "warn" : "ok");
      return false;
    }
    await setType(e.type, log);
    setReason(e.memo);
    for (const key of p.clicks) {
      await clickCell(e.no, key);
      await sleep(900);                 // 연달아 빨리 누르면 한 칸 걸러 찍힌다
    }
    await sleep(400);
    await showRow(e.no);                // 가려진 줄은 칸이 덜 그려져 있을 수 있다
    const got = readRow(scanGrid(), e.no);
    if (!matches(got, e, p.want)) {
      throw new Error(e.no + "번 " + e.type + ": 넣은 모양이 달라 저장하지 않았습니다. 화면에서 " +
        (got ? "「" + got.done + " / " + (got.marked.join(" ") || "교시 없음") + "」" : "빈 줄") +
        " 로 보입니다. 바라던 것은 「" + e.type + " / " + p.want.join(" ") + "」 입니다.");
    }
    await save();
    log("넣었습니다: " + e.mon + "/" + e.day + " " + e.no + "번 " + (e.name || "") + " " + e.text, "ok");
    return true;
  }

  /* ---------- 화면 ---------- */
  const panel = document.createElement("div");
  panel.id = "nxAttPanel";
  panel.innerHTML = `
    <div class="nx-head">
      <b>교무수첩 출결 넣기</b>
      <button type="button" class="nx-fold" aria-label="접기">－</button>
      <button type="button" class="nx-fold nx-x" data-act="off" aria-label="닫기" title="닫기 (툴바의 확장 단추로 다시 켭니다)">×</button>
    </div>
    <div class="nx-body">
      <textarea class="nx-in" rows="5" aria-label="교무수첩에서 복사한 목록" spellcheck="false"></textarea>
      <div class="nx-row">
        <button type="button" class="nx-btn" data-act="paste">클립보드에서 읽기</button>
        <button type="button" class="nx-btn nx-main" data-act="check">무엇을 넣을지 보기</button>
      </div>
      <div class="nx-plan" hidden></div>
      <div class="nx-row nx-go" hidden>
        <button type="button" class="nx-btn" data-act="one">첫 한 건만</button>
        <button type="button" class="nx-btn nx-main" data-act="day">이 날짜만</button>
        <button type="button" class="nx-btn nx-main" data-act="all">다 넣기</button>
      </div>
      <div class="nx-log" role="log"></div>
      <div class="nx-row nx-diag" hidden><button type="button" class="nx-btn" data-act="diag">진단 글 복사</button></div>
    </div>`;
  panel.hidden = true;            /* 저장된 켜짐·꺼짐을 읽기 전에는 안 보인다 */
  document.body.appendChild(panel);

  const q = (s) => panel.querySelector(s);
  const inBox = q(".nx-in"), planBox = q(".nx-plan"), goRow = q(".nx-go"), logBox = q(".nx-log");
  let entries = [], busy = false;

  function log(msg, cls) {
    const p = document.createElement("p");
    if (cls) p.className = "nx-" + cls;
    p.textContent = msg;
    logBox.appendChild(p);
    logBox.scrollTop = logBox.scrollHeight;
  }
  /* 넣는 중에는 닫지도 못하게 한다. 닫아도 넣기는 계속 돌기 때문이다. */
  const lock = (on) => { busy = on; panel.querySelectorAll(".nx-btn, .nx-x").forEach(b => b.disabled = on); };

  function check() {
    logBox.textContent = "";
    entries = parse(inBox.value);
    const bad = entries.filter(e => e.bad);
    const good = entries.filter(e => !e.bad);
    const days = [...new Set(good.map(dateKey))].sort();
    planBox.hidden = false;
    planBox.innerHTML = "";
    if (!good.length) { planBox.textContent = "읽을 수 있는 줄이 없습니다. 수첩의 「나이스 올리기용 복사」 글을 그대로 붙여 주세요."; goRow.hidden = true; return; }
    const h = document.createElement("p");
    h.innerHTML = `<b>${good.length}건</b>, ${days.length}일 (${days.map(d => +d.slice(5, 7) + "/" + +d.slice(8)).join(", ")})`;
    planBox.appendChild(h);
    const ul = document.createElement("ul");
    for (const e of good) {
      const li = document.createElement("li");
      li.textContent = `${e.mon}/${e.day}  ${e.no}번 ${e.name || ""}  ${e.text}`;
      ul.appendChild(li);
    }
    planBox.appendChild(ul);
    for (const e of bad) log(`${e.mon}/${e.day} ${e.no}번 ${e.name || ""}: ${e.bad} (건너뜁니다)`, "warn");
    goRow.hidden = false;
  }

  async function run(list) {
    if (busy) return;
    lock(true);
    notes = ""; trail = []; q(".nx-diag").hidden = true;
    let done = 0, skipped = 0;
    try {
      const days = [...new Set(list.map(dateKey))].sort();
      for (const d of days) {
        const mine = list.filter(e => dateKey(e) === d);
        log(`${+d.slice(5, 7)}/${+d.slice(8)} 로 갑니다 (${mine.length}건)`);
        if (shownDate() !== d) { await setDate(d); await search(d); }
        else { await search(d); }
        for (const e of mine) { if (await putOne(e, log)) done++; else skipped++; }
      }
      log(`끝났습니다. ${done}건 넣었습니다.${skipped ? " " + skipped + "건은 이미 있어 건너뛰었습니다." : ""} 화면에서 한 번 확인해 주세요.`, "ok");
    } catch (err) {
      log(String(err && err.message || err), "err");
      log(`여기서 멈췄습니다. ${done}건까지는 저장됐습니다.`, "warn");
      if (!notes) try { notes = lookGrid(); } catch (_) {}
      if (notes) notes = "멈춘 곳: " + safeErr(err) + (trail.length ? "\n줄 보이기: " + trail.join(", ") : "") + "\n" + notes;
      q(".nx-diag").hidden = !notes;
    } finally { lock(false); }
  }

  panel.addEventListener("click", async (ev) => {
    const act = ev.target && ev.target.dataset && ev.target.dataset.act;
    if (act === "off") return setOn(false);
    if (ev.target.classList && ev.target.classList.contains("nx-fold")) {
      panel.classList.toggle("nx-small");
      ev.target.textContent = panel.classList.contains("nx-small") ? "＋" : "－";
      return;
    }
    if (!act) return;
    if (act === "paste") {
      try { inBox.value = await navigator.clipboard.readText(); check(); }
      catch (_) { log("클립보드를 못 읽었습니다. 칸을 누르고 Ctrl+V 로 붙여 주세요.", "warn"); }
      return;
    }
    if (act === "diag") {
      try { await navigator.clipboard.writeText(notes); log("진단 글을 복사했습니다. 학생 이름은 들어 있지 않습니다.", "ok"); }
      catch (_) { inBox.value = notes; inBox.select(); log("위 칸의 글을 Ctrl+C 로 복사해 주세요.", "warn"); }
      return;
    }
    if (act === "check") return check();
    const good = entries.filter(e => !e.bad);
    if (!good.length) return;
    if (act === "one") return run(good.slice(0, 1));
    if (act === "day") {
      const d = shownDate();
      const mine = good.filter(e => dateKey(e) === d);
      if (!mine.length) return log(`지금 화면(${d || "날짜 모름"})에 넣을 것이 없습니다.`, "warn");
      return run(mine);
    }
    if (act === "all") return run(good);
  });

  /* ---------- 켜기·끄기 ---------- */
  /* 툴바의 확장 단추로 끈다. 끈 것은 브라우저에 남아, 다시 켤 때까지 어느 나이스 화면에서도 안 뜬다. */
  function setOn(on) { panel.hidden = !on; chrome.storage.local.set({ nxOn: on }); }
  chrome.storage.local.get({ nxOn: true }, (v) => { panel.hidden = !v.nxOn; });
  chrome.runtime.onMessage.addListener((m) => { if (m === "nx-toggle") setOn(panel.hidden); });

  /* 화면을 못 찾을 때 들여다보는 손잡이. 확장 쪽에만 보이고 나이스 쪽에서는 안 보인다. */
  globalThis.__NXATT = { scanGrid, readRow, lookGrid, typeCombo, reasonInput, button, okOf, shownDate, dateField, markCols };
})();

/* =====================================================================
   Meal Mate front-end behaviour (vanilla JS, no dependencies)
   Progressive enhancement: every page and form works without this file.
   With it: no full page reloads, toasts, confirmation dialogs, loading
   states, live validation, sortable / searchable tables, live recipe
   scaling and dynamic ingredient rows.
   ===================================================================== */
(() => {
  'use strict';
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => Array.from(r.querySelectorAll(s));

  /* ---------------- toasts ---------------- */
  const ICON_OK = '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><path d="M20 6 9 17l-5-5"/></svg>';
  const ICON_ERR = '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round"><path d="M12 7v6M12 17h.01"/></svg>';
  const ICON_X = '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"><path d="M18 6 6 18M6 6l12 12"/></svg>';

  function toast(msg, type = 'ok') {
    const box = $('#toasts');
    if (!box) return;
    const el = document.createElement('div');
    el.className = 'toast' + (type === 'err' ? ' err' : '');
    el.setAttribute('role', type === 'err' ? 'alert' : 'status');
    el.innerHTML = `<span class="t-ic">${type === 'err' ? ICON_ERR : ICON_OK}</span><span class="t-msg"></span><button type="button" aria-label="Dismiss">${ICON_X}</button>`;
    el.querySelector('.t-msg').textContent = msg;
    const close = () => { el.classList.add('out'); setTimeout(() => el.remove(), 200); };
    el.querySelector('button').addEventListener('click', close);
    box.appendChild(el);
    setTimeout(close, type === 'err' ? 7000 : 4000);
  }
  function showFlash() {
    const d = $('#flash-data');
    if (!d) return;
    try { JSON.parse(d.dataset.flash || '[]').forEach(([t, m]) => toast(m, t)); } catch (_) {}
    d.dataset.flash = '[]';
  }

  /* ---------------- confirm dialog ---------------- */
  function confirmDialog(text, okLabel = 'Confirm') {
    const m = $('#confirm');
    if (!m) return Promise.resolve(window.confirm(text));
    $('#confirm-text').textContent = text;
    const yes = $('[data-confirm-yes]', m), no = $('[data-confirm-no]', m);
    yes.textContent = okLabel;
    m.hidden = false;
    const prev = document.activeElement;
    setTimeout(() => no.focus(), 10);
    return new Promise((resolve) => {
      const done = (v) => {
        m.hidden = true;
        yes.removeEventListener('click', onYes); no.removeEventListener('click', onNo);
        m.removeEventListener('click', onBg); document.removeEventListener('keydown', onKey);
        if (prev && prev.focus) prev.focus();
        resolve(v);
      };
      const onYes = () => done(true), onNo = () => done(false);
      const onBg = (e) => { if (e.target === m) done(false); };
      const onKey = (e) => { if (e.key === 'Escape') done(false); };
      yes.addEventListener('click', onYes); no.addEventListener('click', onNo);
      m.addEventListener('click', onBg); document.addEventListener('keydown', onKey);
    });
  }

  /* ---------------- loading bar ---------------- */
  function loading(on) {
    const bar = $('#loadbar'), main = $('#main');
    if (!bar) return;
    if (on) {
      bar.classList.remove('done'); void bar.offsetWidth; bar.classList.add('on');
      main && main.classList.add('loading');
    } else {
      bar.classList.remove('on'); bar.classList.add('done');
      main && main.classList.remove('loading');
    }
  }

  /* ---------------- page swapping (no full reloads) ---------------- */
  let busy = false;
  async function visit(url, opts = {}) {
    if (busy) return;
    busy = true;
    loading(true);
    try {
      const res = await fetch(url, {
        method: opts.method || 'GET',
        body: opts.body,
        headers: { 'X-Requested-With': 'fetch' },
        credentials: 'same-origin',
      });
      const html = await res.text();
      const doc = new DOMParser().parseFromString(html, 'text/html');
      const shell = doc.querySelector('.shell');
      if (!shell) { window.location.href = res.url; return; }
      const samePage = new URL(res.url).pathname === location.pathname;
      const y = window.scrollY;
      $('.shell').className = shell.className;
      $('.shell').innerHTML = shell.innerHTML;
      document.title = doc.title;
      document.body.classList.remove('nav-open');
      if (opts.push !== false && res.url !== location.href) history.pushState({}, '', res.url);
      else if (opts.replace) history.replaceState({}, '', res.url);
      if (samePage && opts.keepScroll) window.scrollTo(0, y);
      else { window.scrollTo(0, 0); const m = $('#main'); m && m.focus({ preventScroll: true }); }
      init();
    } catch (err) {
      toast('Could not reach the server. Please try again.', 'err');
    } finally {
      busy = false;
      loading(false);
    }
  }

  // Internal link clicks
  document.addEventListener('click', (e) => {
    const a = e.target.closest('a[href]');
    if (!a || e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
    if (a.target || a.hasAttribute('download') || a.dataset.noSwap !== undefined) return;
    const url = new URL(a.href, location.href);
    if (url.origin !== location.origin || !/^\/(?:pantry|recipes|recipe|recipe-new|week|lists|stores|waste|ingredients|use-first|assistant|admin)?$/.test(url.pathname)) return;
    if (url.pathname === location.pathname && url.search === location.search && url.hash) return;
    e.preventDefault();
    visit(url.href);
  });
  window.addEventListener('popstate', () => visit(location.href, { push: false }));

  /* ---------------- forms: validation, confirm, busy, submit ---------------- */
  function markInvalid(form) {
    let first = null;
    Array.from(form.elements).filter(el => el.matches('input, select, textarea')).forEach((el) => {
      if (!el.willValidate) return;
      const field = el.closest('.field');
      const ok = el.checkValidity();
      el.classList.toggle('invalid', !ok);
      if (field) {
        field.classList.toggle('invalid', !ok);
        let msg = $('.err-msg', field);
        if (!ok) {
          if (!msg) { msg = document.createElement('span'); msg.className = 'err-msg'; field.appendChild(msg); }
          msg.textContent = el.dataset.msg || el.validationMessage;
        }
      }
      if (!ok && !first) first = el;
    });
    if (first) first.focus();
    return !first;
  }
  document.addEventListener('input', (e) => {
    const el = e.target;
    if (el.classList && el.classList.contains('invalid') && el.checkValidity()) {
      el.classList.remove('invalid');
      const f = el.closest('.field'); f && f.classList.remove('invalid');
    }
  });

  document.addEventListener('submit', async (e) => {
    const form = e.target;
    if (form.dataset.noSwap !== undefined) return;
    e.preventDefault();
    if (form.dataset.jsValidate && !markInvalid(form)) return;
    const submitter = e.submitter;
    if (form.dataset.confirm) {
      const ok = await confirmDialog(form.dataset.confirm, form.dataset.confirmOk || 'Confirm');
      if (!ok) return;
    }
    const fd = new FormData(form);
    if (submitter && submitter.name) fd.append(submitter.name, submitter.value);
    const btn = submitter || $('button[type=submit], button:not([type])', form);
    btn && btn.classList.add('is-busy');
    const method = (form.getAttribute('method') || 'get').toUpperCase();
    const action = form.getAttribute('action') || location.pathname + location.search;
    if (method === 'GET') {
      const url = new URL(action, location.href);
      url.search = new URLSearchParams(fd).toString();
      await visit(url.href, { keepScroll: true });
    } else {
      await visit(new URL(action, location.href).href, { method: 'POST', body: fd, keepScroll: true });
    }
    btn && btn.classList.remove('is-busy');
  });

  /* ---------------- mobile navigation ---------------- */
  document.addEventListener('click', (e) => {
    if (e.target.closest('[data-toggle-nav]')) document.body.classList.toggle('nav-open');
    else if (e.target.closest('[data-close-nav]')) document.body.classList.remove('nav-open');
    $('[data-toggle-nav]')?.setAttribute('aria-expanded', String(document.body.classList.contains('nav-open')));
  });
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape' && document.body.classList.contains('nav-open')) { document.body.classList.remove('nav-open'); const btn = $('[data-toggle-nav]'); btn?.setAttribute('aria-expanded','false'); btn?.focus(); } });
  window.addEventListener('scroll', () => {
    const t = $('.topbar'); t && t.classList.toggle('scrolled', window.scrollY > 4);
  }, { passive: true });

  /* ---------------- sortable tables ---------------- */
  document.addEventListener('click', (e) => {
    const th = e.target.closest('th[data-sort]');
    if (!th) return;
    const table = th.closest('table'), tbody = table.tBodies[0];
    const idx = Array.from(th.parentNode.children).indexOf(th);
    const asc = th.getAttribute('aria-sort') !== 'ascending';
    $$('th[data-sort]', table).forEach((h) => h.removeAttribute('aria-sort'));
    th.setAttribute('aria-sort', asc ? 'ascending' : 'descending');
    const num = th.dataset.sort === 'num';
    const val = (tr) => {
      const td = tr.children[idx];
      const v = td ? (td.dataset.value ?? td.textContent.trim()) : '';
      return num ? (v === '' ? Infinity : parseFloat(v)) : v.toLowerCase();
    };
    Array.from(tbody.rows)
      .sort((a, b) => { const x = val(a), y = val(b); return (x > y ? 1 : x < y ? -1 : 0) * (asc ? 1 : -1); })
      .forEach((r) => tbody.appendChild(r));
  });

  /* ---------------- search + chip filters ----------------
     <div data-filter-scope>
       <input data-filter-search>        free-text search
       <button data-filter-chip="x">     filter on item's data-status
       [data-item data-search="…" data-status="…"]
       .no-match                         shown when nothing matches   */
  function applyFilter(scope) {
    const q = ($('[data-filter-search]', scope)?.value || '').trim().toLowerCase();
    const chip = $('[data-filter-chip][aria-pressed="true"]', scope);
    const st = chip ? chip.dataset.filterChip : 'all';
    let shown = 0;
    $$('[data-item]', scope).forEach((it) => {
      const text = (it.dataset.search || it.textContent).toLowerCase();
      const ok = (!q || text.includes(q)) && (st === 'all' || (it.dataset.status || '').split(' ').includes(st));
      it.classList.toggle('is-hidden', !ok);
      if (ok) shown++;
    });
    const nm = $('.no-match', scope); nm && nm.classList.toggle('show', shown === 0);
  }
  document.addEventListener('input', (e) => {
    if (e.target.matches('[data-filter-search]')) applyFilter(e.target.closest('[data-filter-scope]'));
  });
  document.addEventListener('click', (e) => {
    const chip = e.target.closest('[data-filter-chip]');
    if (!chip) return;
    const scope = chip.closest('[data-filter-scope]');
    $$('[data-filter-chip]', scope).forEach((c) => c.setAttribute('aria-pressed', c === chip ? 'true' : 'false'));
    applyFilter(scope);
  });

  /* ---------------- live recipe scaling ---------------- */
  function fmt(n) { return (Math.round(n * 100) / 100).toString(); }
  function initScaler() {
    const box = $('[data-scaler]');
    if (!box) return;
    const input = $('[data-serv-input]', box);
    const base = parseFloat(box.dataset.baseServings);
    const update = () => {
      let s = parseInt(input.value, 10);
      if (!Number.isFinite(s) || s < 1) return;
      if (s > 100) { s = 100; input.value = 100; }
      let missing = 0;
      $$('[data-need-row]').forEach((tr) => {
        const need = parseFloat(tr.dataset.baseNeed) * s / base;
        const have = parseFloat(tr.dataset.have);
        const miss = Math.max(need - have, 0);
        const unit = tr.dataset.unit;
        $('[data-need]', tr).textContent = fmt(need);
        $('[data-need]', tr).parentElement.dataset.value = need;
        const pct = need > 0 ? Math.min(100, have / need * 100) : 100;
        const bar = $('.bar', tr);
        bar.classList.toggle('red', pct < 100);
        $('.bar > span', tr).style.width = pct + '%';
        const mc = $('[data-miss]', tr);
        mc.dataset.value = miss;
        mc.innerHTML = miss > 0
          ? `<span class="missing">${fmt(miss)} <span class="unit">${unit}</span></span>`
          : '<span class="ok-mark">✓ enough</span>';
        tr.dataset.status = miss > 0 ? 'missing' : 'ok';
        if (miss > 0) missing++;
      });
      $$('[data-serv-mirror]').forEach((el) => { el.value = s; el.textContent = s; });
      const status = $('[data-cook-status]');
      if (status) {
        status.className = 'status-box ' + (missing ? 'warn' : 'ok');
        status.querySelector('b').textContent = missing ? `${missing} ingredient${missing > 1 ? 's' : ''} missing for ${s} serving${s > 1 ? 's' : ''}` : `You can cook this for ${s} serving${s > 1 ? 's' : ''} right now`;
        status.querySelector('small').textContent = missing ? 'Create a grocery list with only what you need.' : 'Everything is in your pantry.';
      }
      const gen = $('[data-generate]');
      if (gen) { gen.disabled = missing === 0; }
      const kcal = $('[data-total-kcal]');
      if (kcal) kcal.textContent = Math.round(parseFloat(kcal.dataset.perServing) * s);
      const url = new URL(location.href); url.searchParams.set('servings', s);
      history.replaceState({}, '', url);
    };
    input.addEventListener('input', update);
    $$('[data-step]', box).forEach((b) => b.addEventListener('click', () => {
      input.value = Math.max(1, Math.min(100, (parseInt(input.value, 10) || 1) + parseInt(b.dataset.step, 10)));
      update();
    }));
  }

  /* ---------------- dynamic ingredient rows (new recipe) ---------------- */
  function initRows() {
    const wrap = $('[data-rows]');
    if (!wrap) return;
    const tpl = $('#row-template');
    const renumber = () => {
      const rows = $$('.ing-row', wrap);
      rows.forEach((r) => { const b = $('[data-remove-row]', r); b.disabled = rows.length === 1; });
      const c = $('[data-row-count]'); if (c) c.textContent = rows.length;
    };
    $('[data-add-row]')?.addEventListener('click', () => {
      if ($$('.ing-row', wrap).length >= 30) { toast('A recipe can have at most 30 ingredients here.', 'err'); return; }
      wrap.appendChild(tpl.content.cloneNode(true));
      renumber();
      $$('.ing-row', wrap).pop().querySelector('select').focus();
    });
    wrap.addEventListener('click', (e) => {
      const b = e.target.closest('[data-remove-row]');
      if (!b) return;
      b.closest('.ing-row').remove();
      renumber();
    });
    renumber();
  }

  // Filter forms submit themselves when a select / checkbox changes
  document.addEventListener('change', (e) => {
    const form = e.target.closest('form[data-autosubmit]');
    if (form && e.target.matches('select, input[type=checkbox]')) form.requestSubmit();
  });

  /* ---------------- boot ---------------- */
  function init() {
    // take over validation so errors appear under each field, in our style
    $$('form').forEach((f) => { if (!f.noValidate && f.dataset.noSwap === undefined) { f.noValidate = true; f.dataset.jsValidate = '1'; } });
    showFlash();
    document.dispatchEvent(new Event('meal:page'));
    initScaler();
    initRows();
    $$('[data-filter-scope]').forEach(applyFilter);
    const t = $('.topbar'); t && t.classList.toggle('scrolled', window.scrollY > 4);
  }
  document.addEventListener('DOMContentLoaded', init);
})();

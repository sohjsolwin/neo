/* =========================== NEO AURA XR BRIDGE =========================== */
/* Connects the live NEO editor state to Android XR native SpatialPanels and  */
/* Orbiters via Capacitor's AuraXr plugin. Quietly inactive outside auraXr.   */

(function () {
  const cap = window.Capacitor;
  if (!cap) return;

  let xr = null;
  try {
    xr = (cap.Plugins && cap.Plugins.AuraXr)
      || (typeof cap.registerPlugin === 'function' ? cap.registerPlugin('AuraXr') : null);
  } catch { return; }
  if (!xr || typeof xr.isXr !== 'function') return;

  let enabled = false;
  let lastSnapshot = '';
  let syncTimer = null;
  let cachedNotesBookId = '';
  let cachedNotesText = '';
  let loadingNotesFor = '';
  let lastSel = null;
  let draggingTextActive = false;

  function currentLiveManuscriptSelection() {
    const sel = window.getSelection();
    if (!sel || !sel.rangeCount || sel.isCollapsed) return null;
    const range = sel.getRangeAt(0);
    const node = range.startContainer.nodeType === 3 ? range.startContainer.parentElement : range.startContainer;
    const body = node && node.closest ? node.closest('.chapter-body') : null;
    if (!body) return null;
    const normalized = range.cloneRange();
    if (normalized.startContainer.nodeType === 3 && normalized.startOffset === 1) {
      const sc = normalized.startContainer;
      const p = sc.parentElement && sc.parentElement.closest('.chapter-body > p');
      const txt = sc.textContent || '';
      if (p && !p.previousElementSibling && sc === p.firstChild && !/\s/.test(txt[0] || '') && !/\s/.test(txt[1] || '')) {
        normalized.setStart(sc, 0);
      }
    }
    const text = normalized.toString();
    if (!text || !text.trim()) return null;
    const holder = document.createElement('div');
    holder.appendChild(normalized.cloneContents());
    return { range: normalized, html: holder.innerHTML, text, at: Date.now() };
  }

  function captureManuscriptSelection() {
    const cur = currentLiveManuscriptSelection();
    if (cur) {
      lastSel = cur;
      return true;
    }
    return false;
  }

  function activeManuscriptSelection() {
    const live = currentLiveManuscriptSelection();
    if (live) {
      lastSel = live;
      return live;
    }
    if (lastSel && Date.now() - lastSel.at < 15000 && lastSel.range.startContainer.isConnected && lastSel.range.endContainer.isConnected) {
      return lastSel;
    }
    return null;
  }

  function restoreLastSelectionIfNeeded() {
    const sel = window.getSelection();
    if (sel && sel.rangeCount && !sel.isCollapsed) return true;
    if (!lastSel || !lastSel.range.startContainer.isConnected || !lastSel.range.endContainer.isConnected) return false;
    if (!sel) return false;
    sel.removeAllRanges();
    sel.addRange(lastSel.range);
    return true;
  }

  const EXPAND_SVG = '<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M20 4 13.5 10.5"/><path d="M14.5 4H20v5.5"/><path d="M4 20l6.5-6.5"/><path d="M9.5 20H4v-5.5"/></svg>';
  const COLLAPSE_SVG = '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M20 4 13.5 10.5"/><path d="M19 10.5h-5.5V5"/><path d="M4 20l6.5-6.5"/><path d="M5 13.5h5.5V19"/></svg>';

  function injectXrMenuRow() {
    if (!enabled) return;
    const menuWrap = document.getElementById('pocket-menu');
    const sheet = document.getElementById('pocket-menu-sheet');
    if (!menuWrap || menuWrap.hidden || !sheet) return;
    const inSpatial = document.body.classList.contains('aura-xr-spatial');
    let row = sheet.querySelector('.aura-xr-space-row');
    if (row) {
      const btns = row.querySelectorAll('button[data-xr-space]');
      btns.forEach((b) => {
        b.classList.toggle('on', (b.dataset.xrSpace === 'immersive') === inSpatial);
      });
      return;
    }
    row = document.createElement('div');
    row.className = 'pm-row aura-xr-space-row';
    const lbl = document.createElement('span');
    lbl.className = 'pm-label';
    lbl.textContent = 'Space';
    const seg = document.createElement('span');
    seg.className = 'pm-seg';
    [
      ['home', 'Home', !inSpatial, COLLAPSE_SVG],
      ['immersive', 'Immersive', inSpatial, EXPAND_SVG]
    ].forEach(([id, title, on, icon]) => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.dataset.xrSpace = id;
      btn.className = on ? 'on' : '';
      btn.innerHTML = icon + '<span>' + escHtml(title) + '</span>';
      btn.addEventListener('click', (e) => {
        e.preventDefault();
        e.stopPropagation();
        menuWrap.hidden = true;
        if (id === 'home' && typeof xr.requestHomeSpace === 'function') {
          xr.requestHomeSpace().catch(() => {});
        } else if (id === 'immersive' && typeof xr.requestFullSpace === 'function') {
          xr.requestFullSpace().catch(() => {});
        }
        scheduleSync();
      });
      seg.appendChild(btn);
    });
    row.appendChild(lbl);
    row.appendChild(seg);
    const oledBtn = sheet.querySelector('button[data-act="oled"]');
    const oledRow = oledBtn && oledBtn.closest('.pm-row');
    const actionsRow = sheet.querySelector('.pm-actions');
    if (oledRow && oledRow.parentNode === sheet) {
      oledRow.after(row);
    } else if (actionsRow && actionsRow.parentNode === sheet) {
      sheet.insertBefore(row, actionsRow);
    } else {
      sheet.appendChild(row);
    }
  }

  const htmlToPlain = (html) => {
    const tmp = document.createElement('div');
    tmp.innerHTML = html || '';
    tmp.querySelectorAll('p, div, li, br').forEach((n) => n.after('\n'));
    return (tmp.textContent || '')
      .replace(/\u00A0/g, ' ')
      .replace(/\n{3,}/g, '\n\n')
      .trim();
  };

  const escHtml = (s) => String(s || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');

  const plainToHtml = (text) => {
    const lines = String(text || '').replace(/\r\n?/g, '\n').split('\n');
    if (lines.length === 1 && lines[0] === '') return '';
    return lines.map((l) => (l === '' ? '<p><br></p>' : '<p>' + escHtml(l) + '</p>')).join('');
  };

  function chapterWords(chId) {
    if (typeof wordCache !== 'undefined' && wordCache && typeof wordCache[chId] === 'number') {
      return wordCache[chId];
    }
    if (typeof chapterHTML !== 'undefined' && chapterHTML && typeof chapterHTML[chId] === 'string' && typeof countWords === 'function') {
      const tmp = document.createElement('div');
      tmp.innerHTML = chapterHTML[chId];
      return countWords(tmp.textContent || '');
    }
    return 0;
  }

  function loadBookNotes(bookId) {
    if (!bookId || loadingNotesFor === bookId) return;
    loadingNotesFor = bookId;
    const reader = typeof auxRead === 'function'
      ? auxRead(bookId, 'notes')
      : (window.neo && window.neo.readAux ? window.neo.readAux(bookId, 'notes') : Promise.resolve(''));
    Promise.resolve(reader).then((html) => {
      if (typeof book !== 'undefined' && book && book.id === bookId) {
        cachedNotesBookId = bookId;
        cachedNotesText = htmlToPlain(html);
        scheduleSync();
      }
    }).catch(() => {}).finally(() => {
      if (loadingNotesFor === bookId) loadingNotesFor = '';
    });
  }

  function buildPayload() {
    const editor = document.getElementById('editor-view');
    const hasBook = typeof book !== 'undefined' && !!book && !!editor && !editor.hidden;
    const oledOn = !!(window.pocketOledOn && window.pocketOledOn()) && document.body.classList.contains('night');
    const showFindButton = !!(window.pocketFindBtnOn && window.pocketFindBtnOn());
    const pageTheme = (typeof library !== 'undefined' && library && library.pageTheme)
      || (document.body.classList.contains('light') ? 'light' : (document.body.classList.contains('night') ? 'night' : 'paper'));

    if (!hasBook) {
      cachedNotesBookId = '';
      cachedNotesText = '';
      return {
        inBook: false,
        bookId: '',
        bookTitle: '',
        isScript: false,
        activeTab: 'manuscript',
        wordCount: '',
        goalText: '',
        oledOn,
        showFindButton,
        pageTheme,
        tabs: [],
        chapters: [],
        cardsTitle: 'Cards',
        cards: [],
        notesPage: 'book',
        notesPages: [],
        notesSide: { mode: 'book', title: 'Across the book', chapterId: '', outlineNote: '', placeholders: [], darlings: [], chapterNotes: [] },
        sideNotes: [],
        looseCards: [],
        canAddLooseCard: false,
        notesText: '',
        stickies: [],
        darlings: [],
        hasSelection: false,
        draggingText: draggingTextActive,
        searchOpen: false,
        menuOpen: false
      };
    }

    const script = typeof isScript === 'function' && isScript();
    const tab = typeof currentTab !== 'undefined' ? String(currentTab) : 'manuscript';
    const curCh = typeof currentChapterId !== 'undefined' ? currentChapterId : null;
    const openStickies = (typeof stickies !== 'undefined' && Array.isArray(stickies))
      ? stickies.filter((s) => s && !s.resolved)
      : [];

    if (tab === 'notes') {
      const auxEd = document.getElementById('aux-editor');
      if (auxEd && auxEd.dataset.book === book.id && auxEd.dataset.kind === 'notes') {
        cachedNotesBookId = book.id;
        cachedNotesText = htmlToPlain(auxEd.innerHTML);
      }
    } else if (cachedNotesBookId !== book.id) {
      loadBookNotes(book.id);
    }

    let chapters = [];
    if (script) {
      const items = [...document.querySelectorAll('#nav-list .nav-item')];
      chapters = items.map((el, idx) => {
        const labelEl = el.querySelector('.n-label');
        const wordsEl = el.querySelector('.n-words');
        const numWords = wordsEl ? parseInt(String(wordsEl.textContent || '').replace(/[^\d]/g, ''), 10) || 0 : 0;
        return {
          id: el.dataset.sceneId || el.dataset.id || String(idx),
          label: (labelEl ? labelEl.textContent : el.textContent || '').trim(),
          title: '',
          words: numWords,
          current: el.classList.contains('current'),
          hasPlaceholder: !!el.querySelector('.n-flag, .notes-here')
        };
      });
    } else {
      const order = Array.isArray(book.chapterOrder) ? book.chapterOrder : [];
      const titles = book.chapterTitles || {};
      chapters = order.map((chId) => ({
        id: chId,
        label: typeof chapterName === 'function' ? chapterName(chId) : chId,
        title: (titles[chId] || '').trim(),
        words: chapterWords(chId),
        current: chId === curCh,
        hasPlaceholder: openStickies.some((s) => s.chapterId === chId)
      }));
    }

    const stickyList = openStickies.map((s) => ({
      id: String(s.id || ''),
      chapterId: String(s.chapterId || ''),
      chapterLabel: typeof stickyChapterLabel === 'function' ? stickyChapterLabel(s.chapterId) : '',
      text: String(s.text || '')
    }));

    const darlingItems = (typeof darlings !== 'undefined' && Array.isArray(darlings))
      ? darlings.slice(0, 80).map((d) => ({
        id: String(d.id || ''),
        text: String(d.text || htmlToPlain(d.html || '')).slice(0, 500),
        date: String(d.date || '')
      }))
      : [];

    const wordEl = document.getElementById('word-counter');
    const goalEl = document.getElementById('goal-counter');
    const searchEl = document.getElementById('searchbar');
    const menuEl = document.getElementById('pocket-menu');
    const tabs = [...document.querySelectorAll('#tabs .tab')]
      .filter((el) => !el.hidden)
      .map((el) => ({ id: String(el.dataset.tab || ''), label: String(el.textContent || '').trim() }))
      .filter((item) => item.id);

    const cardsTitle = script
      ? (typeof t === 'function' ? t('Scene cards') : 'Scene cards')
      : (typeof t === 'function' ? t('Cards') : 'Cards');
    const cards = [];
    if (tab === 'manuscript' && typeof featureOn === 'function' && featureOn('cards')) {
      const sel = window.getSelection();
      let anchor = sel && sel.rangeCount ? sel.anchorNode : null;
      if (anchor && anchor.nodeType === 3) anchor = anchor.parentElement;
      const para = anchor && anchor.closest ? anchor.closest('.chapter-body > p') : null;
      const body = para ? para.parentElement : null;
      const activeCh = body && body.closest('.chapter') ? body.closest('.chapter').dataset.id : curCh;

      if (activeCh && script) {
        let heading = para;
        while (heading && !heading.classList.contains('sp-heading')) heading = heading.previousElementSibling;
        if (heading) {
          const sid = String(heading.dataset.sceneId || '');
          cards.push({
            kind: 'scene',
            id: sid,
            chId: activeCh,
            label: heading.textContent.trim() || (typeof t === 'function' ? t('Scene') : 'Scene'),
            text: String((book.sceneNotes && book.sceneNotes[sid]) || ''),
            placeholder: typeof t === 'function' ? t('What happens in this scene?') : 'What happens in this scene?',
            current: false
          });
        }
      } else if (activeCh && Array.isArray(book.chapterOrder) && book.chapterOrder.includes(activeCh)
        && (typeof isStory !== 'function' || isStory(activeCh))) {
        const activeSecId = body && typeof sectionOf === 'function' ? sectionOf(body, para) : null;
        const chLabel = ((book.chapterTitles || {})[activeCh] || (typeof chapterName === 'function' ? chapterName(activeCh) : activeCh)).trim();
        cards.push({
          kind: 'chapter',
          id: activeCh,
          chId: activeCh,
          label: chLabel,
          text: String((book.chapterNotes && book.chapterNotes[activeCh]) || ''),
          placeholder: typeof t === 'function' ? t('What happens in this chapter?') : 'What happens in this chapter?',
          current: false
        });
        const secs = (book.sectionNotes && book.sectionNotes[activeCh]) || [];
        secs.forEach((s, i) => {
          const secLabel = typeof t === 'function' && typeof secLetter === 'function'
            ? t('Section {letter}', { letter: secLetter(i) })
            : ('Section ' + String.fromCharCode(65 + i));
          cards.push({
            kind: 'section',
            id: String(s.id || ''),
            chId: activeCh,
            label: secLabel,
            text: String(s.text || ''),
            placeholder: typeof t === 'function' ? t('What happens in this section?') : 'What happens in this section?',
            current: s.id === activeSecId
          });
        });
      }
    }

    const activeNotesPage = typeof notesPage !== 'undefined' ? String(notesPage || 'book') : 'book';
    const countWordsSafe = (txt) => (txt && typeof countWords === 'function' ? countWords(txt) : 0);
    const previewOf = (txt) => String(txt || '').replace(/\s+/g, ' ').trim().slice(0, 120);
    const notesPages = [];
    let notesSide = {
      mode: 'book',
      title: typeof t === 'function' ? t('Across the book') : 'Across the book',
      chapterId: '',
      outlineNote: '',
      placeholders: [],
      darlings: [],
      chapterNotes: []
    };

    const sideNotes = [];
    if (tab === 'manuscript') {
      const chPeeks = typeof notesPeeks !== 'undefined' && notesPeeks ? notesPeeks : {};
      const chNote = curCh && (typeof isStory !== 'function' || isStory(curCh)) ? String(chPeeks[curCh] || '').trim() : '';
      if (chNote) {
        sideNotes.push({
          page: curCh,
          label: typeof notesLabel === 'function' ? notesLabel(curCh) : curCh,
          preview: previewOf(chNote)
        });
      }
      const bookNote = String(
        (typeof notesPeeksBook !== 'undefined' && notesPeeksBook) || (cachedNotesBookId === book.id ? cachedNotesText : '') || ''
      ).trim();
      if (bookNote) {
        sideNotes.push({
          page: 'book',
          label: typeof t === 'function' ? t('The Book') : 'The Book',
          preview: previewOf(bookNote)
        });
      }
    }

    if (tab === 'notes') {
      const bookPeek = typeof notesPeeksBook !== 'undefined' ? notesPeeksBook : '';
      const chPeeks = typeof notesPeeks !== 'undefined' && notesPeeks ? notesPeeks : {};
      notesPages.push({
        id: 'book',
        label: typeof t === 'function' ? t('The Book') : 'The Book',
        words: countWordsSafe(bookPeek),
        preview: previewOf(bookPeek),
        current: activeNotesPage === 'book',
        isWritingChapter: false
      });
      const showChNotes = (chId) => (typeof featureOn === 'function' && featureOn('notesPages')) || !!chPeeks[chId];
      for (const chId of (Array.isArray(book.chapterOrder) ? book.chapterOrder : [])) {
        if ((typeof isStory === 'function' && !isStory(chId)) || !showChNotes(chId)) continue;
        const peek = chPeeks[chId] || '';
        notesPages.push({
          id: chId,
          label: typeof notesLabel === 'function' ? notesLabel(chId) : chId,
          words: countWordsSafe(peek),
          preview: previewOf(peek),
          current: activeNotesPage === chId,
          isWritingChapter: chId === curCh
        });
      }

      const orderOf = (cid) => (Array.isArray(book.chapterOrder) ? book.chapterOrder.indexOf(cid) : -1);
      const inBookStickies = openStickies.filter((s) => orderOf(s.chapterId) >= 0);
      if (activeNotesPage === 'book') {
        const chNotes = (Array.isArray(book.chapterOrder) ? book.chapterOrder : [])
          .filter((chId) => (typeof isStory !== 'function' || isStory(chId)) && String(chPeeks[chId] || '').trim())
          .map((chId) => ({
            chapterId: chId,
            label: typeof notesLabel === 'function' ? notesLabel(chId) : chId,
            preview: previewOf(chPeeks[chId])
          }));
        notesSide = {
          mode: 'book',
          title: typeof t === 'function' ? t('Across the book') : 'Across the book',
          chapterId: '',
          outlineNote: '',
          placeholders: [...inBookStickies]
            .sort((a, b) => orderOf(a.chapterId) - orderOf(b.chapterId))
            .map((s) => ({
              id: String(s.id || ''),
              chapterId: String(s.chapterId || ''),
              chapterLabel: typeof stickyChapterLabel === 'function' ? stickyChapterLabel(s.chapterId) : '',
              text: String(s.text || ''),
              canOpenChapterNotes: typeof isStory === 'function' ? isStory(s.chapterId) : true
            })),
          darlings: [],
          chapterNotes: chNotes
        };
      } else {
        const chDarlings = (typeof darlings !== 'undefined' && Array.isArray(darlings))
          ? darlings.filter((d) => d && d.chapterId === activeNotesPage && d.text).map((d) => ({
            id: String(d.id || ''),
            text: String(d.text || '').slice(0, 500)
          }))
          : [];
        notesSide = {
          mode: 'chapter',
          title: typeof t === 'function' ? t('From this chapter') : 'From this chapter',
          chapterId: activeNotesPage,
          outlineNote: String((book.chapterNotes && book.chapterNotes[activeNotesPage]) || ''),
          placeholders: inBookStickies
            .filter((s) => s.chapterId === activeNotesPage)
            .map((s) => ({
              id: String(s.id || ''),
              chapterId: String(s.chapterId || ''),
              chapterLabel: '',
              text: String(s.text || ''),
              canOpenChapterNotes: false
            })),
          darlings: chDarlings,
          chapterNotes: []
        };
      }
    }

    const looseCards = tab === 'outline'
      ? (book.looseCards || []).map((c) => {
        const heldText = c.html ? htmlToPlain(c.html) : '';
        const heldWords = c.html ? (c.words || countWordsSafe(heldText)) : 0;
        return {
          id: String(c.id || ''),
          text: String(c.text || ''),
          fallbackTitle: String(c.title || heldText.slice(0, 120)),
          heldWords
        };
      })
      : [];
    const canAddLooseCard = !!((typeof featureOn === 'function' && featureOn('cards')) || script);

    return {
      inBook: true,
      bookId: String(book.id || ''),
      bookTitle: String(book.title || ''),
      isScript: !!script,
      activeTab: tab,
      wordCount: wordEl ? String(wordEl.textContent || '').trim() : '',
      goalText: goalEl ? String(goalEl.textContent || '').trim() : '',
      oledOn,
      showFindButton,
      pageTheme,
      tabs,
      chapters,
      cardsTitle,
      cards,
      notesPage: activeNotesPage,
      notesPages,
      notesSide,
      sideNotes,
      looseCards,
      canAddLooseCard,
      notesText: cachedNotesBookId === book.id ? cachedNotesText : '',
      stickies: stickyList,
      darlings: darlingItems,
      hasSelection: !!activeManuscriptSelection(),
      draggingText: draggingTextActive,
      searchOpen: !!(searchEl && !searchEl.hidden),
      menuOpen: !!(menuEl && !menuEl.hidden)
    };
  }

  function pushSyncNow() {
    if (!enabled) return;
    try {
      const payload = buildPayload();
      const serialized = JSON.stringify(payload);
      if (serialized === lastSnapshot) return;
      lastSnapshot = serialized;
      xr.syncState(payload).catch(() => {});
    } catch { /* wait until editor initializes */ }
  }

  function scheduleSync() {
    if (!enabled) return;
    clearTimeout(syncTimer);
    syncTimer = setTimeout(pushSyncNow, 250);
  }

  window.auraXrCommand = (action, payloadJson) => {
    let payload = {};
    try { payload = payloadJson ? JSON.parse(payloadJson) : {}; } catch { payload = {}; }

    if (action === 'setSpatialMode') {
      document.body.classList.toggle('aura-xr-spatial', !!payload.spatial);
      return;
    }
    if (action === 'toggleOled') {
      const cur = !!(window.pocketOledOn && window.pocketOledOn()) && document.body.classList.contains('night');
      const next = !cur;
      if (window.pocketSetOled) window.pocketSetOled(next);
      if (next && typeof library !== 'undefined' && library && library.pageTheme !== 'night' && window.pocketMenu) {
        window.pocketMenu({ type: 'pageTheme', value: 'night' });
      }
      scheduleSync();
      return;
    }
    if (action === 'backToShelf') {
      if (typeof backToShelf === 'function') backToShelf();
      scheduleSync();
      return;
    }
    if (action === 'openSearch' || action === 'toggleSearch') {
      const searchEl = document.getElementById('searchbar');
      if (searchEl && !searchEl.hidden && typeof closeSearch === 'function') {
        closeSearch();
      } else if (typeof openSearch === 'function') {
        openSearch();
      }
      scheduleSync();
      return;
    }
    if (action === 'openMore') {
      const menuWrap = document.getElementById('pocket-menu');
      const more = document.getElementById('pocket-more');
      if (menuWrap && !menuWrap.hidden) {
        menuWrap.hidden = true;
      } else if (more) {
        more.click();
        injectXrMenuRow();
      }
      scheduleSync();
      return;
    }
    if (action === 'openStats') {
      if (typeof openStats === 'function') openStats();
      scheduleSync();
      return;
    }
    if (action === 'cycleWordCount') {
      const wc = document.getElementById('word-counter');
      if (wc) wc.click();
      pushSyncNow();
      return;
    }
    if (action === 'switchTab') {
      if (typeof switchTab === 'function' && payload.tab) switchTab(payload.tab);
      scheduleSync();
      return;
    }
    if (action === 'newChapter') {
      if (typeof newChapter === 'function') newChapter();
      scheduleSync();
      return;
    }
    if (action === 'focusChapter') {
      if (typeof switchTab === 'function' && typeof currentTab !== 'undefined' && currentTab !== 'manuscript') {
        switchTab('manuscript');
      }
      if (typeof isScript === 'function' && isScript()) {
        const items = [...document.querySelectorAll('#nav-list .nav-item')];
        const target = items.find((el, i) => (el.dataset.sceneId || el.dataset.id || String(i)) === String(payload.id));
        if (target) target.click();
      } else if (typeof focusChapter === 'function' && payload.id) {
        focusChapter(payload.id);
      }
      scheduleSync();
      return;
    }
    if (action === 'jumpSticky') {
      if (typeof switchTab === 'function' && typeof currentTab !== 'undefined' && currentTab !== 'manuscript') {
        switchTab('manuscript');
      }
      const mark = payload.id ? document.querySelector(`.ph-mark[data-sid="${CSS.escape(String(payload.id))}"]`) : null;
      if (mark) {
        mark.scrollIntoView({ behavior: 'smooth', block: 'center' });
      } else if (typeof focusChapter === 'function' && payload.chapterId) {
        focusChapter(payload.chapterId);
      }
      scheduleSync();
      return;
    }
    if (action === 'restoreDarling') {
      if (typeof restoreDarling === 'function' && payload.id) restoreDarling(payload.id);
      scheduleSync();
      return;
    }
    if (action === 'moveSelectionToDarlings') {
      restoreLastSelectionIfNeeded();
      const saved = activeManuscriptSelection();
      const text = String(payload.text || (saved && saved.text) || '');
      const html = String(payload.html || (saved && saved.html) || '');
      if (typeof moveSelectionToDarlings === 'function' && text.trim()) {
        Promise.resolve(moveSelectionToDarlings(html, text)).finally(() => {
          lastSel = null;
          scheduleSync();
        });
      }
      return;
    }
    if (action === 'darlingFromSelection') {
      restoreLastSelectionIfNeeded();
      const saved = activeManuscriptSelection();
      if (typeof moveSelectionToDarlings === 'function' && saved && saved.text.trim()) {
        Promise.resolve(moveSelectionToDarlings(saved.html, saved.text)).finally(() => {
          lastSel = null;
          scheduleSync();
        });
      } else if (typeof darlingFromKeyboard === 'function') {
        darlingFromKeyboard();
        lastSel = null;
        scheduleSync();
      }
      return;
    }
    if (action === 'saveNotes') {
      if (typeof book === 'undefined' || !book) return;
      const text = String(payload.text || '');
      const html = plainToHtml(text);
      cachedNotesBookId = book.id;
      cachedNotesText = text.trim();
      if (typeof notesPeeksBook !== 'undefined') notesPeeksBook = text.trim();
      if (typeof renderSideNotesPreview === 'function') renderSideNotesPreview();
      const key = book.id + '/notes';
      if (typeof auxPending !== 'undefined' && typeof flushAux === 'function') {
        auxPending[key] = { bookId: book.id, kind: 'notes', html, inFlight: false };
        flushAux();
      } else if (window.neo && window.neo.writeAux) {
        window.neo.writeAux(book.id, 'notes', html).catch(() => {});
      }
      const auxEd = document.getElementById('aux-editor');
      if (auxEd && auxEd.dataset.book === book.id && auxEd.dataset.kind === 'notes') {
        auxEd.innerHTML = html;
      }
      scheduleSync();
      return;
    }
    if (action === 'appendNotes') {
      appendBookNotes(payload.text);
      return;
    }
    if (action === 'focusCard') {
      if (typeof switchTab === 'function' && typeof currentTab !== 'undefined' && currentTab !== 'manuscript') {
        switchTab('manuscript');
      }
      if (payload.kind === 'chapter' && typeof goToChapterTop === 'function' && payload.id) {
        goToChapterTop(payload.id);
      } else if (payload.kind === 'section' && typeof goToSegment === 'function' && typeof chapterSegments === 'function' && payload.chId) {
        const seg = chapterSegments(payload.chId).find((s) => s.id === payload.id);
        if (seg) goToSegment(payload.chId, seg);
      } else if (payload.kind === 'scene' && typeof goToSceneHeading === 'function') {
        const h = payload.id
          ? document.querySelector(`.chapter-body p.sp-heading[data-scene-id="${CSS.escape(String(payload.id))}"]`)
          : document.querySelector('.chapter-body p.sp-heading');
        if (h) goToSceneHeading(h);
      }
      scheduleSync();
      return;
    }
    if (action === 'saveCardNote') {
      if (typeof book === 'undefined' || !book) return;
      const val = String(payload.text || '').trim();
      if (payload.kind === 'chapter' && payload.id) {
        book.chapterNotes = book.chapterNotes || {};
        book.chapterNotes[payload.id] = val;
        if (typeof notesOutlineLine === 'function') notesOutlineLine();
      } else if (payload.kind === 'section' && payload.chId && payload.id) {
        const sec = ((book.sectionNotes && book.sectionNotes[payload.chId]) || []).find((x) => x.id === payload.id);
        if (sec) sec.text = val;
        if (typeof syncGhosts === 'function') syncGhosts(payload.chId);
      } else if (payload.kind === 'scene' && payload.id) {
        book.sceneNotes = book.sceneNotes || {};
        if (val) book.sceneNotes[payload.id] = val;
        else delete book.sceneNotes[payload.id];
        if (typeof spSchedule === 'function') spSchedule();
      }
      if (typeof scheduleMetaSave === 'function') scheduleMetaSave();
      if (typeof renderNav === 'function') renderNav();
      if (typeof sideCardsUpdate === 'function') sideCardsUpdate(true);
      scheduleSync();
      return;
    }
    if (action === 'resolveSticky') {
      if (typeof resolveSticky === 'function' && payload.id) resolveSticky(payload.id);
      scheduleSync();
      return;
    }
    if (action === 'saveSticky') {
      if (typeof stickies !== 'undefined' && Array.isArray(stickies) && payload.id) {
        const s = stickies.find((x) => x && x.id === payload.id);
        if (s) {
          s.text = String(payload.text || '');
          if (typeof scheduleStickiesSave === 'function') scheduleStickiesSave();
          if (typeof renderStickies === 'function') renderStickies();
          scheduleSync();
        }
      }
      return;
    }
    if (action === 'insertPlaceholder') {
      if (typeof insertPlaceholderFromPane === 'function') insertPlaceholderFromPane();
      else if (typeof insertPlaceholder === 'function') insertPlaceholder();
      if (document.body.classList.contains('aura-xr-spatial')) {
        const pane = document.getElementById('side-pane');
        if (pane) {
          pane.classList.remove('open');
          pane.dataset.clickedOpen = '0';
          if (document.activeElement && document.activeElement.closest && document.activeElement.closest('#side-pane')) {
            document.activeElement.blur();
          }
        }
      }
      pushSyncNow();
      return;
    }
    if (action === 'openNotesPage') {
      if (payload.page) {
        if (typeof jumpToNotesPage === 'function') jumpToNotesPage(payload.page);
        else {
          if (typeof switchTab === 'function' && typeof currentTab !== 'undefined' && currentTab !== 'notes') {
            switchTab('notes');
          }
          if (typeof openNotesPage === 'function') openNotesPage(payload.page);
        }
      }
      pushSyncNow();
      return;
    }
    if (action === 'copyToNotes') {
      const txt = String(payload.text || '');
      if (txt) {
        if (typeof copyToNotes === 'function') copyToNotes(txt);
        else appendBookNotes(txt);
      }
      scheduleSync();
      return;
    }
    if (action === 'addLooseCard') {
      if (typeof book !== 'undefined' && book) {
        (book.looseCards = book.looseCards || []).push({ id: 'lc-' + Date.now().toString(36), text: '' });
        if (typeof scheduleMetaSave === 'function') scheduleMetaSave();
        if (typeof renderLooseCards === 'function') renderLooseCards();
        pushSyncNow();
      }
      return;
    }
    if (action === 'saveLooseCard') {
      if (typeof saveLooseCard === 'function' && payload.id) {
        saveLooseCard(payload.id, String(payload.text || '').trim());
        if (typeof renderLooseCards === 'function') renderLooseCards();
      }
      scheduleSync();
      return;
    }
    if (action === 'removeLooseCard') {
      if (typeof removeLooseCard === 'function' && payload.id) {
        Promise.resolve(removeLooseCard(payload.id)).finally(() => scheduleSync());
      }
      return;
    }
    if (action === 'reorderChapter') {
      if (typeof book === 'undefined' || !book || !Array.isArray(book.chapterOrder)) return;
      if (typeof isScript === 'function' && isScript()) return;
      const chId = String(payload.id || '');
      const from = book.chapterOrder.indexOf(chId);
      const rawTo = Number(payload.toIndex);
      if (from === -1 || !Number.isFinite(rawTo)) return;
      const to = Math.max(0, Math.min(book.chapterOrder.length - 1, Math.round(rawTo)));
      if (from === to) return;
      if (typeof snapshotStructure === 'function') snapshotStructure('chapter reorder');
      book.chapterOrder = book.chapterOrder.filter((c) => c !== chId);
      book.chapterOrder.splice(to, 0, chId);
      Promise.resolve(typeof saveMeta === 'function' ? saveMeta() : null).then(() => {
        if (typeof renderChapters === 'function') renderChapters();
        if (typeof currentTab !== 'undefined' && currentTab === 'outline' && typeof renderOutline === 'function') renderOutline();
        scheduleSync();
      }).catch(() => {});
    }
  };

  function activeNotesTargetPage() {
    const chId = typeof currentChapterId !== 'undefined' ? currentChapterId : null;
    if (chId && typeof notesPageOk === 'function' && notesPageOk(chId)) return chId;
    return 'book';
  }

  async function appendBookNotes(rawText) {
    if (typeof book === 'undefined' || !book) return { ok: false, targetPage: 'book' };
    const snippet = String(rawText || '').trim();
    if (!snippet) return { ok: false, targetPage: 'book' };
    const targetPage = activeNotesTargetPage();
    const kind = typeof notesKind === 'function'
      ? notesKind(targetPage)
      : (targetPage === 'book' ? 'notes' : 'notes-' + targetPage);
    const auxEd = document.getElementById('aux-editor');
    let existingHtml = '';
    if (auxEd && auxEd.dataset.book === book.id && auxEd.dataset.kind === kind) {
      existingHtml = auxEd.innerHTML;
    } else {
      try {
        existingHtml = await Promise.resolve(
          typeof readNotesPage === 'function'
            ? readNotesPage(book.id, targetPage)
            : (typeof auxRead === 'function'
              ? auxRead(book.id, kind)
              : (window.neo && window.neo.readAux ? window.neo.readAux(book.id, kind) : ''))
        );
      } catch {
        existingHtml = (targetPage === 'book' && cachedNotesBookId === book.id) ? plainToHtml(cachedNotesText) : '';
      }
    }
    const cleanExisting = String(existingHtml || '').replace(/(<p>\s*<br\s*\/?>\s*<\/p>\s*)+$/i, '').trim();
    const hasExistingText = !!htmlToPlain(cleanExisting);
    const addHtml = plainToHtml(snippet);
    const nextHtml = hasExistingText ? (cleanExisting + addHtml) : addHtml;
    const nextPlain = htmlToPlain(nextHtml);

    if (targetPage === 'book') {
      cachedNotesBookId = book.id;
      cachedNotesText = nextPlain;
      if (typeof notesPeeksBook !== 'undefined') notesPeeksBook = nextPlain;
    } else if (typeof notesPeeks !== 'undefined' && notesPeeks) {
      notesPeeks[targetPage] = nextPlain;
    }

    const key = book.id + '/' + kind;
    if (typeof auxPending !== 'undefined' && typeof flushAux === 'function') {
      auxPending[key] = { bookId: book.id, kind, html: nextHtml, inFlight: false };
      flushAux();
    } else if (window.neo && window.neo.writeAux) {
      window.neo.writeAux(book.id, kind, nextHtml).catch(() => {});
    }
    if (auxEd && auxEd.dataset.book === book.id && auxEd.dataset.kind === kind) {
      auxEd.innerHTML = nextHtml;
    }
    if (typeof renderNotesNav === 'function' && typeof currentTab !== 'undefined' && currentTab === 'notes') {
      renderNotesNav();
    }
    if (typeof renderSideNotesPreview === 'function') renderSideNotesPreview();
    scheduleSync();
    return { ok: true, targetPage };
  }

  xr.isXr().then((res) => {
    if (!res || !res.supported) return;
    enabled = true;
    document.body.classList.add('aura-xr-ready');
    document.body.classList.toggle('aura-xr-spatial', !!res.spatial);

    // Default to pure-black transparent OST optics on Aura's first launch.
    try {
      if (localStorage.getItem('pocket-oled') === null && window.pocketSetOled) {
        window.pocketSetOled(true);
      }
    } catch { /* ignore */ }

    const obs = new MutationObserver(() => {
      injectXrMenuRow();
      scheduleSync();
    });
    ['editor-view', 'nav-pane', 'side-pane', 'word-counter', 'goal-counter', 'tabs', 'searchbar', 'pocket-menu', 'pocket-find', 'aux-editor'].forEach((id) => {
      const el = document.getElementById(id);
      if (el) obs.observe(el, { childList: true, subtree: true, attributes: true, characterData: true });
    });
    obs.observe(document.body, { attributes: true, attributeFilter: ['class'] });
    const WORD_CHAR = /[^\s.,;:!?()[\]"'“”‘’—–-]/;
    const isSpatial = () => document.body.classList.contains('aura-xr-spatial');

    function pointInSelection(x, y, selObj) {
      if (!selObj || !selObj.range) return false;
      const rects = [...selObj.range.getClientRects()].filter((rc) => rc.width > 0 && rc.height > 0);
      return rects.some((rc) => {
        const inset = (rects.length === 1 && rc.width > 24) ? 5 : 0;
        return x >= rc.left + inset && x <= rc.right - inset && y >= rc.top && y <= rc.bottom;
      });
    }

    function rectHit(el, x, y, padX, padTop, padBottom) {
      if (!el) return false;
      const r = el.getBoundingClientRect();
      if (!r.width || !r.height) return false;
      return x >= r.left - padX && x <= r.right + padX && y >= r.top - padTop && y <= r.bottom + padBottom;
    }

    function caretFromPointInChapters(x, y) {
      if (!document.caretRangeFromPoint) return null;
      const r = document.caretRangeFromPoint(x, y);
      if (!r) return null;
      const node = r.startContainer.nodeType === 3 ? r.startContainer.parentElement : r.startContainer;
      if (!node || !node.closest || !node.closest('#chapters .chapter-body')) return null;
      return r;
    }

    function expandWordRange(caretRange) {
      if (!caretRange || caretRange.startContainer.nodeType !== 3) return caretRange;
      const node = caretRange.startContainer;
      const text = node.textContent || '';
      let s = caretRange.startOffset;
      let e = caretRange.startOffset;
      if (s > 0 && (s >= text.length || !WORD_CHAR.test(text[s])) && WORD_CHAR.test(text[s - 1])) s--;
      e = s;
      while (s > 0 && WORD_CHAR.test(text[s - 1])) s--;
      while (e < text.length && WORD_CHAR.test(text[e])) e++;
      const out = document.createRange();
      out.setStart(node, s);
      out.setEnd(node, e);
      return out;
    }

    function ensureHandles() {
      let startH = document.querySelector('.aura-sel-handle.start');
      let endH = document.querySelector('.aura-sel-handle.end');
      if (!startH) {
        startH = document.createElement('div');
        startH.className = 'aura-sel-handle start';
        startH.hidden = true;
        startH.innerHTML = '<div class="aura-sel-drop"></div>';
        document.body.appendChild(startH);
      }
      if (!endH) {
        endH = document.createElement('div');
        endH.className = 'aura-sel-handle end';
        endH.hidden = true;
        endH.innerHTML = '<div class="aura-sel-drop"></div>';
        document.body.appendChild(endH);
      }
      return [startH, endH];
    }

    function hideSelectionHandles() {
      document.querySelectorAll('.aura-sel-handle').forEach((h) => { h.hidden = true; });
    }

    function updateSelectionHandles() {
      if (!isSpatial() || drag || (typeof currentTab !== 'undefined' && currentTab !== 'manuscript')) {
        hideSelectionHandles();
        return;
      }
      const curSel = currentLiveManuscriptSelection();
      if (!curSel) {
        hideSelectionHandles();
        return;
      }
      const rects = [...curSel.range.getClientRects()].filter((rc) => rc.width > 0 && rc.height > 0);
      if (!rects.length) {
        hideSelectionHandles();
        return;
      }
      const [startH, endH] = ensureHandles();
      const first = rects[0];
      const last = rects[rects.length - 1];
      startH.style.left = (first.left - 16) + 'px';
      startH.style.top = (first.bottom - 2) + 'px';
      startH.hidden = false;
      endH.style.left = (last.right - 16) + 'px';
      endH.style.top = (last.bottom - 2) + 'px';
      endH.hidden = false;
    }

    function setOrderedRange(a, b) {
      const sel = window.getSelection();
      if (!sel || !a || !b) return;
      const forward = a.compareBoundaryPoints(Range.START_TO_START, b) <= 0;
      const first = forward ? a : b;
      const last = forward ? b : a;
      const merged = document.createRange();
      merged.setStart(first.startContainer, first.startOffset);
      merged.setEnd(last.endContainer, last.endOffset);
      sel.removeAllRanges();
      sel.addRange(merged);
      captureManuscriptSelection();
      updateSelectionHandles();
      scheduleSync();
    }

    let drag = null;
    let selGesture = null;
    let handleDrag = null;
    let lpTimer = null;
    let suppressNextClick = false;

    function clearLpTimer() {
      if (lpTimer) {
        clearTimeout(lpTimer);
        lpTimer = null;
      }
    }

    function createDropOverlay(selText) {
      hideSelectionHandles();
      const targetPage = activeNotesTargetPage();
      const notesSub = targetPage === 'book' ? 'Copy passage into book notes' : 'Copy passage into chapter notes';
      const chip = document.createElement('div');
      chip.className = 'aura-drag-chip';
      chip.textContent = selText.trim().replace(/\s+/g, ' ');

      const dock = document.createElement('div');
      dock.className = 'aura-drop-dock';
      const notesTile = document.createElement('div');
      notesTile.className = 'aura-drop-tile';
      notesTile.dataset.drop = 'notes';
      notesTile.innerHTML = '<div class="aura-drop-title">Drop to Notes</div><div class="aura-drop-sub">' + notesSub + '</div>';

      const darlingsTile = document.createElement('div');
      darlingsTile.className = 'aura-drop-tile';
      darlingsTile.dataset.drop = 'darlings';
      darlingsTile.innerHTML = '<div class="aura-drop-title">Drop to Darlings</div><div class="aura-drop-sub">Set aside without losing a word</div>';

      dock.append(notesTile, darlingsTile);
      document.body.append(dock, chip);
      document.body.classList.add('aura-dragging-text');
      draggingTextActive = true;
      pushSyncNow();
      return { chip, dock, notesTile, darlingsTile };
    }

    function updateDragTarget(x, y) {
      if (!drag || !drag.ui) return;
      drag.ui.chip.style.left = x + 'px';
      drag.ui.chip.style.top = y + 'px';

      const spatial = isSpatial();
      const notesTab = !spatial ? document.querySelector('#bottombar .tab[data-tab="notes"]') : null;
      const darlingsTab = !spatial ? document.querySelector('#bottombar .tab.darlings') : null;

      let target = null;
      if (rectHit(drag.ui.notesTile, x, y, 28, 28, 28) || rectHit(notesTab, x, y, 12, 30, 8)) {
        target = 'notes';
      } else if (rectHit(drag.ui.darlingsTile, x, y, 28, 28, 28) || rectHit(darlingsTab, x, y, 12, 30, 8)) {
        target = 'darlings';
      }

      drag.hoverTarget = target;
      drag.ui.notesTile.classList.toggle('hover', target === 'notes');
      drag.ui.darlingsTile.classList.toggle('hover', target === 'darlings');
      if (notesTab) notesTab.classList.toggle('aura-drop-hover', target === 'notes');
      if (darlingsTab) darlingsTab.classList.toggle('aura-drop-hover', target === 'darlings');
    }

    function clearDragUi() {
      draggingTextActive = false;
      document.body.classList.remove('aura-dragging-text');
      if (drag && drag.ui) {
        drag.ui.chip.remove();
        drag.ui.dock.remove();
      }
      document.querySelectorAll('#bottombar .tab.aura-drop-hover').forEach((el) => el.classList.remove('aura-drop-hover'));
      pushSyncNow();
    }

    document.addEventListener('contextmenu', (e) => {
      if (isSpatial() && e.target && e.target.closest && e.target.closest('.chapter-body')) {
        e.preventDefault();
      }
    }, true);

    document.addEventListener('touchstart', (e) => {
      if (e.touches.length !== 1) return;
      if (typeof currentTab !== 'undefined' && currentTab !== 'manuscript') return;
      const tTouch = e.touches[0];
      if (tTouch.target && tTouch.target.closest && tTouch.target.closest('.aura-sel-handle')) {
        e.preventDefault();
        return;
      }
      const body = tTouch.target && tTouch.target.closest ? tTouch.target.closest('.chapter-body') : null;
      if (!body) return;
      const curSel = currentLiveManuscriptSelection();
      if (curSel && pointInSelection(tTouch.clientX, tTouch.clientY, curSel)) {
        e.preventDefault();
      }
    }, { capture: true, passive: false });

    document.addEventListener('touchmove', (e) => {
      if ((selGesture && selGesture.active) || handleDrag || (drag && drag.active)) {
        e.preventDefault();
      }
    }, { capture: true, passive: false });

    document.addEventListener('pointerdown', (e) => {
      clearLpTimer();
      drag = null;
      selGesture = null;
      handleDrag = null;
      if (e.button !== 0) return;
      if (typeof currentTab !== 'undefined' && currentTab !== 'manuscript') return;

      const handleEl = e.target && e.target.closest ? e.target.closest('.aura-sel-handle') : null;
      if (handleEl && isSpatial()) {
        const curSel = currentLiveManuscriptSelection();
        if (!curSel) return;
        e.preventDefault();
        e.stopPropagation();
        const fixed = curSel.range.cloneRange();
        fixed.collapse(handleEl.classList.contains('end'));
        handleDrag = { pointerId: e.pointerId, fixed };
        try { document.documentElement.setPointerCapture(e.pointerId); } catch { /* ignore */ }
        return;
      }

      const body = e.target && e.target.closest ? e.target.closest('.chapter-body') : null;
      if (!body) return;

      const curSel = currentLiveManuscriptSelection();
      if (curSel && pointInSelection(e.clientX, e.clientY, curSel)) {
        e.preventDefault();
        drag = {
          pointerId: e.pointerId,
          startX: e.clientX,
          startY: e.clientY,
          active: false,
          sel: curSel,
          hoverTarget: null,
          ui: null
        };
        try { document.documentElement.setPointerCapture(e.pointerId); } catch { /* ignore */ }
        return;
      }

      if (isSpatial()) {
        const anchor = caretFromPointInChapters(e.clientX, e.clientY);
        if (!anchor) return;
        const sg = {
          pointerId: e.pointerId,
          startX: e.clientX,
          startY: e.clientY,
          active: false,
          snapWord: false,
          anchor
        };
        selGesture = sg;
        lpTimer = setTimeout(() => {
          if (selGesture !== sg || sg.active) return;
          sg.active = true;
          sg.snapWord = true;
          sg.anchor = expandWordRange(sg.anchor);
          suppressNextClick = true;
          setOrderedRange(sg.anchor, sg.anchor);
          pushSyncNow();
        }, 240);
      }
    }, true);

    document.addEventListener('pointermove', (e) => {
      if (handleDrag && e.pointerId === handleDrag.pointerId) {
        e.preventDefault();
        const cur = caretFromPointInChapters(e.clientX, e.clientY - 14);
        if (cur) setOrderedRange(handleDrag.fixed, cur);
        return;
      }

      if (selGesture && e.pointerId === selGesture.pointerId) {
        const dist = Math.hypot(e.clientX - selGesture.startX, e.clientY - selGesture.startY);
        if (!selGesture.active) {
          if (dist <= 8) return;
          clearLpTimer();
          selGesture.active = true;
          suppressNextClick = true;
          try { document.documentElement.setPointerCapture(e.pointerId); } catch { /* ignore */ }
        }
        e.preventDefault();
        const cur = caretFromPointInChapters(e.clientX, e.clientY);
        if (cur) {
          const targetRange = selGesture.snapWord ? expandWordRange(cur) : cur;
          setOrderedRange(selGesture.anchor, targetRange);
        }
        return;
      }

      if (!drag || e.pointerId !== drag.pointerId) return;
      const dx = e.clientX - drag.startX;
      const dy = e.clientY - drag.startY;
      if (!drag.active) {
        if (Math.hypot(dx, dy) <= 10) return;
        drag.active = true;
        lastSel = drag.sel;
        suppressNextClick = true;
        drag.ui = createDropOverlay(drag.sel.text);
      }
      e.preventDefault();
      updateDragTarget(e.clientX, e.clientY);
    }, { capture: true, passive: false });

    function finishPointer(e) {
      clearLpTimer();
      if (handleDrag && (!e || e.pointerId === undefined || e.pointerId === handleDrag.pointerId)) {
        const pid = handleDrag.pointerId;
        handleDrag = null;
        try { document.documentElement.releasePointerCapture(pid); } catch { /* ignore */ }
        captureManuscriptSelection();
        updateSelectionHandles();
        pushSyncNow();
        return;
      }

      if (selGesture && (!e || e.pointerId === undefined || e.pointerId === selGesture.pointerId)) {
        const sg = selGesture;
        selGesture = null;
        if (sg.active) {
          try { document.documentElement.releasePointerCapture(sg.pointerId); } catch { /* ignore */ }
          suppressNextClick = true;
          setTimeout(() => { suppressNextClick = false; }, 120);
          captureManuscriptSelection();
          updateSelectionHandles();
          pushSyncNow();
        }
        return;
      }

      if (!drag || (e && e.pointerId !== undefined && e.pointerId !== drag.pointerId)) return;
      const cur = drag;
      drag = null;
      draggingTextActive = false;
      try { document.documentElement.releasePointerCapture(cur.pointerId); } catch { /* ignore */ }
      document.body.classList.remove('aura-dragging-text');
      if (cur.ui) {
        cur.ui.chip.remove();
        cur.ui.dock.remove();
      }
      document.querySelectorAll('#bottombar .tab.aura-drop-hover').forEach((el) => el.classList.remove('aura-drop-hover'));
      pushSyncNow();

      if (!cur.active) {
        if (e && e.type === 'pointerup' && document.caretRangeFromPoint) {
          const caret = document.caretRangeFromPoint(e.clientX, e.clientY);
          const sel = window.getSelection();
          if (caret && sel) {
            caret.collapse(true);
            sel.removeAllRanges();
            sel.addRange(caret);
          }
        }
        hideSelectionHandles();
        return;
      }

      suppressNextClick = true;
      setTimeout(() => { suppressNextClick = false; }, 120);
      if (!e || e.type !== 'pointerup' || !cur.hoverTarget) {
        updateSelectionHandles();
        return;
      }

      if (cur.hoverTarget === 'darlings') {
        lastSel = cur.sel;
        restoreLastSelectionIfNeeded();
        if (typeof moveSelectionToDarlings === 'function' && cur.sel.text.trim()) {
          Promise.resolve(moveSelectionToDarlings(cur.sel.html, cur.sel.text)).finally(() => {
            lastSel = null;
            hideSelectionHandles();
            scheduleSync();
          });
        }
      } else if (cur.hoverTarget === 'notes') {
        Promise.resolve(appendBookNotes(cur.sel.text)).then((res) => {
          if (res && res.ok && typeof toast === 'function') {
            toast(res.targetPage === 'book'
              ? (typeof t === 'function' ? t('Copied to Notes') : 'Copied to Notes')
              : (typeof t === 'function' ? t('Copied to chapter notes') : 'Copied to chapter notes'));
          }
        }).catch(() => {});
        updateSelectionHandles();
      }
    }

    document.addEventListener('pointerup', finishPointer, true);
    document.addEventListener('pointercancel', (e) => {
      clearDragUi();
      finishPointer(e);
    }, true);

    const scrollerEl = document.getElementById('paper-scroll');
    if (scrollerEl) {
      scrollerEl.addEventListener('scroll', updateSelectionHandles, { passive: true });
    }

    document.addEventListener('selectionchange', () => {
      const ae = document.activeElement;
      if (captureManuscriptSelection()) {
        updateSelectionHandles();
        scheduleSync();
      } else if (ae && ae.closest && ae.closest('.chapter-body')) {
        hideSelectionHandles();
        if (lastSel) {
          lastSel = null;
          scheduleSync();
        }
      }
    });
    document.addEventListener('input', () => {
      lastSel = null;
      hideSelectionHandles();
      scheduleSync();
    }, true);
    document.addEventListener('click', (e) => {
      if (suppressNextClick) {
        suppressNextClick = false;
        e.preventDefault();
        e.stopPropagation();
        return;
      }
      const ed = e.target && e.target.closest ? e.target.closest('.chapter-body') : null;
      if (ed && !captureManuscriptSelection()) lastSel = null;
      scheduleSync();
    }, true);
    setInterval(() => {
      if (typeof book !== 'undefined' && book) pushSyncNow();
    }, 1500);

    pushSyncNow();
  }).catch(() => { /* not on auraXr */ });
})();

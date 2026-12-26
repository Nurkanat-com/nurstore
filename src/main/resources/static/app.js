'use strict';
const $ = s => document.querySelector(s);
const state = {
  me: null, featured: [], slide: 0, owned: new Set(), installed: new Set(),
  installing: new Map(), savedCard: null, chatTimer: null, chatFriendId: null, qrTimer: null,
  lang: localStorage.getItem('nurstore_lang') || 'ru',
  theme: localStorage.getItem('nurstore_theme') || 'dark'
};

const I18N = {
  ru: {
    login: 'Войти', register: 'Регистрация', logout: 'Выйти',
    nav_store: 'МАГАЗИН', nav_library: 'БИБЛИОТЕКА', nav_community: 'СООБЩЕСТВО',
    nav_profile: 'МОЙ ПРОФИЛЬ', nav_admin: 'АДМИН-ПАНЕЛЬ',
    hero_title: 'ЧЁРНАЯ ПЯТНИЦА', hero_sub: 'Скидки до 70% на сотни игр',
    age_notice: 'Включён режим 18-: игры с рейтингом 18+ скрыты',
    featured_title: 'Популярное и рекомендуемое', topup_btn: 'Пополнить кошелёк',
    search_ph: 'Поиск по названию...', all_genres: 'Все жанры', up_to: 'до', price_ph: 'цена, ₸',
    sort_rec: 'Рекомендуемые', sort_disc: 'Размер скидки', sort_asc: 'Цена: по возрастанию', sort_desc: 'Цена: по убыванию',
    not_found: 'По вашему запросу ничего не найдено.', free: 'Бесплатно', in_lib: 'В библиотеке',
    lib_title: 'Моя библиотека', orders_title: 'История покупок и PDF-чеки',
    comm_title: 'Сообщество NurStore', comm_sub: 'Находите игроков, общайтесь в личном чате, просматривайте библиотеки и отзывы.',
    tab_players: 'Игроки', tab_friends: 'Мои друзья и чат', tab_reviews: 'Лента отзывов',
    player_search_ph: 'Поиск игрока по нику, имени или фамилии...',
    admin_title: 'Панель администратора NurStore', admin_sub: 'Управление ценами, скидками, путями запуска игр и блокировка аккаунтов.',
    admin_add_game: '+ Добавить новую игру', admin_games_h: 'Управление играми, ценами и .exe файлами',
    admin_users_h: 'Управление пользователями и баны', admin_user_ph: 'Поиск пользователя по логину или email...',
    chat_btn: 'Чат', chat_ph: 'Напишите сообщение другу...', send_btn: 'Отправить',
    found_cnt: 'Найдено продуктов: ', install_btn: 'Установить игру', play_btn: 'Запустить'
  },
  kz: {
    login: 'Кіру', register: 'Тіркелу', logout: 'Шығу',
    nav_store: 'ДҮКЕН', nav_library: 'КІТАПХАНА', nav_community: 'ҚАУЫМДАСТЫҚ',
    nav_profile: 'МЕНІҢ ПРОФИЛІМ', nav_admin: 'ӘКІМШІ ПАНЕЛІ',
    hero_title: 'ҚАРА ЖҰМА', hero_sub: 'Жүздеген ойындарға 70%-ға дейін жеңілдіктер',
    age_notice: '18- режимі қосулы: 18+ ойындары жасырылған',
    featured_title: 'Танымал және ұсынылатын', topup_btn: 'Әмиянды толтыру',
    search_ph: 'Атауы бойынша іздеу...', all_genres: 'Барлық жанрлар', up_to: 'дейін', price_ph: 'бағасы, ₸',
    sort_rec: 'Ұсынылатын', sort_disc: 'Жеңілдік мөлшері', sort_asc: 'Бағасы: өсу ретімен', sort_desc: 'Бағасы: кему ретімен',
    not_found: 'Сұранысыңыз бойынша ештеңе табылмады.', free: 'Тегін', in_lib: 'Кітапханада бар',
    lib_title: 'Менің кітапханам', orders_title: 'Сатып алу тарихы және PDF-чектер',
    comm_title: 'NurStore қауымдастығы', comm_sub: 'Ойыншыларды табыңыз, жеке чатта сөйлесіңіз, кітапханалар мен пікірлерді қараңыз.',
    tab_players: 'Ойыншылар', tab_friends: 'Достарым және чат', tab_reviews: 'Пікірлер таспасы',
    player_search_ph: 'Ойыншыны нигі немесе аты бойынша іздеу...',
    admin_title: 'NurStore әкімші панелі', admin_sub: 'Бағаларды, жеңілдіктерді, ойын жолдарын басқару және аккаунттарды бұғаттау.',
    admin_add_game: '+ Жаңа ойын қосу', admin_games_h: 'Ойындарды, бағаларды және .exe файлдарды басқару',
    admin_users_h: 'Пайдаланушыларды басқару және бандар', admin_user_ph: 'Логин немесе email бойынша іздеу...',
    chat_btn: 'Чат', chat_ph: 'Досыңызға хабарлама жазыңыз...', send_btn: 'Жіберу',
    found_cnt: 'Табылған өнімдер: ', install_btn: 'Ойынды орнату', play_btn: 'Іске қосу'
  },
  en: {
    login: 'Sign In', register: 'Sign Up', logout: 'Log Out',
    nav_store: 'STORE', nav_library: 'LIBRARY', nav_community: 'COMMUNITY',
    nav_profile: 'MY PROFILE', nav_admin: 'ADMIN PANEL',
    hero_title: 'BLACK FRIDAY', hero_sub: 'Up to 70% off on hundreds of games',
    age_notice: 'Under-18 mode enabled: 18+ rated games are hidden',
    featured_title: 'Featured & Recommended', topup_btn: 'Top Up Wallet',
    search_ph: 'Search by title...', all_genres: 'All genres', up_to: 'up to', price_ph: 'price, ₸',
    sort_rec: 'Recommended', sort_disc: 'Discount size', sort_asc: 'Price: low to high', sort_desc: 'Price: high to low',
    not_found: 'No results found for your query.', free: 'Free', in_lib: 'In Library',
    lib_title: 'My Library', orders_title: 'Purchase History & PDF Receipts',
    comm_title: 'NurStore Community', comm_sub: 'Find players, chat privately with friends, browse libraries and reviews.',
    tab_players: 'Players', tab_friends: 'Friends & Chat', tab_reviews: 'Reviews Feed',
    player_search_ph: 'Search player by nickname or name...',
    admin_title: 'NurStore Admin Panel', admin_sub: 'Manage prices, discounts, game paths, and user bans.',
    admin_add_game: '+ Add New Game', admin_games_h: 'Manage Games, Prices & .exe Paths',
    admin_users_h: 'Manage Users & Bans', admin_user_ph: 'Search user by login or email...',
    chat_btn: 'Chat', chat_ph: 'Write a message to your friend...', send_btn: 'Send',
    found_cnt: 'Products found: ', install_btn: 'Install Game', play_btn: 'Play'
  }
};

const tr = key => (I18N[state.lang] && I18N[state.lang][key]) || I18N.ru[key] || key;

function applyTheme(theme) {
  state.theme = theme === 'light' ? 'light' : 'dark';
  localStorage.setItem('nurstore_theme', state.theme);
  document.body.classList.toggle('light', state.theme === 'light');
  if ($('#themeBtn')) $('#themeBtn').textContent = state.theme === 'light' ? '🌙' : '☀️';
}

function applyLang(lang) {
  state.lang = I18N[lang] ? lang : 'ru';
  localStorage.setItem('nurstore_lang', state.lang);
  if ($('#langSelect')) $('#langSelect').value = state.lang;
  document.querySelectorAll('[data-i18n]').forEach(el => { el.textContent = tr(el.dataset.i18n); });
  document.querySelectorAll('[data-i18n-ph]').forEach(el => { el.placeholder = tr(el.dataset.i18nPh); });
}

const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const money = n => n === 0 ? tr('free') : n.toLocaleString('ru-RU') + ' ₸';

async function api(path, method = 'GET', body = null) {
  const opt = { method };
  if (body) { opt.headers = { 'Content-Type': 'application/x-www-form-urlencoded' }; opt.body = new URLSearchParams(body).toString(); }
  const r = await fetch(path, opt);
  const data = await r.json();
  if (!r.ok) throw new Error(data.error || 'Ошибка запроса');
  return data;
}

function toast(msg, bad = false) {
  const t = $('#toast');
  t.textContent = msg;
  t.className = 'toast' + (bad ? ' bad' : '');
  clearTimeout(toast.h);
  toast.h = setTimeout(() => t.classList.add('hidden'), 3400);
}

function avatarHtml(u, cls = 'avatar-sm') {
  const letter = esc((u.username || '?')[0].toUpperCase());
  return u.avatar ? `<img class="${cls}" src="${esc(u.avatar)}" alt="${letter}">` : `<span class="${cls}">${letter}</span>`;
}

function priceBlock(g) {
  if (g.price === 0) return `<div class="price-row"><div class="pr"><b class="plain">${tr('free')}</b></div></div>`;
  if (g.discount > 0) return `<div class="price-row"><div class="disc">-${g.discount}%</div><div class="pr"><s>${money(g.price)}</s><b>${money(g.finalPrice)}</b></div></div>`;
  return `<div class="price-row"><div class="pr"><b class="plain">${money(g.finalPrice)}</b></div></div>`;
}

function card(g, inLib = false) {
  const owned = state.owned.has(g.id), isInst = state.installed.has(g.id), prog = state.installing.get(g.id);
  const rClass = g.ageRating >= 18 ? 'rating-pill r18' : 'rating-pill';
  let foot = owned ? `<div class="owned">${tr('in_lib')}</div>` : priceBlock(g);
  if (inLib) {
    if (prog !== undefined) {
      foot = `<div class="lib-actions" onclick="event.stopPropagation()"><button class="btn-install installing" disabled>${prog}%</button><div class="prog-wrap"><div class="prog-bar" style="width:${prog}%"></div></div></div>`;
    } else if (isInst) {
      foot = `<div class="lib-actions" onclick="event.stopPropagation()" style="display:flex;gap:6px"><button class="btn-install installed" style="flex:1" data-play="${g.id}" data-title="${esc(g.title)}" data-path="${esc(g.localExePath || '')}">${tr('play_btn')}</button><button class="btn-ghost" style="padding:6px 10px" title="EXE" data-setpath="${g.id}" data-title="${esc(g.title)}" data-path="${esc(g.localExePath || '')}">⚙</button></div>`;
    } else {
      foot = `<div class="lib-actions" onclick="event.stopPropagation()"><button class="btn-install" data-install="${g.id}">${tr('install_btn')}</button></div>`;
    }
  }
  return `<div class="card" data-id="${g.id}"><div class="cover-wrap"><img src="${esc(g.imageUrl)}" alt="${esc(g.title)}" loading="lazy"><span class="${rClass}">${g.ageRating}+</span></div><div class="body"><div><div class="t">${esc(g.title)}</div><div class="meta">${esc(g.typeLabel)} · ${esc(g.genre)} · ${g.year}</div><p class="desc-short">${esc(g.description)}</p></div>${foot}</div></div>`;
}

function bindCards(root) {
  root.querySelectorAll('[data-id]').forEach(el => el.onclick = () => openGame(el.dataset.id));
  root.querySelectorAll('[data-install]').forEach(b => b.onclick = e => { e.stopPropagation(); startInstall(Number(b.dataset.install)); });
  root.querySelectorAll('[data-setpath]').forEach(b => b.onclick = e => { e.stopPropagation(); openExePathModal(Number(b.dataset.setpath), b.dataset.title, b.dataset.path, false); });
  root.querySelectorAll('[data-play]').forEach(b => b.onclick = async e => {
    e.stopPropagation();
    try {
      const res = await api('/api/launch', 'POST', { productId: Number(b.dataset.play) });
      toast(res.title);
    } catch (err) { toast(err.message, true); }
  });
}

function openExePathModal(productId, title, currentPath, autoLaunch) {
  openModal(`<div class="inner"><h3>${esc(title)}</h3><p class="muted">Укажите путь к .exe файлу или выберите демо-программу.</p><label class="field-label">Путь к .exe файлу</label><input id="exePathInput" placeholder="C:\\Games\\Game\\game.exe" value="${esc(currentPath || '')}"><div style="display:flex;gap:8px;margin-top:8px"><button type="button" class="btn-ghost" id="demoCalcBtn">calc.exe</button><button type="button" class="btn-ghost" id="demoNoteBtn">notepad.exe</button></div><div class="err" id="err"></div><div class="row"><button class="btn-green" id="saveExeBtn">Сохранить</button><button class="btn-ghost" id="close">Отмена</button></div></div>`);
  $('#close').onclick = closeModal;
  $('#demoCalcBtn').onclick = () => { $('#exePathInput').value = 'calc.exe'; };
  $('#demoNoteBtn').onclick = () => { $('#exePathInput').value = 'notepad.exe'; };
  $('#saveExeBtn').onclick = async () => {
    const exePath = $('#exePathInput').value.trim();
    if (!exePath) { $('#err').textContent = 'Введите путь к файлу'; return; }
    try {
      await api('/api/library/path', 'POST', { productId, exePath });
      closeModal(); await loadLibrary();
      if (autoLaunch) { const res = await api('/api/launch', 'POST', { productId }); toast(res.title); }
      else toast('Путь сохранён');
    } catch (e) { $('#err').textContent = e.message; }
  };
}

function startInstall(productId) {
  if (state.installing.has(productId)) return;
  let progress = 0;
  state.installing.set(productId, progress);
  loadLibrary();
  const iv = setInterval(async () => {
    progress += Math.floor(Math.random() * 18) + 12;
    if (progress >= 100) {
      clearInterval(iv); state.installing.delete(productId);
      try { await api('/api/install', 'POST', { productId, installed: '1' }); state.installed.add(productId); toast('Установлено'); }
      catch (e) { toast(e.message, true); }
      loadLibrary();
    } else { state.installing.set(productId, progress); loadLibrary(); }
  }, 260);
}

async function loadGames() {
  const p = new URLSearchParams({ q: $('#q').value, genre: $('#genre').value, maxPrice: $('#maxPrice').value, sort: $('#sort').value });
  const games = await api('/api/games?' + p);
  $('#catalogCount').textContent = tr('found_cnt') + games.length;
  $('#grid').innerHTML = games.map(g => card(g, false)).join('');
  $('#empty').classList.toggle('hidden', games.length > 0);
  bindCards($('#grid'));
}

async function loadFeatured() {
  const all = await api('/api/games');
  state.featured = all.filter(g => g.featured);
  state.slide = 0;
  renderSlide();
}

function renderSlide() {
  const g = state.featured[state.slide];
  if (!g) { $('#slide').innerHTML = ''; return; }
  $('#slide').dataset.id = g.id;
  $('#slide').innerHTML = `<img class="cover-img" src="${esc(g.imageUrl)}" alt="${esc(g.title)}"><div class="info"><div><h3>${esc(g.title)}</h3><div class="muted">${esc(g.developer)} · ${esc(g.genre)} · ${g.ageRating}+</div><p>${esc(g.description)}</p></div>${state.owned.has(g.id) ? `<div class="owned">${tr('in_lib')}</div>` : priceBlock(g)}</div>`;
}

function stepSlide(d) {
  if (!state.featured.length) return;
  state.slide = (state.slide + d + state.featured.length) % state.featured.length;
  renderSlide();
}

function openModal(html, maxWidth = '') {
  $('#modalBox').style.maxWidth = maxWidth;
  $('#modalBox').innerHTML = html;
  $('#modal').classList.remove('hidden');
}

function closeModal() {
  if (state.chatTimer) { clearInterval(state.chatTimer); state.chatTimer = null; }
  if (state.qrTimer) { clearInterval(state.qrTimer); state.qrTimer = null; }
  state.chatFriendId = null;
  $('#modalBox').style.maxWidth = '';
  $('#modal').classList.add('hidden');
}

async function openGame(id) {
  try {
    const g = await api('/api/games/' + id);
    const owned = state.owned.has(g.id);
    const cardSummary = state.savedCard ? `**** ${state.savedCard.number.slice(-4)} (${esc(state.savedCard.holder)})` : '-';
    openModal(`<img class="modal-cover" src="${esc(g.imageUrl)}" alt="${esc(g.title)}"><div class="inner"><h3>${esc(g.title)} <span class="rating-pill ${g.ageRating>=18?'r18':''}" style="position:static;vertical-align:middle">${g.ageRating}+</span></h3><div class="muted">${esc(g.typeLabel)} · ${esc(g.genre)} · ${esc(g.developer)} · ${g.year}</div><p style="line-height:1.55">${esc(g.description)}</p>${owned ? `<div class="owned">${tr('in_lib')}</div>` : priceBlock(g)}${owned ? '' : `<label class="field-label">Способ оплаты</label><select id="method"><option value="wallet">Кошелёк NurStore</option><option value="card">Банковская карта (${cardSummary})</option></select><div id="cardBox" class="hidden" style="margin-top:10px;padding:10px;border-radius:4px;border:1px solid var(--line)"><div style="display:flex;justify-content:space-between;align-items:center"><span>${cardSummary}</span><button type="button" class="btn-blue" id="openCardModalBtn">${state.savedCard ? 'Изменить' : 'Ввести карту'}</button></div></div>`}<div class="err" id="err"></div><div class="row">${owned ? '' : '<button class="btn-green" id="buy">Купить</button>'}${owned && state.me ? '<button class="btn-blue" id="writeRevBtn">Отзыв</button>' : ''}<button class="btn-ghost" id="close">Закрыть</button></div></div>`);
    $('#close').onclick = closeModal;
    if (owned && state.me && $('#writeRevBtn')) $('#writeRevBtn').onclick = () => openReviewModal(g);
    if (owned) return;
    $('#method').onchange = e => { $('#cardBox').classList.toggle('hidden', e.target.value !== 'card'); };
    if ($('#openCardModalBtn')) $('#openCardModalBtn').onclick = () => openCardModal(() => openGame(id));
    $('#buy').onclick = async () => {
      if (!state.me) { closeModal(); return openLogin(); }
      const method = $('#method').value;
      if (method === 'card' && !state.savedCard) return openCardModal(() => openGame(id));
      try {
        await api('/api/buy', 'POST', { productId: g.id, method, card: method === 'card' ? state.savedCard.number : '' });
        closeModal(); toast(g.title); await refresh();
      } catch (e) { $('#err').textContent = e.message; }
    };
  } catch (e) { toast(e.message, true); }
}

function bindCardInputs(prefix) {
  $(`#${prefix}Num`).oninput = e => {
    const d = e.target.value.replace(/\D/g, '').slice(0, 16);
    e.target.value = d.replace(/(.{4})/g, '$1 ').trim();
    $(`#${prefix}PrevNum`).textContent = e.target.value || '**** **** **** ****';
  };
  $(`#${prefix}Holder`).oninput = e => { $(`#${prefix}PrevHolder`).textContent = e.target.value.toUpperCase() || 'CARD HOLDER'; };
  $(`#${prefix}Exp`).oninput = e => {
    let v = e.target.value.replace(/\D/g, '').slice(0, 4);
    if (v.length >= 3) v = v.slice(0, 2) + '/' + v.slice(2);
    e.target.value = v;
    $(`#${prefix}PrevExp`).textContent = v || 'MM/YY';
  };
}

function readCardInputs(prefix) {
  const number = $(`#${prefix}Num`).value.replace(/\D/g, '');
  const holder = $(`#${prefix}Holder`).value.trim().toUpperCase();
  const expiry = $(`#${prefix}Exp`).value.trim();
  const cvv = $(`#${prefix}Cvv`).value.trim();
  if (number.length !== 16) throw new Error('Введите 16 цифр номера карты');
  if (holder.length < 3) throw new Error('Укажите имя владельца карты');
  if (!/^(0[1-9]|1[0-2])\/\d{2}$/.test(expiry)) throw new Error('Срок действия в формате ММ/ГГ');
  if (!/^\d{3}$/.test(cvv)) throw new Error('Введите 3 цифры CVV-кода');
  return { number, holder, expiry, cvv };
}

function cardFormHtml(prefix, cur) {
  return `<div class="card-visual"><div class="card-chip"></div><div class="card-num-preview" id="${prefix}PrevNum">${cur.number ? cur.number.replace(/(.{4})/g, '$1 ').trim() : '**** **** **** ****'}</div><div class="card-bottom-preview"><span id="${prefix}PrevHolder">${esc(cur.holder || 'CARD HOLDER')}</span><span id="${prefix}PrevExp">${esc(cur.expiry || 'MM/YY')}</span></div></div><label class="field-label">Номер карты (16 цифр, 0000 отклоняется)</label><input id="${prefix}Num" maxlength="19" placeholder="4111 2222 3333 4444" value="${esc(cur.number.replace(/(.{4})/g, '$1 ').trim())}"><div class="grid-2"><div><label class="field-label">Владелец</label><input id="${prefix}Holder" placeholder="NURLAN AKHMETOV" value="${esc(cur.holder)}"></div><div class="grid-2"><div><label class="field-label">Срок</label><input id="${prefix}Exp" maxlength="5" placeholder="12/28" value="${esc(cur.expiry)}"></div><div><label class="field-label">CVV</label><input id="${prefix}Cvv" type="password" maxlength="3" placeholder="123" value="${esc(cur.cvv)}"></div></div></div>`;
}

function openCardModal(onReturn) {
  const cur = state.savedCard || { number: '', holder: '', expiry: '', cvv: '' };
  openModal(`<div class="inner"><h3>Банковская карта</h3>${cardFormHtml('c', cur)}<div class="err" id="err"></div><div class="row"><button class="btn-green" id="saveCardBtn">Сохранить</button><button class="btn-ghost" id="cancelCardBtn">Назад</button></div></div>`);
  bindCardInputs('c');
  $('#cancelCardBtn').onclick = () => onReturn ? onReturn() : closeModal();
  $('#saveCardBtn').onclick = () => {
    try { state.savedCard = readCardInputs('c'); toast('Карта сохранена'); if (onReturn) onReturn(); else closeModal(); }
    catch (e) { $('#err').textContent = e.message; }
  };
}

function openLogin() {
  openModal(`<div class="inner"><h3>${tr('login')}</h3><div class="login-split"><div><p class="muted">Demo: <b>nurdeus</b> / <b>nurdeus123</b><br>Admin: <b>admin</b> / <b>admin123</b></p><label class="field-label">Логин</label><input id="lu"><label class="field-label">Пароль</label><input id="lp" type="password"><div class="err" id="err"></div><div class="row"><button class="btn-blue" id="doLogin">${tr('login')}</button><button class="btn-ghost" id="switchToReg">${tr('register')}</button></div></div><div class="qr-card"><strong>Вход по QR (Telegram)</strong><div id="qrArea"><p class="muted">Генерация QR...</p></div><button type="button" class="btn-ghost" id="refreshQrBtn" style="margin-top:8px;width:100%">Обновить QR</button></div></div><div class="row" style="justify-content:flex-end"><button class="btn-ghost" id="close">Закрыть</button></div></div>`, '660px');
  $('#close').onclick = closeModal;
  $('#switchToReg').onclick = openRegister;
  $('#doLogin').onclick = async () => {
    try { await api('/api/login', 'POST', { username: $('#lu').value, password: $('#lp').value }); closeModal(); await refresh(); }
    catch (e) { $('#err').textContent = e.message; }
  };

  const startQrLogin = async () => {
    if (state.qrTimer) { clearInterval(state.qrTimer); state.qrTimer = null; }
    try {
      const q = await api('/api/auth/qr/create', 'POST', {});
      const qrSrc = 'https://api.qrserver.com/v1/create-qr-code/?size=200x200&data=' + encodeURIComponent(q.url);
      $('#qrArea').innerHTML = `<img class="qr-img" src="${qrSrc}" alt="QR"><a class="btn-blue" href="${esc(q.url)}" target="_blank" style="display:inline-block;text-decoration:none;width:100%;padding:7px 10px;border-radius:4px">Открыть @${esc(q.bot)}</a><div class="muted" style="font-size:11px;margin-top:6px">Отсканируйте камерой и нажмите Start</div>`;
      state.qrTimer = setInterval(async () => {
        try {
          const st = await api('/api/auth/qr/status?token=' + encodeURIComponent(q.token));
          if (st.status === 'CONFIRMED') {
            closeModal();
            toast('Вход через Telegram выполнен!');
            await refresh();
          } else if (st.status === 'EXPIRED') {
            clearInterval(state.qrTimer);
            state.qrTimer = null;
            $('#qrArea').innerHTML = '<p class="muted">QR-код истёк</p>';
          }
        } catch (e) {}
      }, 2000);
    } catch (e) {
      $('#qrArea').innerHTML = '<p class="err">Ошибка QR</p>';
    }
  };
  $('#refreshQrBtn').onclick = startQrLogin;
  startQrLogin();
}

async function openTelegramLinkModal(playerId) {
  try {
    const q = await api('/api/telegram/link', 'POST', {});
    const qrSrc = 'https://api.qrserver.com/v1/create-qr-code/?size=200x200&data=' + encodeURIComponent(q.url);
    openModal(`<div class="inner" style="text-align:center"><h3>Привязка Telegram</h3><p class="muted">Отсканируйте QR-код телефоном или откройте бота и нажмите <b>Start</b></p><img class="qr-img" src="${qrSrc}" alt="QR"><div class="row" style="justify-content:center"><a class="btn-blue" href="${esc(q.url)}" target="_blank" style="text-decoration:none;padding:8px 14px;border-radius:4px">Открыть @${esc(q.bot)}</a><button class="btn-ghost" id="close">Отмена</button></div></div>`);
    $('#close').onclick = closeModal;
    state.qrTimer = setInterval(async () => {
      try {
        const st = await api('/api/auth/qr/status?token=' + encodeURIComponent(q.token));
        if (st.status === 'CONFIRMED') {
          closeModal();
          toast('Telegram успешно привязан!');
          openPlayerProfile(playerId);
        }
      } catch (e) {}
    }, 2000);
  } catch (e) { toast(e.message, true); }
}

function openRegister() {
  const days = Array.from({ length: 31 }, (_, i) => `<option value="${i + 1}">${i + 1}</option>`).join('');
  const months = ['01','02','03','04','05','06','07','08','09','10','11','12'].map((m, i) => `<option value="${i + 1}">${m}</option>`).join('');
  const cy = new Date().getFullYear();
  const years = Array.from({ length: 90 }, (_, i) => `<option value="${cy - i}" ${cy - i === 2004 ? 'selected' : ''}>${cy - i}</option>`).join('');
  openModal(`<div class="inner"><h3>${tr('register')}</h3><div class="grid-2"><div><label class="field-label">Имя</label><input id="rFirst"></div><div><label class="field-label">Фамилия</label><input id="rLast"></div></div><div class="grid-2"><div><label class="field-label">Логин</label><input id="rUser"></div><div><label class="field-label">E-mail</label><input id="rEmail" type="email"></div></div><label class="field-label">Дата рождения</label><div class="grid-3"><select id="rDay">${days}</select><select id="rMonth">${months}</select><select id="rYear">${years}</select></div><div class="grid-2"><div><label class="field-label">Пароль</label><input id="rPass" type="password"></div><div><label class="field-label">Повторите пароль</label><input id="rPass2" type="password"></div></div><div class="err" id="err"></div><div class="row"><button class="btn-green" id="doReg">${tr('register')}</button><button class="btn-ghost" id="switchToLogin">${tr('login')}</button><button class="btn-ghost" id="close">Отмена</button></div></div>`);
  $('#close').onclick = closeModal; $('#switchToLogin').onclick = openLogin;
  $('#doReg').onclick = async () => {
    try {
      await api('/api/register', 'POST', { firstName: $('#rFirst').value, lastName: $('#rLast').value, username: $('#rUser').value, email: $('#rEmail').value, day: $('#rDay').value, month: $('#rMonth').value, year: $('#rYear').value, password: $('#rPass').value, confirmPassword: $('#rPass2').value });
      closeModal(); await refresh();
    } catch (e) { $('#err').textContent = e.message; }
  };
}

function openTopup() {
  if (!state.me) return openLogin();
  const cur = state.savedCard || { number: '', holder: '', expiry: '', cvv: '' };
  openModal(`<div class="inner"><h3>${tr('topup_btn')}</h3><label class="field-label">Сумма (₸)</label><input id="amt" type="number" min="1" max="1000000" step="500" value="5000">${cardFormHtml('t', cur)}<div class="err" id="err"></div><div class="row"><button class="btn-green" id="ok">Оплатить</button><button class="btn-ghost" id="close">Отмена</button></div></div>`);
  bindCardInputs('t'); $('#close').onclick = closeModal;
  $('#ok').onclick = async () => {
    try {
      const cardData = readCardInputs('t');
      await api('/api/topup', 'POST', { amount: $('#amt').value, card: cardData.number, expiry: cardData.expiry, cvv: cardData.cvv });
      state.savedCard = cardData; closeModal(); await refresh(); toast('+' + $('#amt').value + ' ₸');
    } catch (e) { $('#err').textContent = e.message; }
  };
}

async function loadLibrary() {
  if (!state.me) { $('#libGrid').innerHTML = '<p class="muted">Войдите в аккаунт.</p>'; $('#orders').innerHTML = ''; return; }
  const d = await api('/api/library');
  state.owned = new Set(d.games.map(g => g.id));
  state.installed = new Set(d.games.filter(g => g.installed).map(g => g.id));
  $('#libGrid').innerHTML = d.games.length ? d.games.map(g => card(g, true)).join('') : '<p class="muted">Библиотека пуста.</p>';
  bindCards($('#libGrid'));
  $('#orders').innerHTML = '<tr><th>№</th><th>Товар</th><th>Сумма</th><th>Оплата</th><th>Статус</th><th>Дата</th><th>Чек / Возврат</th></tr>' +
    d.orders.map(o => `<tr><td>${o.id}</td><td>${esc(o.title)}</td><td>${money(o.amount)}</td><td>${o.method === 'card' ? 'Карта' : 'Кошелёк'}</td><td class="st-${o.status}">${o.status}</td><td>${esc(o.createdAt)}</td><td style="display:flex;gap:6px;flex-wrap:wrap"><a class="btn-blue" style="text-decoration:none;padding:5px 10px;border-radius:3px;font-size:12px" href="/api/receipt/${o.id}" target="_blank" download="nurstore-receipt-${o.id}.pdf">PDF</a>${o.status === 'PAID' ? `<button class="btn-ghost" data-refund="${o.id}">Возврат</button>` : ''}</td></tr>`).join('');
  document.querySelectorAll('[data-refund]').forEach(b => b.onclick = async () => {
    if (!confirm('Вернуть покупку?')) return;
    try { await api('/api/refund', 'POST', { orderId: b.dataset.refund }); toast('Возврат выполнен'); await refresh(); }
    catch (e) { toast(e.message, true); }
  });
}

async function loadAdminPanel() {
  if (!state.me || !state.me.isAdmin) return;
  const games = await api('/api/games');
  $('#adminGamesTable').innerHTML = '<tr><th>ID</th><th>Название</th><th>Цена (₸)</th><th>Скидка (%)</th><th>Путь .exe</th><th>Хит</th><th>Действия</th></tr>' +
    games.map(g => `<tr><td>${g.id}</td><td><b>${esc(g.title)}</b></td><td><input type="number" min="0" step="100" id="admPrice_${g.id}" value="${g.price}" style="width:95px"></td><td><input type="number" min="0" max="95" id="admDisc_${g.id}" value="${g.rawDiscount}" style="width:65px"></td><td><input type="text" id="admExe_${g.id}" value="${esc(g.exePath || '')}" style="width:160px"></td><td style="text-align:center"><input type="checkbox" id="admFeat_${g.id}" ${g.featured ? 'checked' : ''}></td><td style="display:flex;gap:6px"><button class="btn-green" data-adm-save="${g.id}">Сохранить</button><button class="btn-danger" data-adm-del="${g.id}">Удалить</button></td></tr>`).join('');
  $('#adminGamesTable').querySelectorAll('[data-adm-save]').forEach(btn => btn.onclick = async () => {
    const id = btn.dataset.admSave;
    try {
      await api('/api/admin/product/update', 'POST', { productId: id, price: $(`#admPrice_${id}`).value, discount: $(`#admDisc_${id}`).value, exePath: $(`#admExe_${id}`).value, featured: $(`#admFeat_${id}`).checked ? '1' : '0' });
      toast('#' + id + ' обновлено'); await loadGames(); await loadFeatured();
    } catch (e) { toast(e.message, true); }
  });
  $('#adminGamesTable').querySelectorAll('[data-adm-del]').forEach(btn => btn.onclick = async () => {
    const id = btn.dataset.admDel;
    if (!confirm('Удалить #' + id + '?')) return;
    try { await api('/api/admin/product/delete', 'POST', { productId: id }); toast('Удалено'); loadAdminPanel(); loadGames(); }
    catch (e) { toast(e.message, true); }
  });
  await loadAdminUsers();
}

async function loadAdminUsers() {
  if (!state.me || !state.me.isAdmin) return;
  const q = $('#adminUserSearch') ? $('#adminUserSearch').value : '';
  const users = await api('/api/admin/users?q=' + encodeURIComponent(q));
  $('#adminUsersTable').innerHTML = '<tr><th>ID</th><th>Логин</th><th>Email</th><th>Роль</th><th>Баланс</th><th>Статус</th><th>Действие</th></tr>' +
    users.map(u => `<tr><td>${u.id}</td><td><b>${esc(u.username)}</b></td><td>${esc(u.email)}</td><td>${u.role}</td><td>${money(u.balance)}</td><td>${u.banned ? '<span class="rec-no">BANNED</span>' : '<span class="rec-yes">ACTIVE</span>'}</td><td>${u.role === 'ADMIN' ? '-' : (u.banned ? `<button class="btn-green" data-ban-uid="${u.id}" data-ban-val="0">Unban</button>` : `<button class="btn-danger" data-ban-uid="${u.id}" data-ban-val="1">Ban</button>`)}</td></tr>`).join('');
  $('#adminUsersTable').querySelectorAll('[data-ban-uid]').forEach(btn => btn.onclick = async () => {
    try { await api('/api/admin/ban', 'POST', { userId: btn.dataset.banUid, banned: btn.dataset.banVal }); toast('Сохранено'); loadAdminUsers(); }
    catch (e) { toast(e.message, true); }
  });
}

function openAdminNewGameModal() {
  openModal(`<div class="inner"><h3>${tr('admin_add_game')}</h3><div class="grid-2"><div><label class="field-label">Название</label><input id="ngTitle"></div><div><label class="field-label">Жанр</label><input id="ngGenre" value="Экшен"></div></div><div class="grid-2"><div><label class="field-label">Разработчик</label><input id="ngDev" value="NurStore Games"></div><div class="grid-2"><div><label class="field-label">Год</label><input id="ngYear" type="number" value="2026"></div><div><label class="field-label">Возраст</label><select id="ngAge"><option value="0">0+</option><option value="12">12+</option><option value="16" selected>16+</option><option value="18">18+</option></select></div></div></div><div class="grid-2"><div><label class="field-label">Цена (₸)</label><input id="ngPrice" type="number" value="12000"></div><div><label class="field-label">Скидка (%)</label><input id="ngDisc" type="number" value="15"></div></div><label class="field-label">Обложка (URL)</label><input id="ngImg" value="https://images.unsplash.com/photo-1542751371-adc38448a05e?w=600&q=80"><label class="field-label">Путь к .exe</label><input id="ngExe" placeholder="calc.exe"><label class="field-label">Описание</label><textarea id="ngDesc" rows="2"></textarea><div class="err" id="err"></div><div class="row"><button class="btn-green" id="ngCreateBtn">Добавить</button><button class="btn-ghost" id="close">Отмена</button></div></div>`);
  $('#close').onclick = closeModal;
  $('#ngCreateBtn').onclick = async () => {
    try {
      await api('/api/admin/product/add', 'POST', { title: $('#ngTitle').value, type: 'GAME', genre: $('#ngGenre').value, developer: $('#ngDev').value, year: $('#ngYear').value, ageRating: $('#ngAge').value, price: $('#ngPrice').value, discount: $('#ngDisc').value, imageUrl: $('#ngImg').value, exePath: $('#ngExe').value, description: $('#ngDesc').value, featured: '1' });
      closeModal(); toast('Добавлено'); loadAdminPanel(); loadGames(); loadFeatured();
    } catch (e) { $('#err').textContent = e.message; }
  };
}

async function openChatModal(friendId, friendName) {
  if (!state.me) return openLogin();
  state.chatFriendId = friendId;
  openModal(`<div class="inner"><div class="chat-head"><div style="display:flex;align-items:center;gap:10px"><strong>${esc(friendName)}</strong></div><button class="btn-ghost" id="closeChat">Закрыть</button></div><div id="chatBox" class="chat-messages"><p class="muted">Загрузка...</p></div><form id="chatForm" class="chat-form"><input id="chatInput" maxlength="1000" placeholder="${tr('chat_ph')}" autocomplete="off"><button type="submit" class="btn-blue">${tr('send_btn')}</button></form></div>`);
  $('#closeChat').onclick = closeModal;

  const renderMessages = async (scrollBottom = true) => {
    if (state.chatFriendId !== friendId) return;
    try {
      const data = await api('/api/chat?friendId=' + friendId);
      const box = $('#chatBox');
      if (!box) return;
      const wasAtBottom = box.scrollTop + box.clientHeight >= box.scrollHeight - 30;
      box.innerHTML = data.messages.length
        ? data.messages.map(m => `<div class="chat-msg ${m.mine ? 'mine' : 'theirs'}">${esc(m.content)}<small>${esc(m.createdAt)}</small></div>`).join('')
        : '<p class="muted" style="text-align:center;margin-top:80px">Напишите первое сообщение!</p>';
      if (scrollBottom || wasAtBottom) box.scrollTop = box.scrollHeight;
      loadFriends();
    } catch (e) {}
  };

  await renderMessages(true);
  if (state.chatTimer) clearInterval(state.chatTimer);
  state.chatTimer = setInterval(() => renderMessages(false), 2500);

  $('#chatForm').onsubmit = async e => {
    e.preventDefault();
    const inp = $('#chatInput');
    const text = inp.value.trim();
    if (!text) return;
    inp.value = '';
    try {
      await api('/api/chat/send', 'POST', { friendId, content: text });
      await renderMessages(true);
    } catch (err) { toast(err.message, true); }
  };
}

async function loadPlayers() {
  const list = await api('/api/players?q=' + encodeURIComponent($('#playerSearch') ? $('#playerSearch').value : ''));
  $('#playersGrid').innerHTML = list.map(p => {
    let btn = '';
    if (p.relation === 'SELF') btn = '<span class="muted">Это вы</span>';
    else if (p.relation === 'FRIEND') btn = `<button class="btn-blue" data-chat="${p.id}" data-cname="${esc(p.username)}">${tr('chat_btn')}</button>`;
    else if (p.relation === 'OUTGOING') btn = '<span class="muted">Запрос отправлен</span>';
    else if (p.relation === 'INCOMING') btn = `<button class="btn-green" data-accept="${p.id}">Принять</button>`;
    else if (state.me) btn = `<button class="btn-blue" data-addfriend="${p.id}">+ В друзья</button>`;
    return `<div class="player-card">${avatarHtml(p, 'avatar-md')}<div class="player-info"><div class="player-name" data-open-player="${p.id}">${esc(p.username)}</div><div class="muted">${esc(p.firstName)} ${esc(p.lastName)}</div><div class="muted" style="font-size:12px">Игр: ${p.gamesCount}</div></div><div>${btn}</div></div>`;
  }).join('');
  $('#playersGrid').querySelectorAll('[data-open-player]').forEach(el => { el.onclick = () => openPlayerProfile(Number(el.dataset.openPlayer)); });
  $('#playersGrid').querySelectorAll('[data-chat]').forEach(b => { b.onclick = () => openChatModal(Number(b.dataset.chat), b.dataset.cname); });
  $('#playersGrid').querySelectorAll('[data-addfriend]').forEach(b => { b.onclick = async () => { try { await api('/api/friends/request', 'POST', { targetId: b.dataset.addfriend }); toast('Заявка отправлена'); loadPlayers(); } catch (e) { toast(e.message, true); } }; });
  $('#playersGrid').querySelectorAll('[data-accept]').forEach(b => { b.onclick = async () => { try { await api('/api/friends/accept', 'POST', { requesterId: b.dataset.accept }); toast('Заявка принята'); loadPlayers(); loadFriends(); } catch (e) { toast(e.message, true); } }; });
}

async function loadFriends() {
  if (!state.me) { $('#friendsContainer').innerHTML = '<p class="muted">Войдите в аккаунт.</p>'; $('#reqBadge').classList.add('hidden'); $('#navChatBadge').classList.add('hidden'); return; }
  const list = await api('/api/friends');
  const inc = list.filter(x => x.relation === 'INCOMING'), fr = list.filter(x => x.relation === 'FRIEND'), out = list.filter(x => x.relation === 'OUTGOING');
  const unreadMsgs = fr.reduce((s, x) => s + (x.unreadMessages || 0), 0);
  const totalBadge = inc.length + unreadMsgs;
  $('#reqBadge').textContent = totalBadge;
  $('#reqBadge').classList.toggle('hidden', totalBadge === 0);
  $('#navChatBadge').textContent = unreadMsgs;
  $('#navChatBadge').classList.toggle('hidden', unreadMsgs === 0);

  const row = (u, act) => `<div class="player-card">${avatarHtml(u, 'avatar-md')}<div class="player-info"><div class="player-name" data-open-player="${u.id}">${esc(u.username)} ${u.unreadMessages ? `<span class="mini-badge">${u.unreadMessages}</span>` : ''}</div><div class="muted">${esc(u.firstName)} ${esc(u.lastName)}</div></div><div class="row" style="margin-top:0">${act}</div></div>`;
  let html = inc.length ? `<h3>Входящие заявки (${inc.length})</h3><div class="players-grid">${inc.map(u => row(u, `<button class="btn-green" data-acc="${u.id}">Принять</button><button class="btn-ghost" data-del="${u.id}">Отклонить</button>`)).join('')}</div>` : '';
  html += `<h3>Мои друзья (${fr.length})</h3>` + (fr.length ? `<div class="players-grid">${fr.map(u => row(u, `<button class="btn-blue" data-chat="${u.id}" data-cname="${esc(u.username)}">${tr('chat_btn')}</button><button class="btn-danger" data-del="${u.id}">Удалить</button>`)).join('')}</div>` : '<p class="muted">Пока нет друзей.</p>');
  if (out.length) html += `<h3>Исходящие заявки (${out.length})</h3><div class="players-grid">${out.map(u => row(u, `<button class="btn-ghost" data-del="${u.id}">Отменить</button>`)).join('')}</div>`;
  $('#friendsContainer').innerHTML = html;
  $('#friendsContainer').querySelectorAll('[data-open-player]').forEach(el => { el.onclick = () => openPlayerProfile(Number(el.dataset.openPlayer)); });
  $('#friendsContainer').querySelectorAll('[data-chat]').forEach(b => { b.onclick = () => openChatModal(Number(b.dataset.chat), b.dataset.cname); });
  $('#friendsContainer').querySelectorAll('[data-acc]').forEach(b => { b.onclick = async () => { await api('/api/friends/accept', 'POST', { requesterId: b.dataset.acc }); toast('Теперь вы друзья'); loadFriends(); }; });
  $('#friendsContainer').querySelectorAll('[data-del]').forEach(b => { b.onclick = async () => { await api('/api/friends/remove', 'POST', { targetId: b.dataset.del }); toast('Удалено'); loadFriends(); }; });
}

async function loadReviewsFeed() {
  const list = await api('/api/reviews');
  $('#reviewsFeed').innerHTML = list.length ? list.map(r => `<div class="review-item"><div class="review-head"><div style="display:flex;align-items:center;gap:10px">${avatarHtml(r, 'avatar-sm')}<strong class="player-name" data-open-player="${r.userId}">${esc(r.username)}</strong><span class="muted">-&gt;</span><strong style="color:var(--blue);cursor:pointer" data-open-game="${r.productId}">${esc(r.productTitle)}</strong></div><span class="${r.recommended ? 'rec-yes' : 'rec-no'}">${r.recommended ? 'Рекомендует' : 'Не рекомендует'}</span></div><p style="margin:6px 0">${esc(r.content)}</p><small class="muted">${esc(r.createdAt)}</small></div>`).join('') : '<p class="muted">Отзывов пока нет.</p>';
  $('#reviewsFeed').querySelectorAll('[data-open-player]').forEach(el => { el.onclick = () => openPlayerProfile(Number(el.dataset.openPlayer)); });
  $('#reviewsFeed').querySelectorAll('[data-open-game]').forEach(el => { el.onclick = () => openGame(Number(el.dataset.openGame)); });
}

function openReviewModal(game) {
  openModal(`<div class="inner"><h3>Отзыв на "${esc(game.title)}"</h3><select id="revRec"><option value="1">Рекомендую</option><option value="0">Не рекомендую</option></select><textarea id="revText" rows="4" style="margin-top:8px" placeholder="Ваш отзыв..."></textarea><div class="err" id="err"></div><div class="row"><button class="btn-green" id="sendRev">Опубликовать</button><button class="btn-ghost" id="close">Отмена</button></div></div>`);
  $('#close').onclick = closeModal;
  $('#sendRev').onclick = async () => {
    try { await api('/api/reviews', 'POST', { productId: game.id, recommended: $('#revRec').value, content: $('#revText').value }); closeModal(); toast('Отзыв опубликован'); }
    catch (e) { $('#err').textContent = e.message; }
  };
}

async function openPlayerProfile(playerId) {
  showView('profile', true);
  const p = await api('/api/players/' + playerId);
  const isSelf = state.me && state.me.id === p.id;
  let act = '';
  if (isSelf) {
    const tgSt = await api('/api/telegram/status').catch(() => ({ linked: false }));
    const tgBtn = tgSt.linked
      ? `<button class="btn-ghost" id="unlinkTgBtn">Telegram привязан (Отвязать)</button>`
      : `<button class="btn-green" id="linkTgBtn">Привязать Telegram</button>`;
    act = `<button class="btn-blue" id="editProfileBtn">Редактировать профиль</button>${tgBtn}`;
  } else if (state.me) {
    if (p.relation === 'FRIEND') act = `<button class="btn-blue" id="profChatBtn">${tr('chat_btn')}</button><button class="btn-danger" id="profDelFriend">Удалить</button>`;
    else if (p.relation === 'OUTGOING') act = `<button class="btn-ghost" disabled>Запрос отправлен</button>`;
    else if (p.relation === 'INCOMING') act = `<button class="btn-green" id="profAccFriend">Принять</button>`;
    else act = `<button class="btn-green" id="profAddFriend">+ В друзья</button>`;
  }
  $('#profileView').innerHTML = `<div class="profile-banner">${avatarHtml(p, 'avatar-lg')}<div class="profile-main"><div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:10px"><div><h2>${esc(p.username)} ${p.role === 'ADMIN' ? '<span style="font-size:13px;color:#f5c542">[ADMIN]</span>' : ''}</h2><div class="muted">${esc(p.firstName)} ${esc(p.lastName)} ${p.email ? '· ' + esc(p.email) : ''}</div></div><div class="row" style="margin-top:0">${act}</div></div><p style="margin:12px 0">${esc(p.bio || '-')}</p><div class="profile-stats"><div class="stat-box"><b>${p.library.length}</b><span class="muted">Игр</span></div><div class="stat-box"><b>${p.reviews.length}</b><span class="muted">Отзывов</span></div><div class="stat-box"><b>${p.friends.filter(f => f.relation === 'FRIEND').length}</b><span class="muted">Друзей</span></div></div></div></div><h2>Библиотека ${esc(p.username)}</h2>${p.library.length ? `<div class="grid" id="profLibGrid">${p.library.map(g => card(g, false)).join('')}</div>` : '<p class="muted">Пусто.</p>'}<h2>Отзывы (${p.reviews.length})</h2><div class="reviews-list">${p.reviews.length ? p.reviews.map(r => `<div class="review-item"><div class="review-head"><strong style="color:var(--blue)">${esc(r.productTitle)}</strong><span class="${r.recommended ? 'rec-yes' : 'rec-no'}">${r.recommended ? 'Рекомендует' : 'Не рекомендует'}</span></div><p style="margin:6px 0">${esc(r.content)}</p><small class="muted">${esc(r.createdAt)}</small></div>`).join('') : '<p class="muted">Нет отзывов.</p>'}</div>`;
  if ($('#profLibGrid')) bindCards($('#profLibGrid'));
  if ($('#editProfileBtn')) $('#editProfileBtn').onclick = () => openEditProfileModal(p);
  if ($('#linkTgBtn')) $('#linkTgBtn').onclick = () => openTelegramLinkModal(p.id);
  if ($('#unlinkTgBtn')) $('#unlinkTgBtn').onclick = async () => { await api('/api/telegram/unlink', 'POST', {}); toast('Telegram отвязан'); openPlayerProfile(p.id); };
  if ($('#profChatBtn')) $('#profChatBtn').onclick = () => openChatModal(p.id, p.username);
  if ($('#profAddFriend')) $('#profAddFriend').onclick = async () => { await api('/api/friends/request', 'POST', { targetId: p.id }); toast('Заявка отправлена'); openPlayerProfile(p.id); };
  if ($('#profAccFriend')) $('#profAccFriend').onclick = async () => { await api('/api/friends/accept', 'POST', { requesterId: p.id }); toast('Заявка принята'); openPlayerProfile(p.id); };
  if ($('#profDelFriend')) $('#profDelFriend').onclick = async () => { await api('/api/friends/remove', 'POST', { targetId: p.id }); toast('Удалено'); openPlayerProfile(p.id); };
}

function openEditProfileModal(p) {
  let avatarData = p.avatar || '';
  openModal(`<div class="inner"><h3>Редактирование профиля</h3><div style="display:flex;align-items:center;gap:16px;margin:12px 0"><div id="avatarPreviewBox" style="cursor:pointer">${avatarHtml(p, 'avatar-lg')}</div><div style="flex:1"><label class="field-label" style="margin-top:0">Аватарка</label><input id="avatarFile" type="file" accept="image/*"><div id="avatarStatus" class="muted" style="font-size:12px;margin-top:6px">Выберите файл</div></div></div><div class="grid-2"><div><label class="field-label">Имя</label><input id="edFirst" value="${esc(p.firstName)}"></div><div><label class="field-label">Фамилия</label><input id="edLast" value="${esc(p.lastName)}"></div></div><label class="field-label">О себе</label><textarea id="edBio" rows="3">${esc(p.bio || '')}</textarea><div class="err" id="err"></div><div class="row"><button class="btn-green" id="saveProfBtn">Сохранить</button><button class="btn-ghost" id="close">Отмена</button></div></div>`);
  $('#close').onclick = closeModal;
  $('#avatarPreviewBox').onclick = () => { $('#avatarFile').click(); };
  $('#avatarFile').onchange = e => {
    const f = e.target.files[0]; if (!f) return;
    const reader = new FileReader();
    reader.onload = ev => {
      const img = new Image();
      img.onload = () => {
        const c = document.createElement('canvas'); c.width = 256; c.height = 256;
        const m = Math.min(img.width, img.height);
        c.getContext('2d').drawImage(img, (img.width - m) / 2, (img.height - m) / 2, m, m, 0, 0, 256, 256);
        avatarData = c.toDataURL('image/jpeg', 0.85);
        $('#avatarPreviewBox').innerHTML = `<img class="avatar-lg" src="${avatarData}">`;
        $('#avatarStatus').textContent = 'Фото готово';
      };
      img.src = ev.target.result;
    };
    reader.readAsDataURL(f);
  };
  $('#saveProfBtn').onclick = async () => {
    try { await api('/api/profile/update', 'POST', { firstName: $('#edFirst').value, lastName: $('#edLast').value, bio: $('#edBio').value, avatar: avatarData }); closeModal(); await refresh(); openPlayerProfile(p.id); }
    catch (e) { $('#err').textContent = e.message; }
  };
}

async function refresh() {
  const me = await api('/api/me');
  state.me = me.user ? me : null;
  $('#loginBtn').classList.toggle('hidden', !!state.me);
  $('#registerBtn').classList.toggle('hidden', !!state.me);
  $('#logoutBtn').classList.toggle('hidden', !state.me);
  $('#wallet').classList.toggle('hidden', !state.me);
  $('#bell').classList.toggle('hidden', !state.me);
  $('#myProfileBtn').classList.toggle('hidden', !state.me);
  $('#navProfile').classList.toggle('hidden', !state.me);
  $('#navAdmin').classList.toggle('hidden', !(state.me && state.me.isAdmin));
  if (state.me) {
    $('#myProfileBtn').innerHTML = `${avatarHtml(state.me, 'avatar-sm')} <span>${esc(state.me.username)}</span>`;
    $('#wallet').textContent = money(state.me.balance).replace(tr('free'), '0 ₸');
    $('#ageNotice').classList.toggle('hidden', state.me.isAdult);
    $('#badge').textContent = state.me.unread;
    $('#badge').classList.toggle('hidden', !state.me.unread);
    const lib = await api('/api/library');
    state.owned = new Set(lib.games.map(g => g.id));
    state.installed = new Set(lib.games.filter(g => g.installed).map(g => g.id));
    loadFriends();
  } else {
    state.owned = new Set(); state.installed = new Set();
    $('#badge').classList.add('hidden'); $('#ageNotice').classList.add('hidden'); $('#navChatBadge').classList.add('hidden');
  }
  const labels = { BLACK_FRIDAY: 'Black Friday Mode', SALE: 'Sale Mode', REGULAR: 'Regular Mode' };
  const mode = me.pricing || (state.me && state.me.pricing);
  $('#priceMode').textContent = mode ? labels[mode] || '' : '';
  await Promise.all([loadGames(), loadFeatured(), loadLibrary()]);
}

function showView(name, skip = false) {
  ['store', 'library', 'community', 'profile', 'admin'].forEach(v => $('#view-' + v).classList.toggle('hidden', v !== name));
  document.querySelectorAll('nav a').forEach(a => a.classList.toggle('active', a.dataset.view === name));
  if (name === 'library') loadLibrary();
  if (name === 'community') { loadPlayers(); loadFriends(); loadReviewsFeed(); }
  if (name === 'profile' && state.me && !skip) openPlayerProfile(state.me.id);
  if (name === 'admin') loadAdminPanel();
}

document.querySelectorAll('nav a').forEach(a => { a.onclick = e => { e.preventDefault(); showView(a.dataset.view); }; });
$('.logo').onclick = () => showView('store');
$('#themeBtn').onclick = () => applyTheme(state.theme === 'dark' ? 'light' : 'dark');
$('#langSelect').onchange = async e => { applyLang(e.target.value); await loadGames(); await loadFeatured(); await loadLibrary(); };
$('#prev').onclick = () => stepSlide(-1);
$('#next').onclick = () => stepSlide(1);
$('#slide').onclick = e => openGame(e.currentTarget.dataset.id);
$('#loginBtn').onclick = openLogin;
$('#registerBtn').onclick = openRegister;
$('#myProfileBtn').onclick = () => state.me && openPlayerProfile(state.me.id);
$('#topupBtn').onclick = openTopup;
$('#wallet').onclick = openTopup;
$('#adminNewGameBtn').onclick = openAdminNewGameModal;
$('#logoutBtn').onclick = async () => { await api('/api/logout', 'POST', {}); await refresh(); showView('store'); };
$('#modal').onclick = e => { if (e.target.id === 'modal') closeModal(); };
$('#bell').onclick = async () => {
  const p = $('#notifPanel');
  if (!state.me) return openLogin();
  if (!p.classList.contains('hidden')) { p.classList.add('hidden'); return; }
  const list = await api('/api/notifications?read=1');
  p.innerHTML = list.length ? list.map(n => `<div>${esc(n.message)}<br><small class="muted">${esc(n.createdAt)}</small></div>`).join('') : '<div>Нет уведомлений</div>';
  p.classList.remove('hidden'); $('#badge').classList.add('hidden');
};
document.querySelectorAll('.tab-btn').forEach(btn => {
  btn.onclick = () => {
    document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
    btn.classList.add('active');
    ['players', 'friends', 'reviews'].forEach(t => $('#ctab-' + t).classList.toggle('hidden', t !== btn.dataset.ctab));
    if (btn.dataset.ctab === 'players') loadPlayers();
    if (btn.dataset.ctab === 'friends') loadFriends();
    if (btn.dataset.ctab === 'reviews') loadReviewsFeed();
  };
});
let timer, pTimer, admTimer;
['#q', '#maxPrice'].forEach(s => { $(s).oninput = () => { clearTimeout(timer); timer = setTimeout(loadGames, 250); }; });
['#genre', '#sort'].forEach(s => { $(s).onchange = loadGames; });
$('#playerSearch').oninput = () => { clearTimeout(pTimer); pTimer = setTimeout(loadPlayers, 250); };
$('#adminUserSearch').oninput = () => { clearTimeout(admTimer); admTimer = setTimeout(loadAdminUsers, 250); };

(async () => {
  applyTheme(state.theme);
  applyLang(state.lang);
  const genres = await api('/api/genres');
  $('#genre').innerHTML += genres.map(g => `<option>${esc(g)}</option>`).join('');
  await refresh();
})();
(function initAiAssistant() {
  const fab = document.createElement('button');
  fab.className = 'ai-fab';
  fab.innerHTML = '🤖 NurAI';

  const box = document.createElement('div');
  box.className = 'ai-box hidden';
  box.innerHTML = `
    <div class="ai-head">
      <div><strong>NurAI Помощник</strong><div style="font-size:11px;opacity:.85">Подбор игр и поддержка</div></div>
      <button type="button" id="aiClose" style="background:transparent;border:0;color:#fff;font-size:16px;padding:2px 6px">✕</button>
    </div>
    <div class="ai-log" id="aiLog">
      <div class="ai-msg bot">Привет! Я NurAI. Помогу подобрать игру под бюджет или жанр, расскажу о скидках, PDF-чеках и входе через Telegram.</div>
    </div>
    <div class="ai-chips">
      <button type="button" class="ai-chip" data-ai-q="Какие сейчас скидки?">🔥 Скидки</button>
      <button type="button" class="ai-chip" data-ai-q="Подбери игры до 10000">💰 До 10 000 ₸</button>
      <button type="button" class="ai-chip" data-ai-q="Как войти через Telegram QR?">📱 QR-вход</button>
    </div>
    <form class="ai-form" id="aiForm">
      <input id="aiInput" placeholder="Спросите NurAI..." autocomplete="off">
      <button type="submit" class="btn-blue">➤</button>
    </form>
  `;

  document.body.append(fab, box);
  fab.onclick = () => box.classList.toggle('hidden');
  box.querySelector('#aiClose').onclick = () => box.classList.add('hidden');

  const sendAi = async text => {
    const log = box.querySelector('#aiLog');
    log.insertAdjacentHTML('beforeend', `<div class="ai-msg usr">${esc(text)}</div>`);
    const typing = document.createElement('div');
    typing.className = 'ai-msg bot muted';
    typing.textContent = 'NurAI печатает...';
    log.appendChild(typing);
    log.scrollTop = log.scrollHeight;
    try {
      const res = await api('/api/ai/chat', 'POST', { message: text });
      typing.className = 'ai-msg bot';
      typing.textContent = res.reply;
    } catch (e) {
      typing.className = 'ai-msg bot';
      typing.textContent = 'Ошибка: ' + e.message;
    }
    log.scrollTop = log.scrollHeight;
  };

  box.querySelectorAll('[data-ai-q]').forEach(b => {
    b.onclick = () => sendAi(b.dataset.aiQ);
  });

  box.querySelector('#aiForm').onsubmit = e => {
    e.preventDefault();
    const inp = box.querySelector('#aiInput');
    const q = inp.value.trim();
    if (!q) return;
    inp.value = '';
    sendAi(q);
  };
})();
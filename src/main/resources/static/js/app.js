/* Campus Loop - single page frontend for the Smart Campus Second-hand Trading Platform.
   Plain JavaScript, no build step: every page calls the REST API with the session cookie.
   All visible text goes through t() from i18n.js, so EN / 中文 can be switched at any time.
   CSP-safe: no inline scripts or inline event attributes. */

const state = {
    user: null,
    meta: null,
    unread: 0,
    registerRole: 'STUDENT',
    search: { keyword: '', category: '', min: '', max: '', conditions: [], sort: 'newest', page: 0 }
};

/* --------------------------------------------------------------- SVG icons */

const svg = (paths, size = 18) =>
    `<svg viewBox="0 0 24 24" width="${size}" height="${size}" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${paths}</svg>`;

const ICONS = {
    search: (s = 16) => svg('<circle cx="11" cy="11" r="8"/><path d="M21 21l-4.35-4.35"/>', s),
    heart: (s = 15) => svg('<path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"/>', s),
    heartSolid: (s = 15) => `<svg viewBox="0 0 24 24" width="${s}" height="${s}" fill="currentColor" aria-hidden="true"><path d="M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z"/></svg>`,
    lock: (s = 26) => svg('<rect x="3" y="11" width="18" height="11" rx="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/>', s),
    compass: (s = 26) => svg('<circle cx="12" cy="12" r="10"/><polygon points="16.24 7.76 14.12 14.12 7.76 16.24 9.88 9.88 16.24 7.76"/>', s),
    alert: (s = 26) => svg('<path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/>', s),
    bell: (s = 26) => svg('<path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/>', s),
    box: (s = 26) => svg('<path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z"/><polyline points="3.27 6.96 12 12.01 20.73 6.96"/><line x1="12" y1="22.08" x2="12" y2="12"/>', s),
    handshake: (s = 26) => svg('<path d="M12 2l2.9 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l7.1-1.01L12 2z"/>', s),
    note: (s = 26) => svg('<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/>', s),
    check: (s = 13) => svg('<polyline points="20 6 9 17 4 12"/>', s),
    copy: (s = 15) => svg('<rect x="9" y="9" width="13" height="13" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/>', s),
    eye: (s = 16) => svg('<path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/>', s),
    eyeOff: (s = 16) => svg('<path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24"/><line x1="1" y1="1" x2="23" y2="23"/>', s),
    loop: (s = 20) => svg('<path d="M17 2l4 4-4 4"/><path d="M3 11v-1a4 4 0 0 1 4-4h14"/><path d="M7 22l-4-4 4-4"/><path d="M21 13v1a4 4 0 0 1-4 4H3"/>', s),
    user: (s = 15) => svg('<path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>', s),
    logout: (s = 15) => svg('<path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/>', s),
    toastOk: (s = 16) => svg('<circle cx="12" cy="12" r="10"/><path d="M9 12l2 2 4-4"/>', s),
    toastErr: (s = 16) => svg('<circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/>', s)
};

function categorySvg(category, size = 32) {
    switch (category) {
        case 'BOOKS':
            return svg('<path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"/>', size);
        case 'ELECTRONICS':
            return svg('<rect x="2" y="3" width="20" height="14" rx="2"/><line x1="8" y1="21" x2="16" y2="21"/><line x1="12" y1="17" x2="12" y2="21"/>', size);
        case 'FURNITURE':
            return svg('<path d="M19 9V6a2 2 0 0 0-2-2H7a2 2 0 0 0-2 2v3"/><path d="M3 16a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-5a2 2 0 0 0-4 0v2H7v-2a2 2 0 0 0-4 0z"/><path d="M5 18v2M19 18v2"/>', size);
        case 'DAILY_SUPPLIES':
            return svg('<path d="M6 2L3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4z"/><line x1="3" y1="6" x2="21" y2="6"/><path d="M16 10a4 4 0 0 1-8 0"/>', size);
        case 'CLOTHING':
            return svg('<path d="M20.38 3.46L16 2a4 4 0 0 1-8 0L3.62 3.46a2 2 0 0 0-1.34 2.23l.58 3.47a1 1 0 0 0 .99.84H6v10c0 1.1.9 2 2 2h8a2 2 0 0 0 2-2V10h2.15a1 1 0 0 0 .99-.84l.58-3.47a2 2 0 0 0-1.34-2.23z"/>', size);
        case 'SPORTS':
            return svg('<circle cx="12" cy="12" r="10"/><path d="M4.93 4.93l14.14 14.14M19.07 4.93L4.93 19.07"/>', size);
        case '':
            return svg('<rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/>', size);
        default:
            return ICONS.box(size);
    }
}

/* ------------------------------------------------------------------ helpers */

const esc = (value) => String(value === null || value === undefined ? '' : value)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;').replace(/'/g, '&#39;');

/** Escapes interpolated values before they enter an innerHTML-bound translation. */
const tEsc = (key, params) => t(key, Object.fromEntries(
    Object.entries(params || {}).map(([name, value]) => [name, esc(value)])
));

const money = (value) => '¥' + Number(value || 0).toFixed(2);

const statusLabel = (status) => t('state.' + status);
const categoryLabel = (value) => t('cat.' + value);
const conditionLabel = (value) => t('cond.' + value);

const initialsOf = (name) => String(name || '?')
    .trim()
    .split(/\s+/)
    .map((part) => part[0])
    .join('')
    .slice(0, 2)
    .toUpperCase() || '?';

const dateStr = (iso) => iso
    ? new Date(iso).toLocaleString(localeCode(), {
        day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit'
    })
    : '';

const dayStr = (iso) => iso
    ? new Date(iso).toLocaleDateString(localeCode(), { day: '2-digit', month: 'short', year: 'numeric' })
    : '';

function toast(message, isError = false) {
    const stack = document.getElementById('toasts');
    const node = document.createElement('div');
    node.className = 'toast' + (isError ? ' error' : '');
    node.innerHTML = `${isError ? ICONS.toastErr(16) : ICONS.toastOk(16)}<span>${esc(message)}</span>`;
    stack.appendChild(node);
    setTimeout(() => node.remove(), 3800);
}

/** Replaces broken external image URLs with the category vector illustration (CSP-safe). */
function attachThumbFallbacks(root) {
    if (!root) {
        return;
    }
    root.querySelectorAll('img[data-fallback-cat]').forEach((img) => {
        img.addEventListener('error', () => {
            const cat = img.dataset.fallbackCat || 'OTHER';
            const size = Number(img.dataset.fallbackSize || 34);
            const placeholder = document.createElement('span');
            placeholder.className = 'thumb-placeholder';
            placeholder.innerHTML = categorySvg(cat, size);
            img.replaceWith(placeholder);
        }, { once: true });
    });
}

function bindPasswordToggles(root) {
    if (!root) {
        return;
    }
    root.querySelectorAll('[data-toggle-pwd]').forEach((button) => {
        button.addEventListener('click', () => {
            const input = document.getElementById(button.dataset.togglePwd);
            if (!input) {
                return;
            }
            const show = input.type === 'password';
            input.type = show ? 'text' : 'password';
            button.innerHTML = show ? ICONS.eyeOff(16) : ICONS.eye(16);
            button.title = t(show ? 'auth.hidePassword' : 'auth.showPassword');
        });
    });
}

async function api(path, options = {}) {
    const method = (options.method || 'GET').toUpperCase();
    const request = {
        method,
        headers: {},
        credentials: 'same-origin',
        cache: 'no-store'
    };
    if (method !== 'GET' && method !== 'HEAD' && method !== 'OPTIONS') {
        request.headers['Content-Type'] = 'application/json';
    }
    if (options.body !== undefined) {
        request.body = JSON.stringify(options.body);
    }
    const response = await fetch('/api' + path, request);
    let payload = null;
    try {
        payload = await response.json();
    } catch (ignored) {
        payload = null;
    }
    if (!response.ok || !payload || payload.success === false) {
        const raw = (payload && payload.message) || 'HTTP ' + response.status;
        throw new Error(serverMessage(raw));
    }
    return payload;
}

/** Product-photo upload; multipart cannot use the JSON helper above. */
async function uploadImage(file) {
    const body = new FormData();
    body.append('file', file);
    const response = await fetch('/api/images', {
        method: 'POST',
        body,
        credentials: 'same-origin'
    });
    let payload = null;
    try {
        payload = await response.json();
    } catch (ignored) {
        payload = null;
    }
    if (!response.ok || !payload || payload.success === false) {
        const raw = (payload && payload.message) || 'HTTP ' + response.status;
        throw new Error(serverMessage(raw));
    }
    return payload.data.url;
}

function go(hash) {
    window.location.hash = hash;
}

function requireLogin() {
    if (state.user) {
        return true;
    }
    document.getElementById('view').innerHTML = `
        <div class="empty">
            <div class="empty-icon">${ICONS.lock(26)}</div>
            <h2>${t('common.pleaseLogin')}</h2>
            <p>${t('common.loginRequired')}</p>
            <div class="row" style="justify-content:center">
                <a class="btn btn-primary" href="#/login">${t('common.login')}</a>
                <a class="btn" href="#/register">${t('common.createAccount')}</a>
            </div>
        </div>`;
    return false;
}

/* -------------------------------------------------------------- chrome/nav */

/** Translates the static shell (header, footer, document title). */
function applyStaticTranslations() {
    document.documentElement.lang = getLang() === 'zh' ? 'zh-CN' : 'en';
    document.title = t('app.title');
    document.querySelectorAll('[data-i18n]').forEach((node) => {
        node.textContent = t(node.dataset.i18n);
    });
    document.querySelectorAll('[data-i18n-title]').forEach((node) => {
        node.title = t(node.dataset.i18nTitle);
    });
    document.querySelectorAll('#lang-switch button').forEach((button) => {
        button.classList.toggle('on', button.dataset.lang === getLang());
    });
}

function renderChrome() {
    const account = document.getElementById('account');
    if (!state.user) {
        account.innerHTML = `<a class="btn btn-sm" href="#/login">${t('common.login')}</a>`;
    } else {
        const initials = initialsOf(state.user.name);
        const displayName = getLang() === 'zh' ? state.user.name : state.user.name.split(' ')[0];
        account.innerHTML = `
            <button class="account-btn" id="account-toggle" type="button">
                <span class="avatar">${esc(initials)}</span>${esc(displayName)}
            </button>
            <div class="menu" id="account-menu">
                <div class="menu-head">
                    <strong>${esc(state.user.name)}</strong>
                    <small>${esc(state.user.studentNo || state.user.email || '')}</small>
                </div>
                <a href="#/profile">${ICONS.user(15)} ${t('menu.profile')}</a>
                <a href="#/my-listings">${ICONS.box(15)} ${t('menu.myListings')}</a>
                <a href="#/requests">${ICONS.note(15)} ${t('menu.myRequests')}</a>
                ${state.user.admin
                    ? `<a href="#/admin">${ICONS.lock(15)} ${t('menu.admin')}</a>`
                    : ''}
                <div class="divider"></div>
                <button type="button" id="logout-btn">${ICONS.logout(15)} ${t('menu.logout')}</button>
            </div>`;
        const toggle = document.getElementById('account-toggle');
        const menu = document.getElementById('account-menu');
        toggle.addEventListener('click', (event) => {
            event.stopPropagation();
            menu.classList.toggle('open');
        });
        menu.addEventListener('click', (event) => {
            if (event.target.closest('a, button')) {
                menu.classList.remove('open');
            }
        });
        document.getElementById('logout-btn').addEventListener('click', async () => {
            await api('/auth/logout', { method: 'POST' });
            state.user = null;
            state.unread = 0;
            renderChrome();
            toast(t('toast.loggedOut'));
            go('#/home');
        });
    }

    const count = document.getElementById('bell-count');
    if (state.unread > 0) {
        count.hidden = false;
        count.textContent = state.unread > 99 ? '99+' : state.unread;
    } else {
        count.hidden = true;
    }
}

function markNav(page) {
    document.querySelectorAll('#nav a, #mobile-nav a').forEach((link) => {
        link.classList.toggle('active', link.dataset.nav === page);
    });
}

async function refreshUnread() {
    if (!state.user) {
        state.unread = 0;
        renderChrome();
        return;
    }
    try {
        const result = await api('/notifications/summary');
        state.unread = result.data.unread;
        renderChrome();
    } catch (ignored) {
        /* silent: the bell is not critical */
    }
}

/* ------------------------------------------------------------- shared bits */

function categoryOptions(selected, placeholderKey) {
    const head = placeholderKey ? `<option value="">${t(placeholderKey)}</option>` : '';
    return head + (state.meta ? state.meta.categories : []).map((item) =>
        `<option value="${esc(item.value)}" ${item.value === selected ? 'selected' : ''}>${esc(categoryLabel(item.value))}</option>`
    ).join('');
}

function conditionOptions(selected) {
    return (state.meta ? state.meta.conditions : []).map((item) =>
        `<option value="${esc(item.value)}" ${item.value === selected ? 'selected' : ''}>${esc(conditionLabel(item.value))}</option>`
    ).join('');
}

function sortOptions(selected) {
    const keys = ['newest', 'price_asc', 'price_desc'];
    return keys.map((key) => {
        const label = key === 'newest' ? t('sort.newest') : key === 'price_asc' ? t('sort.priceAsc') : t('sort.priceDesc');
        return `<option value="${key}" ${key === selected ? 'selected' : ''}>${label}</option>`;
    }).join('');
}

function listingCard(listing, isPreview = false) {
    const cat = listing.category || 'OTHER';
    const visual = listing.photoUrl
        ? `<img src="${esc(listing.photoUrl)}" alt="" data-fallback-cat="${esc(cat)}" data-fallback-size="34">`
        : `<span class="thumb-placeholder">${categorySvg(cat, 34)}</span>`;
    const favCount = listing.favoriteCount > 0
        ? `<span class="fav-pill-mini">${ICONS.heart(12)} ${listing.favoriteCount}</span>`
        : '';
    const inner = `
        <div class="thumb" data-cat="${esc(cat)}">${visual}
            <span class="tag badge-pill status-${esc(listing.status || 'AVAILABLE')}">${statusLabel(listing.status || 'AVAILABLE')}</span>
            <span class="cat-chip">${esc(categoryLabel(cat))}</span>
        </div>
        <div class="listing-body">
            <div class="listing-title">${esc(listing.title || t('publish.previewTitlePh'))}</div>
            <div class="listing-price-row">
                <div class="price">${money(listing.price)}</div>
                <span class="badge-pill badge-soft">${esc(conditionLabel(listing.condition || 'GOOD'))}</span>
            </div>
            <div class="seller-row">
                <span class="seller-chip">
                    <span class="avatar avatar-sm">${esc(initialsOf(listing.sellerName))}</span>
                    <span>${esc(listing.sellerName || '')}</span>
                </span>
                ${favCount}
            </div>
        </div>`;
    return isPreview
        ? `<div class="listing-card">${inner}</div>`
        : `<a class="listing-card" href="#/listing/${listing.id}">${inner}</a>`;
}

function renderSkeletons(count = 8) {
    const card = `
        <div class="skeleton-card">
            <div class="skeleton-box" style="aspect-ratio:4/3"></div>
            <div style="padding:14px;display:flex;flex-direction:column;gap:9px">
                <div class="skeleton-box" style="height:16px;width:86%;border-radius:6px"></div>
                <div class="skeleton-box" style="height:16px;width:54%;border-radius:6px"></div>
                <div class="skeleton-box" style="height:20px;width:44%;border-radius:6px;margin-top:4px"></div>
            </div>
        </div>`;
    return `<div class="grid cards">${Array.from({ length: count }, () => card).join('')}</div>`;
}

/* ----------------------------------------------------------------- routing */

const ROUTES = [
    { pattern: /^\/home$/, page: 'home', view: homeView },
    { pattern: /^\/listing\/(\d+)$/, page: 'home', view: listingView },
    { pattern: /^\/publish$/, page: 'my-listings', view: publishView },
    { pattern: /^\/edit\/(\d+)$/, page: 'my-listings', view: publishView },
    { pattern: /^\/my-listings$/, page: 'my-listings', view: myListingsView },
    { pattern: /^\/requests$/, page: 'requests', view: requestsView },
    { pattern: /^\/matches$/, page: 'matches', view: matchesView },
    { pattern: /^\/favorites$/, page: 'favorites', view: favoritesView },
    { pattern: /^\/notifications$/, page: 'notifications', view: notificationsView },
    { pattern: /^\/profile$/, page: 'profile', view: profileView },
    { pattern: /^\/admin$/, page: 'admin', view: adminView },
    { pattern: /^\/login$/, page: 'login', view: loginView },
    { pattern: /^\/register$/, page: 'register', view: registerView }
];

async function render() {
    const openMenu = document.getElementById('account-menu');
    if (openMenu) {
        openMenu.classList.remove('open');
    }
    const raw = (window.location.hash || '#/home').replace(/^#/, '');
    const path = raw.split('?')[0] || '/home';
    const view = document.getElementById('view');
    view.classList.remove('view-enter');
    void view.offsetWidth;
    view.classList.add('view-enter');
    view.innerHTML = `<div class="empty"><p>${t('common.loading')}</p></div>`;

    let matched = null;
    for (const route of ROUTES) {
        const result = route.pattern.exec(path);
        if (result) {
            matched = { route, params: result.slice(1) };
            break;
        }
    }
    if (!matched) {
        view.innerHTML = `<div class="empty"><div class="empty-icon">${ICONS.compass(26)}</div><h2>${t('common.pageNotFound')}</h2>
            <a class="btn btn-primary" href="#/home">${t('common.backToBrowse')}</a></div>`;
        return;
    }
    markNav(matched.route.page);
    try {
        await matched.route.view(...matched.params);
    } catch (error) {
        view.innerHTML = `<div class="empty"><div class="empty-icon">${ICONS.alert(26)}</div><h2>${t('common.somethingWrong')}</h2>
            <p>${esc(error.message)}</p><a class="btn" href="#/home">${t('common.backToBrowse')}</a></div>`;
    }
    window.scrollTo(0, 0);
}

/* -------------------------------------------------------------------- home */

function heroArtSvg() {
    return `
        <svg viewBox="0 0 180 130" width="170" height="126" fill="none" aria-hidden="true">
            <rect x="14" y="18" width="96" height="94" rx="18" fill="#e6f5f2" stroke="#99f6e4" stroke-width="1.5"/>
            <rect x="68" y="10" width="98" height="94" rx="18" fill="#ffffff" stroke="#cbd5e1" stroke-width="1.2"/>
            <circle cx="117" cy="48" r="21" fill="#0f766e" fill-opacity="0.1"/>
            <path d="M123 39l4 4-4 4M107 48v-1a4 4 0 0 1 4-4h16M111 57l-4-4 4-4M127 48v1a4 4 0 0 1-4 4h-16" stroke="#0f766e" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
            <rect x="86" y="79" width="62" height="8" rx="4" fill="#e2e8f0"/>
            <rect x="98" y="92" width="38" height="6" rx="3" fill="#fef3c7"/>
            <circle cx="38" cy="44" r="10" fill="#fef3c7" stroke="#f59e0b" stroke-width="1.4"/>
            <circle cx="42" cy="88" r="6" fill="#14b8a6" fill-opacity="0.35"/>
        </svg>`;
}

async function homeView() {
    if (!state.meta) {
        state.meta = (await api('/meta')).data;
    }
    const filters = state.search;
    const view = document.getElementById('view');

    const categoryPills = [
        `<button type="button" class="cat-pill ${filters.category === '' ? 'on' : ''}" data-cat-pill="">
            ${categorySvg('', 15)}<span>${t('home.allCategories')}</span>
        </button>`,
        ...(state.meta.categories || []).map((cat) => `
            <button type="button" class="cat-pill ${filters.category === cat.value ? 'on' : ''}" data-cat-pill="${esc(cat.value)}">
                ${categorySvg(cat.value, 15)}<span>${esc(categoryLabel(cat.value))}</span>
            </button>`)
    ].join('');

    const conditionChips = (state.meta.conditions || []).map((condition) => {
        const on = filters.conditions.includes(condition.value);
        return `<span class="chip ${on ? 'on' : ''}" data-condition="${condition.value}">${on ? ICONS.check(12) : ''}${esc(conditionLabel(condition.value))}</span>`;
    }).join('');

    view.innerHTML = `
        <section class="hero-banner">
            <div class="hero-copy">
                <div class="hero-pill"><span class="hero-pill-dot"></span><span>${t('home.badge')}</span></div>
                <h1>${t('home.title')}</h1>
                <p>${t('home.subtitle')}</p>
                <div class="row">
                    <a class="btn btn-primary" href="${state.user ? '#/publish' : '#/login'}">${t('home.sellCta')}</a>
                    <a class="btn" href="#/requests">${t('home.postRequest')}</a>
                </div>
            </div>
            <div class="hero-art">${heroArtSvg()}</div>
        </section>

        <div class="cat-pills" id="cat-pills">${categoryPills}</div>

        <form class="filter-panel" id="filter-form">
            <div class="filter-grid">
                <div class="field">
                    <label for="f-keyword">${t('filter.keyword')}</label>
                    <div class="input-wrap">
                        <span class="input-icon">${ICONS.search(15)}</span>
                        <input class="has-icon" id="f-keyword" placeholder="${t('filter.keywordPh')}" value="${esc(filters.keyword)}">
                    </div>
                </div>
                <div class="field">
                    <label for="f-category">${t('filter.category')}</label>
                    <select id="f-category">${categoryOptions(filters.category, 'filter.allCategories')}</select>
                </div>
                <div class="field">
                    <label for="f-min">${t('filter.minPrice')}</label>
                    <div class="input-wrap">
                        <span class="input-prefix">¥</span>
                        <input class="has-prefix" id="f-min" type="number" min="0" step="1" placeholder="${t('filter.zero')}" value="${esc(filters.min)}">
                    </div>
                </div>
                <div class="field">
                    <label for="f-max">${t('filter.maxPrice')}</label>
                    <div class="input-wrap">
                        <span class="input-prefix">¥</span>
                        <input class="has-prefix" id="f-max" type="number" min="0" step="1" placeholder="${t('filter.anyPrice')}" value="${esc(filters.max)}">
                    </div>
                </div>
                <div class="field">
                    <label for="f-sort">${t('filter.sort')}</label>
                    <select id="f-sort">${sortOptions(filters.sort)}</select>
                </div>
            </div>
            <div class="row" style="margin-top:14px">
                <span style="font-size:13px;font-weight:600;color:var(--text-soft)">${t('filter.condition')}</span>
                <div class="chips" id="condition-chips">${conditionChips}</div>
                <span class="spacer"></span>
                <button class="btn btn-sm" type="button" id="reset-filters">${t('filter.reset')}</button>
                <button class="btn btn-primary btn-sm" type="submit">${ICONS.search(14)} ${t('filter.search')}</button>
            </div>
        </form>

        <div id="results">${renderSkeletons(8)}</div>`;

    document.getElementById('cat-pills').addEventListener('click', (event) => {
        const pill = event.target.closest('[data-cat-pill]');
        if (!pill) {
            return;
        }
        const value = pill.dataset.catPill;
        filters.category = value;
        filters.page = 0;
        document.getElementById('f-category').value = value;
        document.querySelectorAll('#cat-pills [data-cat-pill]').forEach((node) => {
            node.classList.toggle('on', node.dataset.catPill === value);
        });
        loadResults();
    });

    document.getElementById('condition-chips').addEventListener('click', (event) => {
        const chip = event.target.closest('[data-condition]');
        if (!chip) {
            return;
        }
        const value = chip.dataset.condition;
        const active = filters.conditions.includes(value);
        filters.conditions = active
            ? filters.conditions.filter((item) => item !== value)
            : filters.conditions.concat(value);
        chip.classList.toggle('on', !active);
        chip.innerHTML = (!active ? ICONS.check(12) : '') + esc(conditionLabel(value));
    });

    document.getElementById('filter-form').addEventListener('submit', (event) => {
        event.preventDefault();
        filters.keyword = document.getElementById('f-keyword').value.trim();
        filters.category = document.getElementById('f-category').value;
        filters.min = document.getElementById('f-min').value;
        filters.max = document.getElementById('f-max').value;
        filters.sort = document.getElementById('f-sort').value;
        filters.page = 0;
        document.querySelectorAll('#cat-pills [data-cat-pill]').forEach((node) => {
            node.classList.toggle('on', node.dataset.catPill === filters.category);
        });
        loadResults();
    });

    document.getElementById('reset-filters').addEventListener('click', () => {
        state.search = { keyword: '', category: '', min: '', max: '', conditions: [], sort: 'newest', page: 0 };
        homeView();
    });

    document.getElementById('f-category').addEventListener('change', () => {
        document.getElementById('filter-form').requestSubmit();
    });
    document.getElementById('f-sort').addEventListener('change', () => {
        document.getElementById('filter-form').requestSubmit();
    });

    await loadResults();
}

async function loadResults() {
    const filters = state.search;
    const params = new URLSearchParams();
    if (filters.keyword) params.set('keyword', filters.keyword);
    if (filters.category) params.set('category', filters.category);
    if (filters.min !== '') params.set('minPrice', filters.min);
    if (filters.max !== '') params.set('maxPrice', filters.max);
    if (filters.sort) params.set('sort', filters.sort);
    filters.conditions.forEach((condition) => params.append('condition', condition));
    params.set('page', filters.page);
    params.set('size', '20');

    const container = document.getElementById('results');
    container.innerHTML = renderSkeletons(8);
    try {
        const result = await api('/search?' + params.toString());
        const page = result.data;
        if (!page.items.length) {
            container.innerHTML = `
                <div class="empty">
                    <div class="empty-icon">${ICONS.search(26)}</div>
                    <h2>${t('home.emptyTitle')}</h2>
                    <p>${t('home.emptyHint')}</p>
                    <button class="btn" id="clear-all">${t('home.clearFilters')}</button>
                </div>`;
            const clear = document.getElementById('clear-all');
            if (clear) {
                clear.addEventListener('click', () => {
                    state.search = { keyword: '', category: '', min: '', max: '', conditions: [], sort: 'newest', page: 0 };
                    homeView();
                });
            }
            return;
        }
        container.innerHTML = `
            <div class="row" style="margin-bottom:14px;color:var(--text-soft);font-size:13.5px;font-weight:550">
                <span>${t(page.total === 1 ? 'home.countOne' : 'home.countMany', { n: page.total })}</span>
            </div>
            <div class="grid cards">${page.items.map((item) => listingCard(item)).join('')}</div>
            ${pagination(page)}`;

        attachThumbFallbacks(container);

        container.querySelectorAll('[data-page]').forEach((button) => {
            button.addEventListener('click', () => {
                state.search.page = Number(button.dataset.page);
                loadResults();
            });
        });
    } catch (error) {
        container.innerHTML = `<div class="empty"><div class="empty-icon">${ICONS.alert(26)}</div><p>${esc(error.message)}</p></div>`;
    }
}

function pagination(page) {
    if (page.totalPages <= 1) {
        return '';
    }
    return `
        <div class="pagination">
            <button class="btn btn-sm" data-page="${page.page - 1}" ${page.page === 0 ? 'disabled' : ''}>${t('common.previous')}</button>
            <span>${t('common.pageOf', { page: page.page + 1, total: page.totalPages })}</span>
            <button class="btn btn-sm" data-page="${page.page + 1}" ${page.page + 1 >= page.totalPages ? 'disabled' : ''}>${t('common.next')}</button>
        </div>`;
}

/* ---------------------------------------------------------- listing detail */

async function listingView(id) {
    if (!state.meta) {
        state.meta = (await api('/meta')).data;
    }
    const detail = (await api('/listings/' + id)).data;
    const listing = detail.listing;
    const view = document.getElementById('view');

    const history = detail.history.length
        ? `<ul class="timeline">${detail.history.map((item) => `
            <li><span class="dot"></span><span>${item.fromStatus
                ? statusLabel(item.fromStatus) + ' → '
                : t('detail.createdAs', { status: statusLabel(item.toStatus) })}${item.fromStatus ? statusLabel(item.toStatus) : ''}</span>
            <span style="color:var(--text-faint);font-size:12px">${dateStr(item.changedAt)}</span></li>`).join('')}</ul>`
        : `<p style="color:var(--text-faint);font-size:13px">${t('detail.noHistory')}</p>`;

    const ownerActions = detail.owner ? `
        <div class="card tight" style="margin-top:16px;background:var(--surface-2)">
            <h3>${t('detail.sellerActions')}</h3>
            <div class="row">
                ${listing.status === 'AVAILABLE' ? `<button class="btn btn-sm" id="act-reserve">${t('detail.reserve')}</button>` : ''}
                ${listing.status === 'RESERVED' ? `<button class="btn btn-sm btn-primary" id="act-sold">${t('detail.markSold')}</button>
                     <button class="btn btn-sm" id="act-available">${t('detail.markAvailable')}</button>` : ''}
                ${listing.status !== 'SOLD' ? `<a class="btn btn-sm" href="#/edit/${listing.id}">${t('common.edit')}</a>` : ''}
                <button class="btn btn-sm btn-danger" id="act-delete">${t('common.delete')}</button>
            </div>
            <p class="hint" style="margin:10px 0 0;font-size:12.5px;color:var(--text-faint)">${t('detail.statusHint')}</p>
        </div>` : '';

    const favoriteButton = state.user && !detail.owner
        ? `<button class="btn btn-fav ${detail.favorite ? 'is-saved' : ''}" id="fav-btn">
                ${detail.favorite ? ICONS.heartSolid(16) : ICONS.heart(16)}
                <span>${detail.favorite ? t('common.saveState') : t('common.unsaved')}</span>
           </button>`
        : '';
    const reportButton = state.user && !detail.owner
        ? `<button class="btn btn-sm" type="button" id="report-btn">${ICONS.alert(14)} ${t('detail.report')}</button>`
        : '';

    const sellerContact = (listing.sellerContact || '').trim();
    let contactBlock;
    if (!state.user) {
        contactBlock = `<div class="contact-box">
                <small>${t('detail.contact')}</small>
                <p class="hint" style="margin:4px 0 8px">${t('detail.loginToContact')}</p>
                <a class="btn btn-sm btn-primary" href="#/login">${t('detail.loginToView')}</a>
           </div>`;
    } else if (sellerContact) {
        contactBlock = `<div class="contact-box">
                <small>${detail.owner ? t('detail.contactOwner') : t('detail.contact')}</small>
                <div class="row" style="justify-content:space-between;gap:8px;flex-wrap:nowrap;align-items:center">
                    <strong style="font-size:14px;word-break:break-word;min-width:0">${esc(sellerContact)}</strong>
                    <button class="btn btn-sm" type="button" id="copy-contact">${t('detail.copyContact')}</button>
                </div>
           </div>`;
    } else if (detail.owner) {
        contactBlock = `<div class="contact-box">
                <small>${t('detail.contact')}</small>
                <p class="hint" style="margin:4px 0 8px">${t('detail.contactOwnerMissing')}</p>
                <a class="btn btn-sm" href="#/profile">${t('detail.goProfile')}</a>
           </div>`;
    } else {
        contactBlock = `<div class="contact-box">
                <small>${t('detail.contact')}</small>
                <p class="hint" style="margin:4px 0 0">${t('detail.contactMissing')}</p>
           </div>`;
    }

    view.innerHTML = `
        <div class="row" style="margin-bottom:16px;justify-content:space-between">
            <a class="btn btn-sm btn-ghost" href="#/home">${t('common.backToBrowse')}</a>
            <button class="btn btn-sm" type="button" id="copy-link">${ICONS.copy(14)} ${t('detail.copyLink')}</button>
        </div>
        <div class="grid split">
            <div class="card">
                <div class="row" style="align-items:center;gap:8px;margin-bottom:12px">
                    <span class="badge-pill status-${listing.status}">${statusLabel(listing.status)}</span>
                    <span class="badge-pill badge-soft">${esc(conditionLabel(listing.condition))}</span>
                    <span class="badge-pill badge-accent">${esc(categoryLabel(listing.category))}</span>
                </div>
                <div class="detail-head">
                    <div>
                        <h1 style="margin-bottom:6px">${esc(listing.title)}</h1>
                        <div class="listing-meta">${tEsc('detail.listedOn', { date: dayStr(listing.createdAt), seller: listing.sellerName })}</div>
                    </div>
                    <div class="detail-price">${money(listing.price)}</div>
                </div>
                <div class="thumb detail-media" data-cat="${esc(listing.category)}">
                    ${listing.photoUrl
                        ? `<img src="${esc(listing.photoUrl)}" alt="" data-fallback-cat="${esc(listing.category)}" data-fallback-size="52">`
                        : `<span class="thumb-placeholder" style="width:92px;height:92px;border-radius:24px">${categorySvg(listing.category, 50)}</span>`}
                </div>
                <h3>${t('detail.description')}</h3>
                <p class="detail-body">${esc(listing.description)}</p>
                <div class="row" style="margin-top:18px">${favoriteButton}${reportButton}</div>
                ${ownerActions}
            </div>

            <div class="stack sticky-side">
                <div class="card tight">
                    <div class="row" style="margin-bottom:14px;padding-bottom:12px;border-bottom:1px solid var(--border)">
                        <span class="avatar" style="width:38px;height:38px;font-size:14px">${esc(initialsOf(listing.sellerName))}</span>
                        <div>
                            <strong style="display:block;font-size:14.5px">${esc(listing.sellerName)}</strong>
                            <small style="color:var(--text-faint);font-size:12px">${t('detail.campusSeller')}</small>
                        </div>
                    </div>
                    ${contactBlock}
                    <h3>${t('detail.itemDetails')}</h3>
                    <dl class="kv">
                        <dt>${t('detail.price')}</dt><dd style="color:var(--accent-dark);font-weight:700">${money(listing.price)}</dd>
                        <dt>${t('detail.condition')}</dt><dd>${esc(conditionLabel(listing.condition))}</dd>
                        <dt>${t('detail.category')}</dt><dd>${esc(categoryLabel(listing.category))}</dd>
                        <dt>${t('detail.status')}</dt><dd>${statusLabel(listing.status)}</dd>
                        <dt>${t('detail.favoritedBy')}</dt><dd>${listing.favoriteCount}</dd>
                        <dt>${t('detail.lastUpdate')}</dt><dd>${dateStr(listing.updatedAt)}</dd>
                    </dl>
                </div>
                <div class="card tight">
                    <h3>${t('detail.statusHistory')}</h3>
                    ${history}
                </div>
            </div>
        </div>`;

    attachThumbFallbacks(view);

    const copyBtn = document.getElementById('copy-link');
    if (copyBtn) {
        copyBtn.addEventListener('click', async () => {
            try {
                if (navigator.clipboard && navigator.clipboard.writeText) {
                    await navigator.clipboard.writeText(window.location.href);
                }
                toast(t('detail.linkCopied'));
            } catch (ignored) {
                toast(t('detail.linkCopied'));
            }
        });
    }

    const copyContactBtn = document.getElementById('copy-contact');
    if (copyContactBtn) {
        copyContactBtn.addEventListener('click', async () => {
            try {
                if (navigator.clipboard && navigator.clipboard.writeText) {
                    await navigator.clipboard.writeText(sellerContact);
                }
                toast(t('detail.contactCopied'));
            } catch (ignored) {
                toast(t('detail.contactCopied'));
            }
        });
    }

    const favButton = document.getElementById('fav-btn');
    if (favButton) {
        favButton.addEventListener('click', async () => {
            try {
                if (detail.favorite) {
                    await api('/favorites/' + listing.id, { method: 'DELETE' });
                    toast(t('toast.favRemoved'));
                } else {
                    await api('/favorites/' + listing.id, { method: 'POST' });
                    toast(t('toast.favAdded'));
                }
                listingView(id);
            } catch (error) {
                toast(error.message, true);
            }
        });
    }

    const reportButton2 = document.getElementById('report-btn');
    if (reportButton2) {
        reportButton2.addEventListener('click', async () => {
            const reason = window.prompt(t('detail.reportPrompt'), '');
            if (reason === null) {
                return;
            }
            if (!reason.trim()) {
                toast(t('detail.reportPrompt'), true);
                return;
            }
            try {
                await api('/listings/' + listing.id + '/report', { method: 'POST', body: { reason } });
                toast(t('detail.reportSent'));
            } catch (error) {
                toast(error.message, true);
            }
        });
    }

    const act = (elementId, target, messageKey) => {
        const button = document.getElementById(elementId);
        if (!button) {
            return;
        }
        button.addEventListener('click', async () => {
            try {
                await api('/listings/' + listing.id + '/status', { method: 'PUT', body: { status: target } });
                toast(t(messageKey));
                listingView(id);
                refreshUnread();
            } catch (error) {
                toast(error.message, true);
            }
        });
    };
    act('act-reserve', 'RESERVED', 'toast.reserved');
    act('act-sold', 'SOLD', 'toast.sold');
    act('act-available', 'AVAILABLE', 'toast.available');

    const deleteButton = document.getElementById('act-delete');
    if (deleteButton) {
        deleteButton.addEventListener('click', async () => {
            if (!window.confirm(t('detail.confirmDelete'))) {
                return;
            }
            try {
                await api('/listings/' + listing.id, { method: 'DELETE' });
                toast(t('toast.deleted'));
                go('#/my-listings');
            } catch (error) {
                toast(error.message, true);
            }
        });
    }
}

/* --------------------------------------------------------- publish / edit */

async function publishView(editId) {
    if (!requireLogin()) {
        return;
    }
    if (!state.meta) {
        state.meta = (await api('/meta')).data;
    }
    let existing = null;
    if (editId) {
        const detail = (await api('/listings/' + editId)).data;
        if (!detail.owner) {
            document.getElementById('view').innerHTML = `<div class="empty"><div class="empty-icon">${ICONS.lock(26)}</div>
                <h2>${t('publish.notOwner')}</h2><a class="btn" href="#/home">${t('common.backToBrowse')}</a></div>`;
            return;
        }
        existing = detail.listing;
    }

    document.getElementById('view').innerHTML = `
        <div class="page-head">
            <div>
                <h1>${existing ? t('publish.titleEdit') : t('publish.titleNew')}</h1>
                <p>${t('publish.subtitle')}</p>
            </div>
            <a class="btn" href="#/my-listings">${t('publish.myListings')}</a>
        </div>
        <div class="publish-grid">
            <form class="card" id="listing-form">
                <div class="field">
                    <label for="l-title">${t('form.title')}</label>
                    <input id="l-title" maxlength="100" required placeholder="${t('form.titlePh')}" value="${esc(existing ? existing.title : '')}">
                </div>
                <div class="field-row">
                    <div class="field">
                        <label for="l-category">${t('form.category')}</label>
                        <select id="l-category">${categoryOptions(existing ? existing.category : '')}</select>
                    </div>
                    <div class="field">
                        <label for="l-condition">${t('form.condition')}</label>
                        <select id="l-condition">${conditionOptions(existing ? existing.condition : 'GOOD')}</select>
                    </div>
                </div>
                <div class="field">
                    <label for="l-price">${t('form.price')}</label>
                    <div class="input-wrap">
                        <span class="input-prefix">¥</span>
                        <input class="has-prefix" id="l-price" type="number" min="0.01" step="0.01" required value="${existing ? existing.price : ''}">
                    </div>
                </div>
                <div class="field">
                    <label for="l-description">${t('form.description')}</label>
                    <textarea id="l-description" maxlength="2000" required placeholder="${t('form.descriptionPh')}">${esc(existing ? existing.description : '')}</textarea>
                </div>
                <div class="field">
                    <label for="l-photo">${t('form.photo')}</label>
                    <input id="l-photo" maxlength="300" placeholder="https://…" value="${esc(existing && existing.photoUrl ? existing.photoUrl : '')}">
                    <span class="hint">${t('publish.photoHint')}</span>
                </div>
                <div class="field">
                    <label for="l-photo-file">${t('form.upload')}</label>
                    <input id="l-photo-file" type="file" accept="image/jpeg,image/png,image/webp">
                    <span class="hint">${t('form.uploadHint')}</span>
                </div>
                <div class="row">
                    <button class="btn btn-primary" type="submit">${existing ? t('publish.submitEdit') : t('publish.submitNew')}</button>
                    <button class="btn" type="button" id="cancel-btn">${t('common.cancel')}</button>
                </div>
            </form>

            <aside class="sticky-side">
                <div style="margin-bottom:10px">
                    <h3 style="margin-bottom:2px">${t('publish.preview')}</h3>
                    <p style="font-size:12.5px;color:var(--text-faint);margin:0">${t('publish.previewHint')}</p>
                </div>
                <div id="preview-slot"></div>
            </aside>
        </div>`;

    const updatePreview = () => {
        const slot = document.getElementById('preview-slot');
        if (!slot) {
            return;
        }
        const previewData = {
            id: existing ? existing.id : 0,
            title: document.getElementById('l-title').value.trim(),
            category: document.getElementById('l-category').value || 'BOOKS',
            condition: document.getElementById('l-condition').value || 'GOOD',
            price: Number(document.getElementById('l-price').value) || 0,
            status: existing ? existing.status : 'AVAILABLE',
            photoUrl: document.getElementById('l-photo').value.trim() || null,
            sellerName: (state.user && state.user.name) || t('publish.previewSeller'),
            favoriteCount: existing ? existing.favoriteCount : 0
        };
        slot.innerHTML = listingCard(previewData, true);
        attachThumbFallbacks(slot);
    };

    ['l-title', 'l-category', 'l-condition', 'l-price', 'l-photo'].forEach((fieldId) => {
        const el = document.getElementById(fieldId);
        if (el) {
            el.addEventListener('input', updatePreview);
            el.addEventListener('change', updatePreview);
        }
    });
    updatePreview();

    document.getElementById('l-photo-file').addEventListener('change', async (event) => {
        const file = event.target.files && event.target.files[0];
        if (!file) {
            return;
        }
        const label = document.getElementById('l-photo-file');
        const hint = label.parentElement.querySelector('.hint');
        const originalHint = hint.textContent;
        hint.textContent = t('form.uploading');
        label.disabled = true;
        try {
            const url = await uploadImage(file);
            document.getElementById('l-photo').value = url;
            document.getElementById('l-photo').dispatchEvent(new Event('input'));
            toast(t('form.uploaded'));
        } catch (error) {
            toast(error.message || t('form.uploadFailed'), true);
        } finally {
            hint.textContent = originalHint;
            label.disabled = false;
            label.value = '';
        }
    });

    document.getElementById('cancel-btn').addEventListener('click', () => go(existing ? '#/listing/' + existing.id : '#/home'));

    document.getElementById('listing-form').addEventListener('submit', async (event) => {
        event.preventDefault();
        const body = {
            title: document.getElementById('l-title').value.trim(),
            category: document.getElementById('l-category').value,
            condition: document.getElementById('l-condition').value,
            price: Number(document.getElementById('l-price').value),
            description: document.getElementById('l-description').value.trim(),
            photoUrl: document.getElementById('l-photo').value.trim() || null
        };
        try {
            const result = existing
                ? await api('/listings/' + existing.id, { method: 'PUT', body })
                : await api('/listings', { method: 'POST', body });
            if (!existing && result.data.matchCount === 0) {
                // No buyer request matched the new listing: ask the seller for a clearer description.
                toast(t('publish.thinHint'));
            } else {
                toast(t(existing ? 'toast.updated' : 'toast.published'));
            }
            refreshUnread();
            go('#/listing/' + result.data.id);
        } catch (error) {
            toast(error.message, true);
        }
    });
}

/* ------------------------------------------------------------- my listings */

async function myListingsView() {
    if (!requireLogin()) {
        return;
    }
    const listings = (await api('/my/listings')).data;
    const view = document.getElementById('view');

    const availableCount = listings.filter((x) => x.status === 'AVAILABLE').length;
    const reservedCount = listings.filter((x) => x.status === 'RESERVED').length;
    const soldCount = listings.filter((x) => x.status === 'SOLD').length;
    const favTotal = listings.reduce((sum, x) => sum + Number(x.favoriteCount || 0), 0);

    const rows = listings.map((listing) => `
        <tr>
            <td>
                <div class="row" style="gap:10px;flex-wrap:nowrap">
                    <div class="table-thumb thumb" data-cat="${esc(listing.category)}">
                        ${listing.photoUrl
                            ? `<img src="${esc(listing.photoUrl)}" alt="" data-fallback-cat="${esc(listing.category)}" data-fallback-size="18">`
                            : categorySvg(listing.category, 18)}
                    </div>
                    <div style="min-width:0">
                        <a href="#/listing/${listing.id}" style="font-weight:600;color:var(--text)">${esc(listing.title)}</a>
                        <div class="listing-meta">${esc(categoryLabel(listing.category))} · ${esc(conditionLabel(listing.condition))}</div>
                    </div>
                </div>
            </td>
            <td style="font-weight:700;color:var(--accent-dark);font-variant-numeric:tabular-nums;white-space:nowrap">${money(listing.price)}</td>
            <td><span class="badge-pill status-${listing.status}">${statusLabel(listing.status)}</span></td>
            <td><span class="fav-pill-mini">${ICONS.heart(13)} ${listing.favoriteCount}</span></td>
            <td style="color:var(--text-faint);font-size:13px;white-space:nowrap">${dayStr(listing.createdAt)}</td>
            <td>
                <div class="row" style="gap:6px;justify-content:flex-end;flex-wrap:nowrap">
                    ${listing.status !== 'SOLD' ? `<a class="btn btn-sm" href="#/edit/${listing.id}">${t('common.edit')}</a>` : ''}
                    ${listing.status === 'AVAILABLE' ? `<button class="btn btn-sm" data-reserve="${listing.id}">${t('my.reserve')}</button>` : ''}
                    ${listing.status === 'RESERVED' ? `<button class="btn btn-sm btn-primary" data-sold="${listing.id}">${t('my.sold')}</button>` : ''}
                    <button class="btn btn-sm btn-danger" data-delete="${listing.id}">${t('common.delete')}</button>
                </div>
            </td>
        </tr>`).join('');

    view.innerHTML = `
        <div class="page-head">
            <div><h1>${t('my.title')}</h1>
                <p>${t(listings.length === 1 ? 'my.subtitleOne' : 'my.subtitleMany', { n: listings.length })}</p></div>
            <a class="btn btn-primary" href="#/publish">${t('my.new')}</a>
        </div>
        ${listings.length ? `
        <div class="stat-grid">
            <div class="stat-card"><span>${t('my.statTotal')}</span><strong>${listings.length}</strong></div>
            <div class="stat-card"><span>${t('my.statAvailable')}</span><strong style="color:var(--green)">${availableCount}</strong></div>
            <div class="stat-card"><span>${t('my.statReserved')}</span><strong style="color:var(--amber)">${reservedCount}</strong></div>
            <div class="stat-card"><span>${t('my.statSold')}</span><strong style="color:var(--text-soft)">${soldCount}</strong></div>
            <div class="stat-card"><span>${t('my.statFavorites')}</span><strong style="color:var(--rose)">${favTotal}</strong></div>
        </div>
        <div class="card table-wrap" style="padding:0;overflow-x:auto">
            <table>
                <thead><tr>
                    <th>${t('my.item')}</th><th>${t('my.price')}</th><th>${t('my.status')}</th>
                    <th>${t('my.favorites')}</th><th>${t('my.published')}</th><th></th>
                </tr></thead>
                <tbody>${rows}</tbody>
            </table>
        </div>` : `<div class="empty"><div class="empty-icon">${ICONS.box(26)}</div><h2>${t('my.emptyTitle')}</h2>
            <p>${t('my.emptyHint')}</p><a class="btn btn-primary" href="#/publish">${t('my.sell')}</a></div>`}`;

    attachThumbFallbacks(view);

    const change = async (id, status, messageKey) => {
        try {
            await api('/listings/' + id + '/status', { method: 'PUT', body: { status } });
            toast(t(messageKey));
            myListingsView();
        } catch (error) {
            toast(error.message, true);
        }
    };
    view.querySelectorAll('[data-reserve]').forEach((button) => {
        button.addEventListener('click', () => change(button.dataset.reserve, 'RESERVED', 'toast.reserved'));
    });
    view.querySelectorAll('[data-sold]').forEach((button) => {
        button.addEventListener('click', () => change(button.dataset.sold, 'SOLD', 'toast.sold'));
    });
    view.querySelectorAll('[data-delete]').forEach((button) => {
        button.addEventListener('click', async () => {
            if (!window.confirm(t('detail.confirmDelete'))) {
                return;
            }
            try {
                await api('/listings/' + button.dataset.delete, { method: 'DELETE' });
                toast(t('toast.deleted'));
                myListingsView();
            } catch (error) {
                toast(error.message, true);
            }
        });
    });
}

/* --------------------------------------------------------------- requests */

async function requestsView() {
    if (!requireLogin()) {
        return;
    }
    if (!state.meta) {
        state.meta = (await api('/meta')).data;
    }
    const requests = (await api('/my/requests')).data;
    const view = document.getElementById('view');

    const list = requests.map((request) => `
        <div class="card tight">
            <div class="row" style="justify-content:space-between;align-items:flex-start">
                <div>
                    <div class="row" style="gap:8px">
                        <strong style="font-size:15.5px">${esc(request.keywords)}</strong>
                        <span class="badge-pill ${request.status === 'ACTIVE' ? 'status-AVAILABLE' : 'status-SOLD'}">${t('reqState.' + request.status)}</span>
                    </div>
                    <div class="listing-meta" style="margin-top:6px">
                        <span class="badge-pill badge-soft">${esc(categoryLabel(request.category))}</span>
                        <span>${t('req.budget', { min: money(request.minBudget), max: money(request.maxBudget) })}</span>
                        <span>·</span>
                        <span>${t('req.acceptableCondition', { condition: conditionLabel(request.acceptableCondition) })}</span>
                    </div>
                    ${request.requirements ? `<div class="listing-meta" style="margin-top:6px;color:var(--text-soft)">${esc(request.requirements)}</div>` : ''}
                </div>
                ${request.status === 'ACTIVE' ? `<button class="btn btn-sm btn-danger" data-close="${request.id}">${t('req.close')}</button>` : ''}
            </div>
        </div>`).join('');

    view.innerHTML = `
        <div class="page-head">
            <div><h1>${t('req.title')}</h1><p>${t('req.subtitle')}</p></div>
        </div>
        <div class="grid split">
            <div class="stack">
                <h2>${t('req.mine', { n: requests.length })}</h2>
                ${requests.length ? list : `<div class="empty"><div class="empty-icon">${ICONS.note(26)}</div><p>${t('req.emptyHint')}</p></div>`}
            </div>
            <form class="card sticky-side" id="request-form">
                <h3>${t('req.newTitle')}</h3>
                <div class="field">
                    <label for="r-keywords">${t('req.keywords')}</label>
                    <input id="r-keywords" maxlength="200" required placeholder="${t('req.keywordsPh')}">
                </div>
                <div class="field">
                    <label for="r-category">${t('form.category')}</label>
                    <select id="r-category">${categoryOptions('')}</select>
                </div>
                <div class="field-row">
                    <div class="field">
                        <label for="r-min">${t('req.minBudget')}</label>
                        <div class="input-wrap">
                            <span class="input-prefix">¥</span>
                            <input class="has-prefix" id="r-min" type="number" min="0.01" step="0.01" required>
                        </div>
                    </div>
                    <div class="field">
                        <label for="r-max">${t('req.maxBudget')}</label>
                        <div class="input-wrap">
                            <span class="input-prefix">¥</span>
                            <input class="has-prefix" id="r-max" type="number" min="0.01" step="0.01" required>
                        </div>
                    </div>
                </div>
                <div class="field">
                    <label for="r-condition">${t('req.condition')}</label>
                    <select id="r-condition">${conditionOptions('GOOD')}</select>
                </div>
                <div class="field">
                    <label for="r-requirements">${t('req.requirements')}</label>
                    <textarea id="r-requirements" maxlength="500" style="min-height:76px"></textarea>
                </div>
                <button class="btn btn-primary btn-block" type="submit">${t('req.publish')}</button>
            </form>
        </div>`;

    view.querySelectorAll('[data-close]').forEach((button) => {
        button.addEventListener('click', async () => {
            try {
                await api('/requests/' + button.dataset.close + '/close', { method: 'POST' });
                toast(t('toast.reqClosed'));
                requestsView();
            } catch (error) {
                toast(error.message, true);
            }
        });
    });

    document.getElementById('request-form').addEventListener('submit', async (event) => {
        event.preventDefault();
        const body = {
            keywords: document.getElementById('r-keywords').value.trim(),
            category: document.getElementById('r-category').value,
            minBudget: Number(document.getElementById('r-min').value),
            maxBudget: Number(document.getElementById('r-max').value),
            acceptableCondition: document.getElementById('r-condition').value,
            requirements: document.getElementById('r-requirements').value.trim() || null
        };
        try {
            await api('/requests', { method: 'POST', body });
            toast(t('toast.reqPublished'));
            refreshUnread();
            requestsView();
        } catch (error) {
            toast(error.message, true);
        }
    });
}

/* ---------------------------------------------------------------- matches */

function scoreRingSvg(score) {
    const clamped = Math.max(0, Math.min(1, Number(score || 0)));
    const r = 34;
    const c = 2 * Math.PI * r;
    const offset = c * (1 - clamped);
    return `
        <div class="score-ring-wrap">
            <div class="score-svg">
                <svg viewBox="0 0 80 80" width="80" height="80" aria-hidden="true">
                    <circle class="score-track" cx="40" cy="40" r="${r}" fill="none" stroke-width="6"/>
                    <circle class="score-arc" cx="40" cy="40" r="${r}" fill="none" stroke-width="6"
                        stroke-dasharray="${c.toFixed(2)}" stroke-dashoffset="${offset.toFixed(2)}"/>
                </svg>
                <span class="score-val">${clamped.toFixed(2)}</span>
            </div>
            <span class="score-cap">${t('match.scoreLabel')}</span>
        </div>`;
}

async function matchesView() {
    if (!requireLogin()) {
        return;
    }
    const matches = (await api('/matches')).data;
    const view = document.getElementById('view');

    const cards = matches.map((match) => {
        const listing = match.listing;
        const request = match.request;
        const bar = (label, value) => `
            <div class="score-bar">
                <span>${label}</span>
                <div class="bar"><span style="width:${Math.round(value * 100)}%"></span></div>
                <span style="text-align:right;font-variant-numeric:tabular-nums">${value.toFixed(2)}</span>
            </div>`;
        return `
            <div class="card">
                <div class="match-card">
                    ${scoreRingSvg(match.score)}
                    <div>
                        <div class="row" style="gap:8px">
                            <span class="badge-pill badge-accent">${t(match.myRole === 'SELLER' ? 'match.itemFound' : 'match.requestFound')}</span>
                            <span class="badge-pill badge-soft">${t('match.matchedOn', { date: dayStr(match.createdAt) })}</span>
                        </div>
                        <h3 style="margin:10px 0 3px">
                            <a href="#/listing/${listing.id}">${esc(listing.title)}</a>
                            <span style="font-weight:700;color:var(--accent-dark);font-size:15px">· ${money(listing.price)}</span>
                        </h3>
                        <div class="listing-meta">
                            ${tEsc('match.listingLine', {
                                condition: conditionLabel(listing.condition),
                                category: categoryLabel(listing.category),
                                seller: listing.sellerName
                            })}
                        </div>
                        <div class="listing-meta" style="margin-top:6px">
                            ${tEsc('match.requestLine', {
                                keywords: request.keywords,
                                min: money(request.minBudget),
                                max: money(request.maxBudget),
                                buyer: request.buyerName
                            })}
                        </div>
                        <div class="score-bars">
                            ${bar(t('match.ruleCategory'), match.categoryScore)}
                            ${bar(t('match.rulePrice'), match.priceScore)}
                            ${bar(t('match.ruleCondition'), match.conditionScore)}
                            ${bar(t('match.ruleKeyword'), match.keywordScore)}
                        </div>
                    </div>
                </div>
            </div>`;
    }).join('');

    view.innerHTML = `
        <div class="page-head">
            <div><h1>${t('match.title')}</h1><p>${t('match.subtitle')}</p></div>
            <a class="btn" href="#/requests">${t('match.myRequests')}</a>
        </div>
        ${matches.length ? `<div class="stack">${cards}</div>` : `
            <div class="empty">
                <div class="empty-icon">${ICONS.handshake(26)}</div>
                <h2>${t('match.emptyTitle')}</h2>
                <p>${t('match.emptyHint')}</p>
                <div class="row" style="justify-content:center">
                    <a class="btn btn-primary" href="#/publish">${t('match.sell')}</a>
                    <a class="btn" href="#/requests">${t('match.postRequest')}</a>
                </div>
            </div>`}`;
}

/* -------------------------------------------------------------- favorites */

async function favoritesView() {
    if (!requireLogin()) {
        return;
    }
    const favorites = (await api('/favorites')).data;
    const view = document.getElementById('view');

    view.innerHTML = `
        <div class="page-head">
            <div><h1>${t('fav.title')}</h1><p>${t('fav.subtitle')}</p></div>
            ${favorites.length ? `<span class="badge-pill badge-accent">${favorites.length}</span>` : ''}
        </div>
        ${favorites.length
            ? `<div class="grid cards">${favorites.map((item) => listingCard(item)).join('')}</div>`
            : `<div class="empty"><div class="empty-icon">${ICONS.heart(26)}</div><h2>${t('fav.emptyTitle')}</h2>
               <p>${t('fav.emptyHint')}</p>
               <a class="btn btn-primary" href="#/home">${t('fav.browse')}</a></div>`}`;

    attachThumbFallbacks(view);
}

/* ----------------------------------------------------------- notifications */

function notificationItem(item) {
    return `
        <div class="card tight notif-card ${item.read ? '' : 'unread'}">
            <div class="row notif-row">
                <div class="notif-main">
                    <div class="row" style="gap:8px;flex-wrap:wrap">
                        <strong>${esc(serverMessage(item.title))}</strong>
                        ${item.read ? '' : `<span class="badge-pill badge-accent">${t('common.new')}</span>`}
                        ${item.score === null || item.score === undefined ? '' :
                            `<span class="badge-pill badge-soft">${t('notif.score', { score: Number(item.score).toFixed(2) })}</span>`}
                        ${item.listingStatus
                            ? `<span class="badge-pill status-${item.listingStatus}">${statusLabel(item.listingStatus)}</span>`
                            : ''}
                    </div>
                    <div style="color:var(--text-soft);font-size:13.5px;margin-top:5px">${esc(serverMessage(item.body))}</div>
                    <div class="listing-meta" style="margin-top:6px">
                        ${dateStr(item.createdAt)}
                        ${item.listingId ? `· <a href="#/listing/${item.listingId}?from=notifications" data-notif-read="${item.id}">${t('notif.openListing')}</a>` : ''}
                    </div>
                </div>
                ${item.read ? '' : `<button class="btn btn-sm btn-ghost notif-action" data-read="${item.id}">${t('common.markRead')}</button>`}
            </div>
        </div>`;
}

async function notificationsView(pageNumber = 0) {
    if (!requireLogin()) {
        return;
    }
    const page = (await api('/notifications?page=' + pageNumber + '&size=30')).data;
    const view = document.getElementById('view');
    view.dataset.notifPage = String(pageNumber);

    const groupMap = new Map();
    page.items.forEach((item) => {
        const isStatus = item.type === 'STATUS_CHANGED';
        const hasRequest = item.requestId !== null && item.requestId !== undefined;
        const key = isStatus ? 'status' : (hasRequest ? `request-${item.requestId}` : 'other');
        if (!groupMap.has(key)) {
            groupMap.set(key, {
                label: isStatus
                    ? t('notif.statusGroup')
                    : hasRequest
                        ? t('notif.requestGroup', { label: item.requestLabel || ('#' + item.requestId) })
                        : t('notif.otherGroup'),
                items: []
            });
        }
        groupMap.get(key).items.push(item);
    });
    const statusGroup = groupMap.get('status');
    const groups = [...groupMap.values()].filter((group) => group !== statusGroup);
    if (statusGroup) {
        groups.unshift(statusGroup);
    }
    groups.forEach((group) => {
        group.items.sort((a, b) => {
            const left = a.score === null || a.score === undefined ? -1 : a.score;
            const right = b.score === null || b.score === undefined ? -1 : b.score;
            return (right - left) || (new Date(b.createdAt) - new Date(a.createdAt));
        });
    });
    const groupedHtml = groups.map((group) => `
        <div style="margin-top:16px">
            <h3 style="margin:0 0 10px;font-size:14px;color:var(--text-soft);text-transform:uppercase;letter-spacing:0.03em">${esc(group.label)}</h3>
            <div class="stack">${group.items.map(notificationItem).join('')}</div>
        </div>`).join('');

    view.innerHTML = `
        <div class="page-head">
            <div><h1>${t('notif.title')}</h1><p>${t('notif.subtitle')}</p></div>
            <button class="btn" id="read-all">${t('notif.markAll')}</button>
        </div>
        ${page.items.length ? `<div class="stack">${groupedHtml}</div>`
            : `<div class="empty"><div class="empty-icon">${ICONS.bell(26)}</div>
                <h2>${t('notif.emptyTitle')}</h2><p>${t('notif.emptyHint')}</p></div>`}
        ${pagination(page)}`;

    view.onclick = async (event) => {
        const readButton = event.target.closest('[data-read]');
        const readAll = event.target.closest('#read-all');
        const pageButton = event.target.closest('[data-page]');
        try {
            if (readButton) {
                readButton.disabled = true;
                const result = await api('/notifications/' + readButton.dataset.read + '/read', { method: 'POST' });
                state.unread = Number(result.data.unread);
                renderChrome();
                await notificationsView(Number(view.dataset.notifPage));
            } else if (readAll) {
                readAll.disabled = true;
                const result = await api('/notifications/read-all', { method: 'POST' });
                state.unread = Number(result.data.unread);
                renderChrome();
                await notificationsView(Number(view.dataset.notifPage));
            } else if (pageButton) {
                await notificationsView(Number(pageButton.dataset.page));
            }
        } catch (error) {
            toast(error.message, true);
        }
    };
    view.querySelectorAll('[data-notif-read]').forEach((link) => {
        link.addEventListener('click', async () => {
            try {
                const result = await api('/notifications/' + link.dataset.notifRead + '/read', { method: 'POST' });
                state.unread = Number(result.data.unread);
                renderChrome();
            } catch (ignored) {
                /* The listing page still opens if marking read fails. */
            }
        });
    });
}

/* ----------------------------------------------------------------- profile */

async function profileView() {
    if (!requireLogin()) {
        return;
    }
    const user = (await api('/auth/me')).data;
    const view = document.getElementById('view');

    view.innerHTML = `
        <div class="page-head"><div><h1>${t('profile.title')}</h1>
            <p>${t('profile.subtitle')}</p></div></div>
        <div class="profile-banner">
            <span class="avatar avatar-lg">${esc(initialsOf(user.name))}</span>
            <div>
                <h2 style="margin-bottom:4px">${esc(user.name)}</h2>
                <div class="row" style="gap:8px">
                    <span class="badge-pill badge-accent">${esc(user.studentNo || user.roleLabel || t('reg.roleTeacher'))}</span>
                    <span style="font-size:13px;color:var(--text-faint)">${esc(user.email)}</span>
                </div>
            </div>
        </div>
        <div class="grid split">
            <div class="stack">
                <form class="card" id="profile-form">
                    <h3>${t('profile.account')}</h3>
                    <div class="field">
                        <label for="p-name">${t('profile.name')}</label>
                        <input id="p-name" value="${esc(user.name)}" maxlength="60" required>
                    </div>
                    <div class="field">
                        <label for="p-contact">${t('profile.contact')}</label>
                        <input id="p-contact" value="${esc(user.contact || '')}" maxlength="120">
                    </div>
                    <dl class="kv" style="margin:6px 0 16px">
                        ${user.studentNo
                            ? `<dt>${t('profile.studentNo')}</dt><dd>${esc(user.studentNo)}</dd>`
                            : `<dt>${t('admin.role')}</dt><dd>${esc(user.roleLabel || t('reg.roleTeacher'))}</dd>`}
                        <dt>${t('profile.email')}</dt><dd>${esc(user.email)}</dd>
                        <dt>${t('profile.memberSince')}</dt><dd>${dayStr(user.createdAt)}</dd>
                    </dl>
                    <button class="btn btn-primary" type="submit">${t('profile.save')}</button>
                </form>

                <form class="card" id="password-form">
                    <h3>${t('profile.changePassword')}</h3>
                    <div class="field">
                        <label for="p-old">${t('profile.current')}</label>
                        <div class="input-wrap">
                            <input class="has-action" id="p-old" type="password" required>
                            <button class="input-eye" type="button" data-toggle-pwd="p-old" title="${t('auth.showPassword')}">${ICONS.eye(16)}</button>
                        </div>
                    </div>
                    <div class="field">
                        <label for="p-new">${t('profile.newPwd')}</label>
                        <div class="input-wrap">
                            <input class="has-action" id="p-new" type="password" minlength="8" required>
                            <button class="input-eye" type="button" data-toggle-pwd="p-new" title="${t('auth.showPassword')}">${ICONS.eye(16)}</button>
                        </div>
                    </div>
                    <button class="btn" type="submit">${t('profile.updatePwd')}</button>
                </form>
            </div>
            <div class="card tight sticky-side" style="border-color:#fecaca;background:linear-gradient(180deg,#fff,#fef2f2 160%)">
                <h3 style="color:var(--danger)">${t('profile.deleteTitle')}</h3>
                <p style="font-size:13.5px;color:var(--text-soft)">${t('profile.deleteText')}</p>
                <button class="btn btn-danger btn-block" id="delete-account">${t('profile.deleteButton')}</button>
            </div>
        </div>`;

    bindPasswordToggles(view);

    document.getElementById('profile-form').addEventListener('submit', async (event) => {
        event.preventDefault();
        try {
            const result = await api('/me', {
                method: 'PUT',
                body: {
                    name: document.getElementById('p-name').value.trim(),
                    contact: document.getElementById('p-contact').value.trim() || null
                }
            });
            state.user = result.data;
            state.registerRole = 'STUDENT';
            renderChrome();
            toast(t('toast.profileUpdated'));
        } catch (error) {
            toast(error.message, true);
        }
    });

    document.getElementById('password-form').addEventListener('submit', async (event) => {
        event.preventDefault();
        try {
            await api('/me/password', {
                method: 'PUT',
                body: {
                    oldPassword: document.getElementById('p-old').value,
                    newPassword: document.getElementById('p-new').value
                }
            });
            toast(t('toast.pwdChanged'));
            event.target.reset();
        } catch (error) {
            toast(error.message, true);
        }
    });

    document.getElementById('delete-account').addEventListener('click', async () => {
        if (!window.confirm(t('profile.confirmDelete'))) {
            return;
        }
        try {
            await api('/me', { method: 'DELETE' });
            state.user = null;
            state.unread = 0;
            renderChrome();
            toast(t('toast.accountDeleted'));
            go('#/home');
        } catch (error) {
            toast(error.message, true);
        }
    });
}

/* -------------------------------------------------------------- auth pages */

function loginView() {
    const view = document.getElementById('view');
    view.innerHTML = `
        <div class="auth-wrap">
            <div class="card">
                <div class="auth-brand">
                    <span class="brand-mark">${ICONS.loop(19)}</span>
                    <span class="badge-pill badge-accent">${t('auth.campusBadge')}</span>
                </div>
                <h2>${t('login.title')}</h2>
                <p style="color:var(--text-soft);font-size:13.5px;margin-bottom:18px">${t('login.subtitle')}</p>
                <form id="login-form">
                    <div class="field">
                        <label for="login-id">${t('login.identifier')}</label>
                        <input id="login-id" type="text" maxlength="120"
                               placeholder="${t('login.identifierPlaceholder')}" autocomplete="username" required>
                        <p class="hint" style="margin:2px 0 0">${t('login.identifierHint')}</p>
                    </div>
                    <div class="field">
                        <label for="login-password">${t('login.password')}</label>
                        <div class="input-wrap">
                            <input class="has-action" id="login-password" type="password" required autocomplete="current-password">
                            <button class="input-eye" type="button" data-toggle-pwd="login-password" title="${t('auth.showPassword')}">${ICONS.eye(16)}</button>
                        </div>
                    </div>
                    <button class="btn btn-primary btn-block" type="submit">${t('login.submit')}</button>
                </form>
                <div class="demo-hint">
                    <span>${t('auth.demoHint')} <code id="demo-cred">…</code></span>
                    <button class="btn btn-sm" type="button" id="fill-demo">${t('auth.fillDemo')}</button>
                </div>
                <p style="margin-top:16px;font-size:13.5px;text-align:center">${t('login.noAccount')} <a href="#/register">${t('common.register')}</a></p>
            </div>
        </div>`;

    bindPasswordToggles(view);

    // The demo account differs per environment (full seed locally, photo seed when hosted).
    const loadDemo = async () => {
        if (!state.meta) {
            state.meta = (await api('/meta')).data;
        }
        const demo = {
            account: state.meta.demoAccount || '9000000001',
            password: state.meta.demoPassword || 'DemoOnly123!'
        };
        document.getElementById('demo-cred').textContent = demo.account + ' / ' + demo.password;
        return demo;
    };
    loadDemo().catch(() => {
        document.getElementById('demo-cred').textContent = '—';
    });

    document.getElementById('fill-demo').addEventListener('click', async () => {
        const demo = await loadDemo();
        document.getElementById('login-id').value = demo.account;
        document.getElementById('login-password').value = demo.password;
    });

    document.getElementById('login-form').addEventListener('submit', async (event) => {
        event.preventDefault();
        try {
            const result = await api('/auth/login', {
                method: 'POST',
                body: {
                    identifier: document.getElementById('login-id').value.trim(),
                    password: document.getElementById('login-password').value
                }
            });
            state.user = result.data;
            state.registerRole = 'STUDENT';
            renderChrome();
            await refreshUnread();
            toast(t('toast.welcomeBack', { name: getLang() === 'zh' ? state.user.name : state.user.name.split(' ')[0] }));
            go('#/home');
        } catch (error) {
            toast(error.message, true);
        }
    });
}

function registerView() {
    const view = document.getElementById('view');
    let role = state.registerRole === 'TEACHER' ? 'TEACHER' : 'STUDENT';
    view.innerHTML = `
        <div class="auth-wrap">
            <div class="card">
                <div class="auth-brand">
                    <span class="brand-mark">${ICONS.loop(19)}</span>
                    <span class="badge-pill badge-accent">${t('auth.campusBadge')}</span>
                </div>
                <h2>${t('register.title')}</h2>
                <p style="color:var(--text-soft);font-size:13.5px;margin-bottom:18px">${t('register.subtitle')}</p>
                <form id="register-form">
                    <div class="field">
                        <span class="field-label">${t('reg.role')}</span>
                        <div class="role-switch" id="reg-role" role="group" aria-label="${t('reg.role')}">
                            <button type="button" class="role-option ${role === 'STUDENT' ? 'active' : ''}" data-role="STUDENT">
                                ${ICONS.user(15)}<span>${t('reg.roleStudent')}</span>
                            </button>
                            <button type="button" class="role-option ${role === 'TEACHER' ? 'active' : ''}" data-role="TEACHER">
                                ${ICONS.user(15)}<span>${t('reg.roleTeacher')}</span>
                            </button>
                        </div>
                    </div>
                    <div class="field">
                        <label for="reg-name">${t('reg.name')}</label>
                        <input id="reg-name" maxlength="60" required>
                    </div>
                    <div class="field">
                        <label for="reg-no" id="reg-no-label">${t('reg.studentNo')}</label>
                        <input id="reg-no" type="text" inputmode="numeric" maxlength="20"
                               placeholder="${t('reg.studentNoPlaceholder')}" autocomplete="username" required>
                        <p class="hint" style="margin:2px 0 0">
                            ${t('reg.emailAuto')} <strong id="reg-email-preview">@student.must.edu.mo</strong>
                        </p>
                    </div>
                    <div class="field">
                        <label for="reg-code">${t('reg.code')}</label>
                        <div style="display:flex;gap:8px">
                            <input id="reg-code" inputmode="numeric" pattern="[0-9]{6}" maxlength="6"
                                   autocomplete="one-time-code" style="flex:1" required>
                            <button class="btn" type="button" id="send-code">${t('reg.sendCode')}</button>
                        </div>
                        <p class="hint" style="margin:2px 0 0">${t('reg.codeHint')}</p>
                    </div>
                    <div class="field-row">
                        <div class="field">
                            <label for="reg-password">${t('reg.password')}</label>
                            <div class="input-wrap">
                                <input class="has-action" id="reg-password" type="password" minlength="8" required>
                                <button class="input-eye" type="button" data-toggle-pwd="reg-password" title="${t('auth.showPassword')}">${ICONS.eye(16)}</button>
                            </div>
                        </div>
                        <div class="field">
                            <label for="reg-confirm">${t('reg.confirm')}</label>
                            <div class="input-wrap">
                                <input class="has-action" id="reg-confirm" type="password" minlength="8" required>
                                <button class="input-eye" type="button" data-toggle-pwd="reg-confirm" title="${t('auth.showPassword')}">${ICONS.eye(16)}</button>
                            </div>
                        </div>
                    </div>
                    <div class="field">
                        <label class="checkline">
                            <input type="checkbox" id="reg-privacy">
                            <span>${t('privacy.accept')}</span>
                        </label>
                        <p class="hint" style="margin:2px 0 0">${t('privacy.summary')}</p>
                    </div>
                    <button class="btn btn-primary btn-block" type="submit">${t('reg.submit')}</button>
                </form>
                <p style="margin-top:16px;font-size:13.5px;text-align:center">${t('register.haveAccount')} <a href="#/login">${t('common.login')}</a></p>
            </div>
        </div>`;

    bindPasswordToggles(view);

    const noInput = document.getElementById('reg-no');
    const noLabel = document.getElementById('reg-no-label');
    const noPreview = document.getElementById('reg-email-preview');
    const roleGroup = document.getElementById('reg-role');
    // Students derive <studentNo>@student.must.edu.mo; teachers enter <prefix> or <prefix>@must.edu.mo.
    const DOMAINS = { STUDENT: '@student.must.edu.mo', TEACHER: '@must.edu.mo' };
    const campusEmail = () => {
        const raw = noInput.value.trim();
        if (role === 'TEACHER') {
            const lower = raw.toLowerCase();
            return lower.includes('@') ? lower : lower + DOMAINS.TEACHER;
        }
        return raw + DOMAINS.STUDENT;
    };
    const accountInputValid = () => {
        const raw = noInput.value.trim();
        if (role === 'TEACHER') {
            return /^[a-z0-9][a-z0-9._-]{0,63}@must\.edu\.mo$/.test(campusEmail());
        }
        return /^[0-9]{6,20}$/.test(raw);
    };
    const syncPreview = () => {
        noPreview.textContent = campusEmail();
    };
    const syncRoleUi = () => {
        if (role === 'TEACHER') {
            noLabel.textContent = t('reg.teacherEmail');
            noInput.inputMode = 'email';
            noInput.maxLength = 120;
            noInput.placeholder = t('reg.teacherEmailPlaceholder');
        } else {
            noLabel.textContent = t('reg.studentNo');
            noInput.inputMode = 'numeric';
            noInput.maxLength = 20;
            noInput.placeholder = t('reg.studentNoPlaceholder');
            noInput.value = noInput.value.replace(/[^0-9]/g, '');
        }
        syncPreview();
    };
    roleGroup.addEventListener('click', (event) => {
        const button = event.target.closest('[data-role]');
        if (!button) {
            return;
        }
        role = button.dataset.role;
        state.registerRole = role;
        roleGroup.querySelectorAll('[data-role]').forEach((item) => {
            item.classList.toggle('active', item === button);
        });
        syncRoleUi();
    });
    noInput.addEventListener('input', () => {
        if (role === 'STUDENT') {
            noInput.value = noInput.value.replace(/[^0-9]/g, '');
        }
        syncPreview();
    });
    syncRoleUi();

    const sendCode = document.getElementById('send-code');
    sendCode.addEventListener('click', async () => {
        if (!accountInputValid()) {
            toast(t(role === 'TEACHER' ? 'reg.teacherEmailInvalid' : 'reg.studentNoInvalid'), true);
            return;
        }
        const email = campusEmail();
        sendCode.disabled = true;
        try {
            await api('/auth/verification-code', { method: 'POST', body: { email } });
            toast(t('reg.codeSent'));
            setTimeout(() => {
                sendCode.disabled = false;
            }, 60_000);
        } catch (error) {
            sendCode.disabled = false;
            toast(error.message, true);
        }
    });

    document.getElementById('register-form').addEventListener('submit', async (event) => {
        event.preventDefault();
        if (!accountInputValid()) {
            toast(t(role === 'TEACHER' ? 'reg.teacherEmailInvalid' : 'reg.studentNoInvalid'), true);
            return;
        }
        if (!document.getElementById('reg-privacy').checked) {
            toast(t('privacy.required'), true);
            return;
        }
        try {
            const result = await api('/auth/register', {
                method: 'POST',
                body: {
                    name: document.getElementById('reg-name').value.trim(),
                    studentNo: role === 'STUDENT' ? document.getElementById('reg-no').value.trim() : '',
                    email: campusEmail(),
                    verificationCode: document.getElementById('reg-code').value.trim(),
                    password: document.getElementById('reg-password').value,
                    confirmPassword: document.getElementById('reg-confirm').value,
                    role,
                    privacyAccepted: document.getElementById('reg-privacy').checked
                }
            });
            state.user = result.data;
            state.registerRole = 'STUDENT';
            renderChrome();
            await refreshUnread();
            toast(t('toast.welcome'));
            go('#/home');
        } catch (error) {
            toast(error.message, true);
        }
    });
}

/* ------------------------------------------------------------------ admin */

async function adminView() {
    const view = document.getElementById('view');
    if (!state.user || !state.user.admin) {
        view.innerHTML = `<div class="empty"><div class="empty-icon">${ICONS.lock(26)}</div>
            <h2>${t('admin.deniedTitle')}</h2><p>${t('admin.deniedHint')}</p></div>`;
        return;
    }
    view.innerHTML = `
        <div class="page-head"><div><h1>${t('admin.title')}</h1><p>${t('admin.subtitle')}</p></div></div>
        <div class="chips" id="admin-tabs">
            <button class="chip on" type="button" data-tab="listings">${t('admin.tabListings')}</button>
            <button class="chip" type="button" data-tab="reports">${t('admin.tabReports')}</button>
            <button class="chip" type="button" data-tab="users">${t('admin.tabUsers')}</button>
            <button class="chip" type="button" data-tab="audit">${t('admin.tabAudit')}</button>
        </div>
        <div id="admin-body"></div>`;
    const body = document.getElementById('admin-body');
    const tabs = document.getElementById('admin-tabs');

    const table = (head, rows) => `
        <div class="card table-wrap" style="padding:0;overflow-x:auto">
            <table class="admin-table">
                <thead><tr>${head}</tr></thead>
                <tbody>${rows}</tbody>
            </table>
        </div>`;

    const empty = (key) => `<div class="empty"><p>${t(key)}</p></div>`;
    const loading = () => `<div class="card" style="padding:18px">${t('admin.loading')}</div>`;

    // ------------------------------------------------------------- listings
    const renderListings = async () => {
        body.innerHTML = loading();
        const page = (await api('/admin/listings?size=100')).data;
        if (!page.items.length) {
            body.innerHTML = empty('admin.emptyListings');
            return;
        }
        body.innerHTML = table(
            `<th>${t('my.item')}</th><th>${t('my.price')}</th>
             <th class="col-hide-sm">${t('admin.seller')}</th>
             <th>${t('my.status')}</th><th class="col-hide-sm">${t('my.published')}</th>
             <th>${t('admin.actions')}</th>`,
            page.items.map((l) => `
                <tr>
                    <td><div class="row" style="gap:10px;flex-wrap:nowrap">
                        <div class="table-thumb thumb" data-cat="${esc(l.category)}">
                            ${l.photoUrl
                                ? `<img src="${esc(l.photoUrl)}" alt="" data-fallback-cat="${esc(l.category)}" data-fallback-size="18">`
                                : categorySvg(l.category, 18)}
                        </div>
                        <div style="min-width:0">
                            <a href="#/listing/${l.id}" style="font-weight:600;color:var(--text)">${esc(l.title)}</a>
                            <div class="listing-meta">${esc(categoryLabel(l.category))} · ${esc(conditionLabel(l.condition))}</div>
                        </div>
                    </div></td>
                    <td style="font-weight:700;color:var(--accent-dark);white-space:nowrap">${money(l.price)}</td>
                    <td class="col-hide-sm" style="white-space:nowrap">${esc(l.sellerName || '')}</td>
                    <td>${l.hidden
                        ? `<span class="badge-pill status-SOLD">${t('admin.hidden')}</span>`
                        : `<span class="badge-pill status-${l.status}">${statusLabel(l.status)}</span>`}</td>
                    <td class="col-hide-sm" style="color:var(--text-faint);font-size:13px;white-space:nowrap">${dayStr(l.createdAt)}</td>
                    <td><div class="row" style="gap:6px;justify-content:flex-end;flex-wrap:nowrap">
                        ${l.hidden
                            ? `<button class="btn btn-sm" data-admin-restore="${l.id}">${t('admin.restore')}</button>`
                            : `<button class="btn btn-sm" data-admin-hide="${l.id}">${t('admin.hide')}</button>`}
                        <button class="btn btn-sm btn-danger" data-admin-delete="${l.id}">${t('admin.delete')}</button>
                    </div></td>
                </tr>`).join(''));
        attachThumbFallbacks(body);

        body.querySelectorAll('[data-admin-hide]').forEach((button) => {
            button.addEventListener('click', async () => {
                const reason = window.prompt(t('admin.hidePrompt'), '');
                if (reason === null) {
                    return;
                }
                try {
                    await api('/admin/listings/' + button.dataset.adminHide + '/hide',
                        { method: 'POST', body: { reason } });
                    toast(t('admin.listingHidden'));
                    await renderListings();
                } catch (error) {
                    toast(error.message, true);
                }
            });
        });
        body.querySelectorAll('[data-admin-restore]').forEach((button) => {
            button.addEventListener('click', async () => {
                try {
                    await api('/admin/listings/' + button.dataset.adminRestore + '/restore',
                        { method: 'POST', body: {} });
                    toast(t('admin.listingRestored'));
                    await renderListings();
                } catch (error) {
                    toast(error.message, true);
                }
            });
        });
        body.querySelectorAll('[data-admin-delete]').forEach((button) => {
            button.addEventListener('click', async () => {
                if (!window.confirm(t('admin.confirmDelete'))) {
                    return;
                }
                try {
                    await api('/admin/listings/' + button.dataset.adminDelete, { method: 'DELETE' });
                    toast(t('admin.deleted'));
                    await renderListings();
                } catch (error) {
                    toast(error.message, true);
                }
            });
        });
    };

    // -------------------------------------------------------------- reports
    const renderReports = async () => {
        body.innerHTML = loading();
        const reports = (await api('/admin/reports')).data;
        if (!reports.length) {
            body.innerHTML = empty('admin.emptyReports');
            return;
        }
        body.innerHTML = table(
            `<th>${t('admin.report')}</th><th>${t('admin.reporter')}</th>
             <th>${t('admin.reportReason')}</th><th class="col-hide-sm">${t('admin.auditTime')}</th>
             <th>${t('admin.actions')}</th>`,
            reports.map((r) => `
                <tr>
                    <td><a href="#/listing/${r.listingId}" style="font-weight:600">${esc(r.listingTitle || ('#' + r.listingId))}</a></td>
                    <td style="white-space:nowrap">${esc(r.reporterName || ('#' + r.reporterId))}</td>
                    <td style="max-width:280px">${esc(r.reason)}</td>
                    <td class="col-hide-sm" style="color:var(--text-faint);font-size:13px;white-space:nowrap">${dayStr(r.createdAt)}</td>
                    <td><div class="row" style="gap:6px;justify-content:flex-end;flex-wrap:nowrap">
                        <button class="btn btn-sm" data-report-dismiss="${r.id}">${t('admin.dismiss')}</button>
                    </div></td>
                </tr>`).join(''));
        body.querySelectorAll('[data-report-dismiss]').forEach((button) => {
            button.addEventListener('click', async () => {
                try {
                    await api('/admin/reports/' + button.dataset.reportDismiss + '/dismiss',
                        { method: 'POST', body: {} });
                    toast(t('admin.reportDismissed'));
                    await renderReports();
                } catch (error) {
                    toast(error.message, true);
                }
            });
        });
    };

    // ---------------------------------------------------------------- users
    const renderUsers = async () => {
        body.innerHTML = loading();
        const users = (await api('/admin/users')).data;
        if (!users.length) {
            body.innerHTML = empty('admin.emptyUsers');
            return;
        }
        body.innerHTML = table(
            `<th>${t('admin.user')}</th><th>${t('admin.number')}</th>
             <th class="col-hide-sm">${t('admin.email')}</th><th class="col-hide-sm">${t('admin.role')}</th>
             <th>${t('my.status')}</th><th>${t('admin.actions')}</th>`,
            users.map((u) => `
                <tr>
                    <td style="font-weight:600">${esc(u.name)}</td>
                    <td style="white-space:nowrap">${esc(u.studentNo || '—')}</td>
                    <td class="col-hide-sm" style="font-size:13px">${esc(u.email)}</td>
                    <td class="col-hide-sm">${esc(u.roleLabel)}</td>
                    <td>${u.banned
                        ? `<span class="badge-pill status-SOLD">${t('admin.banned')}${u.bannedUntil ? ' · ' + esc(t('admin.until', { date: dayStr(u.bannedUntil) })) : ''}</span>`
                        : `<span class="badge-pill status-AVAILABLE">${t('admin.active')}</span>`}</td>
                    <td>${u.admin
                        ? `<span style="color:var(--text-faint);font-size:13px">${t('admin.protected')}</span>`
                        : (u.banned
                            ? `<button class="btn btn-sm" data-admin-unban="${u.id}">${t('admin.unban')}</button>`
                            : `<button class="btn btn-sm btn-danger" data-admin-ban="${u.id}">${t('admin.ban')}</button>`)}</td>
                </tr>`).join(''));
        body.querySelectorAll('[data-admin-ban]').forEach((button) => {
            button.addEventListener('click', async () => {
                const reason = window.prompt(t('admin.banPrompt'), '');
                if (reason === null) {
                    return;
                }
                const days = window.prompt(t('admin.banDays'), '7');
                if (days === null) {
                    return;
                }
                const untilHours = Math.max(0, Number(days) || 0) * 24;
                try {
                    await api('/admin/users/' + button.dataset.adminBan + '/ban',
                        { method: 'POST', body: { banned: true, reason, untilHours } });
                    toast(t('admin.userBanned'));
                    await renderUsers();
                } catch (error) {
                    toast(error.message, true);
                }
            });
        });
        body.querySelectorAll('[data-admin-unban]').forEach((button) => {
            button.addEventListener('click', async () => {
                try {
                    await api('/admin/users/' + button.dataset.adminUnban + '/ban',
                        { method: 'POST', body: { banned: false } });
                    toast(t('admin.userUnbanned'));
                    await renderUsers();
                } catch (error) {
                    toast(error.message, true);
                }
            });
        });
    };

    // ---------------------------------------------------------------- audit
    const renderAudit = async () => {
        body.innerHTML = loading();
        const actions = (await api('/admin/audit')).data;
        if (!actions.length) {
            body.innerHTML = empty('admin.emptyAudit');
            return;
        }
        body.innerHTML = table(
            `<th class="col-hide-sm">${t('admin.auditTime')}</th><th>${t('admin.auditActor')}</th>
             <th>${t('admin.auditAction')}</th><th>${t('admin.auditTarget')}</th>
             <th>${t('admin.auditDetail')}</th>`,
            actions.map((a) => `
                <tr>
                    <td class="col-hide-sm" style="color:var(--text-faint);font-size:13px;white-space:nowrap">${dayStr(a.createdAt)}</td>
                    <td style="white-space:nowrap">${esc(a.actorName || ('#' + a.actorId))}</td>
                    <td><code style="font-size:12px">${esc(a.action)}</code></td>
                    <td style="white-space:nowrap">${esc(a.targetType || '')} #${esc(String(a.targetId || ''))}</td>
                    <td style="max-width:260px;font-size:13px">${esc(a.reason || a.detail || '')}</td>
                </tr>`).join(''));
    };

    const renderers = { listings: renderListings, reports: renderReports, users: renderUsers, audit: renderAudit };
    const switchTab = async (tab) => {
        tabs.querySelectorAll('[data-tab]').forEach((button) => {
            button.classList.toggle('on', button.dataset.tab === tab);
        });
        try {
            await (renderers[tab] || renderListings)();
        } catch (error) {
            body.innerHTML = `<div class="empty"><p>${esc(error.message)}</p></div>`;
        }
    };
    tabs.addEventListener('click', (event) => {
        const button = event.target.closest('[data-tab]');
        if (button) {
            switchTab(button.dataset.tab);
        }
    });
    await switchTab('listings');
}

/* -------------------------------------------------------------------- boot */

function bindLanguageSwitch() {
    document.getElementById('lang-switch').addEventListener('click', async (event) => {
        const button = event.target.closest('[data-lang]');
        if (!button || button.dataset.lang === getLang()) {
            return;
        }
        setLang(button.dataset.lang);
        applyStaticTranslations();
        renderChrome();
        await render();
    });
}

async function boot() {
    initLang();
    setLang(getLang());
    applyStaticTranslations();
    bindLanguageSwitch();

    const goPublish = () => go(state.user ? '#/publish' : '#/login');
    document.getElementById('publish-btn').addEventListener('click', goPublish);
    const mobilePublish = document.getElementById('mobile-publish-btn');
    if (mobilePublish) {
        mobilePublish.addEventListener('click', goPublish);
    }

    document.addEventListener('click', (event) => {
        const menu = document.getElementById('account-menu');
        if (menu && !event.target.closest('.account')) {
            menu.classList.remove('open');
        }
    });
    window.addEventListener('hashchange', render);

    try {
        const result = await api('/auth/me');
        state.user = result.data;
    } catch (ignored) {
        state.user = null;
    }
    renderChrome();
    await refreshUnread();
    await render();
}

boot();

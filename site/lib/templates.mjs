// HTML templates for the Kotlin Grand Tour site. URLs are written root-relative ("/…");
// build.mjs rewrites them for the GitHub Pages base path.
import { escapeHtml as e } from './markdown.mjs';

const GITHUB_ICON = '<svg viewBox="0 0 16 16" width="20" height="20" aria-hidden="true"><path fill="currentColor" d="M8 0C3.58 0 0 3.58 0 8c0 3.54 2.29 6.53 5.47 7.59.4.07.55-.17.55-.38 0-.19-.01-.82-.01-1.49-2.01.37-2.53-.49-2.69-.94-.09-.23-.48-.94-.82-1.13-.28-.15-.68-.52-.01-.53.63-.01 1.08.58 1.23.82.72 1.21 1.87.87 2.33.66.07-.52.28-.87.51-1.07-1.78-.2-3.64-.89-3.64-3.95 0-.87.31-1.59.82-2.15-.08-.2-.36-1.02.08-2.12 0 0 .67-.21 2.2.82.64-.18 1.32-.27 2-.27.68 0 1.36.09 2 .27 1.53-1.04 2.2-.82 2.2-.82.44 1.1.16 1.92.08 2.12.51.56.82 1.27.82 2.15 0 3.07-1.87 3.75-3.65 3.95.29.25.54.73.54 1.48 0 1.07-.01 1.93-.01 2.2 0 .21.15.46.55.38A8.013 8.013 0 0016 8c0-4.42-3.58-8-8-8z"/></svg>';

// A road-bike wheel drawn in SVG: the lesson badge (the number sits on the hub), in the day's colour.
const WHEEL = (cls = '') => `<svg class="wheel-svg ${cls}" viewBox="0 0 120 120" aria-hidden="true">` +
  '<circle class="wheel-tyre" cx="60" cy="60" r="54"/>' +
  '<circle class="wheel-rim" cx="60" cy="60" r="47"/>' +
  '<g class="wheel-spokes">' + Array.from({ length: 16 }, (_, i) => `<path d="M60 60L60 14" transform="rotate(${i * 22.5 + (i % 2 ? 4 : 0)} 60 60)"/>`).join('') + '</g>' +
  '<circle class="wheel-hub" cx="60" cy="60" r="25"/></svg>';

// A side-on road bike with a rider in the yellow jersey: the cover of every deck and the 404 page.
const BIKE = (cls = '', num = '1') => `<svg class="bike-svg ${cls}" viewBox="0 0 260 150" aria-hidden="true">` +
  '<g class="speed-lines"><path d="M2 56h30"/><path d="M10 74h26"/><path d="M0 92h22"/></g>' +
  '<g class="bike-wheel"><circle class="bw-tyre" cx="62" cy="108" r="34"/><g class="bw-spokes"><path d="M62 76v64M30 108h64M39 85l46 46M85 85l-46 46"/></g><circle class="bw-hub" cx="62" cy="108" r="4"/></g>' +
  '<g class="bike-wheel"><circle class="bw-tyre" cx="204" cy="108" r="34"/><g class="bw-spokes"><path d="M204 76v64M172 108h64M181 85l46 46M227 85l-46 46"/></g><circle class="bw-hub" cx="204" cy="108" r="4"/></g>' +
  '<path class="bike-frame" d="M62 108L118 108L104 60L182 56L118 108M104 60L62 108M182 56L188 70L204 108"/>' +
  '<path class="bike-bits" d="M104 60L101 50M90 48h22M182 56l12-5c8-2 10 6 6 12l-6 3"/>' +
  '<circle class="bike-crank" cx="118" cy="108" r="7"/>' +
  '<g class="rider">' +
  '<path class="rider-leg" d="M104 46L136 74L124 116"/>' +
  '<path class="rider-leg rider-leg-back" d="M104 46L124 80L110 100"/>' +
  '<path class="rider-body" d="M102 44L158 30"/>' +
  '<path class="rider-arm" d="M156 33L178 46L192 52"/>' +
  '<circle class="rider-head" cx="171" cy="24" r="9.5"/><path class="rider-helmet" d="M160 22c2-9 16-12 22-4l-4 3z"/>' +
  `<g class="rider-bib" transform="rotate(-14 124 38)"><rect x="112" y="31" width="24" height="14" rx="2"/><text x="124" y="42">${num}</text></g>` +
  '</g></svg>';

// The home page's map: the Kotlin Island Grand Tour, seven stages around one island.
const ROUTE = 'M110 270 C70 250 50 190 78 148 C100 108 150 86 190 90 C230 94 256 56 290 60 C306 92 290 126 300 150 ' +
  'C340 170 400 168 430 200 C444 240 404 280 360 280 C320 284 270 304 230 300 C190 296 150 292 110 270 Z';
const ISLAND = 'M54 304 C18 262 16 176 38 126 C60 74 132 50 200 54 C262 40 334 22 374 58 C424 92 482 150 472 222 ' +
  'C464 282 420 322 350 326 C280 336 200 342 128 332 C98 328 74 320 54 304 Z';
const MAP = `<svg class="island" viewBox="0 0 500 360" role="img" aria-label="Map of Kotlin Island and the seven-stage route: Kotlin Harbour, Lighthouse Point, Granite Ridge, Mount Bytecode, Bytecode Valley, Port Gradle, Coroutine Pass and Kotlin City">
<defs><path id="route" d="${ROUTE}"/></defs>
<g class="sea-waves"><path d="M20 40q10-6 20 0t20 0"/><path d="M430 30q10-6 20 0t20 0"/><path d="M440 330q10-6 20 0t20 0"/><path d="M14 340q10-6 20 0t20 0"/></g>
<path class="island-land" d="${ISLAND}"/>
<g class="island-contours"><path d="M250 76c40-12 80 2 70 30s-66 24-84 4 0-28 14-34z"/><path d="M262 88c22-6 44 2 38 18s-38 12-46 2 0-16 8-20z"/><path d="M330 240c30-14 64 6 52 30s-52 22-66 6 2-28 14-36z"/><path d="M344 252c16-6 32 4 26 16s-28 10-34 2 2-14 8-18z"/></g>
<use href="#route" class="route-casing"/><use href="#route" class="route-line"/>
<g class="island-peaks"><path d="M278 66l12-22 12 22z"/><path d="M348 286l12-22 12 22z"/><path d="M200 84l8-14 8 14z"/></g>
<g class="island-towns"><circle cx="110" cy="270" r="6"/><circle cx="78" cy="148" r="5"/><circle cx="190" cy="90" r="5"/><circle cx="300" cy="150" r="5"/><circle cx="430" cy="200" r="5"/><circle cx="230" cy="300" r="6"/></g>
<circle class="island-rider island-rider-2" r="5"><animateMotion dur="18s" begin="-1.2s" repeatCount="indefinite"><mpath href="#route"/></animateMotion></circle>
<circle class="island-rider" r="7"><animateMotion dur="18s" repeatCount="indefinite"><mpath href="#route"/></animateMotion></circle>
<g class="island-labels">
<text x="100" y="296" text-anchor="end">Kotlin Harbour</text>
<text x="92" y="153">Lighthouse Point</text>
<text x="190" y="74" text-anchor="middle">Granite Ridge</text>
<text x="290" y="36" text-anchor="middle">Mount Bytecode</text>
<text x="288" y="168" text-anchor="end">Bytecode Valley</text>
<text x="436" y="226" text-anchor="middle">Port Gradle</text>
<text x="360" y="306" text-anchor="middle">Coroutine Pass</text>
<text x="230" y="324" text-anchor="middle">Kotlin City</text>
</g>
<g class="island-stages"><circle cx="120" cy="250" r="10"/><text x="120" y="254">1</text><circle cx="56" cy="206" r="10"/><text x="56" y="210">2</text><circle cx="140" cy="100" r="10"/><text x="140" y="104">3</text><circle cx="246" cy="80" r="10"/><text x="246" y="84">4</text><circle cx="370" cy="160" r="10"/><text x="370" y="164">5</text><circle cx="420" cy="258" r="10"/><text x="420" y="262">6</text><circle cx="180" cy="282" r="10"/><text x="180" y="286">7</text></g>
</svg>`;

/** Inline `code` in short config strings (blurbs), after escaping. */
const inline = (s) => e(s).replace(/`([^`]+)`/g, '<code>$1</code>');

function head({ site, title, description, bodyClass, extraHead = '' }) {
  const full = title ? `${title} · ${site.title}` : `${site.title}: ${site.tagline}`;
  return `<!DOCTYPE html>
<html lang="en" data-os="mac">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${e(full)}</title>
<meta name="description" content="${e(description || site.description)}">
<meta property="og:title" content="${e(full)}">
<meta property="og:description" content="${e(description || site.description)}">
<meta property="og:image" content="${site.url}/assets/img/og-card.png">
<meta property="og:type" content="website">
<meta name="twitter:card" content="summary_large_image">
<meta name="theme-color" content="#10192b">
<link rel="icon" href="/assets/img/favicon.svg" type="image/svg+xml">
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=Barlow+Condensed:ital,wght@0,500;0,700;0,800;0,900;1,800;1,900&family=Caveat:wght@600;700&family=DM+Sans:opsz,wght@9..40,400;9..40,500;9..40,700&family=JetBrains+Mono:wght@400;600&display=swap" rel="stylesheet">
<link rel="stylesheet" href="/assets/css/site.css">
${extraHead}<script>(function(){try{var o=localStorage.getItem('${site.storagePrefix}os');if(!o){o=/Mac|iPhone|iPad/.test(navigator.platform||navigator.userAgent)?'mac':'win'}document.documentElement.setAttribute('data-os',o)}catch(_){}})();</script>
</head>
<body class="${bodyClass || ''}">
<a class="skip" href="#main">Skip to content</a>`;
}

function topbar({ site, current, total, withSidebar }) {
  const links = [{ slug: '', label: 'Home' }, ...site.nav]
    .map((n) => `<a href="/${n.slug ? n.slug + '/' : ''}"${current === (n.slug || 'home') ? ' aria-current="page"' : ''}>${e(n.label)}</a>`)
    .join('');
  return `<header class="topbar"><div class="topbar-inner">
${withSidebar ? '<button class="nav-toggle" type="button" aria-controls="sidebar" aria-expanded="false"><span aria-hidden="true">☰</span><span class="sr">Course menu</span></button>' : ''}
<a class="brand" href="/"><img src="/assets/img/logo.svg" alt="" width="38" height="38"><span class="brand-text">Kotlin <em>Grand Tour</em></span></a>
<nav class="topnav" aria-label="Main">${links}</nav>
<div class="topbar-tools">
  <div class="os-toggle" role="group" aria-label="Show keyboard shortcuts for">
    <button type="button" data-set-os="mac">⌘ Mac</button><button type="button" data-set-os="win">Win / Linux</button>
  </div>
  <a class="stamp-count" href="/#loyalty" title="Lessons you've completed (saved in this browser)"><span class="stamp-dot" aria-hidden="true"></span><span><b data-stamps>0</b>/${total}</span><span class="sr"> lessons completed</span></a>
  <a class="gh" href="${site.repoUrl}" target="_blank" rel="noopener" aria-label="Course repository on GitHub">${GITHUB_ICON}</a>
</div>
</div><div class="awning" aria-hidden="true"></div></header>`;
}

function footer({ site }) {
  return `<footer class="site-foot">
<div class="foot-flags" aria-hidden="true"><span></span><span></span><span></span><span></span><span></span></div>
<p><strong>${e(site.title)}</strong> · ${e(site.tagline)}</p>
<p class="small">Course code and materials on <a href="${site.repoUrl}" target="_blank" rel="noopener">GitHub</a> ·
Kotlin ${e(site.kotlin)} on JDK ${e(site.jdk)} · Every rider, team and town is invented. No riders were harmed; several were smart-cast.</p>
</footer>
<div class="lightbox" hidden><button type="button" class="lightbox-close" aria-label="Close">✕</button><img alt=""></div>
<script src="/assets/js/site.js" defer></script>
</body></html>`;
}

const dayOf = (site, lesson) => site.days[lesson.module - 1];

function sidebar({ site, lessons, current }) {
  const groups = site.days.map((d) => {
    const items = lessons.filter((l) => l.module === d.n).map((l) => {
      const k = site.kinds[l.kind];
      return `<li><a href="/lessons/${l.slug}/" data-slug="${l.slug}" data-day="${d.n}"${current === l.slug ? ' aria-current="page"' : ''}>` +
        `<span class="cup-badge roast-${d.roast}" aria-hidden="true">${e(l.number)}</span>` +
        `<span class="nav-title">${e(l.short || l.title)}</span><span class="nav-kind" title="${k.label}">${k.icon}</span>` +
        `<span class="nav-done" aria-hidden="true">✓</span></a></li>`;
    }).join('');
    return `<section class="nav-group roast-${d.roast}"><h2><span class="bean-dot roast-${d.roast}" aria-hidden="true"></span><span>Day ${d.n} · ${e(d.title)}<small>${e(d.subtitle)}</small></span></h2><ol>${items}</ol></section>`;
  }).join('');
  return `<aside class="sidebar" id="sidebar" aria-label="Course lessons"><div class="sidebar-inner">
<a class="nav-setup${current === 'setup' ? ' is-current' : ''}" href="/setup/"><span aria-hidden="true">🔧</span>Setup: before the start</a>
${groups}
<div class="nav-extra"><a href="/cheat-sheet/">📋 Cheat Sheet</a><a href="/takeaways/">🍌 Feed Zone: Key Takeaways</a><a href="/certificate/" data-cert-link>🏅 Finisher's Certificate</a><a href="/slides/">🎞️ Slide Decks</a><a href="/instructor/">🧢 Instructor Guide</a></div>
</div></aside>`;
}

function toc(items) {
  const h2 = items.filter((t) => t.level === 2);
  if (h2.length < 2) return '<aside class="toc" aria-hidden="true"></aside>';
  return `<aside class="toc" aria-label="On this page"><div class="toc-inner"><p class="toc-title">On this stage</p><ol>${h2
    .map((t) => `<li><a href="#${t.slug}">${e(t.title.replace(/^[^\p{L}\p{N}`"“(]+/u, ''))}</a></li>`)
    .join('')}</ol></div></aside>`;
}

function pager(prev, next, site) {
  const card = (l, dir) => {
    if (!l) return '<span></span>';
    const d = dayOf(site, l);
    return `<a class="pager-card ${dir}" href="/lessons/${l.slug}/"><span class="pager-dir">${dir === 'prev' ? '← Previous' : 'Next →'}</span>` +
      `<span class="pager-title"><span class="cup-badge roast-${d.roast}" aria-hidden="true">${e(l.number)}</span>${e(l.short || l.title)}</span></a>`;
  };
  return `<nav class="pager" aria-label="Lesson navigation">${card(prev, 'prev')}${card(next, 'next')}</nav>`;
}

export function lessonPage({ site, lesson, lessons, html, toc: tocItems, prev, next, solutionHtml, testCount }) {
  const d = dayOf(site, lesson);
  const k = site.kinds[lesson.kind];
  const objectives = (lesson.objectives || []).length
    ? `<section class="objectives"><h2 class="objectives-title">On today's route: you'll be able to…</h2><ul>${lesson.objectives
        .map((o) => `<li>${o}</li>`).join('')}</ul></section>`
    : '';
  const setup = lesson.kind === 'lab' || lesson.start
    ? `<section class="order-ticket" aria-label="Lab setup"><div class="ot-item"><span class="ot-label">Start from</span>` +
      (lesson.start ? `<a href="${site.repoUrl}/tree/${site.branch}/${lesson.start}" target="_blank" rel="noopener"><code>${e(lesson.start)}/</code></a><span class="ot-hint">or your own code from the last stage</span>` : '<span>your current code</span>') +
      `</div>` +
      (lesson.solution ? `<div class="ot-item"><span class="ot-label">Reference solution</span><a href="${site.repoUrl}/tree/${site.branch}/${lesson.solution}" target="_blank" rel="noopener"><code>${e(lesson.solution)}/</code></a><a class="ot-hint" href="#solution">see the photo finish ↓</a></div>` : '') +
      (testCount ? `<div class="ot-item"><span class="ot-label">Tests at the finish</span><span class="ot-big">${testCount}</span></div>` : '') +
      `</section>`
    : '';
  const body = `
<div class="cafe-layout">
${sidebar({ site, lessons, current: lesson.slug })}
<main class="main" id="main">
<article class="paper lesson roast-${d.roast}" data-slug="${lesson.slug}">
<header class="lesson-head">
  <div class="lesson-cup roast-${d.roast}${lesson.kind === 'lab' ? ' is-lab' : ''}" aria-hidden="true">${WHEEL()}<span class="lesson-cup-num">${e(lesson.number)}</span></div>
  <div class="lesson-meta">
    <p class="eyebrow"><span class="bean-dot roast-${d.roast}"></span> Day ${d.n} · ${e(d.title)} · ${e(d.subtitle)}</p>
    <h1>${e(lesson.title)}</h1>
    ${lesson.summary ? `<p class="lede">${e(lesson.summary)}</p>` : ''}
    <ul class="tags"><li class="tag tag-${lesson.kind}">${k.icon} ${k.label}</li>${lesson.minutes ? `<li class="tag">⏱ ${lesson.minutes} min</li>` : ''}</ul>
  </div>
</header>
${objectives}
${setup}
<div class="prose">
${html}
</div>
${solutionHtml || ''}
<div class="brewed"><button type="button" class="brewed-btn" data-stamp="${lesson.slug}" aria-pressed="false"><span class="stamp-dot" aria-hidden="true"></span><span class="brewed-label">Lesson complete: cross the line</span></button></div>
</article>
${pager(prev, next, site)}
</main>
${toc(tocItems)}
</div>`;
  return head({ site, title: lesson.title, description: lesson.summary, bodyClass: 'is-lesson' }) +
    topbar({ site, current: lesson.slug, total: lessons.length, withSidebar: true }) + body + footer({ site });
}

export function simplePage({ site, page, lessons, html, toc: tocItems }) {
  const body = `
<div class="cafe-layout">
${sidebar({ site, lessons, current: page.slug })}
<main class="main" id="main">
<article class="paper page">
<header class="page-head">
  ${page.eyebrow ? `<p class="eyebrow">${e(page.eyebrow)}</p>` : ''}
  <h1>${e(page.title)}</h1>
  ${page.summary ? `<p class="lede">${e(page.summary)}</p>` : ''}
</header>
<div class="prose">
${html}
</div>
</article>
</main>
${toc(tocItems)}
</div>`;
  return head({ site, title: page.title, description: page.summary, bodyClass: 'is-page' }) +
    topbar({ site, current: page.slug, total: lessons.length, withSidebar: true }) + body + footer({ site });
}

export function homePage({ site, lessons, checkpoints, totals, decks = [] }) {
  const board = site.days.map((d) =>
    `<li><a href="#day-${d.n}"><span class="bean-dot roast-${d.roast}" aria-hidden="true"></span><span class="board-day">Day ${d.n}</span>` +
    `<span class="board-name">${e(d.title)}</span><span class="board-dots" aria-hidden="true"></span><span class="board-what">${e(d.subtitle)}</span></a></li>`).join('');

  const menu = site.days.map((d) => {
    const ls = lessons.filter((l) => l.module === d.n);
    const minutes = ls.reduce((s, l) => s + (Number(l.minutes) || 0), 0);
    const labs = ls.filter((l) => l.kind === 'lab').length;
    const items = ls.map((l) => {
      const k = site.kinds[l.kind];
      return `<li><a class="menu-entry" href="/lessons/${l.slug}/" data-slug="${l.slug}">` +
        `<span class="mi-num">${e(l.number)}</span><span class="mi-name" data-label="${e(l.number)} ${e(l.short || l.title)}">${e(l.short || l.title)}</span>` +
        `<span class="mi-kind" title="${k.label}">${k.icon}</span><span class="mi-dots" aria-hidden="true"></span>` +
        `<span class="mi-min">${l.minutes ? `${l.minutes} min` : ''}</span><span class="mi-stamp" aria-hidden="true">DONE</span></a></li>`;
    }).join('');
    const hours = Math.floor(minutes / 60);
    return `<section class="menu-day roast-${d.roast}" id="day-${d.n}">
  <header class="menu-day-head">
    <div class="roast-swatch roast-${d.roast}" aria-hidden="true"><span>${d.n}</span></div>
    <div><p class="eyebrow">Day ${d.n} · ${e(d.subtitle)}</p><h3>${e(d.title)}</h3><p>${inline(d.blurb)}</p>
    <p class="menu-stats">${ls.length} lesson${ls.length === 1 ? '' : 's'}${labs ? ` · ${labs} lab${labs === 1 ? '' : 's'}` : ''} · about ${hours ? `${hours} h` : ''}${minutes % 60 ? ` ${minutes % 60} min` : ''}${decks.some((k) => k.day === d.n) ? ` · <a class="menu-slides" href="/slides/${decks.find((k) => k.day === d.n).slug}/">🎞️ slides</a>` : ''}</p></div>
  </header>
  <ol class="menu-entries">${items}</ol>
</section>`;
  }).join('');

  const track = checkpoints.map((c, i) =>
    `<li><a href="${site.repoUrl}/tree/${site.branch}/${c.dir}" target="_blank" rel="noopener" class="cp-bean${i === 0 ? ' cp-start' : ''}" title="${e(c.dir)}">` +
    `<span class="cp-num">${i === 0 ? '▶' : e(c.num || String(i).padStart(2, '0'))}</span></a><span class="cp-label">${e(c.label)}</span><span class="cp-tests">${c.tests} tests</span></li>`).join('');

  const stamps = lessons.map((l) => `<a class="loyalty-stamp" href="/lessons/${l.slug}/" data-slug="${l.slug}" title="${e(l.number)} ${e(l.short || l.title)}"><span>${e(l.number)}</span></a>`).join('');

  const repoName = site.repoUrl.split('/').pop();
  const body = `
<main id="main" class="home">
<section class="hero">
  <div class="hero-copy">
    <p class="hero-kicker">Kotlin for Java developers · ${site.days.length} days · ${totals.lessons} lessons · ${totals.labs} hands-on stages</p>
    <h1 class="hero-title"><span class="ht-the">The</span> Kotlin <span class="ht-roastery">Grand Tour</span></h1>
    <p class="hero-tagline">${e(site.tagline)}</p>
    <p class="hero-lede">Build one app all week: <b>Peloton</b>, the results service for the Kotlin Island Grand Tour. It starts as four empty functions on Kotlin ${e(site.kotlin)} and JDK ${e(site.jdk)} and finishes as a web service with live race coverage. On the way: <b>CSV parsing without a single <code>!!</code></b>, <b>a race model where wrong states don't compile</b>, <b>a route-book DSL</b>, <b>coroutines and Flow</b>, and <b>a Ktor API</b>.</p>
    <div class="hero-cta"><a class="btn btn-crema" href="/setup/">Clip in: set up <span aria-hidden="true">→</span></a><a class="btn btn-ghost" href="#menu">See the route</a></div>
    <p class="resume" data-resume aria-live="polite"></p>
  </div>
  <div class="hero-art">
    <div class="circuit-card"><p class="circuit-name">Kotlin Island · 7 stages · 996.2 km · 2 summit finishes</p>${MAP}</div>
    <div class="chalkboard">
      <p class="chalk-title">The week</p>
      <ol class="board-list">${board}</ol>
    </div>
  </div>
</section>

<section class="how" aria-labelledby="how">
  <h2 id="how" class="section-title"><span>How the week works</span></h2>
  <div class="how-grid">
    <div class="how-tile"><span class="ht-icon" aria-hidden="true">📖</span><h3>Road books</h3><p>Short briefings, one idea per section, each with an everyday analogy, real Peloton code and a quick check.</p></div>
    <div class="how-tile"><span class="ht-icon" aria-hidden="true">🚴</span><h3>Stages</h3><p>Hands-on labs in IntelliJ IDEA or VS Code: write the code, run the tests, see real output. Then ⛰️ KOM climbs for the quick.</p></div>
    <div class="how-tile"><span class="ht-icon" aria-hidden="true">🏁</span><h3>Checkpoints</h3><p>Every stage has a verified solution folder whose tests all pass. Fall behind? Start the next stage from the checkpoint.</p></div>
    <div class="how-tile"><span class="ht-icon" aria-hidden="true">🍌</span><h3>Feed zone</h3><p>Every lesson ends with key takeaways, all collected on one page to review before you go back to your own code.</p></div>
  </div>
</section>

<section class="cafe-menu" id="menu" aria-labelledby="menu-title">
  <h2 id="menu-title" class="section-title"><span>The route</span></h2>
  <p class="section-lede">${inline(site.menuIntro)} Start with <a href="/setup/">setup</a>, then ride the lessons in order: each stage builds on the one before.</p>
  ${menu}
</section>

<section class="meet" aria-labelledby="meet">
  <div class="meet-text">
    <h2 id="meet" class="section-title left"><span>Meet Peloton</span></h2>
    <p>Peloton reads the start list and the stage results of a seven-stage race (72 riders, 12 teams), works out the gaps, the four jerseys and the team classification, checks jury corrections, and serves it all as JSON with a live feed. Every rider, team and town is invented; the numbers it prints are real.</p>
    <p>Each day adds one layer of Kotlin: null safety and collections, then types, then idioms and Java interop, then coroutines and Flow, then a Ktor service. By Friday it prints this:</p>
    <div class="code"><div class="code-head"><span class="code-title"><span class="code-icon" aria-hidden="true">❯</span>Terminal</span><button class="copy" type="button">Copy</button></div><pre><code class="hljs"><span class="cl">cd ${e(repoName)}/checkpoints/99-queen-stage</span><span class="cl">./gradlew -q run --args="jerseys"</span>🚴 Peloton · Kotlin 2.5.0 · JDK 25
🏆 Jerseys after stage 7
   🟡 General classification  Andrés Quintanar (Sealed Class Racing)
   🟢 Points                  Kai Lindqvist (Lambda Velo)
   🔴 Mountains               Iñigo Sarasola (Smart Cast CC)
   ⚪ Best young rider        Jonas Vermeulen (Extension Velo)</code></pre><textarea class="code-raw" hidden>cd ${e(repoName)}/checkpoints/99-queen-stage
./gradlew -q run --args="jerseys"</textarea></div>
  </div>
  <figure class="meet-shot meet-bike" aria-hidden="true">${BIKE('meet-rider')}</figure>
</section>

<section class="loyalty" id="loyalty" aria-labelledby="loyalty-title">
  <div class="loyalty-card">
    <header><h2 id="loyalty-title">Your race card</h2><p>A stamp for every lesson you finish. Fill a day's row to win the stage. Saved in this browser only.</p></header>
    <div class="loyalty-grid">${stamps}</div>
    <p class="loyalty-count"><b data-stamps>0</b> of ${totals.lessons} lessons</p>
    <div class="loyalty-rank"><span class="rank-badge"><span class="rank-icon" aria-hidden="true" data-rank-icon>🎟️</span><span><small>Your rank</small><span data-rank>Roadside fan</span></span></span><p class="rank-next" data-rank-next>Finish your first lesson to clip in as a club rider.</p><span class="dbl-tally" title="KOM climbs you've completed"><span aria-hidden="true">⛰️</span> <b data-dbl>0</b> KOM climbs</span><a class="cert-link" href="/certificate/" data-cert-link><span aria-hidden="true">🏅</span> Your finisher's certificate <span aria-hidden="true">→</span></a></div>
  </div>
</section>

<section class="checkpoints" aria-labelledby="cps">
  <h2 id="cps" class="section-title"><span>Checkpoints: join the race anywhere</span></h2>
  <p class="section-lede">The repo holds the <code>starter/</code>, a verified checkpoint after every stage, and the capstone's <code>queen-stage/</code> with its own reference solution. Each one is a standalone Gradle build whose tests pass.</p>
  <ol class="cp-track">${track}</ol>
</section>
</main>`;
  return head({ site, title: '', description: site.description, bodyClass: 'is-home' }) +
    topbar({ site, current: 'home', total: lessons.length, withSidebar: false }) + body + footer({ site });
}

/**
 * The finisher's certificate. site.js fills it in from the race card in localStorage (lessons, KOM climbs,
 * rank) plus a name the student types. It prints on one landscape page.
 */
export function certificate({ site, lessons }) {
  const labs = lessons.filter((l) => l.kind === 'lab').length;
  const days = site.days.map((d) =>
    `<li class="cert-day roast-${d.roast}" data-cert-day="${d.n}"><span class="cert-bean" aria-hidden="true"></span>` +
    `<span>Day ${d.n}<small>${e(d.title)}</small></span><span class="sr" data-cert-day-state>: not finished yet</span></li>`).join('');
  const seal = '<svg class="cert-seal" viewBox="0 0 120 120" aria-hidden="true">' +
    '<defs><path id="seal-ring" d="M16 60a44 44 0 1 1 88 0a44 44 0 1 1-88 0"/></defs>' +
    '<circle class="seal-edge" cx="60" cy="60" r="58"/><circle class="seal-face" cx="60" cy="60" r="53"/>' +
    '<text class="seal-text"><textPath href="#seal-ring" textLength="270" lengthAdjust="spacing">KOTLIN GRAND TOUR · NULL SAFE · IDIOMATIC ·</textPath></text>' +
    '<circle class="seal-inner" cx="60" cy="60" r="32"/>' +
    '<g class="seal-wheel"><circle cx="60" cy="60" r="22"/>' + Array.from({ length: 12 }, (_, n) => `<path d="M60 60L60 38" transform="rotate(${n * 30} 60 60)"/>`).join('') + '<circle class="seal-hub" cx="60" cy="60" r="4"/></g></svg>';
  return `<div class="cert-tools">
  <p class="cert-status" data-cert-status aria-live="polite">At the start line</p>
  <label class="cert-field"><span>Name on the certificate</span><input type="text" data-cert-name maxlength="40" autocomplete="name" placeholder="Your name"></label>
  <button class="btn btn-crema" type="button" data-cert-print><span aria-hidden="true">🖨️</span> Print it</button>
</div>
<div class="cert" data-cert data-labs="${labs}">
  <div class="cert-frame">
    <span class="cert-corner tl" aria-hidden="true"></span><span class="cert-corner tr" aria-hidden="true"></span><span class="cert-corner bl" aria-hidden="true"></span><span class="cert-corner br" aria-hidden="true"></span>
    <p class="cert-kicker"><img src="/assets/img/logo.svg" alt="" width="34" height="34"> ${e(site.title)}</p>
    <p class="cert-title">Finisher's <em>Certificate</em></p>
    <p class="cert-lead">This is to certify that</p>
    <p class="cert-name" data-cert-show-name>A Mystery Rider</p>
    <p class="cert-body">has completed <b data-stamps>0</b> of ${lessons.length} lessons and <b data-dbl>0</b> KOM climbs of the Kotlin Grand Tour, on Kotlin ${e(site.kotlin)} and JDK ${e(site.jdk)}, and finishes the race as</p>
    <p class="cert-rank"><span class="cert-rank-icon" data-rank-icon aria-hidden="true">🎟️</span> <span data-rank>Roadside fan</span></p>
    <p class="cert-honours" data-cert-honours hidden>⛰️ with King of the Mountains honours</p>
    <ol class="cert-days" aria-label="Days finished">${days}</ol>
    <div class="cert-foot">
      <div class="cert-sign"><span class="cert-ink">The Race Director</span><small>Race Director</small></div>
      ${seal}
      <div class="cert-sign"><span class="cert-ink" data-cert-date>today</span><small>Date</small></div>
    </div>
  </div>
  <p class="cert-ribbon" aria-hidden="true">Finisher</p>
</div>`;
}

/** The ladder of rider ranks; site.js marks the ones earned and the current one. */
export function rankLadder({ site, lessons }) {
  const rungs = site.ranks.map((r, i) => {
    const at = r.at === 'all' ? lessons.length : r.at;
    const need = r.at === 'all' ? `all ${lessons.length} lessons` : at === 0 ? 'no lessons yet' : `${at} lesson${at === 1 ? '' : 's'}`;
    return `<li class="rung" data-rung="${i}"><span class="rung-icon" aria-hidden="true">${r.icon}</span>` +
      `<span class="rung-text"><b>${e(r.name)}</b><span>${inline(r.blurb)}</span></span><span class="rung-at">${need}</span>` +
      `<span class="rung-you" aria-hidden="true">You are here</span><span class="sr" data-rung-state></span></li>`;
  }).join('');
  return `<ol class="rank-ladder" data-rank-ladder>${rungs}</ol>`;
}

export function notFoundPage({ site, lessons }) {
  return head({ site, title: 'Off the route', description: 'Page not found', bodyClass: 'is-404' }) +
    topbar({ site, current: '', total: lessons.length, withSidebar: false }) +
    `<main id="main" class="empty-cup"><div class="empty-cup-art">${BIKE('spun', '404')}</div><p class="empty-code">404</p><h1>Wrong turn at the roundabout.</h1><p>That page isn't in the road book. It may have returned <code>null</code>.</p><p><a class="btn btn-crema" href="/">Back to the start</a></p></main>` +
    footer({ site });
}

// ---------------------------------------------------------------------------------------------------------------
// Slide decks (see lib/slides.mjs and assets/js/slides.js)

const KEYS_HELP = [
  ['→ Space PgDn', 'next'], ['← PgUp', 'back'], ['Home End', 'first / last'], ['O or Esc', 'overview of every slide'],
  ['N', 'speaker notes'], ['P', 'presenter view (a second window with notes, the next slide and a clock)'], ['F', 'full screen'],
  ['B or .', 'black out the screen'], ['?', 'this help'],
];

/** A whole deck: every slide on one page, one shown at a time by slides.js. */
export function deckPage({ site, deck, day, slides, decks }) {
  const total = slides.length;
  const i0 = decks.indexOf(deck);
  const next = decks[i0 + 1];
  const frames = slides.map((sl, i) => {
    const n = i + 1;
    const classes = ['slide', ...sl.classes.map((c) => 'is-' + c)].join(' ');
    const cover = sl.classes.includes('cover')
      ? `<div class="cover-art" aria-hidden="true">${BIKE('cover-cup')}</div><p class="cover-day"><span class="roast-pill">Day ${day.n} · ${e(day.title)}</span></p>`
      : '';
    const brk = sl.classes.includes('break') ? `<div class="break-art" aria-hidden="true">${WHEEL('break-cup')}</div><p class="break-timer" data-break-timer></p>` : '';
    return `<div class="frame" data-frame id="slide-${n}">
<section class="${classes}" aria-roledescription="slide" aria-label="${n} of ${total}">
${cover}<div class="slide-body">${sl.html}</div>${brk}
<footer class="slide-foot" aria-hidden="true"><span class="sf-brand"><span class="bean-dot roast-${day.roast}"></span>Kotlin Grand Tour · Day ${day.n}</span><span class="sf-num">${n}</span></footer>
</section>
${sl.notes ? `<aside class="slide-notes" data-notes>${sl.notes}</aside>` : ''}
</div>`;
  }).join('\n');
  const help = KEYS_HELP.map(([k, what]) => `<dt>${k.split(' ').map((x) => `<kbd>${e(x)}</kbd>`).join(' ')}</dt><dd>${e(what)}</dd>`).join('');
  const body = `
<div class="deck roast-${day.roast}" data-deck data-total="${total}" data-day="${day.n}">
<header class="deck-bar">
  <a class="deck-home" href="/slides/" title="All slide decks"><img src="/assets/img/logo.svg" alt="" width="28" height="28"><span>Slides</span></a>
  <p class="deck-title"><span class="roast-pill">Day ${day.n}</span> ${e(deck.title || day.title)}</p>
  <div class="deck-tools">
    <button type="button" data-act="overview" title="Overview (O)">▦<span class="sr"> Overview</span></button>
    <button type="button" data-act="notes" title="Speaker notes (N)">✎<span class="sr"> Speaker notes</span></button>
    <button type="button" data-act="presenter" title="Presenter view (P)">⧉<span class="sr"> Presenter view</span></button>
    <button type="button" data-act="fullscreen" title="Full screen (F)">⛶<span class="sr"> Full screen</span></button>
    <button type="button" data-act="help" title="Keyboard shortcuts (?)">?<span class="sr"> Keyboard shortcuts</span></button>
  </div>
</header>
<main class="stage" id="main" data-stage>
${frames}
</main>
<div class="deck-progress" aria-hidden="true"><span data-progress></span></div>
<nav class="deck-nav" aria-label="Slides">
  <button type="button" data-act="prev" aria-label="Previous slide">‹</button>
  <span class="deck-count" aria-live="polite"><b data-current>1</b> / ${total}</span>
  <button type="button" data-act="next" aria-label="Next slide">›</button>
</nav>
<section class="notes-panel" data-notes-panel hidden aria-label="Speaker notes"><h2>Speaker notes · slide <span data-notes-n>1</span></h2><div data-notes-body></div></section>
<div class="deck-help" data-help hidden role="dialog" aria-label="Keyboard shortcuts"><h2>Driving the slides</h2><dl>${help}</dl>
<p>Print or save as PDF from the browser: one slide per page, every step shown.${next ? ` Next deck: <a href="/slides/${next.slug}/">Day ${next.day}</a>.` : ''}</p></div>
<div class="blackout" data-blackout hidden></div>
</div>
<script src="/assets/js/slides.js"></script>`;
  return head({
    site, title: `Slides · Day ${day.n}: ${deck.title || day.title}`, description: deck.summary || day.blurb, bodyClass: 'deck-body',
    extraHead: '<link rel="stylesheet" href="/assets/css/slides.css">\n',
  }).replace('<a class="skip" href="#main">Skip to content</a>', '') + body + '\n</body>\n</html>\n';
}

/** The cards on the slides page, one per deck. */
export function deckCards({ site, decks }) {
  const cards = decks.map((deck) => {
    const day = site.days.find((d) => d.n === deck.day);
    return `<li class="deck-card roast-${day.roast}"><a href="/slides/${deck.slug}/">
<span class="roast-swatch roast-${day.roast}" aria-hidden="true"><span>${day.n}</span></span>
<span class="deck-card-text"><small>Day ${day.n} · ${e(day.subtitle)}</small><b>${e(deck.title || day.title)}</b><span>${deck.slides.length} slides</span></span></a></li>`;
  }).join('');
  const total = decks.reduce((n, d) => n + d.slides.length, 0);
  return `<p class="deck-total">${decks.length} deck${decks.length === 1 ? "" : "s"} · ${total} slides</p><ul class="deck-cards">${cards}</ul>`;
}

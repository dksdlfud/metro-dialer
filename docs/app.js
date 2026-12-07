(function () {
  const cfg = window.METRO_CONFIG || {};

  // Official WP8 Accent Swatches (Emerald Green Icon default + classic WP8 palette)
  const ACCENTS = [
    { name: "에메랄드", color: "#109e3a", dark: "#0b7b2c" },
    { name: "코발트", color: "#0050ef", dark: "#0039ab" },
    { name: "시안", color: "#1ba1e2", dark: "#1273a3" },
    { name: "틸", color: "#00aba9", dark: "#007876" },
    { name: "마젠타", color: "#d80073", dark: "#9c0053" },
    { name: "크림슨", color: "#a20025", dark: "#72001a" },
    { name: "앰버", color: "#f0a30a", dark: "#ad7406" },
    { name: "바이올렛", color: "#aa00ff", dark: "#7900b8" }
  ];

  // Apply config metadata & links
  const setText = (id, v) => { const el = document.getElementById(id); if (el && v) el.textContent = v; };
  const setHref = (id, url, hideIfEmpty) => {
    const el = document.getElementById(id);
    if (!el) return;
    if (!url) { if (hideIfEmpty) el.classList.add("hidden"); return; }
    el.setAttribute("href", url);
    el.classList.remove("hidden");
  };

  setText("metaVersion", "v" + (cfg.version || "1.6.0"));
  setText("metaSize", cfg.apkSize || "1.16 MB");
  setText("metaAndroid", cfg.minAndroid || "Android 6.0 이상");
  setText("changelogVer", `v${cfg.version || "1.6.0"} 주요 업데이트`);
  setText("changelogDate", cfg.releaseDate || "2026-12-07");
  const dlSub = `v${cfg.version || "1.6.0"} (${cfg.apkSize || "1.16 MB"})`;
  setText("downloadSub", dlSub);
  setText("downloadSubInstall", dlSub);

  setHref("downloadBtn", cfg.apkDownloadUrl, false);
  setHref("downloadBtnInstall", cfg.apkDownloadUrl, false);
  setHref("appbarDownloadBtn", cfg.apkDownloadUrl, false);
  setHref("menuDownloadLink", cfg.apkDownloadUrl, false);
  setHref("githubLink", cfg.githubRepoUrl, true);
  setHref("menuGithubLink", cfg.githubRepoUrl, true);
  setHref("menuReleasesLink", cfg.releaseNotesUrl, true);
  setHref("menuCafeLink", cfg.naverCafeUrl, true);

  // Live WP8 Accent Swatches
  const swatchRow = document.getElementById("swatchRow");
  if (swatchRow) {
    ACCENTS.forEach((a, idx) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "swatch" + (idx === 0 ? " active" : "");
      btn.style.backgroundColor = a.color;
      btn.title = a.name;
      btn.setAttribute("aria-label", a.name);
      btn.addEventListener("click", () => {
        document.documentElement.style.setProperty("--accent", a.color);
        document.documentElement.style.setProperty("--accent-dark", a.dark);
        swatchRow.querySelectorAll(".swatch").forEach((s) => s.classList.remove("active"));
        btn.classList.add("active");
      });
      swatchRow.appendChild(btn);
    });
  }

  // Dark / Light Toggle
  const modeToggle = document.getElementById("modeToggle");
  const menuThemeToggle = document.getElementById("menuThemeToggle");
  function toggleTheme() {
    const isDark = document.documentElement.getAttribute("data-theme") !== "light";
    document.documentElement.setAttribute("data-theme", isDark ? "light" : "dark");
    if (modeToggle) modeToggle.textContent = isDark ? "다크" : "라이트";
  }
  if (modeToggle) modeToggle.addEventListener("click", toggleTheme);
  if (menuThemeToggle) menuThemeToggle.addEventListener("click", () => { setAppBarOpen(false); toggleTheme(); });

  // =========================================================================
  // Windows Phone 8.1 Infinite Ring Pivot Engine (Ported from MetroPivot.kt)
  // =========================================================================
  const viewport = document.getElementById("pivotViewport");
  const headerTrack = document.getElementById("pivotHeaderTrack");
  const headerViewport = document.getElementById("pivotHeaderViewport");
  const panes = Array.from(document.querySelectorAll(".pivot-pane"));
  const titles = panes.map((p) => p.getAttribute("data-title") || "");
  const N = panes.length;

  let currentIndex = 0;
  let headerFirst = 0;
  let headerSelected = 0;
  let headerOffset = 0;
  let dragDx = 0;
  let neighborIndex = -1;
  let busy = false;
  let titleWidths = new Array(N).fill(120);
  let headerItems = [];

  const ring = (i) => ((i % N) + N) % N;
  const pagePad = () => 18;

  // Measure title widths accurately using hidden DOM elements
  function buildHeaderItems() {
    headerTrack.innerHTML = "";
    headerItems = [];
    // Create N + 2 slots (prev wrap + current..N + next wrap) for seamless infinite ring
    for (let slot = -1; slot <= N; slot++) {
      const el = document.createElement("div");
      el.className = "pivot-header-item";
      el.dataset.slot = String(slot);
      headerTrack.appendChild(el);
      headerItems.push(el);
    }
    measureTitleWidths();
    renderHeader();
  }

  function measureTitleWidths() {
    const probe = document.createElement("div");
    probe.className = "pivot-header-item";
    probe.style.visibility = "hidden";
    probe.style.position = "absolute";
    headerTrack.appendChild(probe);
    for (let i = 0; i < N; i++) {
      probe.textContent = titles[i];
      titleWidths[i] = Math.max(60, probe.getBoundingClientRect().width);
    }
    probe.remove();
  }

  function renderHeader() {
    const pad = pagePad();
    const firstW = titleWidths[ring(headerFirst)];
    const prevW = titleWidths[ring(headerFirst - 1)];
    const move = headerOffset < 0
      ? Math.min(1, -headerOffset / firstW)
      : headerOffset > 0
        ? Math.min(1, headerOffset / prevW)
        : 0;

    // Position slot -1 (incoming from left when dragging right)
    const leftEl = headerItems[0];
    const prevIdx = ring(headerFirst - 1);
    leftEl.textContent = titles[prevIdx];
    leftEl.classList.toggle("selected", prevIdx === headerSelected);
    leftEl.style.transform = `translate3d(${(pad + headerOffset - prevW).toFixed(1)}px, 0, 0)`;
    leftEl.style.opacity = headerOffset > 0 ? String(move) : "0";
    leftEl.dataset.steps = String(N - 1);

    // Position slots 0..N
    let x = pad + headerOffset;
    for (let k = 0; k <= N; k++) {
      const el = headerItems[k + 1];
      const idx = ring(headerFirst + k);
      el.textContent = titles[idx];
      el.dataset.steps = String(k);
      const isRepeat = k === N;
      el.classList.toggle("selected", idx === headerSelected && !isRepeat);
      let alpha = 1;
      if (k === N) alpha = headerOffset < 0 ? move : 0;
      else if (k === N - 1 && headerOffset > 0) alpha = 1 - move;
      el.style.transform = `translate3d(${x.toFixed(1)}px, 0, 0)`;
      el.style.opacity = String(Math.max(0, Math.min(1, alpha)));
      x += titleWidths[idx];
    }
  }

  function updateAppBarActive() {
    document.querySelectorAll(".appbar-btn[data-goto-pane]").forEach((btn) => {
      const idx = Number(btn.getAttribute("data-goto-pane"));
      btn.classList.toggle("active", idx === currentIndex);
    });
  }

  function showOnly(idx) {
    panes.forEach((p, i) => {
      p.classList.toggle("active", i === idx);
      p.classList.remove("neighbor");
      p.style.transform = "";
      p.style.opacity = "";
    });
    currentIndex = idx;
    neighborIndex = -1;
    dragDx = 0;
    updateAppBarActive();
  }

  function applyPan(d) {
    dragDx = d;
    const w = Math.max(1, viewport.clientWidth);
    const nextNeighbor = d < 0 ? ring(currentIndex + 1) : d > 0 ? ring(currentIndex - 1) : -1;
    if (neighborIndex !== nextNeighbor) {
      if (neighborIndex >= 0 && neighborIndex !== currentIndex) {
        panes[neighborIndex].classList.remove("neighbor");
        panes[neighborIndex].style.transform = "";
      }
      neighborIndex = nextNeighbor;
      if (neighborIndex >= 0 && neighborIndex !== currentIndex) {
        panes[neighborIndex].classList.add("neighbor");
      }
    }
    panes[currentIndex].style.transform = `translate3d(${d.toFixed(1)}px, 0, 0)`;
    if (neighborIndex >= 0 && neighborIndex !== currentIndex) {
      const nx = d < 0 ? d + w : d - w;
      panes[neighborIndex].style.transform = `translate3d(${nx.toFixed(1)}px, 0, 0)`;
    }
    const tw = d < 0 ? titleWidths[currentIndex] : titleWidths[ring(currentIndex - 1)];
    headerOffset = (d / w) * tw;
    headerSelected = Math.abs(d) > w * 0.5 ? ring(currentIndex + (d < 0 ? 1 : -1)) : currentIndex;
    renderHeader();
  }

  function animateValue(durationMs, easingFn, onFrame, onDone) {
    const start = performance.now();
    function tick(now) {
      const raw = Math.min(1, (now - start) / durationMs);
      onFrame(easingFn(raw), raw);
      if (raw < 1) {
        requestAnimationFrame(tick);
      } else if (onDone) {
        onDone();
      }
    }
    requestAnimationFrame(tick);
  }

  const easeOutCubic = (t) => 1 - Math.pow(1 - t, 3);
  // KeySpline(0.1, 0.9, 0.2, 1.0) smooth fast-in long-settle approximation
  const flySpline = (t) => 1 - Math.pow(1 - t, 4.2);

  function releasePan(vx) {
    const w = Math.max(1, viewport.clientWidth);
    const projected = dragDx + vx * 0.28;
    const dir = projected <= -w * 0.42 ? 1 : projected >= w * 0.42 ? -1 : 0;
    const from = dragDx;
    const to = -dir * w;
    const dist = Math.abs(to - from);
    const ms = Math.abs(vx) > 50 ? Math.max(180, Math.min(380, Math.round((3000 * dist) / Math.abs(vx)))) : 300;

    busy = true;
    animateValue(ms, easeOutCubic, (f) => {
      applyPan(from + (to - from) * f);
    }, () => {
      if (dir !== 0) {
        const target = ring(currentIndex + dir);
        showOnly(target);
        headerFirst = target;
        headerSelected = target;
      } else {
        showOnly(currentIndex);
        headerSelected = currentIndex;
      }
      headerOffset = 0;
      renderHeader();
      busy = false;
    });
  }

  // WP8.1 PivotAnimator Fly-out (83ms) -> Fly-in (560ms KeySpline)
  function flyToSteps(stepsForward) {
    const k = ring(stepsForward);
    if (k === 0 || busy) return;
    const target = ring(currentIndex + k);
    let dist = 0;
    for (let i = 0; i < k; i++) dist += titleWidths[ring(headerFirst + i)];

    busy = true;
    const outPane = panes[currentIndex];
    const inPane = panes[target];

    // Glide header strip smoothly
    animateValue(640, flySpline, (f) => {
      headerOffset = -dist * f;
      renderHeader();
    }, () => {
      headerFirst = target;
      headerSelected = target;
      headerOffset = 0;
      renderHeader();
    });

    // Fly-out outgoing pane (-8px, 83ms)
    animateValue(83, (t) => t, (f) => {
      outPane.style.transform = `translate3d(${(-8 * f).toFixed(1)}px, 0, 0)`;
      outPane.style.opacity = String(Math.max(0, 1 - f * 1.25));
    }, () => {
      showOnly(target);
      headerSelected = target;
      inPane.style.transform = "translate3d(24px, 0, 0)";
      inPane.style.opacity = "0";
      animateValue(560, flySpline, (f, raw) => {
        inPane.style.transform = `translate3d(${(24 * (1 - f)).toFixed(1)}px, 0, 0)`;
        inPane.style.opacity = String(Math.min(1, flySpline(Math.min(1, raw * 2.1))));
      }, () => {
        inPane.style.transform = "";
        inPane.style.opacity = "";
        busy = false;
      });
    });
  }

  function flyToPage(targetIdx) {
    const steps = ring(targetIdx - currentIndex);
    if (steps !== 0) flyToSteps(steps);
  }

  // Header tap -> Fly to tapped ring title
  headerViewport.addEventListener("click", (e) => {
    const item = e.target.closest(".pivot-header-item");
    if (!item || busy) return;
    const steps = Number(item.dataset.steps || "0");
    if (steps > 0 && steps < N) flyToSteps(steps);
  });

  // Buttons with data-goto-pane
  document.querySelectorAll("[data-goto-pane]").forEach((btn) => {
    btn.addEventListener("click", () => {
      setAppBarOpen(false);
      flyToPage(Number(btn.getAttribute("data-goto-pane")));
    });
  });

  // Touch & Mouse Horizontal Panning with Vertical Scroll Lock
  let pDown = false, pLocked = null, startX = 0, startY = 0, lastX = 0, lastT = 0, vx = 0;

  function onPointerStart(x, y) {
    if (busy || appBarOpen) return;
    pDown = true;
    pLocked = null;
    startX = lastX = x;
    startY = y;
    lastT = performance.now();
    vx = 0;
  }

  function onPointerMove(x, y, prevent) {
    if (!pDown) return;
    const dx = x - startX;
    const dy = y - startY;
    if (pLocked === null) {
      if (Math.abs(dx) > 10 && Math.abs(dx) > Math.abs(dy) * 1.35) {
        pLocked = "x";
        startX = x - Math.sign(dx) * 4;
      } else if (Math.abs(dy) > 10) {
        pLocked = "y";
      }
    }
    if (pLocked === "x") {
      if (prevent) prevent();
      const now = performance.now();
      const dt = Math.max(1, now - lastT);
      vx = ((x - lastX) / dt) * 1000;
      lastX = x;
      lastT = now;
      applyPan(x - startX);
    }
  }

  function onPointerEnd() {
    if (!pDown) return;
    const wasX = pLocked === "x";
    pDown = false;
    pLocked = null;
    if (wasX) releasePan(vx);
  }

  viewport.addEventListener("touchstart", (e) => {
    if (e.touches.length === 1) onPointerStart(e.touches[0].clientX, e.touches[0].clientY);
  }, { passive: true });
  viewport.addEventListener("touchmove", (e) => {
    if (e.touches.length === 1) {
      onPointerMove(e.touches[0].clientX, e.touches[0].clientY, () => e.preventDefault());
    }
  }, { passive: false });
  viewport.addEventListener("touchend", onPointerEnd);
  viewport.addEventListener("touchcancel", onPointerEnd);

  viewport.addEventListener("mousedown", (e) => {
    if (e.button === 0 && !e.target.closest("a, button")) onPointerStart(e.clientX, e.clientY);
  });
  window.addEventListener("mousemove", (e) => onPointerMove(e.clientX, e.clientY, null));
  window.addEventListener("mouseup", onPointerEnd);

  // Keyboard arrow navigation on desktop
  window.addEventListener("keydown", (e) => {
    if (e.key === "ArrowRight") flyToSteps(1);
    else if (e.key === "ArrowLeft") flyToSteps(N - 1);
    else if (e.key === "Escape" && appBarOpen) setAppBarOpen(false);
  });

  window.addEventListener("resize", () => {
    measureTitleWidths();
    renderHeader();
  });

  // =========================================================================
  // WP8 Bottom Application Bar (Click "..." or Flick Up/Down)
  // =========================================================================
  const appBar = document.getElementById("metroAppBar");
  const appbarDots = document.getElementById("appbarDots");
  const appbarScrim = document.getElementById("appbarScrim");
  let appBarOpen = false;

  function setAppBarOpen(open) {
    appBarOpen = open;
    appBar.classList.toggle("open", open);
    appbarScrim.classList.toggle("open", open);
    appbarDots.setAttribute("aria-expanded", String(open));
  }

  appbarDots.addEventListener("click", () => setAppBarOpen(!appBarOpen));
  appbarScrim.addEventListener("click", () => setAppBarOpen(false));

  let barTouchY = 0;
  appBar.addEventListener("touchstart", (e) => {
    if (e.touches.length === 1) barTouchY = e.touches[0].clientY;
  }, { passive: true });
  appBar.addEventListener("touchmove", (e) => {
    if (e.touches.length !== 1) return;
    const dy = e.touches[0].clientY - barTouchY;
    if (dy < -28 && !appBarOpen) setAppBarOpen(true);
    else if (dy > 28 && appBarOpen) setAppBarOpen(false);
  }, { passive: true });

  // =========================================================================
  // Gallery Switcher (supports wide foldable frame expansion)
  const galleryImg = document.getElementById("galleryImg");
  const galleryFrame = document.getElementById("galleryFrame");
  const galleryCaption = document.getElementById("galleryCaption");
  const shotGrid = document.getElementById("shotGrid");

  function selectGalleryShot(btn) {
    if (!btn || !shotGrid || !galleryImg) return;
    shotGrid.querySelectorAll(".shot-btn").forEach((b) => b.classList.remove("active"));
    btn.classList.add("active");
    const src = btn.getAttribute("data-src");
    const cap = btn.getAttribute("data-caption");
    const isWide = btn.getAttribute("data-wide") === "1";
    galleryImg.style.opacity = "0.25";
    setTimeout(() => {
      if (src) galleryImg.src = src;
      if (cap && galleryCaption) galleryCaption.textContent = cap;
      if (galleryFrame) galleryFrame.classList.toggle("is-wide", isWide);
      galleryImg.style.opacity = "1";
    }, 95);
  }

  if (shotGrid && galleryImg) {
    shotGrid.addEventListener("click", (e) => {
      const btn = e.target.closest(".shot-btn");
      if (btn) selectGalleryShot(btn);
    });
  }

  // Deep-link buttons that jump directly to a specific screenshot (e.g. foldable 2-pane)
  document.querySelectorAll("[data-jump-shot]").forEach((el) => {
    el.addEventListener("click", () => {
      const targetSrc = el.getAttribute("data-jump-shot");
      if (!targetSrc || !shotGrid) return;
      const match = shotGrid.querySelector(`.shot-btn[data-src="${targetSrc}"]`);
      if (match) selectGalleryShot(match);
    });
  });

  // =========================================================================
  // Authentic WP8 3D Directional Perspective Tilt on .metro-tile
  // =========================================================================
  const MAX_DEG = 10;
  document.querySelectorAll(".metro-tile").forEach((tile) => {
    const applyTilt = (clientX, clientY) => {
      const r = tile.getBoundingClientRect();
      if (!r.width || !r.height) return;
      const nx = Math.max(0, Math.min(1, (clientX - r.left) / r.width));
      const ny = Math.max(0, Math.min(1, (clientY - r.top) / r.height));
      const xm = Math.abs(nx - 0.5);
      const ym = Math.abs(ny - 0.5);
      const mag = xm + ym;
      const xShare = mag > 0 ? xm / mag : 0;
      const angle = mag * MAX_DEG;
      const ry = angle * xShare * Math.sign(nx - 0.5);
      const rx = angle * (1 - xShare) * Math.sign(0.5 - ny);
      const scale = 1 - (1 - mag) * 0.025;
      tile.style.transform = `perspective(900px) rotateX(${rx.toFixed(2)}deg) rotateY(${ry.toFixed(2)}deg) scale(${scale.toFixed(4)})`;
    };
    const resetTilt = () => { tile.style.transform = ""; };
    tile.addEventListener("pointerdown", (e) => applyTilt(e.clientX, e.clientY));
    tile.addEventListener("pointerup", () => setTimeout(resetTilt, 120));
    tile.addEventListener("pointerleave", resetTilt);
    tile.addEventListener("pointercancel", resetTilt);
  });

  // Init
  buildHeaderItems();
  showOnly(0);
})();

(() => {
  const PAGE_SIZE = 100;

  let allApps = [];
  let historyData = null;
  let activeFilter = "all";
  let searchQuery = "";
  let sortField = "votes";
  let sortDir = "desc";
  let currentPage = 1;
  let trendsChart = null;

  const els = {
    lastUpdated: document.getElementById("last-updated"),
    statsGrid: document.getElementById("stats-grid"),
    filterTabs: document.getElementById("filter-tabs"),
    searchInput: document.getElementById("search-input"),
    resultsCount: document.getElementById("results-count"),
    pagination: document.getElementById("pagination"),
    tbody: document.getElementById("apps-tbody"),
    dateSelector: document.getElementById("date-selector"),
    changelogContent: document.getElementById("changelog-content"),
    historyRange: document.getElementById("history-range"),
    toast: document.getElementById("toast"),
  };

  function showToast(msg) {
    els.toast.textContent = msg;
    els.toast.classList.add("show");
    clearTimeout(showToast._t);
    showToast._t = setTimeout(() => els.toast.classList.remove("show"), 1800);
  }

  function escapeHtml(str) {
    return String(str ?? "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function formatDate(isoStr) {
    if (!isoStr) return "-";
    const d = new Date(isoStr);
    if (isNaN(d.getTime())) {
      return escapeHtml(isoStr.replace("T", " ").replace(/Z$/, "").slice(0, 16));
    }
    const year = d.getFullYear();
    const month = String(d.getMonth() + 1).padStart(2, "0");
    const day = String(d.getDate()).padStart(2, "0");
    const hours = String(d.getHours()).padStart(2, "0");
    const minutes = String(d.getMinutes()).padStart(2, "0");
    return `${year}-${month}-${day} ${hours}:${minutes}`;
  }

  function statusBadge(app) {
    const s = app.status;
    let html = "";
    if (s === "CLEAN") html = '<span class="badge badge-clean">Pure Clean</span>';
    else if (s === "CLEAN_PAIRIP_LOW") html = '<span class="badge badge-pairip-low">PairIP Low</span>';
    else if (s === "NOT_FOUND") html = '<span class="badge badge-not-found">Not Found</span>';
    else if (app.pairip_level === "HIGH" || s === "PAIRIP_HIGH") html = '<span class="badge badge-pairip-high">PairIP High</span>';
    else if (app.is_flutter || s === "FLUTTER") html = '<span class="badge badge-flutter">Flutter</span>';
    else html = `<span class="badge badge-not-found">${escapeHtml(s || "Unknown")}</span>`;

    if (app.is_react_native) {
      html += '<span class="badge badge-rn">RN</span>';
    }
    return html;
  }

  function renderStats(summary) {
    if (!summary) return;
    const cards = [
      { label: "Total Open", value: summary.total, color: "var(--text)" },
      { label: "Pure Clean", value: summary.pure_clean, color: "var(--green)" },
      { label: "PairIP Low", value: summary.pairip_low, color: "var(--yellow)" },
      { label: "React Native (Clean)", value: summary.react_native, color: "var(--cyan)" },
      { label: "Flutter", value: summary.flutter, color: "var(--purple)" },
      { label: "PairIP High", value: summary.pairip_high, color: "var(--red)" },
      { label: "Not Found", value: summary.not_found, color: "var(--muted)" },
    ];
    els.statsGrid.innerHTML = cards
      .map(
        (c) => `
      <div class="stat-card">
        <span class="stat-label">${c.label}</span>
        <div class="stat-value" style="color:${c.color}">${Number(c.value || 0).toLocaleString()}</div>
      </div>`
      )
      .join("");
  }

  function matchesFilter(app, filter) {
    if (filter === "all") return true;
    if (filter === "clean") return app.status === "CLEAN";
    if (filter === "pairip_low") return app.status === "CLEAN_PAIRIP_LOW";
    if (filter === "rn") return app.is_react_native && (app.status === "CLEAN" || app.status === "CLEAN_PAIRIP_LOW");
    if (filter === "flutter") return app.is_flutter;
    if (filter === "pairip_high") return app.pairip_level === "HIGH";
    if (filter === "not_found") return app.status === "NOT_FOUND";
    return true;
  }

  function renderFilterTabs() {
    const defs = [
      { id: "all", label: "All Open" },
      { id: "clean", label: "Pure Clean" },
      { id: "pairip_low", label: "PairIP Low" },
      { id: "rn", label: "React Native" },
      { id: "flutter", label: "Flutter" },
      { id: "pairip_high", label: "PairIP High" },
      { id: "not_found", label: "Not Found" },
    ];
    els.filterTabs.innerHTML = defs
      .map((d) => {
        const count = allApps.filter((a) => matchesFilter(a, d.id)).length;
        const active = activeFilter === d.id ? "active" : "";
        return `<button class="filter-pill ${active}" data-filter="${d.id}">${d.label} (${count.toLocaleString()})</button>`;
      })
      .join("");
  }

  function getFilteredAndSorted() {
    const q = searchQuery.trim().toLowerCase();
    const filtered = allApps.filter((app) => {
      if (!matchesFilter(app, activeFilter)) return false;
      if (!q) return true;
      return (
        (app.name || "").toLowerCase().includes(q) ||
        (app.pkg || "").toLowerCase().includes(q)
      );
    });

    const dir = sortDir === "asc" ? 1 : -1;
    filtered.sort((a, b) => {
      if (sortField === "votes") {
        return (a.votes - b.votes) * dir || (a.name || "").localeCompare(b.name || "");
      }
      if (sortField === "created") {
        const va = a.created || "";
        const vb = b.created || "";
        return va.localeCompare(vb) * dir || ((b.votes || 0) - (a.votes || 0));
      }
      const va = String(a[sortField] || "").toLowerCase();
      const vb = String(b[sortField] || "").toLowerCase();
      return va.localeCompare(vb) * dir;
    });
    return filtered;
  }

  function renderTable() {
    const list = getFilteredAndSorted();
    const totalPages = Math.max(1, Math.ceil(list.length / PAGE_SIZE));
    if (currentPage > totalPages) currentPage = totalPages;

    const start = (currentPage - 1) * PAGE_SIZE;
    const pageItems = list.slice(start, start + PAGE_SIZE);

    els.resultsCount.textContent = `Showing ${pageItems.length ? start + 1 : 0}–${start + pageItems.length} of ${list.length.toLocaleString()} apps`;

    els.pagination.innerHTML = `
      <button class="page-btn" id="prev-page" ${currentPage <= 1 ? "disabled" : ""}>Prev</button>
      <span>Page ${currentPage} / ${totalPages}</span>
      <button class="page-btn" id="next-page" ${currentPage >= totalPages ? "disabled" : ""}>Next</button>
    `;

    if (!pageItems.length) {
      els.tbody.innerHTML = '<tr><td colspan="9" class="empty-state">No matching apps found.</td></tr>';
      return;
    }

    els.tbody.innerHTML = pageItems
      .map((app, idx) => {
        const rank = start + idx + 1;
        const pkg = escapeHtml(app.pkg);
        const name = escapeHtml(app.name || app.pkg);
        const iconHtml = app.icon
          ? `<img class="app-icon" src="${escapeHtml(app.icon)}" alt="" loading="lazy" onerror="this.outerHTML='<div class=\\'icon-fallback\\'>📦</div>'">`
          : '<div class="icon-fallback">📦</div>';

        const playUrl = `https://play.google.com/store/apps/details?id=${encodeURIComponent(app.pkg)}`;
        const dlUrl =
          app.source === "APKPure-XAPK"
            ? `https://apkpure.com/search?q=${encodeURIComponent(app.pkg)}`
            : `https://www.apkmirror.com/?post_type=app_release&searchtype=apk&s=${encodeURIComponent(app.pkg)}`;
        const dlLabel = app.source === "APKPure-XAPK" ? "APKPure" : "APKMirror";

        return `
        <tr>
          <td>${rank}</td>
          <td>${iconHtml}</td>
          <td><span class="votes-badge">${Number(app.votes || 0).toLocaleString()}</span></td>
          <td><strong>${name}</strong></td>
          <td>
            <div class="pkg-cell">
              <span class="pkg-code">${pkg}</span>
              <button class="copy-btn" data-copy="${pkg}" title="Copy package name">Copy</button>
            </div>
          </td>
          <td>${statusBadge(app)}</td>
          <td><span class="muted">${escapeHtml(app.source || "-")}</span></td>
          <td class="time-cell" title="UTC: ${escapeHtml(app.created || '-')}"><span class="muted">${formatDate(app.created)}</span></td>
          <td class="links-cell">
            <a href="${playUrl}" target="_blank" rel="noopener">Play Store</a> •
            <a href="${dlUrl}" target="_blank" rel="noopener">${dlLabel}</a>
          </td>
        </tr>`;
      })
      .join("");
  }

  function renderChart(daysObj) {
    const dates = Object.keys(daysObj || {}).sort();
    if (!dates.length || typeof Chart === "undefined") return;

    els.historyRange.textContent = `${dates[0]} → ${dates[dates.length - 1]} (${dates.length} day${dates.length > 1 ? "s" : ""})`;

    const ctx = document.getElementById("trends-chart").getContext("2d");
    if (trendsChart) trendsChart.destroy();

    const series = [
      { key: "pure_clean", label: "Pure Clean", color: "#3fb950" },
      { key: "pairip_low", label: "PairIP Low", color: "#d29922" },
      { key: "react_native", label: "React Native", color: "#39c5cf" },
      { key: "flutter", label: "Flutter", color: "#a371f7" },
      { key: "pairip_high", label: "PairIP High", color: "#f85149" },
      { key: "not_found", label: "Not Found", color: "#8b949e" },
    ];

    trendsChart = new Chart(ctx, {
      type: "line",
      data: {
        labels: dates,
        datasets: series.map((s) => ({
          label: s.label,
          data: dates.map((d) => daysObj[d]?.summary?.[s.key] ?? 0),
          borderColor: s.color,
          backgroundColor: s.color + "33",
          tension: 0.25,
          fill: false,
        })),
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: { labels: { color: "#e6edf3" } },
        },
        scales: {
          x: { ticks: { color: "#8b949e" }, grid: { color: "#30363d" } },
          y: { ticks: { color: "#8b949e" }, grid: { color: "#30363d" } },
        },
      },
    });
  }

  function renderChangelog(dateStr) {
    const day = historyData?.days?.[dateStr];
    if (!day) {
      els.changelogContent.innerHTML = '<p class="empty-state">No history recorded yet.</p>';
      return;
    }

    const diff = day.diff || {};
    const added = diff.added || [];
    const removed = diff.removed || [];
    const voteChanges = diff.vote_changes || [];
    const statusChanges = diff.status_changes || [];

    const renderList = (items, emptyMsg, rowFn) => {
      if (!items.length) return `<p class="muted">${emptyMsg}</p>`;
      return `<ul class="diff-list">${items.slice(0, 100).map(rowFn).join("")}</ul>`;
    };

    els.changelogContent.innerHTML = `
      <div class="diff-box">
        <h3><span>➕ Added Apps</span><span class="muted">${added.length}</span></h3>
        ${renderList(added, "No new apps added.", (a) => `
          <li class="diff-item">
            <span><strong>${escapeHtml(a.name || a.pkg)}</strong><br><span class="pkg-code">${escapeHtml(a.pkg)}</span></span>
            <span class="votes-badge">${a.votes}</span>
          </li>`)}
      </div>
      <div class="diff-box">
        <h3><span>✅ Removed / Completed</span><span class="muted">${removed.length}</span></h3>
        ${renderList(removed, "No apps removed.", (a) => `
          <li class="diff-item">
            <span><strong>${escapeHtml(a.name || a.pkg)}</strong><br><span class="pkg-code">${escapeHtml(a.pkg)}</span></span>
            <span class="muted">${escapeHtml(a.status)}</span>
          </li>`)}
      </div>
      <div class="diff-box">
        <h3><span>📈 Biggest Vote Movers</span><span class="muted">${voteChanges.length}</span></h3>
        ${renderList(voteChanges, "No vote changes.", (v) => {
          const cls = v.delta > 0 ? "delta-pos" : "delta-neg";
          const sign = v.delta > 0 ? "+" : "";
          return `
          <li class="diff-item">
            <span><strong>${escapeHtml(v.name || v.pkg)}</strong><br><span class="muted">${v.old_votes} → ${v.new_votes}</span></span>
            <span class="${cls}">${sign}${v.delta}</span>
          </li>`;
        })}
      </div>
      <div class="diff-box">
        <h3><span>🔄 Status Changes</span><span class="muted">${statusChanges.length}</span></h3>
        ${renderList(statusChanges, "No status changes.", (s) => `
          <li class="diff-item">
            <span><strong>${escapeHtml(s.name || s.pkg)}</strong><br><span class="pkg-code">${escapeHtml(s.pkg)}</span></span>
            <span class="muted">${escapeHtml(s.old_status)} → ${escapeHtml(s.new_status)}</span>
          </li>`)}
      </div>
    `;
  }

  function initHistoryUI() {
    const days = historyData?.days || {};
    const dates = Object.keys(days).sort().reverse();
    if (!dates.length) {
      els.changelogContent.innerHTML = '<p class="empty-state">No history entries yet.</p>';
      return;
    }

    const defaultDate =
      dates.find((d) => {
        const df = days[d]?.diff;
        return df && (df.added?.length || df.removed?.length || df.vote_changes?.length || df.status_changes?.length);
      }) || dates[0];

    els.dateSelector.innerHTML = dates
      .map((d) => `<option value="${d}" ${d === defaultDate ? "selected" : ""}>${d}</option>`)
      .join("");

    renderChart(days);
    renderChangelog(defaultDate);
  }

  function updateSortUI() {
    document.querySelectorAll(".apps-table th.sortable").forEach((h) => {
      const field = h.dataset.sort;
      if (field === sortField) {
        h.classList.add("active-sort");
        h.querySelector(".sort-indicator").textContent = sortDir === "desc" ? "▼" : "▲";
      } else {
        h.classList.remove("active-sort");
        h.querySelector(".sort-indicator").textContent = "";
      }
    });
  }

  // Event Listeners
  document.querySelectorAll(".nav-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      document.querySelectorAll(".nav-btn").forEach((b) => b.classList.remove("active"));
      btn.classList.add("active");
      const target = btn.dataset.view;
      document.querySelectorAll(".view").forEach((v) => v.classList.remove("active"));
      document.getElementById(`view-${target}`).classList.add("active");
      if (target === "history" && historyData) {
        renderChart(historyData.days);
      }
    });
  });

  els.filterTabs.addEventListener("click", (e) => {
    const pill = e.target.closest(".filter-pill");
    if (!pill) return;
    activeFilter = pill.dataset.filter;
    currentPage = 1;
    renderFilterTabs();
    renderTable();
  });

  els.searchInput.addEventListener("input", (e) => {
    searchQuery = e.target.value;
    currentPage = 1;
    renderTable();
  });

  document.querySelectorAll(".apps-table th.sortable").forEach((th) => {
    th.addEventListener("click", () => {
      const field = th.dataset.sort;
      if (sortField === field) {
        sortDir = sortDir === "desc" ? "asc" : "desc";
      } else {
        sortField = field;
        sortDir = (field === "votes" || field === "created") ? "desc" : "asc";
      }
      updateSortUI();
      currentPage = 1;
      renderTable();
    });
  });

  els.pagination.addEventListener("click", (e) => {
    if (e.target.id === "prev-page" && currentPage > 1) {
      currentPage--;
      renderTable();
    } else if (e.target.id === "next-page") {
      currentPage++;
      renderTable();
    }
  });

  els.tbody.addEventListener("click", async (e) => {
    const btn = e.target.closest(".copy-btn");
    if (!btn) return;
    const text = btn.dataset.copy;
    try {
      await navigator.clipboard.writeText(text);
      showToast(`Copied: ${text}`);
    } catch {
      showToast("Copy failed");
    }
  });

  els.dateSelector.addEventListener("change", (e) => {
    renderChangelog(e.target.value);
  });

  async function init() {
    try {
      const [appsRes, histRes] = await Promise.all([
        fetch("./apps.json"),
        fetch("./history.json").catch(() => null),
      ]);

      if (!appsRes.ok) throw new Error("Failed to load apps.json");
      const appsJson = await appsRes.json();
      allApps = appsJson.apps || [];

      els.lastUpdated.textContent = appsJson.updated_at
        ? `Last updated: ${formatDate(appsJson.updated_at)}`
        : "Loaded";

      renderStats(appsJson.summary);
      renderFilterTabs();
      updateSortUI();
      renderTable();

      if (histRes && histRes.ok) {
        historyData = await histRes.json();
        initHistoryUI();
      }
    } catch (err) {
      els.tbody.innerHTML = `<tr><td colspan="9" class="empty-state">Error loading dashboard data: ${escapeHtml(err.message)}</td></tr>`;
    }
  }

  init();
})();


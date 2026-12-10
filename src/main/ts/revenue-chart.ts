const chart = document.querySelector<HTMLElement>("[data-revenue-chart]");
if (chart) {
  const points = Array.from(chart.querySelectorAll<HTMLButtonElement>("button[data-period]"));
  const period = chart.querySelector<HTMLElement>("[data-revenue-period]");
  const amount = chart.querySelector<HTMLElement>("[data-revenue-value]");
  const invoiceLink = chart.querySelector<HTMLAnchorElement>("[data-revenue-count]");
  const canvas = chart.querySelector<HTMLElement>("[data-revenue-canvas]");
  const barsContainer = chart.querySelector<HTMLElement>(".revenue-chart-bars");
  const tooltip = chart.querySelector<HTMLElement>("[data-revenue-tooltip]");
  const tooltipDate = chart.querySelector<HTMLElement>("[data-tooltip-date]");
  const tooltipAmount = chart.querySelector<HTMLElement>("[data-tooltip-amount]");
  const tooltipCount = chart.querySelector<HTMLElement>("[data-tooltip-count]");
  const svgNs = "http://www.w3.org/2000/svg";

  const PLOT_HEIGHT = 200;
  const PAD_TOP = 18;
  const PAD_BOTTOM = 10;
  const USABLE_HEIGHT = PLOT_HEIGHT - PAD_TOP - PAD_BOTTOM;

  let activeIndex = Math.max(0, points.findIndex((p) => p.getAttribute("aria-pressed") === "true"));
  let hoveredIndex: number | null = null;
  let cachedCoords: Array<{ x: number; y: number }> = [];
  let trendSvg: SVGSVGElement | null = null;

  // Monotone cubic interpolation (Fritsch-Carlson) so the curve never overshoots below 0 or above peak.
  const buildMonotonePath = (coords: Array<{ x: number; y: number }>): string => {
    const n = coords.length;
    if (n === 0) return "";
    if (n === 1) return `M ${coords[0].x.toFixed(1)} ${coords[0].y.toFixed(1)}`;

    const dx: number[] = [];
    const dy: number[] = [];
    const m: number[] = [];
    for (let i = 0; i < n - 1; i++) {
      dx.push(coords[i + 1].x - coords[i].x);
      dy.push(coords[i + 1].y - coords[i].y);
      m.push(dx[i] === 0 ? 0 : dy[i] / dx[i]);
    }

    const tangents: number[] = new Array(n).fill(0);
    tangents[0] = m[0];
    tangents[n - 1] = m[n - 2];
    for (let i = 1; i < n - 1; i++) {
      if (m[i - 1] * m[i] <= 0) {
        tangents[i] = 0;
      } else {
        const w1 = 2 * dx[i] + dx[i - 1];
        const w2 = dx[i] + 2 * dx[i - 1];
        tangents[i] = (w1 + w2) / (w1 / m[i - 1] + w2 / m[i]);
      }
    }

    let d = `M ${coords[0].x.toFixed(1)} ${coords[0].y.toFixed(1)}`;
    for (let i = 0; i < n - 1; i++) {
      const step = dx[i] / 3;
      const cp1x = coords[i].x + step;
      const cp1y = coords[i].y + tangents[i] * step;
      const cp2x = coords[i + 1].x - step;
      const cp2y = coords[i + 1].y - tangents[i + 1] * step;
      d += ` C ${cp1x.toFixed(1)} ${cp1y.toFixed(1)}, ${cp2x.toFixed(1)} ${cp2y.toFixed(1)}, ${coords[i + 1].x.toFixed(1)} ${coords[i + 1].y.toFixed(1)}`;
    }
    return d;
  };

  const positionTooltip = (index: number): void => {
    if (!tooltip || !barsContainer || !cachedCoords[index]) return;
    const point = points[index];
    const coord = cachedCoords[index];
    if (tooltipDate) tooltipDate.textContent = point.dataset.period ?? "";
    if (tooltipAmount) tooltipAmount.textContent = point.dataset.amount ?? "";
    if (tooltipCount) tooltipCount.textContent = point.dataset.count ?? "";
    tooltip.hidden = false;

    const maxWidth = barsContainer.scrollWidth;
    const tipWidth = tooltip.offsetWidth || 136;
    const half = tipWidth / 2;
    const clampedX = Math.max(half + 6, Math.min(maxWidth - half - 6, coord.x));
    const placeBelow = coord.y < 64;

    tooltip.style.left = `${clampedX.toFixed(1)}px`;
    tooltip.style.top = placeBelow ? `${(coord.y + 18).toFixed(1)}px` : `${Math.max(4, coord.y - 14).toFixed(1)}px`;
    tooltip.dataset.place = placeBelow ? "below" : "above";
  };

  const renderAreaChart = (animate = false): void => {
    if (!canvas || !barsContainer || points.length === 0) return;
    const width = barsContainer.scrollWidth;
    if (width <= 0) return;

    cachedCoords = points.map((point) => {
      const pct = Math.max(0, Math.min(100, Number(point.dataset.height ?? "0")));
      const x = point.offsetLeft + point.offsetWidth / 2;
      const y = PAD_TOP + ((100 - pct) / 100) * USABLE_HEIGHT;
      return { x, y };
    });

    if (!trendSvg) {
      trendSvg = document.createElementNS(svgNs, "svg");
      trendSvg.setAttribute("class", "revenue-chart-svg");
      trendSvg.setAttribute("aria-hidden", "true");
      canvas.prepend(trendSvg);
    }

    trendSvg.setAttribute("viewBox", `0 0 ${width} ${PLOT_HEIGHT}`);
    trendSvg.style.width = `${width}px`;
    trendSvg.style.height = `${PLOT_HEIGHT}px`;

    const highlightIndex = hoveredIndex ?? activeIndex;
    const baseline = PLOT_HEIGHT - PAD_BOTTOM;

    let pathMarkup = "";
    if (cachedCoords.length >= 2) {
      const linePath = buildMonotonePath(cachedCoords);
      const first = cachedCoords[0];
      const last = cachedCoords[cachedCoords.length - 1];
      const areaPath = `${linePath} L ${last.x.toFixed(1)} ${baseline} L ${first.x.toFixed(1)} ${baseline} Z`;
      pathMarkup = `
        <path class="revenue-area-fill${animate ? " is-revealing" : ""}" d="${areaPath}" fill="url(#revenue-area-grad)" />
        <path class="revenue-spline-line${animate ? " is-drawing" : ""}" pathLength="1" d="${linePath}" />
      `;
    } else {
      const only = cachedCoords[0];
      pathMarkup = `<line class="revenue-spline-line" x1="${only.x.toFixed(1)}" y1="${baseline}" x2="${only.x.toFixed(1)}" y2="${only.y.toFixed(1)}" />`;
    }

    const activeCoord = cachedCoords[highlightIndex];
    const crosshair = activeCoord
      ? `<line class="revenue-crosshair" x1="${activeCoord.x.toFixed(1)}" y1="${PAD_TOP}" x2="${activeCoord.x.toFixed(1)}" y2="${baseline}" />`
      : "";

    const dots = cachedCoords
      .map((c, index) => {
        const isCurrent = index === highlightIndex;
        const halo = isCurrent
          ? `<circle class="revenue-node-halo" cx="${c.x.toFixed(1)}" cy="${c.y.toFixed(1)}" r="10" />`
          : "";
        return `${halo}<circle class="revenue-node${isCurrent ? " is-active" : ""}" cx="${c.x.toFixed(1)}" cy="${c.y.toFixed(1)}" r="${isCurrent ? 5.2 : 3.4}" />`;
      })
      .join("");

    trendSvg.innerHTML = `
      <defs>
        <linearGradient id="revenue-area-grad" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stop-color="#2563eb" stop-opacity="0.24" />
          <stop offset="55%" stop-color="#38bdf8" stop-opacity="0.08" />
          <stop offset="100%" stop-color="#38bdf8" stop-opacity="0" />
        </linearGradient>
      </defs>
      ${pathMarkup}
      ${crosshair}
      ${dots}
    `;

    positionTooltip(highlightIndex);
  };

  const selectPoint = (index: number, focus = false): void => {
    const point = points[index];
    if (!point) return;
    activeIndex = index;
    chart.querySelector('[aria-pressed="true"]')?.setAttribute("aria-pressed", "false");
    point.setAttribute("aria-pressed", "true");
    if (period) period.textContent = point.dataset.period ?? "";
    if (amount) {
      amount.textContent = point.dataset.amount ?? "";
      amount.classList.remove("is-updating");
      void amount.offsetWidth;
      amount.classList.add("is-updating");
    }
    if (invoiceLink && point.dataset.invoicesUrl) {
      invoiceLink.textContent = point.dataset.count ?? "";
      invoiceLink.href = point.dataset.invoicesUrl;
    }
    if (focus) point.focus();
    renderAreaChart(false);
  };

  points.forEach((point, index) => {
    point.addEventListener("click", () => selectPoint(index));
    point.addEventListener("mouseenter", () => {
      hoveredIndex = index;
      renderAreaChart(false);
    });
    point.addEventListener("focus", () => {
      hoveredIndex = index;
      renderAreaChart(false);
    });
    point.addEventListener("keydown", (event) => {
      if (event.key === "ArrowRight") {
        event.preventDefault();
        selectPoint(Math.min(points.length - 1, index + 1), true);
      } else if (event.key === "ArrowLeft") {
        event.preventDefault();
        selectPoint(Math.max(0, index - 1), true);
      } else if (event.key === "Home") {
        event.preventDefault();
        selectPoint(0, true);
      } else if (event.key === "End") {
        event.preventDefault();
        selectPoint(points.length - 1, true);
      }
    });
  });

  barsContainer?.addEventListener("mouseleave", () => {
    hoveredIndex = null;
    renderAreaChart(false);
  });
  barsContainer?.addEventListener("focusout", (event) => {
    if (!barsContainer.contains(event.relatedTarget as Node | null)) {
      hoveredIndex = null;
      renderAreaChart(false);
    }
  });

  const scrollBox = chart.querySelector<HTMLElement>(".revenue-chart-scroll");
  requestAnimationFrame(() => {
    renderAreaChart(true);
    if (scrollBox && scrollBox.scrollWidth > scrollBox.clientWidth) {
      scrollBox.scrollLeft = scrollBox.scrollWidth;
    }
  });
  if (typeof ResizeObserver !== "undefined" && barsContainer) {
    new ResizeObserver(() => renderAreaChart(false)).observe(barsContainer);
  }
}

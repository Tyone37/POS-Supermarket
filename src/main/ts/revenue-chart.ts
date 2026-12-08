const chart = document.querySelector<HTMLElement>("[data-revenue-chart]");
if (chart) {
  const points = Array.from(chart.querySelectorAll<HTMLButtonElement>("button[data-period]"));
  const period = chart.querySelector("[data-revenue-period]");
  const amount = chart.querySelector("[data-revenue-value]");
  const invoiceLink = chart.querySelector<HTMLAnchorElement>("[data-revenue-count]");

  points.forEach((point) => {
    point.addEventListener("click", () => {
      chart.querySelector('[aria-pressed="true"]')?.setAttribute("aria-pressed", "false");
      point.setAttribute("aria-pressed", "true");
      if (period) period.textContent = point.dataset.period ?? "";
      if (amount) amount.textContent = point.dataset.amount ?? "";
      if (invoiceLink && point.dataset.invoicesUrl) {
        invoiceLink.textContent = point.dataset.count ?? "";
        invoiceLink.href = point.dataset.invoicesUrl;
      }
    });
  });
}

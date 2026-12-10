(() => {
  if (typeof HTMLElement.prototype.showPopover !== "function") return;

  const zone = "Asia/Ho_Chi_Minh";
  const todayFormat = new Intl.DateTimeFormat("sv-SE", { timeZone: zone, year: "numeric", month: "2-digit", day: "2-digit" });
  const fullDate = new Intl.DateTimeFormat("vi-VN", { timeZone: "UTC", dateStyle: "full" });
  const monthName = new Intl.DateTimeFormat("vi-VN", { timeZone: "UTC", year: "numeric", month: "long" });
  const iso = (date: Date): string => date.toISOString().split("T")[0];
  const fromIso = (value: string): Date => new Date(value + "T00:00:00Z");
  const shiftDays = (date: Date, days: number): Date => {
    const next = new Date(date);
    next.setUTCDate(next.getUTCDate() + days);
    return next;
  };
  const monthStart = (date: Date, offset = 0): Date => {
    const next = new Date(date);
    next.setUTCMonth(next.getUTCMonth() + offset, 1);
    return next;
  };
  const makeButton = (label: string, className = ""): HTMLButtonElement => {
    const button = document.createElement("button");
    button.type = "button";
    button.className = className;
    button.textContent = label;
    return button;
  };

  document.querySelectorAll<HTMLInputElement>('.pos-app input[type="date"]').forEach((input, index) => {
    if (input.disabled || input.readOnly || !input.parentNode) return;
    const wrap = document.createElement("div");
    wrap.className = "date-field";
    input.before(wrap);
    wrap.append(input);

    const label = Array.from(input.labels ?? []).map(item => item.textContent?.trim()).join(" ") || "ngày";
    const key = "pos-calendar-" + (input.id || index);
    const trigger = makeButton("", "date-field-trigger");
    trigger.setAttribute("aria-label", "Mở lịch: " + label);
    trigger.setAttribute("aria-haspopup", "dialog");
    trigger.setAttribute("aria-expanded", "false");
    trigger.setAttribute("aria-controls", key);
    trigger.title = "Mở lịch";
    const icon = document.createElement("span");
    icon.className = "date-field-icon";
    icon.setAttribute("aria-hidden", "true");
    trigger.append(icon);

    const panel = document.createElement("div");
    panel.className = "date-calendar";
    panel.id = key;
    panel.setAttribute("popover", "auto");
    panel.setAttribute("role", "dialog");
    panel.setAttribute("aria-label", "Lịch: " + label);

    const header = document.createElement("div");
    header.className = "date-calendar-header";
    const prev = makeButton("‹", "date-calendar-arrow");
    prev.setAttribute("aria-label", "Tháng trước");
    const next = makeButton("›", "date-calendar-arrow");
    next.setAttribute("aria-label", "Tháng sau");
    const month = document.createElement("span");
    month.className = "date-calendar-month";
    month.setAttribute("aria-live", "polite");
    header.append(prev, month, next);

    const grid = document.createElement("div");
    grid.className = "date-calendar-grid";
    const footer = document.createElement("div");
    footer.className = "date-calendar-footer";
    const clear = makeButton("Xóa ngày", "date-calendar-option");
    const today = makeButton("Hôm nay", "date-calendar-option");
    footer.append(clear, today);
    panel.append(header, grid, footer);
    wrap.append(trigger, panel);

    let viewedMonth = monthStart(new Date());
    const todayValue = (): string => todayFormat.format(new Date());
    const minimum = (): string => input.min || "0001-01-01";
    const maximum = (): string => input.max || "9999-12-31";
    const clamp = (value: string): string => {
      const date = fromIso(value);
      if (date < fromIso(minimum())) return minimum();
      if (date > fromIso(maximum())) return maximum();
      return value;
    };
    const allowed = (value: string): boolean => value === clamp(value);
    const open = (): boolean => panel.matches(":popover-open");

    function position(): void {
      if (!open()) return;
      const rect = wrap.getBoundingClientRect();
      const gutter = 8;
      const width = Math.min(320, window.innerWidth - gutter * 2);
      const below = window.innerHeight - rect.bottom - gutter * 2;
      const above = rect.top - gutter * 2;
      const upward = below < 356 && above > below;
      panel.style.width = width + "px";
      panel.style.maxHeight = Math.max(120, upward ? above : below) + "px";
      panel.style.left = Math.max(gutter, Math.min(rect.left, window.innerWidth - width - gutter)) + "px";
      panel.style.top = Math.max(gutter, upward ? rect.top - panel.offsetHeight - gutter : rect.bottom + gutter) + "px";
      panel.dataset.direction = upward ? "up" : "down";
    }

    function select(value: string): void {
      if (value && !allowed(value)) return;
      if (input.value !== value) {
        input.value = value;
        input.dispatchEvent(new Event("input", { bubbles: true }));
        input.dispatchEvent(new Event("change", { bubbles: true }));
      }
      panel.hidePopover();
      trigger.focus({ preventScroll: true });
    }

    function render(focusValue?: string): void {
      const viewed = iso(viewedMonth).slice(0, 7);
      const now = todayValue();
      month.textContent = monthName.format(viewedMonth);
      prev.disabled = viewed <= minimum().slice(0, 7);
      next.disabled = viewed >= maximum().slice(0, 7);
      clear.disabled = !input.value;
      today.disabled = !allowed(now);

      const first = shiftDays(viewedMonth, -((viewedMonth.getUTCDay() + 6) % 7));
      grid.replaceChildren();
      ["T2", "T3", "T4", "T5", "T6", "T7", "CN"].forEach(text => {
        const day = document.createElement("span");
        day.className = "date-calendar-weekday";
        day.textContent = text;
        day.setAttribute("aria-hidden", "true");
        grid.append(day);
      });
      let focusButton: HTMLButtonElement | undefined;
      for (let offset = 0; offset < 42; offset++) {
        const date = shiftDays(first, offset);
        const value = iso(date);
        const button = makeButton(String(date.getUTCDate()), "date-calendar-day");
        button.dataset.date = value;
        button.dataset.adjacent = String(!value.startsWith(viewed));
        button.disabled = !allowed(value);
        button.tabIndex = -1;
        button.setAttribute("aria-label", fullDate.format(date));
        button.setAttribute("aria-pressed", String(value === input.value));
        if (value === now) button.setAttribute("aria-current", "date");
        if (!button.disabled && (value === focusValue || (!focusButton && value.startsWith(viewed)))) {
          focusButton = button;
        }
        grid.append(button);
      }
      if (focusButton) focusButton.tabIndex = 0;
      if (focusValue) focusButton?.focus({ preventScroll: true });
    }

    trigger.addEventListener("click", () => {
      if (open()) {
        panel.hidePopover();
        return;
      }
      const current = clamp(input.value || todayValue());
      viewedMonth = monthStart(fromIso(current));
      render();
      panel.showPopover();
      position();
      const day = grid.querySelector<HTMLButtonElement>(`[data-date="${current}"]`);
      if (day) {
        grid.querySelector<HTMLButtonElement>("button[tabindex='0']")?.setAttribute("tabindex", "-1");
        day.tabIndex = 0;
        day.focus({ preventScroll: true });
      }
    });
    panel.addEventListener("toggle", () => trigger.setAttribute("aria-expanded", String(open())));
    panel.addEventListener("keydown", event => {
      if (event.key !== "Escape") return;
      event.preventDefault();
      event.stopPropagation();
      panel.hidePopover();
      trigger.focus({ preventScroll: true });
    });
    grid.addEventListener("click", event => {
      if (!(event.target instanceof HTMLButtonElement) || !event.target.dataset.date) return;
      select(event.target.dataset.date);
    });
    grid.addEventListener("keydown", event => {
      if (!(event.target instanceof HTMLButtonElement) || !event.target.dataset.date) return;
      const offsets: Record<string, number> = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7 };
      const offset = offsets[event.key];
      const months = (event.key === "PageUp" ? -1 : event.key === "PageDown" ? 1 : 0) * (event.shiftKey ? 12 : 1);
      if (offset === undefined && !months) return;
      event.preventDefault();
      const current = fromIso(event.target.dataset.date);
      const target = offset !== undefined ? shiftDays(current, offset) : monthStart(current, months);
      if (months) {
        const lastDay = shiftDays(monthStart(target, 1), -1).getUTCDate();
        target.setUTCDate(Math.min(current.getUTCDate(), lastDay));
      }
      const value = clamp(iso(target));
      viewedMonth = monthStart(fromIso(value));
      render(value);
    });

    prev.addEventListener("click", () => { viewedMonth = monthStart(viewedMonth, -1); render(); });
    next.addEventListener("click", () => { viewedMonth = monthStart(viewedMonth, 1); render(); });
    clear.addEventListener("click", () => select(""));
    today.addEventListener("click", () => select(todayValue()));
    window.addEventListener("resize", position);
    window.addEventListener("scroll", position, true);
  });
})();

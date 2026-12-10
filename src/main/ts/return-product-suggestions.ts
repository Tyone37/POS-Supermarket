type ReplacementSuggestion = { code: string; name: string; imageUrl: string | null };

(() => {
  const rows = document.querySelector<HTMLElement>("[data-return-replacements]");
  const url = rows?.dataset.suggestionsUrl;
  const placeholder = rows?.dataset.placeholderImage;
  if (!rows || !url || !placeholder) return;

  const list = document.createElement("ul");
  list.id = "return-product-options";
  list.className = "return-product-options";
  list.setAttribute("role", "listbox");
  list.setAttribute("aria-label", "Gợi ý hàng đổi");
  list.hidden = true;
  let field: HTMLInputElement | undefined;
  let request: AbortController | undefined;
  let timer: ReturnType<typeof setTimeout> | undefined;
  let suggestions: ReplacementSuggestion[] = [];
  let active = -1;

  function close() {
    clearTimeout(timer);
    request?.abort();
    list.hidden = true;
    list.replaceChildren();
    suggestions = [];
    active = -1;
    field?.setAttribute("aria-expanded", "false");
    field?.removeAttribute("aria-activedescendant");
  }

  function select(index: number) {
    const product = suggestions[index];
    if (!product || !field) return;
    field.value = product.code;
    const picker = field.closest(".return-product-picker");
    const selected = document.createElement("small");
    selected.className = "return-product-selection muted";
    selected.textContent = product.name;
    picker?.append(selected);
    close();
  }

  function render(products: ReplacementSuggestion[]) {
    suggestions = products;
    products.forEach((product, index) => {
      const option = document.createElement("li");
      option.id = `return-product-option-${index}`;
      option.dataset.index = String(index);
      option.setAttribute("role", "option");
      option.setAttribute("aria-selected", "false");
      const image = document.createElement("img");
      image.alt = "";
      image.referrerPolicy = "no-referrer";
      image.src = product.imageUrl?.startsWith("https://") ? product.imageUrl : placeholder!;
      image.addEventListener("error", () => { image.src = placeholder!; }, {once:true});
      const text = document.createElement("span");
      const code = document.createElement("small");
      code.textContent = product.code;
      text.append(product.name, code);
      option.append(image, text);
      list.append(option);
    });
    list.hidden = !products.length;
    field?.setAttribute("aria-expanded", String(!!products.length));
  }

  function search(input: HTMLInputElement) {
    close();
    input.closest(".return-product-picker")?.querySelector(".return-product-selection")?.remove();
    const query = input.value.trim();
    if (!query) return;
    timer = setTimeout(async () => {
      const lookup = new URL(url!, location.origin);
      lookup.searchParams.set("q", query);
      const pending = new AbortController();
      request = pending;
      try {
        const response = await fetch(lookup, {signal:pending.signal, headers:{Accept:"application/json"}});
        if (!response.ok) return;
        const products: ReplacementSuggestion[] = await response.json();
        if (!pending.signal.aborted && field === input && input.value.trim() === query) render(products);
      } catch {
        // Direct entry by product code or barcode remains available.
      }
    }, 180);
  }

  rows.addEventListener("focusin", event => {
    const input = event.target;
    if (!(input instanceof HTMLInputElement) || !input.hasAttribute("data-return-product")) return;
    close();
    field = input;
    input.setAttribute("role", "combobox");
    input.setAttribute("aria-autocomplete", "list");
    input.setAttribute("aria-expanded", "false");
    input.setAttribute("aria-controls", list.id);
    input.closest(".return-product-picker")?.append(list);
  });
  rows.addEventListener("focusout", event => { if (event.target === field) close(); });
  rows.addEventListener("input", event => {
    if (field && event.target === field && !(event as InputEvent).isComposing) search(field);
  });
  rows.addEventListener("compositionend", event => {
    if (field && event.target === field) search(field);
  });
  rows.addEventListener("keydown", event => {
    if (event.target !== field || list.hidden || event.isComposing) return;
    if (event.key === "Escape") {
      event.preventDefault();
      close();
    } else if (event.key === "Enter") {
      event.preventDefault();
      select(Math.max(active, 0));
    } else if (event.key === "ArrowDown" || event.key === "ArrowUp") {
      event.preventDefault();
      list.children[active]?.setAttribute("aria-selected", "false");
      active = event.key === "ArrowDown" ? Math.min(active + 1, suggestions.length - 1)
        : active < 0 ? suggestions.length - 1 : Math.max(active - 1, 0);
      const option = list.children[active];
      option.setAttribute("aria-selected", "true");
      field?.setAttribute("aria-activedescendant", option.id);
      option.scrollIntoView({block:"nearest"});
    }
  });
  list.addEventListener("mousedown", event => event.preventDefault());
  list.addEventListener("click", event => {
    const option = (event.target as Element).closest<HTMLElement>("[data-index]");
    if (option) select(Number(option.dataset.index));
  });
})();

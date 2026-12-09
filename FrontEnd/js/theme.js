(() => {
  const storageKey = 'bluemoon.theme';
  const system = window.matchMedia('(prefers-color-scheme: dark)');
  const toggleSelector = '[data-theme-toggle]';
  const icons = {
    light: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M19 5l-1.5 1.5m-11 11L5 19"/>',
    dark: '<path d="M20.9 13.3A9 9 0 0 1 10.7 3.1a9 9 0 1 0 10.2 10.2Z"/>'
  };

  function readPreference() {
    try {
      const saved = localStorage.getItem(storageKey);
      return saved === 'light' || saved === 'dark' ? saved : null;
    } catch {
      return null;
    }
  }

  let preference = readPreference();

  function refreshButtons() {
    const theme = document.documentElement.dataset.theme;
    const dark = theme === 'dark';
    for (const button of document.querySelectorAll(toggleSelector)) {
      if (button.getAttribute('aria-pressed') === String(dark)) continue;
      button.setAttribute('aria-label', 'Chế độ tối');
      button.setAttribute('aria-pressed', String(dark));
      button.title = dark ? 'Chuyển sang chế độ sáng' : 'Chuyển sang chế độ tối';
      button.innerHTML = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${icons[theme]}</svg><span class="theme-toggle-label" aria-hidden="true">${dark ? 'Tối' : 'Sáng'}</span>`;
    }
  }

  function applyTheme() {
    document.documentElement.dataset.theme = preference || (system.matches ? 'dark' : 'light');
    refreshButtons();
  }

  applyTheme();
  system.addEventListener('change', applyTheme);
  window.addEventListener('storage', (event) => {
    if (event.key === storageKey || event.key === null) {
      preference = readPreference();
      applyTheme();
    }
  });
  document.addEventListener('click', (event) => {
    if (!event.target.closest?.(toggleSelector)) return;
    preference = document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark';
    try {
      localStorage.setItem(storageKey, preference);
    } catch { /* Chế độ vẫn đổi trong trang hiện tại. */ }
    applyTheme();
  });
  document.addEventListener('DOMContentLoaded', () => {
    refreshButtons();
    new MutationObserver(refreshButtons).observe(document.body, { childList: true });
  }, { once: true });
})();

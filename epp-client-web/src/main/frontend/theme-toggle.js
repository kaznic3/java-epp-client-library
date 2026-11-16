const preferenceKey = 'epp-client-theme';
const root = document.documentElement;
const readPreference = () => {
  try { return localStorage.getItem(preferenceKey) === 'dark' ? 'dark' : 'light'; }
  catch { return 'light'; }
};
const applyTheme = theme => {
  root.dataset.theme = theme;
  root.style.colorScheme = theme;
  root.style.setProperty('--aura-color-scheme', theme);
  document.dispatchEvent(new CustomEvent('epp-theme-changed', {detail: theme}));
};
applyTheme(readPreference());
window.addEventListener('storage', event => {
  if (event.key === preferenceKey) applyTheme(readPreference());
});

class EppThemeToggle extends HTMLElement {
  constructor() {
    super();
    const shadow = this.attachShadow({mode: 'open'});
    shadow.innerHTML = `
      <style>
        :host { display: inline-flex; flex: none; }
        button { width: 4.4rem; height: 2.3rem; border: 1px solid var(--epp-border);
          border-radius: 2rem; cursor: pointer; background: var(--epp-toggle-bg);
          position: relative; padding: 3px; color: var(--epp-muted); }
        button:focus-visible { outline: 3px solid var(--aura-accent-text-color); outline-offset: 3px; }
        .thumb { display: grid; place-items: center; width: 1.8rem; height: 1.8rem;
          border-radius: 50%; background: var(--epp-surface); color: var(--aura-accent-text-color);
          box-shadow: 0 1px 4px #0002; transform: translateX(0); transition: transform .18s ease; }
        button[aria-checked="true"] .thumb { transform: translateX(1.95rem); }
        svg { width: 1.1rem; height: 1.1rem; fill: none; stroke: currentColor; stroke-width: 1.7; }
        @media (prefers-reduced-motion: reduce) { .thumb { transition: none; } }
      </style>
      <button type="button" role="switch" aria-label="Тёмная тема"><span class="thumb"></span></button>`;
    this._button = shadow.querySelector('button');
    this._thumb = shadow.querySelector('.thumb');
    this._refresh = () => {
      const dark = root.dataset.theme === 'dark';
      this._button.setAttribute('aria-checked', String(dark));
      this._button.title = dark ? 'Переключить на светлую тему' : 'Переключить на тёмную тему';
      this._thumb.innerHTML = dark
        ? '<svg aria-hidden="true" viewBox="0 0 24 24"><path d="M20.5 13.1A8.7 8.7 0 0 1 10.9 3.5a8.7 8.7 0 1 0 9.6 9.6Z"/></svg>'
        : '<svg aria-hidden="true" viewBox="0 0 24 24"><circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5"/></svg>';
    };
    this._button.addEventListener('click', () => {
      const next = root.dataset.theme === 'dark' ? 'light' : 'dark';
      try { localStorage.setItem(preferenceKey, next); } catch { /* Still works for this page. */ }
      applyTheme(next);
    });
  }
  connectedCallback() {
    document.addEventListener('epp-theme-changed', this._refresh);
    this._refresh();
  }
  disconnectedCallback() { document.removeEventListener('epp-theme-changed', this._refresh); }
}
customElements.define('epp-theme-toggle', EppThemeToggle);
const preferenceKey = 'epp-client-theme';
const root = document.documentElement;
// Dark is the default of the design system; a saved choice still wins.
const readPreference = () => {
  try { return localStorage.getItem(preferenceKey) === 'light' ? 'light' : 'dark'; }
  catch { return 'dark'; }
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

const icons = {
  light: '<svg aria-hidden="true" viewBox="0 0 24 24"><circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5"/></svg>',
  dark: '<svg aria-hidden="true" viewBox="0 0 24 24"><path d="M20.5 13.1A8.7 8.7 0 0 1 10.9 3.5a8.7 8.7 0 1 0 9.6 9.6Z"/></svg>'
};

/** Segmented Light | Dark switch: square 4 px corners, monochrome 13 px icons. */
class EppThemeToggle extends HTMLElement {
  constructor() {
    super();
    const shadow = this.attachShadow({mode: 'open'});
    shadow.innerHTML = `
      <style>
        :host { display: inline-flex; flex: none; }
        .segmented { display: inline-flex; gap: 2px; height: 26px; padding: 2px; box-sizing: border-box;
          border: 1px solid var(--epp-hairline-strong); border-radius: 4px; background: var(--epp-canvas); }
        button { all: unset; display: inline-flex; align-items: center; gap: 4px; padding: 0 8px;
          border-radius: 3px; cursor: pointer; color: var(--epp-muted);
          font: 600 var(--epp-fs-ui, 13px)/1 var(--aura-font-family, system-ui, sans-serif); }
        button:hover { color: var(--epp-text); }
        button[aria-checked="true"] { background: var(--epp-selection); color: var(--epp-text); }
        button:focus-visible { outline: 1px solid var(--epp-accent); outline-offset: 1px; }
        svg { width: 14px; height: 14px; fill: none; stroke: currentColor; stroke-width: 1.5; }
      </style>
      <div class="segmented" role="radiogroup" aria-label="Тема оформления">
        <button type="button" role="radio" data-theme="light">${icons.light}<span>Светлая</span></button>
        <button type="button" role="radio" data-theme="dark">${icons.dark}<span>Тёмная</span></button>
      </div>`;
    this._buttons = [...shadow.querySelectorAll('button')];
    this._refresh = () => {
      for (const button of this._buttons) {
        const checked = button.dataset.theme === root.dataset.theme;
        button.setAttribute('aria-checked', String(checked));
        button.tabIndex = checked ? 0 : -1;
      }
    };
    for (const button of this._buttons) {
      button.addEventListener('click', () => this._choose(button.dataset.theme));
      button.addEventListener('keydown', event => {
        if (!['ArrowLeft', 'ArrowRight'].includes(event.key)) return;
        event.preventDefault();
        const next = root.dataset.theme === 'dark' ? 'light' : 'dark';
        this._choose(next);
        this._buttons.find(item => item.dataset.theme === next).focus();
      });
    }
  }
  _choose(theme) {
    try { localStorage.setItem(preferenceKey, theme); } catch { /* The theme remains active for the current page when persistence fails. */ }
    applyTheme(theme);
  }
  connectedCallback() {
    document.addEventListener('epp-theme-changed', this._refresh);
    this._refresh();
  }
  disconnectedCallback() { document.removeEventListener('epp-theme-changed', this._refresh); }
}
customElements.define('epp-theme-toggle', EppThemeToggle);

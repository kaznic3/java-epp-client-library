import {basicSetup} from 'codemirror';
import {xml} from '@codemirror/lang-xml';
import {indentWithTab} from '@codemirror/commands';
import {HighlightStyle, indentUnit, syntaxHighlighting} from '@codemirror/language';
import {Compartment, EditorState} from '@codemirror/state';
import {EditorView, keymap, placeholder} from '@codemirror/view';
import {tags} from '@lezer/highlight';

const colors = HighlightStyle.define([
  {tag: [tags.tagName, tags.angleBracket], color: 'light-dark(#005a9c, #80c7ff)'},
  {tag: tags.attributeName, color: 'light-dark(#795000, #e9c46a)'},
  {tag: tags.attributeValue, color: 'light-dark(#176338, #a8d5a2)'},
  {tag: [tags.comment, tags.processingInstruction], color: 'light-dark(#626873, #a5adb8)'},
  {tag: [tags.character, tags.escape], color: 'light-dark(#7943a3, #d8b4fe)'},
  {tag: tags.invalid, color: 'light-dark(#b42318, #ff9999)', textDecoration: 'underline'}
]);

const editorTheme = EditorView.theme({
  '&': {height: '100%', fontSize: '13px'},
  '.cm-scroller': {overflow: 'auto', fontFamily: 'Consolas, "Cascadia Code", monospace', lineHeight: '1.6',
    scrollbarWidth: 'thin', scrollbarColor: 'light-dark(#c8cdd3, #454b55) transparent'},
  '.cm-content': {padding: '8px 0', caretColor: 'light-dark(#18212c, #e3e7ed)'},
  '.cm-gutters': {backgroundColor: 'transparent', color: 'light-dark(#626873, #a5adb8)', borderRightColor: 'light-dark(#dce0e5, #454b55)'},
  '.cm-activeLine, .cm-activeLineGutter': {backgroundColor: 'light-dark(#edf3fa, #2b3543)'},
  '.cm-selectionBackground, &.cm-focused .cm-selectionBackground': {backgroundColor: 'light-dark(#c6ddfa, #344e71)'},
  '.cm-foldPlaceholder': {backgroundColor: 'transparent', color: 'inherit', borderColor: 'light-dark(#c8cdd3, #454b55)'},
  '&.cm-focused': {outline: '2px solid light-dark(#2563eb, #80c7ff)', outlineOffset: '-2px'}
});

class EppXmlEditor extends HTMLElement {
  constructor() {
    super();
    this._value = '';
    this._label = '';
    this._accessibleName = '';
    this._readOnly = false;
    this._disabled = false;
    this.maxLength ??= 0;
    this._configuration = new Compartment();
    this.attachShadow({mode: 'open'});
    const style = document.createElement('style');
    style.textContent = `
      :host { display: flex; flex-direction: column; min-width: 0; min-height: 0; }
      .label { font: inherit; font-size: .875rem; margin-bottom: .4rem; }
      .label:empty { display: none; }
      .editor { flex: 1; min-height: 0; overflow: hidden; border: 1px solid light-dark(#c8cdd3, #454b55);
        border-radius: .5rem; background: light-dark(#ffffff, #20242b); color: light-dark(#18212c, #e3e7ed); }
    `;
    this._labelElement = document.createElement('span');
    this._labelElement.className = 'label';
    this._labelElement.setAttribute('part', 'label');
    this._container = document.createElement('div');
    this._container.className = 'editor';
    this._container.setAttribute('part', 'editor');
    this.shadowRoot.append(style, this._labelElement, this._container);
  }

  connectedCallback() {
    // Flow may assign properties before the custom element has been registered.
    for (const name of ['value', 'label', 'accessibleName', 'readOnly', 'readonly', 'disabled']) {
      if (Object.prototype.hasOwnProperty.call(this, name)) {
        const value = this[name];
        delete this[name];
        this[name] = value;
      }
    }
    if (this._view) return;
    this._view = new EditorView({
      parent: this._container,
      root: this.shadowRoot,
      state: EditorState.create({
        doc: this._value,
        extensions: this._extensions = this._createExtensions()
      })
    });
  }

  _createExtensions() {
    return [
      basicSetup,
      xml(),
      indentUnit.of('    '),
      EditorState.tabSize.of(4),
      syntaxHighlighting(colors),
      placeholder('XML запроса или свой <epp>…</epp>'),
      this._configuration.of(this._settings()),
      keymap.of([
        {...indentWithTab, run: view => !this._readOnly && !this._disabled && indentWithTab.run(view)},
        {key: 'Ctrl-Shift-f', mac: 'Mod-Shift-f', run: () => {
          if (this._readOnly || this._disabled) return false;
          this.dispatchEvent(new CustomEvent('format-xml', {bubbles: true, composed: true}));
          return true;
        }}
      ]),
      EditorState.transactionFilter.of(transaction => {
        if (!this._applyingValue && transaction.docChanged && this.maxLength > 0
            && transaction.newDoc.length > this.maxLength
            && transaction.newDoc.length > transaction.startState.doc.length) return [];
        return transaction;
      }),
      EditorView.updateListener.of(update => {
        if (!update.docChanged) return;
        this._value = update.state.doc.toString();
        if (!this._applyingValue) {
          this.dispatchEvent(new CustomEvent('value-changed', {
            detail: {value: this._value}, bubbles: true, composed: true
          }));
        }
      }),
      editorTheme
    ];
  }

  disconnectedCallback() {
    if (this._view) {
      this._view.destroy();
      this._view = null;
    }
  }

  _settings() {
    return [
      EditorState.readOnly.of(this._readOnly || this._disabled),
      EditorView.editable.of(!this._readOnly && !this._disabled),
      EditorView.contentAttributes.of({
        'aria-label': this._accessibleName || this._label || 'XML',
        'aria-readonly': String(this._readOnly),
        'aria-disabled': String(this._disabled),
        spellcheck: 'false',
        tabindex: this._disabled ? '-1' : '0'
      })
    ];
  }

  _reconfigure() {
    this._view?.dispatch({effects: this._configuration.reconfigure(this._settings())});
  }

  get value() { return this._value; }
  set value(value) {
    const next = value == null ? '' : String(value);
    if (next === this._value) return;
    this._value = next;
    if (this._view) {
      this._applyingValue = true;
      try {
        // A new server document (including logout's empty value) must forget previous undo data.
        this._view.setState(EditorState.create({doc: next, extensions: this._extensions}));
        this._reconfigure();
      } finally {
        this._applyingValue = false;
      }
    }
  }

  get label() { return this._label; }
  set label(value) {
    this._label = value || '';
    this._labelElement.textContent = this._label;
    this._reconfigure();
  }

  get accessibleName() { return this._accessibleName; }
  set accessibleName(value) {
    this._accessibleName = value || '';
    this._reconfigure();
  }

  get readOnly() { return this._readOnly; }
  set readOnly(value) {
    this._readOnly = Boolean(value);
    this._reconfigure();
  }

  // HasValueAndElement uses the lowercase property name in Vaadin Flow.
  get readonly() { return this.readOnly; }
  set readonly(value) { this.readOnly = value; }

  get disabled() { return this._disabled; }
  set disabled(value) {
    this._disabled = Boolean(value);
    this._reconfigure();
  }

  focus() { this._view?.focus(); }
}

customElements.define('epp-xml-editor', EppXmlEditor);

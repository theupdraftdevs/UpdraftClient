(function () {
  'use strict';

  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;

  if (!state) return;

  var runtime = state.runtime;

  var STYLE_ID = 'updraft-mod-menu-style';
  var OVERLAY_ID = 'updraft-mod-menu-overlay';

  function createStyle() {
    var style = root.document.createElement('style');
    style.id = STYLE_ID;
    style.textContent =
      '#updraft-mod-menu-overlay{position:fixed;inset:0;z-index:2147483000;display:flex;align-items:center;justify-content:center;padding:20px;box-sizing:border-box;background:rgba(4,8,12,.74);backdrop-filter:blur(6px);-webkit-backdrop-filter:blur(6px);font-family:"Segoe UI",system-ui,Arial,sans-serif;color:#e7eef4}' +
      '#updraft-mod-menu{width:min(980px,96vw);height:min(640px,90vh);display:flex;flex-direction:column;background:#0d1319;border:1px solid #22303c;border-radius:16px;box-shadow:0 24px 90px rgba(0,0,0,.65),0 0 0 1px rgba(53,239,203,.06) inset;overflow:hidden}' +
      '#updraft-mod-menu *{box-sizing:border-box}' +
      '#updraft-mod-menu .upd-header{display:flex;align-items:center;gap:16px;padding:16px 18px;background:linear-gradient(180deg,#121b23,#0e151b);border-bottom:1px solid #1e2a34}' +
      '#updraft-mod-menu .upd-brand{display:flex;align-items:center;gap:11px;min-width:0}' +
      '#updraft-mod-menu .upd-logo{width:34px;height:34px;border-radius:10px;background:linear-gradient(145deg,#35efcb,#159c86);display:flex;align-items:center;justify-content:center;font-weight:800;color:#04211c;font-size:17px;box-shadow:0 6px 18px rgba(53,239,203,.35);flex:0 0 auto}' +
      '#updraft-mod-menu .upd-title{font-size:18px;font-weight:700;letter-spacing:.2px;line-height:1.1}' +
      '#updraft-mod-menu .upd-subtitle{font-size:11.5px;color:#7f93a3;margin-top:2px;letter-spacing:.5px;text-transform:uppercase}' +
      '#updraft-mod-menu .upd-search{margin-left:auto;position:relative;display:flex;align-items:center;flex:0 1 300px;min-width:0}' +
      '#updraft-mod-menu .upd-search svg{position:absolute;left:11px;width:15px;height:15px;color:#6f8494;pointer-events:none}' +
      '#updraft-mod-menu .upd-search input{width:100%;padding:9px 12px 9px 34px;border-radius:9px;border:1px solid #24323d;background:#0a1015;color:#e7eef4;outline:none;font-size:13px;font-family:inherit}' +
      '#updraft-mod-menu .upd-search input::placeholder{color:#5d7180}' +
      '#updraft-mod-menu .upd-search input:focus{border-color:#35efcb;box-shadow:0 0 0 3px rgba(53,239,203,.12)}' +
      '#updraft-mod-menu .upd-icon-btn{width:34px;height:34px;border-radius:9px;border:1px solid #24323d;background:#111a21;color:#9fb0bc;cursor:pointer;font-size:18px;line-height:1;display:flex;align-items:center;justify-content:center;flex:0 0 auto}' +
      '#updraft-mod-menu .upd-icon-btn:hover{background:#182630;color:#fff;border-color:#35505f}' +
      '#updraft-mod-menu .upd-body{display:flex;flex:1;min-height:0}' +
      '#updraft-mod-menu .upd-sidebar{width:330px;min-width:260px;display:flex;flex-direction:column;border-right:1px solid #1e2a34;background:#0b1116}' +
      '#updraft-mod-menu .upd-list-head{display:flex;align-items:center;justify-content:space-between;padding:13px 16px 9px;font-size:11.5px;letter-spacing:.8px;text-transform:uppercase;color:#7f93a3}' +
      '#updraft-mod-menu .upd-count{background:#16212a;color:#9fb0bc;border-radius:20px;padding:1px 8px;font-size:11px}' +
      '#updraft-mod-menu .upd-list{flex:1;overflow:auto;padding:0 10px 12px;display:flex;flex-direction:column;gap:6px}' +
      '#updraft-mod-menu .upd-item{display:flex;align-items:center;gap:11px;width:100%;text-align:left;padding:10px;border-radius:10px;border:1px solid transparent;background:transparent;color:inherit;cursor:pointer;font:inherit}' +
      '#updraft-mod-menu .upd-item:hover{background:#121c24;border-color:#1f2d38}' +
      '#updraft-mod-menu .upd-item.active{background:#12211f;border-color:rgba(53,239,203,.45);box-shadow:0 0 0 1px rgba(53,239,203,.12) inset}' +
      '#updraft-mod-menu .upd-avatar{width:38px;height:38px;border-radius:10px;display:flex;align-items:center;justify-content:center;font-weight:800;font-size:15px;color:#052019;flex:0 0 auto;letter-spacing:.5px}' +
      '#updraft-mod-menu .upd-item-text{min-width:0;flex:1}' +
      '#updraft-mod-menu .upd-item-name{font-size:13.5px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}' +
      '#updraft-mod-menu .upd-item-meta{font-size:11.5px;color:#8296a5;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;margin-top:2px}' +
      '#updraft-mod-menu .upd-status-dot{width:7px;height:7px;border-radius:50%;background:#43525e;flex:0 0 auto}' +
      '#updraft-mod-menu .upd-status-dot.ok{background:#35efcb;box-shadow:0 0 8px rgba(53,239,203,.8)}' +
      '#updraft-mod-menu .upd-status-dot.warn{background:#e6b45a}' +
      '#updraft-mod-menu .upd-status-dot.err{background:#ff6b78}' +
      '#updraft-mod-menu .upd-empty{padding:28px 16px;text-align:center;color:#7f93a3;font-size:12.5px;line-height:1.55}' +
      '#updraft-mod-menu .upd-detail{flex:1;min-width:0;overflow:auto;padding:24px 26px;display:flex;flex-direction:column;gap:16px;background:radial-gradient(120% 90% at 100% 0,#122028 0,#0d1319 55%)}' +
      '#updraft-mod-menu .upd-detail-empty{margin:auto;max-width:320px;text-align:center;color:#7f93a3;line-height:1.6;font-size:13px}' +
      '#updraft-mod-menu .upd-detail-head{display:flex;gap:16px;align-items:flex-start}' +
      '#updraft-mod-menu .upd-avatar-lg{width:72px;height:72px;border-radius:18px;display:flex;align-items:center;justify-content:center;font-weight:800;font-size:28px;color:#052019;flex:0 0 auto;box-shadow:0 10px 26px rgba(0,0,0,.35);letter-spacing:1px}' +
      '#updraft-mod-menu .upd-detail-title{min-width:0}' +
      '#updraft-mod-menu .upd-detail-name{font-size:23px;font-weight:700;line-height:1.15;letter-spacing:.1px;overflow-wrap:anywhere}' +
      '#updraft-mod-menu .upd-detail-by{font-size:12.5px;color:#8ba0ae;margin-top:5px}' +
      '#updraft-mod-menu .upd-chips{display:flex;flex-wrap:wrap;gap:6px;margin-top:9px}' +
      '#updraft-mod-menu .upd-chip{font-size:11px;padding:3px 9px;border-radius:20px;border:1px solid #25343f;background:#111a21;color:#9fb0bc}' +
      '#updraft-mod-menu .upd-chip.accent{border-color:rgba(53,239,203,.4);color:#7ff0da;background:rgba(53,239,203,.08)}' +
      '#updraft-mod-menu .upd-desc{font-size:13.5px;line-height:1.6;color:#b9c8d2;overflow-wrap:anywhere;white-space:pre-wrap}' +
      '#updraft-mod-menu .upd-muted{color:#7f93a3;font-size:12.5px}' +
      '#updraft-mod-menu .upd-note{padding:12px 14px;border-radius:10px;border:1px solid #25343f;background:#101920;color:#a9bac6;font-size:12.5px;line-height:1.55;overflow-wrap:anywhere}' +
      '#updraft-mod-menu .upd-note.warn{border-color:rgba(230,180,90,.4);color:#e6c98f;background:rgba(230,180,90,.07)}' +
      '#updraft-mod-menu .upd-note.err{border-color:rgba(255,107,120,.4);color:#ffb3ba;background:rgba(255,107,120,.07)}' +
      '#updraft-mod-menu .upd-note.ok{border-color:rgba(53,239,203,.35);color:#9df1df;background:rgba(53,239,203,.06)}' +
      '#updraft-mod-menu .upd-mono{font-family:Consolas,"SF Mono",Menlo,monospace;font-size:11.5px;line-height:1.6;color:#9fb0bc;white-space:pre-wrap;overflow-wrap:anywhere}' +
      '#updraft-mod-menu .upd-detail-actions{display:flex;gap:9px;flex-wrap:wrap;margin-top:auto;padding-top:8px}' +
      '#updraft-mod-menu .upd-btn{border:1px solid #2a3b48;background:#131d25;color:#dbe7ee;border-radius:9px;padding:9px 14px;font-size:12.5px;font-weight:600;cursor:pointer;font-family:inherit;line-height:1.2}' +
      '#updraft-mod-menu .upd-btn:hover{background:#1a2833;border-color:#3a5566}' +
      '#updraft-mod-menu .upd-btn:disabled{opacity:.5;cursor:default}' +
      '#updraft-mod-menu .upd-btn.primary{background:linear-gradient(180deg,#35efcb,#22c4a8);border-color:#35efcb;color:#04211c}' +
      '#updraft-mod-menu .upd-btn.primary:hover{background:linear-gradient(180deg,#5cf5d7,#2bd6b8)}' +
      '#updraft-mod-menu .upd-btn.danger:hover{background:rgba(255,107,120,.12);border-color:#ff6b78;color:#ff9aa3}' +
      '#updraft-mod-menu .upd-footer{display:flex;align-items:center;gap:14px;padding:13px 18px;border-top:1px solid #1e2a34;background:#0b1116}' +
      '#updraft-mod-menu .upd-footer-status{flex:1;min-width:0;font-size:12px;color:#8ba0ae;overflow-wrap:anywhere;line-height:1.4}' +
      '#updraft-mod-menu .upd-footer-status.ok{color:#7ff0da}' +
      '#updraft-mod-menu .upd-footer-status.err{color:#ffb3ba}' +
      '#updraft-mod-menu .upd-footer-actions{display:flex;gap:8px;flex-wrap:wrap;justify-content:flex-end}' +
      '@media(max-width:760px){#updraft-mod-menu .upd-body{flex-direction:column}#updraft-mod-menu .upd-sidebar{width:auto;max-height:42%;border-right:none;border-bottom:1px solid #1e2a34}#updraft-mod-menu .upd-detail{padding:18px}#updraft-mod-menu .upd-search{flex-basis:150px}}' +
      '@media(max-width:560px){#updraft-mod-menu .upd-subtitle{display:none}#updraft-mod-menu .upd-search{display:none}}';
    return style;
  }

  function el(tag, className, text) {
    var node = root.document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined && text !== null) node.textContent = String(text);
    return node;
  }

  function hashHue(value) {
    var text = String(value === undefined || value === null ? '?' : value);
    var hash = 0;
    for (var i = 0; i < text.length; i++) {
      hash = (hash * 31 + text.charCodeAt(i)) & 0xffff;
    }
    return hash % 360;
  }

  function applyAvatar(node, name) {
    var hue = hashHue(name);
    node.setAttribute('style',
      'background:linear-gradient(145deg,hsl(' + hue + ',72%,58%),hsl(' + ((hue + 42) % 360) + ',78%,42%))');
  }

  function initials(name) {
    var text = String(name || '?').replace(/[^A-Za-z0-9 _-]/g, '').trim();
    if (!text) return '?';
    var parts = text.split(/[\s_-]+/).filter(function (part) { return part.length > 0; });
    if (parts.length >= 2) {
      return (parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
    }
    return text.slice(0, 2).toUpperCase();
  }

  function authorLabel(mod) {
    var authors = mod && mod.authors;
    if (!authors || !authors.length) return 'Unknown author';
    var names = [];
    for (var i = 0; i < authors.length; i++) {
      var author = authors[i];
      names.push(typeof author === 'string' ? author : (author && author.name ? author.name : 'Unknown'));
    }
    return names.join(', ');
  }

  function descriptionText(mod) {
    var value = mod && mod.description;
    if (typeof value !== 'string' || !value.trim()) {
      return 'No description was provided in fabric.mod.json.';
    }
    return value.trim();
  }

  function environmentLabel(mod) {
    var env = mod && mod.environment;
    if (env === 'client') return 'Client';
    if (env === 'server') return 'Server';
    return 'Universal';
  }

  function annotateClasses(classes) {
    var mixins = 0;
    var totalMethods = 0;
    var names = [];
    for (var i = 0; i < classes.length; i++) {
      var item = classes[i];
      names.push(item.name);
      for (var m = 0; m < item.methods.length; m++) {
        totalMethods++;
        var annotations = item.methods[m].annotations || [];
        for (var a = 0; a < annotations.length; a++) {
          if (/\/(Mixin|Inject|Redirect|ModifyArg|ModifyArgs|ModifyVariable|ModifyConstant|Overwrite);$/.test(annotations[a])) {
            mixins++;
          }
        }
      }
    }
    return { classes: classes.length, methods: totalMethods, mixins: mixins, names: names };
  }

  runtime.openModMenu = function () {
    var doc = root.document;

    if (!doc || !doc.body) {
      throw new Error('The browser mod menu requires a document');
    }

    if (doc.getElementById(OVERLAY_ID)) {
      return;
    }

    var menuState = {
      mods: [],
      selectedId: null,
      query: '',
      runs: Object.create(null),
      inspections: Object.create(null)
    };

    var style = createStyle();
    (doc.head || doc.documentElement).appendChild(style);

    var overlay = el('div');
    overlay.id = OVERLAY_ID;

    var panel = el('section');
    panel.id = 'updraft-mod-menu';
    panel.setAttribute('role', 'dialog');
    panel.setAttribute('aria-modal', 'true');
    panel.setAttribute('aria-label', 'Updraft mod manager');

    /* header ---------------------------------------------------------- */
    var header = el('div', 'upd-header');

    var brand = el('div', 'upd-brand');
    var logo = el('div', 'upd-logo', 'U');
    var brandText = el('div');
    brandText.appendChild(el('div', 'upd-title', 'Mods'));
    brandText.appendChild(el('div', 'upd-subtitle', 'Updraft mod manager'));
    brand.appendChild(logo);
    brand.appendChild(brandText);

    var search = el('div', 'upd-search');
    var searchIcon = doc.createElementNS('http://www.w3.org/2000/svg', 'svg');
    searchIcon.setAttribute('viewBox', '0 0 24 24');
    searchIcon.setAttribute('fill', 'none');
    searchIcon.setAttribute('stroke', 'currentColor');
    searchIcon.setAttribute('stroke-width', '2.2');
    searchIcon.setAttribute('stroke-linecap', 'round');
    var circle = doc.createElementNS('http://www.w3.org/2000/svg', 'circle');
    circle.setAttribute('cx', '11');
    circle.setAttribute('cy', '11');
    circle.setAttribute('r', '7');
    var handle = doc.createElementNS('http://www.w3.org/2000/svg', 'path');
    handle.setAttribute('d', 'M20 20l-3.5-3.5');
    searchIcon.appendChild(circle);
    searchIcon.appendChild(handle);
    var searchInput = el('input');
    searchInput.type = 'search';
    searchInput.placeholder = 'Search installed mods';
    searchInput.setAttribute('aria-label', 'Search installed mods');
    search.appendChild(searchIcon);
    search.appendChild(searchInput);

    var close = el('button', 'upd-icon-btn', '\u00d7');
    close.type = 'button';
    close.setAttribute('aria-label', 'Close mod manager');
    close.title = 'Close (Esc)';

    header.appendChild(brand);
    header.appendChild(search);
    header.appendChild(close);

    /* body ------------------------------------------------------------ */
    var body = el('div', 'upd-body');

    var sidebar = el('div', 'upd-sidebar');
    var listHead = el('div', 'upd-list-head');
    listHead.appendChild(el('span', null, 'Installed'));
    var count = el('span', 'upd-count', '0');
    listHead.appendChild(count);
    var list = el('div', 'upd-list');
    sidebar.appendChild(listHead);
    sidebar.appendChild(list);

    var detail = el('div', 'upd-detail');
    body.appendChild(sidebar);
    body.appendChild(detail);

    /* footer ---------------------------------------------------------- */
    var footer = el('div', 'upd-footer');
    var footerStatus = el('div', 'upd-footer-status');
    footerStatus.textContent = 'JARs stay in this browser. Fabric entrypoints run with a limited Minecraft, registry and event surface.';
    var footerActions = el('div', 'upd-footer-actions');

    var run = el('button', 'upd-btn', 'Run sandbox');
    run.type = 'button';
    var install = el('button', 'upd-btn primary', 'Install JAR');
    install.type = 'button';
    var done = el('button', 'upd-btn', 'Done');
    done.type = 'button';

    footerActions.appendChild(run);
    footerActions.appendChild(install);
    footerActions.appendChild(done);
    footer.appendChild(footerStatus);
    footer.appendChild(footerActions);

    panel.appendChild(header);
    panel.appendChild(body);
    panel.appendChild(footer);

    var input = el('input');
    input.type = 'file';
    input.accept = '.jar,application/java-archive';
    input.multiple = true;
    input.style.display = 'none';
    panel.appendChild(input);

    overlay.appendChild(panel);
    doc.body.appendChild(overlay);

    function setStatus(message, kind) {
      footerStatus.className = 'upd-footer-status' + (kind ? ' ' + kind : '');
      footerStatus.textContent = message;
    }

    function closeMenu() {
      if (overlay.parentNode) overlay.parentNode.removeChild(overlay);
      if (style.parentNode) style.parentNode.removeChild(style);
      doc.removeEventListener('keydown', onKeyDown);
    }

    function onKeyDown(event) {
      if (event.key === 'Escape') closeMenu();
    }

    function selectedMod() {
      for (var i = 0; i < menuState.mods.length; i++) {
        if (menuState.mods[i].id === menuState.selectedId) return menuState.mods[i];
      }
      return null;
    }

    function runStateFor(mod) {
      return menuState.runs[mod.id] || null;
    }

    function statusClass(mod) {
      var runState = runStateFor(mod);
      if (!runState) return '';
      if (runState.kind === 'ok') return 'ok';
      if (runState.kind === 'warn') return 'warn';
      return 'err';
    }

    function renderList() {
      list.textContent = '';
      var query = menuState.query.trim().toLowerCase();
      var visible = [];
      for (var i = 0; i < menuState.mods.length; i++) {
        var mod = menuState.mods[i];
        if (!query) {
          visible.push(mod);
          continue;
        }
        var haystack = (mod.name + ' ' + mod.id + ' ' + (mod.description || '') + ' ' + authorLabel(mod)).toLowerCase();
        if (haystack.indexOf(query) !== -1) visible.push(mod);
      }

      count.textContent = String(menuState.mods.length);

      if (!menuState.mods.length) {
        list.appendChild(el('div', 'upd-empty', 'No mods installed yet.\nUse Install JAR to add a Fabric mod.'));
        return;
      }
      if (!visible.length) {
        list.appendChild(el('div', 'upd-empty', 'No mods match "' + menuState.query + '".'));
        return;
      }

      visible.forEach(function (mod) {
        var item = el('button', 'upd-item' + (mod.id === menuState.selectedId ? ' active' : ''));
        item.type = 'button';
        item.setAttribute('role', 'option');
        item.setAttribute('aria-selected', mod.id === menuState.selectedId ? 'true' : 'false');

        var avatar = el('div', 'upd-avatar', initials(mod.name || mod.id));
        applyAvatar(avatar, mod.id || mod.name);

        var text = el('div', 'upd-item-text');
        text.appendChild(el('div', 'upd-item-name', mod.name || mod.id));
        text.appendChild(el('div', 'upd-item-meta', 'v' + mod.version + '  \u00b7  ' + authorLabel(mod)));

        var dot = el('div', 'upd-status-dot' + (statusClass(mod) ? ' ' + statusClass(mod) : ''));

        item.appendChild(avatar);
        item.appendChild(text);
        item.appendChild(dot);
        item.addEventListener('click', function () {
          menuState.selectedId = mod.id;
          renderList();
          renderDetail();
        });
        list.appendChild(item);
      });
    }

    function detailAction(label, className, onClick) {
      var button = el('button', 'upd-btn' + (className ? ' ' + className : ''), label);
      button.type = 'button';
      button.addEventListener('click', onClick);
      return button;
    }

    function renderDetail() {
      detail.textContent = '';
      var mod = selectedMod();
      if (!mod) {
        detail.appendChild(el('div', 'upd-detail-empty',
          menuState.mods.length
            ? 'Select a mod from the list to see its details.'
            : 'Install a Fabric mod JAR to get started. Mods are stored locally in this browser.'));
        return;
      }

      var head = el('div', 'upd-detail-head');
      var avatar = el('div', 'upd-avatar-lg', initials(mod.name || mod.id));
      applyAvatar(avatar, mod.id || mod.name);

      var title = el('div', 'upd-detail-title');
      title.appendChild(el('div', 'upd-detail-name', mod.name || mod.id));
      title.appendChild(el('div', 'upd-detail-by', 'by ' + authorLabel(mod)));

      var chips = el('div', 'upd-chips');
      chips.appendChild(el('span', 'upd-chip accent', 'v' + mod.version));
      chips.appendChild(el('span', 'upd-chip', environmentLabel(mod)));
      chips.appendChild(el('span', 'upd-chip', mod.id));
      title.appendChild(chips);

      head.appendChild(avatar);
      head.appendChild(title);
      detail.appendChild(head);

      detail.appendChild(el('div', 'upd-desc', descriptionText(mod)));

      var runState = runStateFor(mod);
      if (runState) {
        var runNote = el('div', 'upd-note ' + (runState.kind === 'ok' ? 'ok' : (runState.kind === 'warn' ? 'warn' : 'err')));
        runNote.textContent = runState.label + (runState.detail ? ' \u2014 ' + runState.detail : '');
        detail.appendChild(runNote);
      } else {
        detail.appendChild(el('div', 'upd-note',
          'This mod has not been loaded in the sandbox yet. Run the sandbox from the footer to test its entrypoints.'));
      }

      var inspection = menuState.inspections[mod.id];
      if (inspection && inspection.error) {
        detail.appendChild(el('div', 'upd-note err', inspection.error));
      } else if (inspection) {
        var stats = el('div', 'upd-chips');
        stats.appendChild(el('span', 'upd-chip', inspection.classes + ' classes'));
        stats.appendChild(el('span', 'upd-chip', inspection.methods + ' methods'));
        stats.appendChild(el('span', 'upd-chip' + (inspection.mixins ? ' accent' : ''), inspection.mixins + ' mixin annotations'));
        detail.appendChild(stats);
        var mono = el('div', 'upd-mono');
        var preview = inspection.names.slice(0, 14).join('\n');
        if (inspection.names.length > 14) preview += '\n\u2026 and ' + (inspection.names.length - 14) + ' more';
        mono.textContent = preview;
        detail.appendChild(mono);
      }

      var actions = el('div', 'upd-detail-actions');
      var inspectButton = detailAction(inspection ? 'Re-inspect classes' : 'Inspect classes', '', function () {
        inspectButton.disabled = true;
        inspectButton.textContent = 'Inspecting\u2026';
        setStatus('Reading classes from ' + (mod.name || mod.id) + '\u2026');
        runtime.getJar(mod.id).then(function (bytes) {
          if (!bytes) throw new Error('Stored JAR data is missing');
          return runtime.inspectJar(bytes);
        }).then(function (classes) {
          var summary = annotateClasses(classes);
          menuState.inspections[mod.id] = summary;
          setStatus('Parsed ' + summary.classes + ' classes and found ' + summary.mixins + ' mixin annotation(s). Nothing is transformed.', 'ok');
          renderDetail();
          renderList();
        }).catch(function (error) {
          menuState.inspections[mod.id] = { error: 'Inspection failed: ' + error.message };
          setStatus('Inspection failed: ' + error.message, 'err');
          renderDetail();
        });
      });

      var removeButton = detailAction('Remove mod', 'danger', function () {
        if (root.confirm && !root.confirm('Remove ' + (mod.name || mod.id) + ' from this browser?')) {
          return;
        }
        removeButton.disabled = true;
        removeButton.textContent = 'Removing\u2026';
        runtime.removeMod(mod.id).then(function () {
          delete menuState.runs[mod.id];
          delete menuState.inspections[mod.id];
          if (menuState.selectedId === mod.id) menuState.selectedId = null;
          setStatus('Removed ' + (mod.name || mod.id) + '.');
          refresh();
        }).catch(function (error) {
          removeButton.disabled = false;
          removeButton.textContent = 'Remove mod';
          setStatus(error.message, 'err');
        });
      });

      actions.appendChild(inspectButton);
      actions.appendChild(removeButton);
      detail.appendChild(actions);
    }

    function refresh() {
      return runtime.listMods().then(function (mods) {
        menuState.mods = mods || [];
        if (menuState.selectedId && !selectedMod()) {
          menuState.selectedId = null;
        }
        if (!menuState.selectedId && menuState.mods.length) {
          menuState.selectedId = menuState.mods[0].id;
        }
        renderList();
        renderDetail();
      }).catch(function (error) {
        list.textContent = '';
        list.appendChild(el('div', 'upd-empty', error.message));
        setStatus(error.message, 'err');
      });
    }

    function runSandbox() {
      if (typeof runtime.loadInstalledMods !== 'function') {
        setStatus('The sandbox loader is unavailable in this build.', 'err');
        return;
      }

      run.disabled = true;
      run.textContent = 'Running\u2026';
      setStatus('Loading installed archives into the isolated Java sandbox\u2026');

      runtime.listMods().then(function (installed) {
        if (!installed.length) {
          setStatus('Install at least one JAR before running the sandbox.', 'err');
          return null;
        }
        return runtime.loadInstalledMods({
          environment: 'client',
          minecraftVersion: '1.14.4'
        });
      }).then(function (result) {
        if (!result) return;

        menuState.runs = Object.create(null);
        var initialized = 0;
        var issues = 0;

        (result.mods || []).forEach(function (mod) {
          if (mod.status === 'initialized' || mod.status === 'loaded') {
            initialized++;
            menuState.runs[mod.id] = { kind: 'ok', label: 'Initialized in sandbox' };
          } else if (mod.status === 'skipped_environment') {
            menuState.runs[mod.id] = { kind: 'warn', label: 'Skipped', detail: mod.error || 'Not compatible with the client environment' };
          } else {
            issues++;
            menuState.runs[mod.id] = { kind: 'err', label: 'Failed to initialize', detail: mod.error || String(mod.status) };
          }
        });

        (result.crashes || []).forEach(function (crash) {
          issues++;
          menuState.runs[crash.mod || '(loader)'] = { kind: 'err', label: 'Crashed during startup', detail: crash.error };
        });

        setStatus('Sandbox finished: ' + initialized + ' initialized, ' + issues + ' issue(s). Live Minecraft objects and full Mixin coverage are still in progress.',
          issues ? 'err' : 'ok');
        renderList();
        renderDetail();
      }).catch(function (error) {
        setStatus('Sandbox failed: ' + error.message, 'err');
      }).then(function () {
        run.disabled = false;
        run.textContent = 'Run sandbox';
      });
    }

    searchInput.addEventListener('input', function () {
      menuState.query = searchInput.value || '';
      renderList();
    });

    close.addEventListener('click', closeMenu);
    done.addEventListener('click', closeMenu);
    overlay.addEventListener('click', function (event) {
      if (event.target === overlay) closeMenu();
    });
    doc.addEventListener('keydown', onKeyDown);

    install.addEventListener('click', function () {
      input.click();
    });

    run.addEventListener('click', runSandbox);

    input.addEventListener('change', function () {
      var files = Array.prototype.slice.call(input.files || []);
      if (!files.length) return;

      install.disabled = true;
      install.textContent = 'Installing\u2026';
      setStatus('Installing ' + files.length + ' JAR file(s)\u2026');

      var chain = Promise.resolve();
      files.forEach(function (file) {
        chain = chain.then(function () {
          return runtime.installJar(file).then(function (mod) {
            delete menuState.runs[mod.id];
            menuState.selectedId = mod.id;
            setStatus('Installed ' + (mod.name || mod.id) + ' ' + mod.version + '.');
          }, function (error) {
            setStatus(file.name + ': ' + error.message, 'err');
          });
        });
      });

      chain.then(function () {
        install.disabled = false;
        install.textContent = 'Install JAR';
        input.value = '';
        refresh();
      }, function (error) {
        install.disabled = false;
        install.textContent = 'Install JAR';
        input.value = '';
        setStatus(error.message, 'err');
        refresh();
      });
    });

    refresh();
    if (searchInput.focus) {
      try {
        searchInput.focus();
      } catch (ignored) {
        // focus is best-effort only
      }
    }
  };
})();

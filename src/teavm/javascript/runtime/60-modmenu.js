(function () {
  'use strict';

  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;

  if (!state) return;

  var runtime = state.runtime;

  runtime.openModMenu = function () {
    var doc = root.document;

    if (!doc || !doc.body) {
      throw new Error('The browser mod menu requires a document');
    }

    if (doc.getElementById('updraft-mod-menu-overlay')) {
      return;
    }

    var lastRunResults = Object.create(null);
    var style = doc.createElement('style');
    style.id = 'updraft-mod-menu-style';
    style.textContent =
      '#updraft-mod-menu-overlay{position:fixed;inset:0;z-index:2147483000;background:rgba(4,9,15,.86);display:flex;align-items:center;justify-content:center;padding:18px;box-sizing:border-box;font-family:Arial,sans-serif;color:#e8f1f5}' +
      '#updraft-mod-menu{width:min(760px,96vw);max-height:88vh;overflow:auto;background:#101923;border:1px solid #315064;border-radius:12px;box-shadow:0 20px 70px #000b;padding:22px;box-sizing:border-box}' +
      '#updraft-mod-menu .up-header{display:flex;align-items:center;justify-content:space-between;gap:12px;border-bottom:1px solid #293d4b;padding-bottom:14px}' +
      '#updraft-mod-menu h2{margin:0;color:#8ce6d2;font-size:22px;letter-spacing:1px}' +
      '#updraft-mod-menu .up-sub{color:#9aafbd;font-size:13px;margin-top:5px}' +
      '#updraft-mod-menu button{border:1px solid #426174;background:#1b2b38;color:#e8f1f5;border-radius:6px;padding:9px 13px;cursor:pointer;font-weight:600}' +
      '#updraft-mod-menu button:hover{background:#284355;border-color:#70d6c4}' +
      '#updraft-mod-menu button:disabled{opacity:.5;cursor:wait}' +
      '#updraft-mod-menu .up-primary{background:#176b65;border-color:#36a99a}' +
      '#updraft-mod-menu .up-list{display:flex;flex-direction:column;gap:9px;margin:18px 0}' +
      '#updraft-mod-menu .up-card{display:flex;align-items:center;justify-content:space-between;gap:14px;padding:13px;background:#172430;border:1px solid #293d4b;border-radius:8px}' +
      '#updraft-mod-menu .up-name{font-weight:700;font-size:15px;color:#f3f7f9}' +
      '#updraft-mod-menu .up-meta{font-size:12px;color:#91a8b7;margin-top:4px;overflow-wrap:anywhere}' +
      '#updraft-mod-menu .up-state{font-size:11px;color:#e0b36b;margin-top:5px;overflow-wrap:anywhere}' +
      '#updraft-mod-menu .up-empty{padding:35px 12px;text-align:center;color:#9aafbd;border:1px dashed #365064;border-radius:8px}' +
      '#updraft-mod-menu .up-footer{display:flex;align-items:center;justify-content:space-between;gap:12px;border-top:1px solid #293d4b;padding-top:14px}' +
      '#updraft-mod-menu .up-status{font-size:12px;color:#9aafbd;overflow-wrap:anywhere;max-width:470px}' +
      '#updraft-mod-menu .up-actions{display:flex;gap:7px;flex-wrap:wrap;justify-content:flex-end}' +
      '#updraft-mod-menu .up-close{font-size:20px;padding:4px 10px}';

    (doc.head || doc.documentElement).appendChild(style);

    var overlay = doc.createElement('div');
    overlay.id = 'updraft-mod-menu-overlay';

    var panel = doc.createElement('section');
    panel.id = 'updraft-mod-menu';
    panel.setAttribute('role', 'dialog');
    panel.setAttribute('aria-modal', 'true');
    panel.setAttribute('aria-label', 'Updraft mod manager');

    var header = doc.createElement('div');
    header.className = 'up-header';

    var heading = doc.createElement('div');
    var title = doc.createElement('h2');
    title.textContent = 'UPDRAFT MODS';

    var subtitle = doc.createElement('div');
    subtitle.className = 'up-sub';
    subtitle.textContent = 'Installed Java archives';

    heading.appendChild(title);
    heading.appendChild(subtitle);

    var close = doc.createElement('button');
    close.className = 'up-close';
    close.type = 'button';
    close.textContent = '×';
    close.setAttribute('aria-label', 'Close mod manager');

    header.appendChild(heading);
    header.appendChild(close);
    panel.appendChild(header);

    var list = doc.createElement('div');
    list.className = 'up-list';
    panel.appendChild(list);

    var footer = doc.createElement('div');
    footer.className = 'up-footer';

    var status = doc.createElement('div');
    status.className = 'up-status';
    status.textContent =
      'JARs stay in this browser. Sandbox execution supports limited Java bytecode only; Minecraft APIs and Mixins are not connected.';

    var actions = doc.createElement('div');
    actions.className = 'up-actions';

    var run = doc.createElement('button');
    run.type = 'button';
    run.textContent = 'Run sandbox';

    var upload = doc.createElement('button');
    upload.className = 'up-primary';
    upload.type = 'button';
    upload.textContent = 'Install JAR';

    var done = doc.createElement('button');
    done.type = 'button';
    done.textContent = 'Close';

    actions.appendChild(run);
    actions.appendChild(upload);
    actions.appendChild(done);
    footer.appendChild(status);
    footer.appendChild(actions);
    panel.appendChild(footer);

    var input = doc.createElement('input');
    input.type = 'file';
    input.accept = '.jar,application/java-archive';
    input.multiple = true;
    input.style.display = 'none';
    panel.appendChild(input);

    overlay.appendChild(panel);
    doc.body.appendChild(overlay);

    function closeMenu() {
      if (overlay.parentNode) {
        overlay.parentNode.removeChild(overlay);
      }
      if (style.parentNode) {
        style.parentNode.removeChild(style);
      }
      doc.removeEventListener('keydown', onKeyDown);
    }

    function onKeyDown(event) {
      if (event.key === 'Escape') {
        closeMenu();
      }
    }

    function addText(parent, className, value) {
      var node = doc.createElement('div');
      node.className = className;
      node.textContent = value;
      parent.appendChild(node);
      return node;
    }

    function getRunLabel(mod) {
      var result = lastRunResults[mod.id];
      if (!result) {
        return 'STORED LOCALLY  ·  NOT RUN';
      }
      return result;
    }

    function refresh() {
      list.textContent = '';

      runtime.listMods().then(function (mods) {
        if (!mods.length) {
          addText(list, 'up-empty', 'No JARs installed. Choose a Java archive containing fabric.mod.json.');
          return;
        }

        mods.forEach(function (mod) {
          var card = doc.createElement('div');
          card.className = 'up-card';

          var info = doc.createElement('div');
          info.style.minWidth = '0';

          addText(info, 'up-name', (mod.name || mod.id) + '  ·  ' + mod.version);

          var authors = mod.authors && mod.authors.length
            ? '  ·  ' + mod.authors.map(function (author) {
              return typeof author === 'string' ? author : author.name;
            }).join(', ')
            : '';

          addText(info, 'up-meta', mod.id + authors);
          addText(info, 'up-state', getRunLabel(mod));

          var inspect = doc.createElement('button');
          inspect.type = 'button';
          inspect.textContent = 'Inspect classes';

          inspect.addEventListener('click', function () {
            inspect.disabled = true;
            inspect.textContent = 'Inspecting…';

            runtime.getJar(mod.id).then(function (bytes) {
              if (!bytes) {
                throw new Error('Stored JAR data is missing');
              }
              return runtime.inspectJar(bytes);
            }).then(function (classes) {
              var details = doc.createElement('div');
              details.className = 'up-meta';

              var mixinAnnotations = 0;
              classes.forEach(function (item) {
                item.methods.forEach(function (method) {
                  mixinAnnotations += method.annotations.filter(function (annotation) {
                    return /\/(Mixin|Inject|Redirect|ModifyArg|ModifyArgs|ModifyVariable|ModifyConstant|Overwrite);$/.test(annotation);
                  }).length;
                });
              });

              details.textContent =
                classes.length + ' class file(s), ' +
                mixinAnnotations + ' Mixin annotation(s) detected: ' +
                classes.slice(0, 8).map(function (item) {
                  return item.name + ' (' + item.methods.length + ' methods)';
                }).join(' · ') +
                (classes.length > 8 ? ' · …' : '');

              info.appendChild(details);
              inspect.textContent = 'Inspected';
              status.textContent = 'Class files parsed. Detected annotations are reported only; no Mixin transformations were applied.';
            }).catch(function (error) {
              status.textContent = error.message;
              inspect.textContent = 'Retry inspect';
              inspect.disabled = false;
            });
          });

          var remove = doc.createElement('button');
          remove.type = 'button';
          remove.textContent = 'Remove';

          remove.addEventListener('click', function () {
            if (root.confirm && !root.confirm('Remove ' + (mod.name || mod.id) + ' from this browser?')) {
              return;
            }

            remove.disabled = true;
            runtime.removeMod(mod.id).then(function () {
              delete lastRunResults[mod.id];
              status.textContent = 'Removed ' + mod.id;
              refresh();
            }, function (error) {
              status.textContent = error.message;
              remove.disabled = false;
            });
          });

          var controls = doc.createElement('div');
          controls.style.display = 'flex';
          controls.style.gap = '7px';
          controls.appendChild(inspect);
          controls.appendChild(remove);

          card.appendChild(info);
          card.appendChild(controls);
          list.appendChild(card);
        });
      }).catch(function (error) {
        addText(list, 'up-empty', error.message);
      });
    }

    function runSandbox() {
      if (typeof runtime.loadInstalledMods !== 'function') {
        status.textContent = 'The sandbox loader is unavailable in this build.';
        return;
      }

      run.disabled = true;
      status.textContent = 'Loading installed archives into the isolated Java sandbox…';

      runtime.listMods().then(function (installed) {
        if (!installed.length) {
          status.textContent = 'Install at least one JAR before running the sandbox.';
          return null;
        }

        return runtime.loadInstalledMods({
          environment: 'client',
          minecraftVersion: '1.14.4'
        });
      }).then(function (result) {
        if (!result) return;

        lastRunResults = Object.create(null);

        var initialized = 0;
        var issues = 0;

        var reportedIssues = Object.create(null);
        result.mods.forEach(function (mod) {
          if (mod.status === 'initialized') {
            initialized++;
            lastRunResults[mod.id] = 'SANDBOX  ·  INITIALIZED';
          } else {
            issues++;
            reportedIssues[mod.id] = true;
            lastRunResults[mod.id] = 'SANDBOX  ·  ' + mod.status.toUpperCase() +
              (mod.error ? '  ·  ' + mod.error : '');
          }
        });

        result.crashes.forEach(function (crash) {
          if (!reportedIssues[crash.mod]) {
            issues++;
          }
          lastRunResults[crash.mod] = 'SANDBOX ERROR  ·  ' + crash.error;
        });

        status.textContent =
          'Sandbox finished: ' + initialized + ' initialized, ' + issues +
          ' issue(s). This does not connect mods to Minecraft or apply Mixins.';

        refresh();
      }).catch(function (error) {
        status.textContent = 'Sandbox failed: ' + error.message;
      }).then(function () {
        run.disabled = false;
      }, function (error) {
        status.textContent = 'Sandbox failed: ' + error.message;
        run.disabled = false;
      });
    }

    close.addEventListener('click', closeMenu);
    done.addEventListener('click', closeMenu);
    overlay.addEventListener('click', function (event) {
      if (event.target === overlay) {
        closeMenu();
      }
    });
    doc.addEventListener('keydown', onKeyDown);

    upload.addEventListener('click', function () {
      input.click();
    });

    run.addEventListener('click', runSandbox);

    input.addEventListener('change', function () {
      var files = Array.prototype.slice.call(input.files || []);
      if (!files.length) return;

      upload.disabled = true;
      status.textContent = 'Installing ' + files.length + ' JAR file(s)…';

      var chain = Promise.resolve();
      files.forEach(function (file) {
        chain = chain.then(function () {
          return runtime.installJar(file).then(function (mod) {
            delete lastRunResults[mod.id];
            status.textContent = 'Installed metadata for ' + mod.id;
          }, function (error) {
            status.textContent = file.name + ': ' + error.message;
          });
        });
      });

      chain.then(function () {
        upload.disabled = false;
        input.value = '';
        refresh();
      }, function (error) {
        upload.disabled = false;
        input.value = '';
        status.textContent = error.message;
        refresh();
      });
    });

    refresh();
  };
})();

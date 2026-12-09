(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  // Updraft API: the shared library every supported mod binds to.
  //
  // This file only defines the surface. A host binding fills in live data
  // through `api.bind(host)`. When a binding is missing the accessors return
  // neutral values instead of throwing, so a mod can initialize and report a
  // clear "not supported yet" state.
  //
  // Naming follows the Fabric 1.14.4 surface where one exists, so a ported mod
  // can call the familiar names. Updraft-only hooks are grouped under
  // `UpdraftApi`.

  function makeEvent(name) {
    var listeners = [];
    return {
      __eventName: name,
      __listeners: listeners,
      register: function (listener) {
        if (typeof listener !== 'function') throw new TypeError(name + ' listener must be a function');
        if (listeners.indexOf(listener) === -1) listeners.push(listener);
      },
      unregister: function (listener) {
        var index = listeners.indexOf(listener);
        if (index !== -1) listeners.splice(index, 1);
      },
      hasListeners: function () { return listeners.length > 0; },
      invoker: function () {
        var args = arguments;
        var result;
        for (var i = 0; i < listeners.length; i++) {
          var value = listeners[i].apply(null, args);
          if (value !== undefined) result = value;
        }
        return result;
      }
    };
  }

  var noop = function () {};

  var events = {
    clientStarted: makeEvent('ClientLifecycleEvents.clientStarted'),
    clientStopping: makeEvent('ClientLifecycleEvents.clientStopping'),
    clientTickStart: makeEvent('ClientTickEvents.START_CLIENT_TICK'),
    clientTickEnd: makeEvent('ClientTickEvents.END_CLIENT_TICK'),
    worldTick: makeEvent('ServerTickEvents.END_WORLD_TICK'),
    hudRender: makeEvent('HudRenderCallback'),
    worldRender: makeEvent('WorldRenderEvents.END'),
    entityRender: makeEvent('EntityRenderEvents.BEFORE_ENTITY'),
    blockRender: makeEvent('BlockRenderEvents.BEFORE_BLOCK'),
    tooltip: makeEvent('ItemTooltipCallback'),
    mouseScroll: makeEvent('MouseScrollEvents.BEFORE_SCROLL'),
    keyPressed: makeEvent('KeyEvents.KEY_PRESSED'),
    windowFocus: makeEvent('WindowEvents.FOCUS_CHANGED'),
    cameraHurt: makeEvent('CameraEvents.HURT'),
    screenOpen: makeEvent('ScreenEvents.AFTER_INIT'),
    musicPlay: makeEvent('MusicEvents.PLAY'),
    resourceReload: makeEvent('ResourceReloadEvents.END')
  };

  // Mutable host bindings. The client sets these once per frame/tick.
  var host = {
    player: null,
    world: null,
    inventory: null,
    hunger: null,
    effects: null,
    ping: 0,
    clientInfo: null,
    focused: true,
    window: null,
    tooltip: null
  };

  var configStore = Object.create(null);

  function neutral(value) { return value === undefined ? null : value; }

  var accessors = {
    getPlayer: function () { return neutral(host.player); },
    getWorld: function () { return neutral(host.world); },
    getInventory: function () { return neutral(host.inventory); },
    getHunger: function () { return host.hunger || { foodLevel: 20, saturation: 5, exhaustion: 0 }; },
    getEffects: function () { return host.effects ? host.effects.slice() : []; },
    getPing: function () { return typeof host.ping === 'number' ? host.ping : 0; },
    getClientInfo: function () {
      return host.clientInfo || { uuid: '', address: '', username: '' };
    },
    isFocused: function () { return host.focused !== false; },
    getTooltip: function () { return neutral(host.tooltip); },
    getWindow: function () { return neutral(host.window); }
  };

  var config = {
    get: function (modId, key, fallback) {
      var mod = configStore[modId];
      if (!mod || !Object.prototype.hasOwnProperty.call(mod, key)) return fallback;
      return mod[key];
    },
    set: function (modId, key, value) {
      if (!configStore[modId]) configStore[modId] = Object.create(null);
      configStore[modId][key] = value;
      return value;
    },
    all: function (modId) {
      var mod = configStore[modId];
      if (!mod) return {};
      var copy = {};
      Object.keys(mod).forEach(function (key) { copy[key] = mod[key]; });
      return copy;
    },
    replace: function (modId, values) {
      configStore[modId] = Object.create(null);
      Object.keys(values || {}).forEach(function (key) { configStore[modId][key] = values[key]; });
    },
    clear: function (modId) { delete configStore[modId]; }
  };

  // One descriptor per mod the loader knows how to help. `needs` lists the
  // library events/accessors the mod uses. The loader can check this before it
  // claims a mod is supported.
  var mods = {
    'sodium': { needs: ['worldRender', 'blockRender'], renderer: true },
    'lithium': { needs: ['worldTick'], renderer: false },
    'entityculling': { needs: ['entityRender'], renderer: false },
    'immediatelyfast': { needs: ['worldRender'], renderer: true },
    'ferrite-core': { needs: [], renderer: false },
    'threadtweak': { needs: [], renderer: false },
    'dynamic-fps': { needs: ['windowFocus'], renderer: false },
    'cull-fewer-leaves': { needs: ['blockRender'], renderer: false },
    'more-culling': { needs: ['blockRender', 'entityRender'], renderer: false },
    'better-block-entities': { needs: ['blockRender'], renderer: true },
    'ukus-armor-hud': { needs: ['hudRender', 'getInventory'], renderer: false },
    'betterhurtcam': { needs: ['cameraHurt'], renderer: false },
    'bettershields': { needs: ['hudRender'], renderer: false },
    'totemcounter': { needs: ['hudRender', 'getInventory'], renderer: false },
    'potioncounter': { needs: ['hudRender', 'getEffects'], renderer: false },
    'tiertagger': { needs: ['tooltip'], renderer: false },
    'nowheel': { needs: ['mouseScroll'], renderer: false },
    'zoomify': { needs: ['keyPressed'], renderer: false },
    'why-am-i-on-fire': { needs: ['hudRender', 'getPlayer'], renderer: false },
    'appleskin': { needs: ['hudRender', 'getHunger'], renderer: false },
    'xaeros-minimap': { needs: ['hudRender', 'getWorld'], renderer: false },
    'whoami': { needs: ['getClientInfo'], renderer: false },
    'numeral-ping': { needs: ['getPing'], renderer: false },
    'customhud': { needs: ['hudRender'], renderer: false },
    'inventory-hud': { needs: ['hudRender', 'getInventory'], renderer: false },
    'shulkerboxtooltip': { needs: ['tooltip'], renderer: false },
    'gamma-utils': { needs: [], renderer: false },
    'viafabricplus': { needs: [], renderer: false },
    'craftpresence': { needs: [], renderer: false },
    'fancymenu': { needs: ['screenOpen'], renderer: false },
    'in-game-account-switcher': { needs: ['screenOpen'], renderer: false },
    'no-chat-reports': { needs: ['screenOpen'], renderer: false },
    'model-gap-fix': { needs: ['entityRender'], renderer: false },
    'cubes-without-borders': { needs: ['windowFocus'], renderer: false },
    'melody': { needs: ['musicPlay'], renderer: false },
    'sodium-extra': { needs: ['worldRender'], renderer: true },
    'reeses-sodium-options': { needs: ['screenOpen'], renderer: false },
    'yosbr': { needs: [], renderer: false },
    'resource-pack-overrides': { needs: ['resourceReload'], renderer: false },
    'fabric-api': { needs: [], renderer: false },
    'fabric-language-kotlin': { needs: [], renderer: false },
    'architectury-api': { needs: [], renderer: false },
    'cloth-config': { needs: ['screenOpen'], renderer: false },
    'yacl': { needs: ['screenOpen'], renderer: false },
    'ukulib': { needs: ['hudRender'], renderer: false },
    'unilib': { needs: [], renderer: false },
    'konkrete': { needs: ['screenOpen'], renderer: false },
    'iris': { needs: ['worldRender'], renderer: true },
    'modmenu': { needs: ['screenOpen'], renderer: false },
    '3d-skin-layers': { needs: ['entityRender'], renderer: false },
    'betterf3': { needs: ['hudRender'], renderer: false },
    'chat-heads': { needs: ['hudRender'], renderer: false },
    'morechathistory': { needs: [], renderer: false },
    'notenoughanimations': { needs: ['entityRender'], renderer: false },
    'simple-voice-chat': { needs: ['hudRender'], renderer: false },
    'particle-core': { needs: ['worldRender'], renderer: false }
  };

  var api = {
    version: '1.0.0',
    events: events,
    config: config,
    mods: mods,
    host: accessors,
    bind: function (bindings) {
      if (!bindings) return;
      Object.keys(bindings).forEach(function (key) {
        if (key === 'focused') host.focused = bindings.focused;
        else if (key === 'ping') host.ping = bindings.ping;
        else if (key === 'window') host.window = bindings.window;
        else if (key === 'tooltip') host.tooltip = bindings.tooltip;
        else host[key] = bindings[key];
      });
    },
    supports: function (modId) {
      var entry = mods[modId];
      if (!entry) return false;
      if (entry.renderer) return false; // renderer rewrites are not provided
      for (var i = 0; i < entry.needs.length; i++) {
        var need = entry.needs[i];
        var found = (need.indexOf('get') === 0) ? !!accessors[need] : !!events[need];
        if (!found) return false;
      }
      return true;
    },
    seedDefaults: function (defaults) {
      Object.keys(defaults || {}).forEach(function (modId) {
        if (!configStore[modId]) config.replace(modId, defaults[modId]);
      });
    }
  };

  // Fabric-style aliases so a ported mod can keep its imports.
  api.ClientTickEvents = {
    START_CLIENT_TICK: events.clientTickStart,
    END_CLIENT_TICK: events.clientTickEnd
  };
  api.ClientLifecycleEvents = {
    CLIENT_STARTED: events.clientStarted,
    CLIENT_STOPPING: events.clientStopping
  };
  api.HudRenderCallback = events.hudRender;
  api.ItemTooltipCallback = events.tooltip;
  api.WindowEvents = { FOCUS_CHANGED: events.windowFocus };
  api.MouseScrollEvents = { BEFORE_SCROLL: events.mouseScroll };
  api.KeyEvents = { KEY_PRESSED: events.keyPressed };
  api.CameraEvents = { HURT: events.cameraHurt };
  api.ScreenEvents = { AFTER_INIT: events.screenOpen };
  api.MusicEvents = { PLAY: events.musicPlay };
  api.ResourceReloadEvents = { END: events.resourceReload };
  api.UpdraftApi = {
    getPlayer: accessors.getPlayer,
    getWorld: accessors.getWorld,
    getInventory: accessors.getInventory,
    getHunger: accessors.getHunger,
    getEffects: accessors.getEffects,
    getPing: accessors.getPing,
    getClientInfo: accessors.getClientInfo,
    isFocused: accessors.isFocused,
    config: config
  };

  runtime.updraftApi = api;
  runtime.installUpdraftApi = function (loader) {
    if (loader) {
      loader.updraftApi = api;
      loader.events = events;
    }
    return api;
  };

  // Bridge the loader's existing tick events into the shared bus so older and
  // newer mods see the same tick.
  if (runtime.addEventListener && typeof runtime.onClientTick === 'function') {
    runtime.onClientTick(function () { events.clientTickEnd.invoker(); });
  }
})();

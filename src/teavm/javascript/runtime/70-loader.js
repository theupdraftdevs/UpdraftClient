(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  var MAX_CLASSES_PER_MOD = 4096;
  var MAX_CLASS_BYTES_PER_MOD = 134217728;
  var SPECIAL_DEPENDENCIES = ['minecraft', 'fabricloader', 'java', 'fabric', 'fabric-api',
    'mixinextras', 'autoconfig1u', 'com_electronwill_nightconfig_core'];

  function isSpecialDependency(id) {
    if (SPECIAL_DEPENDENCIES.indexOf(id) !== -1) return true;
    // Fabric API ships as many module ids (fabric-key-binding-api-v1,
    // fabric-lifecycle-events-v1, ...). Treat them as provided when the
    // fabric-api compatibility surface is present instead of demanding a
    // separate JAR for every module.
    if (id.indexOf('fabric-') === 0 || id.slice(-7) === '-api-v1') return true;
    return false;
  }

  function splitVersion(value) {
    return String(value).split(/[.+\-]/).filter(function (part) { return part.length > 0; });
  }

  function compareVersions(a, b) {
    var left = splitVersion(a);
    var right = splitVersion(b);
    var length = Math.max(left.length, right.length);
    for (var i = 0; i < length; i++) {
      var x = left[i];
      var y = right[i];
      if (x === undefined) x = '0';
      if (y === undefined) y = '0';
      var nx = /^\d+$/.test(x) ? Number(x) : null;
      var ny = /^\d+$/.test(y) ? Number(y) : null;
      if (nx !== null && ny !== null) {
        if (nx !== ny) return nx < ny ? -1 : 1;
      } else if (nx !== null) {
        return 1; // numeric segments sort after pre-release words
      } else if (ny !== null) {
        return -1;
      } else if (x !== y) {
        return x < y ? -1 : 1;
      }
    }
    return 0;
  }

  function numericParts(value) {
    var parts = String(value).split('.');
    var result = [];
    for (var i = 0; i < parts.length; i++) {
      var n = Number(parts[i]);
      result.push(isFinite(n) ? n : 0);
    }
    return result;
  }

  function caretUpper(value) {
    var p = numericParts(value);
    if ((p[0] || 0) > 0) return (p[0] + 1) + '.0.0';
    if ((p[1] || 0) > 0) return '0.' + (p[1] + 1) + '.0';
    return '0.0.' + ((p[2] || 0) + 1);
  }

  function tildeUpper(value) {
    var p = numericParts(value);
    if (p.length <= 1) return ((p[0] || 0) + 1) + '.0.0';
    return (p[0] || 0) + '.' + ((p[1] || 0) + 1) + '.0';
  }

  function satisfiesPart(version, part) {
    part = part.trim();
    if (part === '' || part === '*') return true;
    if (part.charAt(0) === '[' || part.charAt(0) === '(') {
      var range = /^([\[(])([^,]*),([^\])]*)([\])])$/.exec(part);
      if (!range) return false;
      var low = range[2].trim();
      var high = range[3].trim();
      var lowOk = low === '' ? true :
        (range[1] === '[' ? compareVersions(version, low) >= 0 : compareVersions(version, low) > 0);
      var highOk = high === '' ? true :
        (range[4] === ']' ? compareVersions(version, high) <= 0 : compareVersions(version, high) < 0);
      return lowOk && highOk;
    }
    var match = /^(>=|<=|>|<|=|\^|~)?\s*(.+)$/.exec(part);
    if (!match) return false;
    var op = match[1] || '';
    var target = match[2].trim();
    if (target === '*') return true;
    if (/[xX*]/.test(target)) {
      var prefix = target.replace(/[xX*]+/g, '').replace(/[.\-]$/, '');
      return version === prefix || version.indexOf(prefix + '.') === 0 ||
        version.indexOf(prefix + '-') === 0;
    }
    var cmp = compareVersions(version, target);
    switch (op) {
      case '>=': return cmp >= 0;
      case '>': return cmp > 0;
      case '<=': return cmp <= 0;
      case '<': return cmp < 0;
      case '^': return cmp >= 0 && compareVersions(version, caretUpper(target)) < 0;
      case '~': return cmp >= 0 && compareVersions(version, tildeUpper(target)) < 0;
      case '=': return cmp === 0;
      default: return cmp === 0;
    }
  }

  function satisfiesVersion(version, range) {
    if (range === undefined || range === null || range === '') return true;
    if (Array.isArray(range)) {
      for (var i = 0; i < range.length; i++) {
        if (satisfiesVersion(version, range[i])) return true;
      }
      return false;
    }
    var alternatives = String(range).split('||');
    for (var a = 0; a < alternatives.length; a++) {
      var terms = alternatives[a].trim().split(/\s+/);
      var ok = true;
      for (var t = 0; t < terms.length; t++) {
        if (!satisfiesPart(version, terms[t])) { ok = false; break; }
      }
      if (ok) return true;
    }
    return false;
  }

  runtime.compareVersions = compareVersions;
  runtime.satisfiesVersion = satisfiesVersion;

  function toArrayBuffer(input) {
    if (input instanceof ArrayBuffer) return Promise.resolve(input);
    if (ArrayBuffer.isView(input)) {
      return Promise.resolve(input.buffer.slice(input.byteOffset, input.byteOffset + input.byteLength));
    }
    if (input && typeof input.arrayBuffer === 'function') return input.arrayBuffer();
    return Promise.reject(new TypeError('Expected a JAR File, Blob, ArrayBuffer, or typed array'));
  }

  function decodeUtf8(buffer, what) {
    try {
      return new TextDecoder('utf-8', { fatal: true }).decode(buffer);
    } catch (error) {
      throw new Error(what + ' is not valid UTF-8');
    }
  }

  function toInternalName(value) {
    var name = String(value).trim();
    if (name.slice(-6) === '.class') name = name.slice(0, -6);
    if (name.indexOf('/') === -1) name = name.replace(/\./g, '/');
    return name;
  }

  function entrypointValue(entry) {
    return typeof entry === 'string' ? entry : entry.value;
  }

  function entrypointAdapter(entry) {
    return (entry && typeof entry === 'object' && entry.adapter) ? entry.adapter : 'default';
  }

  /**
   * Creates a browser-side mod loader backed by the constrained interpreter.
   * It loads every class in a Fabric JAR, checks dependencies and invokes
   * `main`/`client` entrypoints. Mods are isolated: a failure in one mod is
   * recorded as a crash and the remaining mods still initialize.
   *
   * This is not a Fabric compatibility layer. Classes that reference
   * Minecraft, Mixin or API classes the interpreter does not provide will fail
   * at execution time, and their mod is reported as crashed.
   */
  runtime.createModLoader = function (options) {
    options = options || {};
    var jr = options.javaRuntime || runtime.createJavaRuntime({
      log: options.log,
      limits: options.limits
    });
    var loader = {
      javaRuntime: jr,
      mods: [],
      byId: Object.create(null),
      crashes: [],
      environment: options.environment === 'server' ? 'server' : 'client',
      minecraftVersion: options.minecraftVersion || '1.14.4',
      loaderVersion: options.loaderVersion || '0.19.5',
      javaVersion: options.javaVersion || '17',
      fabricApiVersion: options.fabricApiVersion || '0.28.5+1.14',
      classBytes: 0,
      lifecycle: 'collecting',
      pendingAdds: [],
      initializePromise: null,
      keyBindings: [],
      keyStates: Object.create(null),
      mixinWarnings: []
    };

    // Fabric entrypoint interfaces are registered so `instanceof` checks and
    // hierarchy walks resolve, even though their implementation lives in mods.
    jr.registerHostClass('net/fabricmc/api/ModInitializer', 'java/lang/Object');
    jr.registerHostClass('net/fabricmc/api/ClientModInitializer', 'java/lang/Object');
    jr.registerHostClass('net/fabricmc/api/DedicatedServerModInitializer', 'java/lang/Object');

    // Minimal Fabric client-tick event surface. The event object is scoped to
    // this loader, and registrations retain their owning mod for isolation.
    var fabricEventClass = 'net/fabricmc/fabric/api/event/Event';
    var clientTickEventsClass = 'net/fabricmc/fabric/api/client/event/lifecycle/v1/ClientTickEvents';
    var clientStartTickClass = clientTickEventsClass + '$StartTick';
    var clientEndTickClass = clientTickEventsClass + '$EndTick';
    var minecraftClientClass = 'net/minecraft/client/Minecraft';
    var gameSettingsClass = 'net/minecraft/client/GameSettings';
    var playerControllerClass = 'net/minecraft/client/multiplayer/PlayerController';
    var keyBindingClass = 'net/minecraft/client/settings/KeyBinding';
    var keyBindingHelperClass = 'net/fabricmc/fabric/api/client/keybinding/v1/KeyBindingHelper';
    function createFabricEvent(hostClass) {
      hostClass = hostClass || fabricEventClass;
      return {
        __javaObject: jr.ensureHostClass(hostClass),
        __hostClass: hostClass,
        __listeners: []
      };
    }
    var clientStartTickEvent = createFabricEvent();
    var clientEndTickEvent = createFabricEvent();
    var updraftEventClass = 'net/updraft/api/event/Event';
    var livingEntityJumpCallbackClass = 'net/updraft/api/event/LivingEntityJumpCallback';
    var livingEntityJumpContextClass = 'net/updraft/api/event/LivingEntityJumpContext';
    var updraftEventsClass = 'net/updraft/api/event/UpdraftEvents';
    var livingEntityJumpEvent = createFabricEvent(updraftEventClass);
    jr.registerHostClass(fabricEventClass, 'java/lang/Object');
    jr.registerHostClass(updraftEventClass, 'java/lang/Object');
    jr.registerHostClass(clientTickEventsClass, 'java/lang/Object');
    jr.registerHostClass(clientStartTickClass, 'java/lang/Object');
    jr.registerHostClass(clientEndTickClass, 'java/lang/Object');
    jr.registerHostClass(livingEntityJumpCallbackClass, 'java/lang/Object');
    jr.registerHostClass(livingEntityJumpContextClass, 'java/lang/Object');
    jr.registerHostClass(updraftEventsClass, 'java/lang/Object');
    jr.registerHostClass(minecraftClientClass, 'java/lang/Object');
    jr.registerHostClass(gameSettingsClass, 'java/lang/Object');
    jr.registerHostClass(playerControllerClass, 'java/lang/Object');
    jr.registerHostClass(keyBindingClass, 'java/lang/Object');
    jr.registerHostClass(keyBindingHelperClass, 'java/lang/Object');
    // A deliberately small, read-only Minecraft 1.14.4 client surface.
    // The hierarchy mirrors the real game classes so inherited calls resolve.
    var entityClass = 'net/minecraft/entity/Entity';
    var livingEntityClass = 'net/minecraft/entity/LivingEntity';
    var playerEntityClass = 'net/minecraft/entity/player/PlayerEntity';
    var abstractClientPlayerClass = 'net/minecraft/client/entity/player/AbstractClientPlayerEntity';
    var playerClass = 'net/minecraft/client/entity/player/ClientPlayerEntity';
    var worldBaseClass = 'net/minecraft/world/World';
    var worldClass = 'net/minecraft/client/world/ClientWorld';
    var textClass = 'net/minecraft/util/text/ITextComponent';
    var foodStatsClass = 'net/minecraft/util/FoodStats';
    var inventoryClass = 'net/minecraft/entity/player/PlayerInventory';
    var abilitiesClass = 'net/minecraft/entity/player/PlayerAbilities';
    var itemStackClass = 'net/minecraft/item/ItemStack';
    var clientSnapshot = null;
    var minecraftClient = {
      __javaObject: jr.ensureHostClass(minecraftClientClass),
      __hostClass: minecraftClientClass
    };
    jr.registerHostClass(entityClass, 'java/lang/Object');
    jr.registerHostClass(livingEntityClass, entityClass);
    jr.registerHostClass(playerEntityClass, livingEntityClass);
    jr.registerHostClass(abstractClientPlayerClass, playerEntityClass);
    jr.registerHostClass(playerClass, abstractClientPlayerClass);
    jr.registerHostClass(worldBaseClass, 'java/lang/Object');
    jr.registerHostClass(worldClass, worldBaseClass);
    jr.registerHostClass(textClass, 'java/lang/Object');
    jr.registerHostClass(foodStatsClass, 'java/lang/Object');
    jr.registerHostClass(inventoryClass, 'java/lang/Object');
    jr.registerHostClass(abilitiesClass, 'java/lang/Object');
    jr.registerHostClass(itemStackClass, 'java/lang/Object');
    jr.registerHostClass('net/minecraft/util/text/StringTextComponent', textClass);
    jr.registerHostMethod(minecraftClientClass, 'getInstance', '()Lnet/minecraft/client/Minecraft;', function () {
      return minecraftClient;
    });
    jr.registerHostField(playerEntityClass, 'inventory', 'Lnet/minecraft/entity/player/PlayerInventory;', function () {
      return { __javaObject: jr.ensureHostClass(inventoryClass), __hostClass: inventoryClass };
    });
    jr.registerHostField(playerEntityClass, 'abilities', 'Lnet/minecraft/entity/player/PlayerAbilities;', function () {
      return { __javaObject: jr.ensureHostClass(abilitiesClass), __hostClass: abilitiesClass };
    });
    jr.registerHostField(inventoryClass, 'currentItem', 'I', function () {
      return clientSnapshot ? clientSnapshot.selectedSlot : 0;
    });
    ['disableDamage', 'isFlying', 'allowFlying', 'isCreativeMode', 'allowEdit'].forEach(function (field) {
      jr.registerHostField(abilitiesClass, field, 'Z', function () {
        return !!(clientSnapshot && clientSnapshot.abilities && clientSnapshot.abilities[field]);
      });
    });
    jr.registerHostField(minecraftClientClass, 'gameSettings',
      'Lnet/minecraft/client/GameSettings;', function () {
        return { __javaObject: jr.ensureHostClass(gameSettingsClass), __hostClass: gameSettingsClass };
      });
    jr.registerHostField(minecraftClientClass, 'playerController',
      'Lnet/minecraft/client/multiplayer/PlayerController;', function () {
        return { __javaObject: jr.ensureHostClass(playerControllerClass), __hostClass: playerControllerClass };
      });
    var settingFields = {
      fov: 'D', gamma: 'D', renderDistanceChunks: 'I', framerateLimit: 'I',
      guiScale: 'I', thirdPersonView: 'I', hideGUI: 'Z', showDebugInfo: 'Z',
      vsync: 'Z', fullscreen: 'Z', viewBobbing: 'Z', fancyGraphics: 'Z',
      pauseOnLostFocus: 'Z', autoJump: 'Z', smoothCamera: 'Z',
      toggleSprintActive: 'Z', toggleSneakActive: 'Z'
    };
    Object.keys(settingFields).forEach(function (field) {
      jr.registerHostField(gameSettingsClass, field, settingFields[field], function () {
        return clientSnapshot && clientSnapshot.options ? clientSnapshot.options[field] : 0;
      });
    });
    var controllerMethods = {
      'isInCreativeMode()Z': 'creative',
      'isSpectatorMode()Z': 'spectator',
      'isNotCreative()Z': 'notCreative',
      'gameIsSurvivalOrAdventure()Z': 'survivalOrAdventure',
      'shouldDrawHUD()Z': 'shouldDrawHUD',
      'extendedReach()Z': 'extendedReach',
      'getIsHittingBlock()Z': 'hittingBlock',
      'getBlockReachDistance()F': 'blockReachDistance'
    };
    Object.keys(controllerMethods).forEach(function (signature) {
      var split = signature.indexOf('(');
      var name = signature.slice(0, split);
      var descriptor = signature.slice(split);
      var key = controllerMethods[signature];
      jr.registerHostMethod(playerControllerClass, name, descriptor, function () {
        var controller = clientSnapshot && clientSnapshot.options && clientSnapshot.options.controller;
        return controller && controller.available ? controller[key] : (descriptor === '()Z' ? false : 0);
      });
    });
    function getKeyState(keyCode) {
      return loader.keyStates[String(Number(keyCode))] || null;
    }
    function keyName(keyCode) {
      if (keyCode >= 65 && keyCode <= 90) return String.fromCharCode(keyCode);
      if (keyCode >= 48 && keyCode <= 57) return String.fromCharCode(keyCode);
      if (keyCode >= 290 && keyCode <= 314) return 'F' + (keyCode - 289);
      var names = { 32: 'SPACE', 256: 'ESC', 257: 'ENTER', 258: 'TAB',
        259: 'BACKSPACE', 260: 'INSERT', 261: 'DELETE', 262: 'RIGHT',
        263: 'LEFT', 264: 'DOWN', 265: 'UP', 340: 'LEFT SHIFT',
        341: 'LEFT CTRL', 342: 'LEFT ALT', 344: 'RIGHT SHIFT',
        345: 'RIGHT CTRL', 346: 'RIGHT ALT' };
      return names[keyCode] || 'KEY ' + keyCode;
    }
    function createKeyBinding(receiver, args) {
      var description = String(args[0] || '');
      var keyCode = Math.floor(Number(args[1]));
      var category = String(args[2] || 'key.categories.misc');
      receiver.__keyBinding = {
        description: description,
        keyCode: keyCode,
        defaultKeyCode: keyCode,
        category: category,
        pressed: false,
        pressTime: 0,
        modId: loader.currentMod ? loader.currentMod.id : null
      };
      loader.keyBindings.push(receiver);
      return receiver;
    }
    jr.registerHostMethod(keyBindingClass, '<init>',
      '(Ljava/lang/String;ILjava/lang/String;)V', function (receiver, args) {
        createKeyBinding(receiver, args);
      });
    jr.registerHostMethod(keyBindingClass, 'isKeyDown', '()Z', function (receiver) {
      return !!(receiver.__keyBinding && receiver.__keyBinding.pressed);
    });
    jr.registerHostMethod(keyBindingClass, 'isPressed', '()Z', function (receiver) {
      if (!receiver.__keyBinding || receiver.__keyBinding.pressTime <= 0) return false;
      receiver.__keyBinding.pressTime--;
      return true;
    });
    jr.registerHostMethod(keyBindingClass, 'getKeyDescription', '()Ljava/lang/String;', function (receiver) {
      return receiver.__keyBinding ? receiver.__keyBinding.description : '';
    });
    jr.registerHostMethod(keyBindingClass, 'getKeyCategory', '()Ljava/lang/String;', function (receiver) {
      return receiver.__keyBinding ? receiver.__keyBinding.category : 'key.categories.misc';
    });
    jr.registerHostMethod(keyBindingClass, 'getLocalizedName', '()Ljava/lang/String;', function (receiver) {
      return receiver.__keyBinding ? keyName(receiver.__keyBinding.keyCode) : 'UNKNOWN';
    });
    jr.registerHostMethod(keyBindingClass, 'getTranslationKey', '()Ljava/lang/String;', function (receiver) {
      return receiver.__keyBinding ? 'key.keyboard.' + keyName(receiver.__keyBinding.keyCode).toLowerCase().replace(/ /g, '.') : 'key.keyboard.unknown';
    });
    jr.registerHostMethod(keyBindingClass, 'isDefault', '()Z', function (receiver) {
      return !!(receiver.__keyBinding && receiver.__keyBinding.keyCode === receiver.__keyBinding.defaultKeyCode);
    });
    jr.registerHostMethod(keyBindingClass, 'isInvalid', '()Z', function (receiver) {
      return !receiver.__keyBinding || receiver.__keyBinding.keyCode < 0;
    });
    jr.registerHostMethod(keyBindingClass, 'matchesKey', '(II)Z', function (receiver, args) {
      return !!(receiver.__keyBinding && receiver.__keyBinding.keyCode === Number(args[0]));
    });
    jr.registerHostMethod(keyBindingClass, 'matchesMouseKey', '(I)Z', function () { return false; });
    jr.registerHostMethod(keyBindingHelperClass, 'registerKeyBinding',
      '(Lnet/minecraft/client/settings/KeyBinding;)Lnet/minecraft/client/settings/KeyBinding;',
      function (receiver, args) {
        var binding = args[0];
        if (!binding || !binding.__keyBinding) throw new TypeError('Expected a KeyBinding instance');
        if (loader.keyBindings.indexOf(binding) === -1) loader.keyBindings.push(binding);
        return binding;
      });
    loader.setKeyState = function (keyCode, pressed, repeat) {
      keyCode = Math.floor(Number(keyCode));
      if (!isFinite(keyCode)) return;
      var key = String(keyCode);
      var state = loader.keyStates[key] || (loader.keyStates[key] = { pressed: false });
      if (pressed) {
        if (!state.pressed && !repeat) {
          for (var i = 0; i < loader.keyBindings.length; i++) {
            var binding = loader.keyBindings[i].__keyBinding;
            if (binding && binding.keyCode === keyCode) binding.pressTime++;
          }
        }
        state.pressed = true;
      } else {
        state.pressed = false;
      }
      for (var j = 0; j < loader.keyBindings.length; j++) {
        var registered = loader.keyBindings[j].__keyBinding;
        if (registered && registered.keyCode === keyCode) registered.pressed = !!pressed;
      }
    };
    loader.clearKeyStates = function () {
      Object.keys(loader.keyStates).forEach(function (key) {
        loader.setKeyState(Number(key), false, false);
      });
    };
    function eventKeyCode(event) {
      var code = event && event.code || '';
      if (/^Key[A-Z]$/.test(code)) return code.charCodeAt(3);
      if (/^Digit[0-9]$/.test(code)) return code.charCodeAt(5);
      if (/^Numpad[0-9]$/.test(code)) return 320 + Number(code.slice(6));
      if (/^F([1-9]|1[0-9]|2[0-5])$/.test(code)) return 289 + Number(code.slice(1));
      var codes = {
        Space: 32, Escape: 256, Enter: 257, NumpadEnter: 335, Tab: 258,
        Backspace: 259, Insert: 260, Delete: 261, ArrowRight: 262,
        ArrowLeft: 263, ArrowDown: 264, ArrowUp: 265, PageUp: 266,
        PageDown: 267, Home: 268, End: 269, CapsLock: 280, NumLock: 282,
        ScrollLock: 281, Pause: 284, PrintScreen: 283, ShiftLeft: 340,
        ControlLeft: 341, AltLeft: 342, MetaLeft: 343, ShiftRight: 344,
        ControlRight: 345, AltRight: 346, MetaRight: 347, Minus: 45,
        Equal: 61, BracketLeft: 91, BracketRight: 93, Backslash: 92,
        Semicolon: 59, Quote: 39, Backquote: 96, Comma: 44,
        Period: 46, Slash: 47, NumpadAdd: 334, NumpadSubtract: 333,
        NumpadMultiply: 332, NumpadDivide: 331, NumpadDecimal: 330
      };
      if (Object.prototype.hasOwnProperty.call(codes, code)) return codes[code];
      var legacy = Number(event && event.keyCode);
      if (legacy >= 65 && legacy <= 90 || legacy >= 48 && legacy <= 57) return legacy;
      var legacyCodes = { 8: 259, 9: 258, 13: 257, 27: 256, 32: 32,
        16: 340, 17: 341, 18: 342, 37: 263, 38: 265, 39: 262, 40: 264 };
      if (legacy >= 112 && legacy <= 123) return 290 + legacy - 112;
      return legacyCodes[legacy] === undefined ? -1 : legacyCodes[legacy];
    }
    if (root.document && typeof root.addEventListener === 'function' && !loader.__keyboardBridgeInstalled) {
      loader.__keyboardBridgeInstalled = true;
      root.addEventListener('keydown', function (event) {
        var target = event && event.target;
        if (target && (/^(INPUT|TEXTAREA|SELECT)$/.test(target.tagName || '') || target.isContentEditable)) return;
        var keyCode = eventKeyCode(event);
        if (keyCode >= 0) loader.setKeyState(keyCode, true, !!event.repeat);
      });
      root.addEventListener('keyup', function (event) {
        var keyCode = eventKeyCode(event);
        if (keyCode >= 0) loader.setKeyState(keyCode, false, false);
      });
      root.addEventListener('blur', loader.clearKeyStates);
    }
    jr.registerHostField(minecraftClientClass, 'player',
      'Lnet/minecraft/client/entity/player/ClientPlayerEntity;', function () {
        if (!clientSnapshot || !clientSnapshot.playerName) return null;
        return {
          __javaObject: jr.ensureHostClass(playerClass),
          __hostClass: playerClass,
          __updraftPlayer: true
        };
      });
    jr.registerHostField(minecraftClientClass, 'world',
      'Lnet/minecraft/client/world/ClientWorld;', function () {
        if (!clientSnapshot || !clientSnapshot.inWorld) return null;
        return {
          __javaObject: jr.ensureHostClass(worldClass),
          __hostClass: worldClass
        };
      });
    jr.registerHostField(worldBaseClass, 'isRemote', 'Z', function () { return true; });
    jr.registerHostMethod(worldBaseClass, 'isRemote', '()Z', function () { return true; });
    jr.registerHostField(entityClass, 'posX', 'D', function () {
      return clientSnapshot ? clientSnapshot.x : 0;
    });
    jr.registerHostField(entityClass, 'posY', 'D', function () {
      return clientSnapshot ? clientSnapshot.y : 0;
    });
    jr.registerHostField(entityClass, 'posZ', 'D', function () {
      return clientSnapshot ? clientSnapshot.z : 0;
    });
    jr.registerHostField(entityClass, 'rotationYaw', 'F', function () {
      return clientSnapshot ? clientSnapshot.yaw : 0;
    });
    jr.registerHostField(entityClass, 'onGround', 'Z', function () {
      return !!(clientSnapshot && clientSnapshot.onGround);
    });
    jr.registerHostMethod(entityClass, 'getName', '()Lnet/minecraft/util/text/ITextComponent;', function () {
      return {
        __javaObject: jr.ensureHostClass(textClass),
        __hostClass: textClass,
        __text: clientSnapshot ? clientSnapshot.playerName : ''
      };
    });
    jr.registerHostMethod(textClass, 'getString', '()Ljava/lang/String;', function (receiver) {
      return receiver && receiver.__text ? receiver.__text : '';
    });
    jr.registerHostMethod(livingEntityClass, 'getHealth', '()F', function () {
      return clientSnapshot ? clientSnapshot.health : 0;
    });
    jr.registerHostMethod(livingEntityClass, 'isAlive', '()Z', function () {
      return !!(clientSnapshot && clientSnapshot.health > 0);
    });
    jr.registerHostMethod(entityClass, 'isSneaking', '()Z', function () {
      return !!(clientSnapshot && clientSnapshot.sneaking);
    });
    jr.registerHostMethod(entityClass, 'isSprinting', '()Z', function () {
      return !!(clientSnapshot && clientSnapshot.sprinting);
    });
    function createItemStack(slot) {
      var empty = !slot || slot.empty === true || Number(slot.count || 0) <= 0;
      return {
        __javaObject: jr.ensureHostClass(itemStackClass),
        __hostClass: itemStackClass,
        __empty: empty,
        __count: empty ? 0 : Math.max(0, Math.floor(Number(slot.count || 0))),
        __name: empty ? '' : String(slot.name || ''),
        __damage: empty ? 0 : Math.max(0, Math.floor(Number(slot.damage || 0))),
        __maxDamage: empty ? 0 : Math.max(0, Math.floor(Number(slot.maxDamage || 0))),
        __damageable: !empty && slot.damageable === true,
        __damaged: !empty && slot.damaged === true
      };
    }
    jr.registerHostMethod(livingEntityClass, 'getHeldItemMainhand', '()Lnet/minecraft/item/ItemStack;', function () {
      var slot = clientSnapshot && clientSnapshot.inventory[clientSnapshot.selectedSlot];
      return createItemStack(slot || {
        empty: !clientSnapshot || clientSnapshot.heldItemCount <= 0,
        count: clientSnapshot ? clientSnapshot.heldItemCount : 0,
        name: clientSnapshot ? clientSnapshot.heldItemName : ''
      });
    });
    jr.registerHostMethod(itemStackClass, 'isEmpty', '()Z', function (receiver) {
      return !receiver || receiver.__empty === true;
    });
    jr.registerHostMethod(itemStackClass, 'getCount', '()I', function (receiver) {
      return receiver && !receiver.__empty ? receiver.__count : 0;
    });
    jr.registerHostMethod(itemStackClass, 'getDamage', '()I', function (receiver) {
      return receiver && !receiver.__empty ? receiver.__damage : 0;
    });
    jr.registerHostMethod(itemStackClass, 'getMaxDamage', '()I', function (receiver) {
      return receiver && !receiver.__empty ? receiver.__maxDamage : 0;
    });
    jr.registerHostMethod(itemStackClass, 'isDamageable', '()Z', function (receiver) {
      return !!(receiver && !receiver.__empty && receiver.__damageable);
    });
    jr.registerHostMethod(itemStackClass, 'isDamaged', '()Z', function (receiver) {
      return !!(receiver && !receiver.__empty && receiver.__damaged);
    });
    jr.registerHostMethod(itemStackClass, 'getDisplayName', '()Lnet/minecraft/util/text/ITextComponent;', function (receiver) {
      return { __javaObject: jr.ensureHostClass(textClass), __hostClass: textClass,
        __text: receiver && !receiver.__empty ? receiver.__name : '' };
    });
    jr.registerHostMethod(inventoryClass, 'getCurrentItem', '()Lnet/minecraft/item/ItemStack;', function () {
      var slot = clientSnapshot && clientSnapshot.inventory[clientSnapshot.selectedSlot];
      return createItemStack(slot || null);
    });
    jr.registerHostMethod(inventoryClass, 'getSizeInventory', '()I', function () {
      return 41;
    });
    jr.registerHostMethod(inventoryClass, 'getStackInSlot', '(I)Lnet/minecraft/item/ItemStack;', function (receiver, args) {
      var index = Number(args[0]);
      if (!clientSnapshot || !Number.isInteger(index) || index < 0 || index >= clientSnapshot.inventory.length) {
        return createItemStack(null);
      }
      return createItemStack(clientSnapshot.inventory[index]);
    });
    jr.registerHostMethod(playerEntityClass, 'getFoodStats', '()Lnet/minecraft/util/FoodStats;', function () {
      return {
        __javaObject: jr.ensureHostClass(foodStatsClass),
        __hostClass: foodStatsClass
      };
    });
    jr.registerHostMethod(foodStatsClass, 'getFoodLevel', '()I', function () {
      return clientSnapshot ? clientSnapshot.foodLevel : 0;
    });
    jr.registerHostMethod(foodStatsClass, 'getSaturationLevel', '()F', function () {
      return clientSnapshot ? clientSnapshot.saturation : 0;
    });

    // The Fabric compatibility surface lives in 68-fabric.js so the loader can
    // stay focused on archive handling, dependency ordering and lifecycle. It
    // receives the loader and the already-created event helper so HUD events
    // share the same ownership and isolation rules as the tick events.
    var fabricCompat = null;
    if (typeof runtime.installFabricCompat === 'function') {
      fabricCompat = runtime.installFabricCompat(loader, jr, {
        createEvent: createFabricEvent,
        recordCrash: recordCrash
      });
    }
    loader.fabricCompat = fabricCompat;
    loader.dispatchHudRender = function (partialTicks) {
      if (!fabricCompat || typeof fabricCompat.dispatchHudRender !== 'function') return 0;
      return fabricCompat.dispatchHudRender(partialTicks);
    };

    function registerEventListener(receiver, args) {
      var listener = args[0];
      if (!listener || typeof listener !== 'object') {
        jr.throwJava('java/lang/IllegalArgumentException', 'Event listener must be an object');
      }
      receiver.__listeners.push({ listener: listener, mod: loader.currentMod });
    }
    jr.registerHostMethod(fabricEventClass, 'register', '(Ljava/lang/Object;)V', registerEventListener);
    jr.registerHostMethod(updraftEventClass, 'register', '(Ljava/lang/Object;)V', registerEventListener);
    jr.registerHostStaticField(clientTickEventsClass, 'START_CLIENT_TICK',
      'Lnet/fabricmc/fabric/api/event/Event;', clientStartTickEvent);
    jr.registerHostStaticField(clientTickEventsClass, 'END_CLIENT_TICK',
      'Lnet/fabricmc/fabric/api/event/Event;', clientEndTickEvent);
    jr.registerHostStaticField(updraftEventsClass, 'LIVING_ENTITY_JUMP',
      'Lnet/updraft/api/event/Event;', livingEntityJumpEvent);
    jr.registerHostMethod(livingEntityJumpContextClass, 'getEntityId', '()I', function (receiver) { return receiver.__jump.entityId; });
    jr.registerHostMethod(livingEntityJumpContextClass, 'getX', '()D', function (receiver) { return receiver.__jump.x; });
    jr.registerHostMethod(livingEntityJumpContextClass, 'getY', '()D', function (receiver) { return receiver.__jump.y; });
    jr.registerHostMethod(livingEntityJumpContextClass, 'getZ', '()D', function (receiver) { return receiver.__jump.z; });
    jr.registerHostMethod(livingEntityJumpContextClass, 'getYaw', '()F', function (receiver) { return receiver.__jump.yaw; });
    jr.registerHostMethod(livingEntityJumpContextClass, 'isSprinting', '()Z', function (receiver) { return receiver.__jump.sprinting; });


    function recordCrash(mod, error) {
      var message = error && error.message ? error.message : String(error);
      mod.status = 'crashed';
      mod.error = message;
      loader.crashes.push({ mod: mod.id, error: message });
    }

    function collectClasses(zip) {
      var classes = zip.entries.filter(function (entry) {
        return entry.name.slice(-6) === '.class';
      });
      if (classes.length > MAX_CLASSES_PER_MOD) {
        throw new Error('Mod exceeds the ' + MAX_CLASSES_PER_MOD + ' class-file limit');
      }
      var total = classes.reduce(function (sum, entry) { return sum + entry.size; }, 0);
      if (total > MAX_CLASS_BYTES_PER_MOD) {
        throw new Error('Mod class files exceed the 32 MiB limit');
      }
      return classes;
    }

    function parseClasses(zip) {
      var entries = collectClasses(zip);
      var parsed = [];
      var chain = Promise.resolve();
      entries.forEach(function (entry) {
        chain = chain.then(function () {
          return runtime.extractZipEntry(zip, entry).then(function (buffer) {
            var classFile;
            try {
              classFile = runtime.parseClassFile(buffer);
              if (typeof runtime.remapMinecraftClassNames === 'function') {
                classFile = runtime.remapMinecraftClassNames(classFile);
              }
            } catch (error) {
              throw new Error(entry.name + ': ' + error.message);
            }
            parsed.push({ entry: entry, classFile: classFile });
          });
        });
      });
      return chain.then(function () { return parsed; });
    }

    function checkDuplicateClasses(parsed) {
      var seen = Object.create(null);
      for (var i = 0; i < parsed.length; i++) {
        var name = parsed[i].classFile.name;
        if (seen[name]) throw new Error('JAR contains the class twice: ' + name);
        seen[name] = true;
        if (jr.classes[name]) {
          throw new Error('Duplicate class definition across mods: ' + name);
        }
      }
    }

    function findMetadataEntry(zip) {
      var matches = zip.entries.filter(function (entry) { return entry.name === 'fabric.mod.json'; });
      if (matches.length === 0) throw new Error('JAR does not contain a root fabric.mod.json');
      if (matches.length > 1) throw new Error('JAR contains more than one fabric.mod.json');
      if (matches[0].size > 1048576) throw new Error('fabric.mod.json exceeds the 1 MiB limit');
      return matches[0];
    }

    loader.addJar = function (input) {
      if (loader.lifecycle !== 'collecting') {
        return Promise.reject(new Error('Cannot add JARs after initialization has started'));
      }
      var addPromise = toArrayBuffer(input).then(function (buffer) {
        var zip = runtime.readZipDirectory(buffer);
        var metadataEntry = findMetadataEntry(zip);
        return runtime.extractZipEntry(zip, metadataEntry).then(function (metadataBuffer) {
          var metadata = runtime.parseMetadata(decodeUtf8(metadataBuffer, 'fabric.mod.json'));
          if (loader.byId[metadata.id]) {
            throw new Error('A mod with id "' + metadata.id + '" is already loaded');
          }
          if ((metadata.environment === 'server' && loader.environment === 'client') ||
              (metadata.environment === 'client' && loader.environment === 'server')) {
            var skipped = {
              id: metadata.id,
              metadata: metadata,
              status: 'skipped_environment',
              error: 'This mod is ' + metadata.environment + '-only',
              classes: [],
              entrypointsRun: [],
              classCount: 0,
              jar: buffer
            };
            loader.mods.push(skipped);
            loader.byId[metadata.id] = skipped;
            return skipped;
          }
          return runtime.loadMixinConfigs(zip, metadata.mixins, decodeUtf8,
            runtime.extractZipEntry).then(function (mixinConfigs) {
            return parseClasses(zip).then(function (parsed) {
              checkDuplicateClasses(parsed);
              var mixinPlans = [];
              mixinConfigs.forEach(function (config) {
                var names = config.mixins.slice();
                if (loader.environment === 'client') names = names.concat(config.client);
                else if (loader.environment === 'server') names = names.concat(config.server);
                names.forEach(function (name) {
                  var className = config.package ? config.package.split('.').join('/') + '/' + name : name;
                  var item = parsed.find(function (candidate) { return candidate.classFile.name === className; });
                  if (!item) {
                    // A missing mixin class is common when a mod ships a mixin
                    // for another Minecraft version. Skip it and keep the mod
                    // running instead of rejecting the whole JAR.
                    loader.mixinWarnings.push({ mod: metadata.id, message: 'Mixin class is missing: ' + className });
                    return;
                  }
                  var inspected = runtime.inspectMixinClass(item.classFile, config.path);
                   mixinPlans.push(Object.freeze({ className: inspected.className, configPath: inspected.configPath,
                     targets: inspected.targets, shadows: inspected.shadows, unsupportedMembers: inspected.unsupportedMembers, injectors: inspected.injectors, required: config.required, defaultRequire: config.defaultRequire }));
                });
              });
              var mod = {
                id: metadata.id,
                metadata: metadata,
                status: 'loaded',
                error: null,
                classes: [],
                mixinConfigs: mixinConfigs,
                mixinPlans: Object.freeze(mixinPlans),
                entrypointsRun: [],
                classCount: parsed.length,
                jar: buffer
              };
              parsed.forEach(function (item) {
                jr.addParsedClass(item.classFile, metadata.id);
                mod.classes.push(item.classFile.name);
                loader.classBytes += item.entry.size;
              });
              loader.mods.push(mod);
              loader.byId[mod.id] = mod;
              return mod;
            });
          });
        });
      });
      // Keep initialization aware of installs already in flight, without
      // turning an individual install failure into a loader-wide rejection.
      loader.pendingAdds.push(addPromise.then(function () {}, function () {}));
      return addPromise;
    };

    function dependencyVersion(id) {
      if (id === 'minecraft') return loader.minecraftVersion;
      if (id === 'fabricloader') return loader.loaderVersion;
      if (id === 'java') return loader.javaVersion;
      if (id === 'fabric' || id === 'fabric-api') return loader.fabricApiVersion;
      var mod = loader.byId[id];
      return mod ? mod.metadata.version : null;
    }

    function checkModDependencies(mod) {
      var depends = mod.metadata.depends || {};
      var ids = Object.keys(depends);
      for (var i = 0; i < ids.length; i++) {
        var id = ids[i];
        var version = dependencyVersion(id);
        if (version === null || version === undefined) {
          if (!isSpecialDependency(id)) {
            mod.status = 'missing_dependency';
            mod.error = 'Missing dependency: ' + id;
            return;
          }
          continue;
        }
        if (!satisfiesVersion(version, depends[id])) {
          mod.status = 'missing_dependency';
          mod.error = 'Requires ' + id + ' ' + JSON.stringify(depends[id]) + ' but ' + version + ' is available';
          return;
        }
      }
      var conflicts = mod.metadata.conflicts || null;
      if (conflicts) {
        var conflictIds = Object.keys(conflicts);
        for (var c = 0; c < conflictIds.length; c++) {
          var other = loader.byId[conflictIds[c]];
          if (other && other !== mod && satisfiesVersion(other.metadata.version, conflicts[conflictIds[c]])) {
            mod.status = 'conflict';
            mod.error = 'Conflicts with loaded mod ' + other.id;
            return;
          }
        }
      }

      // Fabric's "breaks" declarations are directional: this mod explicitly
      // declares which versions of another mod it cannot run alongside.
      var breaks = mod.metadata.breaks || null;
      if (breaks) {
        var brokenIds = Object.keys(breaks);
        for (var b = 0; b < brokenIds.length; b++) {
          var broken = loader.byId[brokenIds[b]];
          if (broken && broken !== mod && satisfiesVersion(broken.metadata.version, breaks[brokenIds[b]])) {
            mod.status = 'breaks_dependency';
            mod.error = 'Breaks loaded mod ' + broken.id;
            return;
          }
        }
      }
    }

    function orderMods() {
      var ordered = [];
      var visiting = Object.create(null);
      var visited = Object.create(null);
      function visit(mod, stack) {
        if (visited[mod.id]) return;
        if (visiting[mod.id]) {
          for (var s = 0; s < stack.length; s++) {
            var member = loader.byId[stack[s]];
            if (member && member.status === 'loaded') {
              member.status = 'dependency_cycle';
              member.error = 'Dependency cycle detected';
            }
          }
          return;
        }
        visiting[mod.id] = true;
        stack.push(mod.id);
        var depends = mod.metadata.depends || {};
        Object.keys(depends).forEach(function (id) {
          if (isSpecialDependency(id)) return;
          var target = loader.byId[id];
          if (target) visit(target, stack);
        });
        stack.pop();
        visiting[mod.id] = false;
        visited[mod.id] = true;
        if (mod.status === 'loaded') ordered.push(mod);
      }
      loader.mods.forEach(function (mod) {
        if (mod.status === 'loaded') visit(mod, []);
      });
      return ordered;
    }

    function invokeEntrypoint(mod, key, entry) {
      var adapter = entrypointAdapter(entry);
      if (adapter !== 'default') {
        throw new Error('Unsupported entrypoint adapter: ' + adapter);
      }
      var value = entrypointValue(entry);
      var className = toInternalName(value);
      var method = key === 'client' ? 'onInitializeClient' :
        (key === 'server' ? 'onInitializeServer' : 'onInitialize');
      var info = jr.classInfo(className);
      var expectedInterface = key === 'client' ? 'net/fabricmc/api/ClientModInitializer' :
        (key === 'server' ? 'net/fabricmc/api/DedicatedServerModInitializer' : 'net/fabricmc/api/ModInitializer');
      var implementsExpectedInterface = false;
      jr.walkHierarchy(info, function (current) {
        if (current.name === expectedInterface) {
          implementsExpectedInterface = true;
          return false;
        }
      });
      if (!implementsExpectedInterface) {
        throw new Error('Entrypoint ' + value + ' does not implement ' + expectedInterface.split('/').join('.'));
      }
      jr.initializeClass(info);
      if (!jr.findMethod(info, method, '()V')) {
        throw new Error('Entrypoint ' + value + ' is missing ' + method + '()V');
      }
      var previousMod = loader.currentMod;
      loader.currentMod = mod;
      try {
        var instance = jr.construct(className, '()V', []);
        jr.invokeVirtualByName(instance, method, '()V', []);
      } finally {
        loader.currentMod = previousMod;
      }
      mod.entrypointsRun.push({ key: key, value: value });
    }

    loader.initialize = function () {
      // Initialization is a one-way transition. Returning the same promise
      // makes concurrent and repeated calls safe and prevents entrypoints
      // from being invoked more than once.
      if (loader.initializePromise) return loader.initializePromise;
      loader.lifecycle = 'initializing';

      loader.initializePromise = Promise.all(loader.pendingAdds.slice()).then(function () {
        var allMixinPlans = [];
        loader.mods.forEach(function (mod) {
          if (mod.status === 'loaded' && mod.mixinPlans) allMixinPlans = allMixinPlans.concat(mod.mixinPlans);
        });
        loader.mixinDispatcher = runtime.createMixinDispatcher(jr, allMixinPlans, { continueOnError: true });
        // A mixin that cannot be applied is a warning, not a crash. The mod
        // still initializes; only the transformation is skipped.
        (loader.mixinDispatcher.errors || []).forEach(function (mixinError) {
          loader.mixinWarnings.push({ mod: null, message: mixinError.message });
        });
        loader.dispatchMixinInjections = function (targetClass, targetMethod, targetDescriptor, point, targetArgs) {
          return loader.mixinDispatcher.dispatch(targetClass, targetMethod, targetDescriptor, point, targetArgs);
        };
        runtime.activeModLoader = loader;
        runtime.dispatchMixinInjections = loader.dispatchMixinInjections;
        loader.mods.forEach(function (mod) {
          if (mod.status === 'loaded') checkModDependencies(mod);
        });
        var ordered = orderMods();
        ordered.forEach(function (mod) {
          if (mod.status !== 'loaded') return;

          // A dependency can be present and version-compatible but still fail
          // during its own initialization. Never start dependants in that case.
          var dependsOn = mod.metadata.depends || {};
          var failedDependency = null;
          Object.keys(dependsOn).some(function (id) {
            if (isSpecialDependency(id)) return false;
            var dependency = loader.byId[id];
            if (!dependency || dependency.status !== 'initialized') {
              failedDependency = id;
              return true;
            }
            return false;
          });
          if (failedDependency) {
            mod.status = 'dependency_failed';
            mod.error = 'Dependency ' + failedDependency + ' did not initialize';
            return;
          }

          var entrypoints = mod.metadata.entrypoints || {};
          var keys = loader.environment === 'server' ? ['main', 'server'] : ['main', 'client'];
          try {
            for (var k = 0; k < keys.length; k++) {
              var entries = entrypoints[keys[k]];
              if (!entries) continue;
              for (var e = 0; e < entries.length; e++) {
                invokeEntrypoint(mod, keys[k], entries[e]);
              }
            }
            mod.status = 'initialized';
          } catch (error) {
            recordCrash(mod, error);
          }
        });
        loader.lifecycle = 'initialized';
        return loader.getMods();
      }, function (error) {
        loader.lifecycle = 'failed';
        throw error;
      });

      return loader.initializePromise;
    };

    loader.getMods = function () {
      return loader.mods.map(function (mod) {
        return {
          id: mod.id,
          name: mod.metadata.name || mod.id,
          version: mod.metadata.version,
          environment: mod.metadata.environment,
          status: mod.status,
          error: mod.error,
          classCount: mod.classCount,
          entrypoints: mod.entrypointsRun.slice()
        };
      });
    };

    loader.dispatchClientTick = function (phase) {
      if (loader.lifecycle !== 'initialized') return 0;
      var isStart = phase === 'start';
      var event = isStart ? clientStartTickEvent : clientEndTickEvent;
      var callback = isStart ? 'onStartTick' : 'onEndTick';
      var listeners = event.__listeners.slice();
      var client = {
        __javaObject: jr.ensureHostClass(minecraftClientClass),
        __hostClass: minecraftClientClass
      };
      var invoked = 0;
      for (var i = 0; i < listeners.length; i++) {
        var registration = listeners[i];
        if (!registration.mod || registration.mod.status !== 'initialized') continue;
        try {
          jr.invokeVirtualByName(registration.listener, callback,
            '(Lnet/minecraft/client/Minecraft;)V', [client]);
          invoked++;
        } catch (error) {
          recordCrash(registration.mod, error);
        }
      }
      return invoked;
    };

    loader.dispatchLivingEntityJump = function (context) {
      if (loader.lifecycle !== 'initialized') return true;
      context = context || {};
      var snapshot = {
        entityId: Math.floor(Number(context.entityId || 0)),
        x: Number(context.x || (context.position && context.position.x) || 0),
        y: Number(context.y || (context.position && context.position.y) || 0),
        z: Number(context.z || (context.position && context.position.z) || 0),
        yaw: Number(context.yaw || 0),
        sprinting: context.sprinting === true
      };
      var javaContext = {
        __javaObject: jr.ensureHostClass(livingEntityJumpContextClass),
        __hostClass: livingEntityJumpContextClass,
        __jump: snapshot
      };
      var listeners = livingEntityJumpEvent.__listeners.slice();
      var allowed = true;
      for (var i = 0; i < listeners.length; i++) {
        var registration = listeners[i];
        if (!registration.mod || registration.mod.status !== 'initialized') continue;
        try {
          var callbackResult = jr.invokeVirtualByName(registration.listener, 'onJump',
            '(Lnet/updraft/api/event/LivingEntityJumpContext;)Z', [javaContext]);
          // Interpreted Java boolean returns use JVM int values (0/1).
          if (callbackResult === false || callbackResult === 0) {
            allowed = false;
          }
        } catch (error) {
          recordCrash(registration.mod, error);
        }
      }
      return allowed;
    };

    loader.setClientSnapshot = function (snapshot) {
      if (snapshot === null || snapshot === undefined) {
        clientSnapshot = null;
        return;
      }
      if (typeof snapshot !== 'object') throw new TypeError('Client snapshot must be an object');
      var inventory = Array.isArray(snapshot.inventory) ? snapshot.inventory.slice(0, 41).map(function (slot) {
        slot = slot && typeof slot === 'object' ? slot : {};
        var count = Math.max(0, Math.floor(Number(slot.count || 0)));
        return {
          empty: slot.empty === true || count <= 0,
          count: count,
          name: String(slot.name || ''),
          damage: Math.max(0, Math.floor(Number(slot.damage || 0))),
          maxDamage: Math.max(0, Math.floor(Number(slot.maxDamage || 0))),
          damageable: slot.damageable === true,
          damaged: slot.damaged === true
        };
      }) : [];
      var selectedSlot = Math.max(0, Math.min(8, Math.floor(Number(snapshot.selectedSlot || 0))));
      if (!Array.isArray(snapshot.inventory) && Number(snapshot.heldItemCount || 0) > 0) {
        inventory[selectedSlot] = {
          empty: false,
          count: Math.max(0, Math.floor(Number(snapshot.heldItemCount || 0))),
          name: String(snapshot.heldItemName || '')
        };
      }
      while (inventory.length < 41) inventory.push({ empty: true, count: 0, name: '' });
      clientSnapshot = {
        playerName: snapshot.playerName == null ? '' : String(snapshot.playerName),
        health: Number(snapshot.health || 0),
        x: Number(snapshot.x || 0),
        y: Number(snapshot.y || 0),
        z: Number(snapshot.z || 0),
        yaw: Number(snapshot.yaw || 0),
        onGround: snapshot.onGround === true,
        foodLevel: Math.max(0, Math.min(20, Math.floor(Number(snapshot.foodLevel || 0)))),
        saturation: Math.max(0, Number(snapshot.saturation || 0)),
        selectedSlot: selectedSlot,
        heldItemName: String(snapshot.heldItemName || ''),
        heldItemCount: Math.max(0, Math.floor(Number(snapshot.heldItemCount || 0))),
        inventory: inventory,
        sprinting: snapshot.sprinting === true,
        sneaking: snapshot.sneaking === true,
        abilities: snapshot.abilities || {},
        inWorld: snapshot.inWorld === true,
        options: snapshot.options && typeof snapshot.options === 'object' ? snapshot.options : {}
      };
    };

    loader.getCrashes = function () { return loader.crashes.slice(); };

    return loader;
  };

  /**
   * Loads a list of `{ id, bytes }` JARs into one shared sandbox, skips JARs
   * that fail to parse and resolves with the mod status list plus crashes.
   */
  runtime.createModLoaderFromJars = function (jars, options) {
    var loader = runtime.createModLoader(options);
    var failures = [];
    var chain = Promise.resolve();
    (jars || []).forEach(function (jar) {
      chain = chain.then(function () {
        var bytes = jar && jar.bytes !== undefined ? jar.bytes : jar;
        var id = jar && jar.id ? jar.id : '(unknown)';
        return loader.addJar(bytes).catch(function (error) {
          failures.push({ mod: id, error: error.message });
        });
      });
    });
    return chain.then(function () {
      return loader.initialize();
    }).then(function (mods) {
      // Point every live game hook at the newly initialized sandbox. Without
      // this, installing a JAR after startup would update the menu but leave
      // Minecraft dispatching to the previous loader.
      runtime.lastModLoader = loader;
      runtime.activeModLoader = loader;
      runtime.dispatchLivingEntityJump = function (context) {
        return loader.dispatchLivingEntityJump(context);
      };
      runtime.dispatchFabricClientTick = function (phase) {
        return loader.dispatchClientTick(phase);
      };
      runtime.dispatchHudRender = function (partialTicks) {
        return loader.dispatchHudRender(partialTicks);
      };
      runtime.dispatchMixinInjections = function (targetClass, targetMethod, targetDescriptor, point, targetArgs) {
        return loader.dispatchMixinInjections(targetClass, targetMethod, targetDescriptor, point, targetArgs);
      };
      return {
        mods: mods,
        crashes: loader.getCrashes().concat(failures),
        loader: loader
      };
    });
  };
})();

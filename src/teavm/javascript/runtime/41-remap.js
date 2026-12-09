(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  // Real Fabric 1.14.4 JARs are compiled against Yarn *intermediary* names such
  // as net/minecraft/class_2960. This client and the sandbox host bindings use
  // readable names, so every Minecraft class reference has to be translated
  // before a mod class is registered.
  //
  // The client does not use a single standard namespace: it is mostly Yarn
  // ("Identifier", "PlayerEntity") with a handful of MCP/Mojang-style names
  // ("Minecraft", "GameSettings", "PlayerController"). This table therefore
  // maps the intermediary name to the exact name the sandbox exposes, and only
  // covers the Minecraft surface the sandbox actually implements. Unmapped
  // intermediary classes keep their original name and fail loudly with
  // NoClassDefFoundError, which is the accurate result for an unsupported API.
  var INTERMEDIARY_CLASS_ALIASES = {
    'net/minecraft/class_2248': 'net/minecraft/block/Block',
    'net/minecraft/class_2248$class_2251': 'net/minecraft/block/Block$Settings',
    'net/minecraft/class_3614': 'net/minecraft/block/Material',
    'net/minecraft/class_742': 'net/minecraft/client/entity/player/AbstractClientPlayerEntity',
    'net/minecraft/class_746': 'net/minecraft/client/entity/player/ClientPlayerEntity',
    'net/minecraft/class_315': 'net/minecraft/client/GameSettings',
    'net/minecraft/class_310': 'net/minecraft/client/Minecraft',
    'net/minecraft/class_636': 'net/minecraft/client/multiplayer/PlayerController',
    'net/minecraft/class_304': 'net/minecraft/client/settings/KeyBinding',
    'net/minecraft/class_638': 'net/minecraft/client/world/ClientWorld',
    'net/minecraft/class_1297': 'net/minecraft/entity/Entity',
    'net/minecraft/class_1309': 'net/minecraft/entity/LivingEntity',
    'net/minecraft/class_1702': 'net/minecraft/entity/player/HungerManager',
    'net/minecraft/class_1656': 'net/minecraft/entity/player/PlayerAbilities',
    'net/minecraft/class_1657': 'net/minecraft/entity/player/PlayerEntity',
    'net/minecraft/class_1661': 'net/minecraft/entity/player/PlayerInventory',
    'net/minecraft/class_1792': 'net/minecraft/item/Item',
    'net/minecraft/class_1814': 'net/minecraft/item/Item$Rarity',
    'net/minecraft/class_1792$class_1793': 'net/minecraft/item/Item$Settings',
    'net/minecraft/class_1761': 'net/minecraft/item/ItemGroup',
    'net/minecraft/class_1799': 'net/minecraft/item/ItemStack',
    'net/minecraft/class_2498': 'net/minecraft/sound/BlockSoundGroup',
    'net/minecraft/class_3414': 'net/minecraft/sound/SoundEvent',
    'net/minecraft/class_2350': 'net/minecraft/util/Direction',
    'net/minecraft/class_2960': 'net/minecraft/util/Identifier',
    'net/minecraft/class_2378': 'net/minecraft/util/registry/Registry',
    'net/minecraft/class_2561': 'net/minecraft/util/text/ITextComponent',
    'net/minecraft/class_2585': 'net/minecraft/util/text/StringTextComponent',
    'net/minecraft/class_1937': 'net/minecraft/world/World',
    'net/minecraft/class_155': 'net/minecraft/SharedConstants',
    'com/mojang/bridge/game/GameVersion': 'net/minecraft/GameVersion'
  };
  runtime.INTERMEDIARY_CLASS_ALIASES = INTERMEDIARY_CLASS_ALIASES;

  function remapInternalName(name, map) {
    if (typeof name !== 'string') return name;
    // CONSTANT_Class also encodes array types, e.g. [Lnet/minecraft/class_2960;.
    if (name.charAt(0) === '[') return remapDescriptor(name, map);
    return Object.prototype.hasOwnProperty.call(map, name) ? map[name] : name;
  }

  function remapDescriptor(descriptor, map) {
    if (typeof descriptor !== 'string' || descriptor.indexOf('L') === -1) return descriptor;
    return descriptor.replace(/L([^;]+);/g, function (match, name) {
      return Object.prototype.hasOwnProperty.call(map, name) ? 'L' + map[name] + ';' : match;
    });
  }

  function remapAnnotations(annotations, repointDescriptor) {
    if (!annotations || annotations.length === 0) return annotations;
    return annotations.map(function (annotation) {
      return remapAnnotation(annotation, repointDescriptor);
    });
  }

  function remapAnnotation(annotation, repointDescriptor) {
    return {
      descriptor: repointDescriptor(annotation.descriptor),
      values: (annotation.values || []).map(function (pair) {
        return { name: pair.name, value: remapElementValue(pair.value, repointDescriptor) };
      })
    };
  }

  function remapElementValue(value, repointDescriptor) {
    if (!value || typeof value !== 'object') return value;
    if (value.tag === 'c') {
      return { tag: 'c', constantIndex: repointDescriptor(value.constantIndex) };
    }
    if (value.tag === 'e') {
      return { tag: 'e', typeName: repointDescriptor(value.typeName), constantName: value.constantName };
    }
    if (value.tag === '@') {
      return { tag: '@', annotation: remapAnnotation(value.annotation, repointDescriptor) };
    }
    if (value.tag === '[') {
      return { tag: '[', values: (value.values || []).map(function (item) {
        return remapElementValue(item, repointDescriptor);
      }) };
    }
    return value;
  }

  /**
   * Returns a copy of a parsed class file with every Minecraft class reference
   * translated from intermediary names to the names the sandbox exposes.
   *
   * Constant-pool indices are preserved. Changed UTF-8 values are appended to
   * the pool instead of mutating shared entries, so a string literal that
   * happens to share its pool entry with a descriptor is never corrupted.
   */
  runtime.remapClassFileNames = function (classFile, map) {
    if (!classFile || !classFile.constantPool) throw new TypeError('Expected a parsed class file');
    map = map || INTERMEDIARY_CLASS_ALIASES;
    var originalPoolLength = classFile.constantPool.length;
    var cp = classFile.constantPool.slice();

    function addUtf8(value) {
      cp.push({ tag: 1, value: value });
      return cp.length - 1;
    }
    function remapDescriptorString(descriptor) {
      return remapDescriptor(descriptor, map);
    }
    function descriptorText(index) {
      var entry = cp[index];
      if (!entry) throw new Error('Invalid descriptor constant pool reference ' + index);
      if (entry.tag === 1) return entry.value;
      // Some producers point a descriptor at a CONSTANT_Class whose name is
      // the descriptor string. Follow it instead of rejecting the class.
      if (entry.tag === 7) {
        var inner = cp[entry.index];
        if (inner && inner.tag === 1) return inner.value;
      }
      throw new Error('Invalid descriptor constant pool reference ' + index);
    }
    function repointDescriptor(index) {
      // Annotation descriptors and enum type names are descriptor strings,
      // while element-value class references are constant-pool indices.
      if (typeof index === 'string') return remapDescriptorString(index);
      var original = descriptorText(index);
      var remapped = remapDescriptorString(original);
      return remapped === original ? index : addUtf8(remapped);
    }

    for (var i = 1; i < originalPoolLength; i++) {
      var entry = cp[i];
      if (!entry) continue;
      if (entry.tag === 7) {
        var classUtf8 = cp[entry.index];
        if (!classUtf8 || classUtf8.tag !== 1) {
          throw new Error('Invalid class name constant pool reference ' + entry.index);
        }
        var remappedName = remapInternalName(classUtf8.value, map);
        if (remappedName !== classUtf8.value) {
          cp[i] = { tag: 7, index: addUtf8(remappedName) };
        }
      } else if (entry.tag === 12) {
        cp[i] = { tag: 12, first: entry.first, second: repointDescriptor(entry.second) };
      } else if (entry.tag === 16) {
        cp[i] = { tag: 16, index: repointDescriptor(entry.index) };
      }
    }

    function remapMember(member) {
      var remapped = {
        access: member.access,
        name: member.name,
        descriptor: remapDescriptorString(member.descriptor),
        attributes: member.attributes,
        annotations: remapAnnotations(member.annotations, repointDescriptor),
        constantValue: member.constantValue,
        code: member.code
      };
      return remapped;
    }

    return Object.freeze({
      minorVersion: classFile.minorVersion,
      majorVersion: classFile.majorVersion,
      access: classFile.access,
      name: classFile.name,
      superName: remapInternalName(classFile.superName, map),
      interfaces: Object.freeze(classFile.interfaces.map(function (name) {
        return remapInternalName(name, map);
      })),
      thisClassIndex: classFile.thisClassIndex,
      superClassIndex: classFile.superClassIndex,
      annotations: Object.freeze(remapAnnotations(classFile.annotations, repointDescriptor)),
      constantPool: Object.freeze(cp),
      fields: Object.freeze(classFile.fields.map(remapMember)),
      methods: Object.freeze(classFile.methods.map(remapMember)),
      attributes: classFile.attributes,
      bootstrapMethods: classFile.bootstrapMethods
    });
  };

  runtime.remapMinecraftClassNames = function (classFile) {
    return runtime.remapClassFileNames(classFile, INTERMEDIARY_CLASS_ALIASES);
  };
})();

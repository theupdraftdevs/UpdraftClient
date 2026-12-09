(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  /**
   * Installs the Fabric-facing compatibility surface used by installed mods.
   *
   * This is a deliberately small object model, not a reimplementation of
   * Minecraft. It covers the initialization-time APIs that simple client mods
   * commonly touch:
   *
   *   - FabricLoader / ModContainer / ModMetadata / Version
   *   - Identifier and the generic Registry
   *   - Item, Item.Settings, ItemGroup, Block, Block.Settings, SoundEvent
   *   - a no-op MatrixStack and the HudRenderCallback event
   *   - a sandboxed in-memory Path / Files / File view for config files
   *
   * Anything outside this surface still fails loudly with
   * NoSuchMethodError/NoSuchFieldError, which the loader records as a mod
   * crash. Nothing here exposes live Minecraft objects.
   */
  runtime.installFabricCompat = function (loader, jr, helpers) {
    helpers = helpers || {};
    var createEvent = helpers.createEvent || function () {
      return {
        __javaObject: jr.ensureHostClass('net/fabricmc/fabric/api/event/Event'),
        __hostClass: 'net/fabricmc/fabric/api/event/Event',
        __listeners: []
      };
    };
    var recordCrash = helpers.recordCrash || function (mod, error) {
      var message = error && error.message ? error.message : String(error);
      if (mod) {
        mod.status = 'crashed';
        mod.error = message;
      }
      loader.crashes.push({ mod: mod ? mod.id : '(loader)', error: message });
    };

    function hostObject(className, fields) {
      var object = {
        __javaObject: jr.ensureHostClass(className),
        __hostClass: className
      };
      if (fields) {
        Object.keys(fields).forEach(function (key) { object[key] = fields[key]; });
      }
      return object;
    }
    function javaString(value) {
      return value === null || value === undefined ? null : String(value);
    }
    function bool(value) {
      return value ? true : false;
    }

    /* -------------------------------------------------------------------
     * Sandboxed in-memory file system
     * ------------------------------------------------------------------- */

    var fileSystem = Object.create(null);

    function normalizePath(value) {
      var text = String(value === null || value === undefined ? '' : value).replace(/\\/g, '/');
      var absolute = text.charAt(0) === '/';
      var parts = [];
      text.split('/').forEach(function (part) {
        if (!part || part === '.') return;
        if (part === '..') {
          if (parts.length && parts[parts.length - 1] !== '..') parts.pop();
          else if (!absolute) parts.push('..');
          return;
        }
        parts.push(part);
      });
      var joined = parts.join('/');
      if (absolute) return '/' + joined;
      return joined || '.';
    }

    function resolvePath(base, child) {
      var text = String(child === null || child === undefined ? '' : child).replace(/\\/g, '/');
      if (text.charAt(0) === '/') return normalizePath(text);
      var parent = normalizePath(base);
      if (parent === '.') return normalizePath(text);
      return normalizePath(parent.replace(/\/$/, '') + '/' + text);
    }

    function pathText(value) {
      if (value && typeof value === 'object' && typeof value.__path === 'string') return value.__path;
      return normalizePath(javaString(value));
    }

    function pathObject(value) {
      return hostObject('java/nio/file/Path', { __path: pathText(value) });
    }

    function parentPath(value) {
      var text = pathText(value);
      if (text === '/' || text === '.') return null;
      var index = text.lastIndexOf('/');
      if (index <= 0) return text.charAt(0) === '/' ? '/' : '.';
      return text.slice(0, index);
    }

    function fileName(value) {
      var text = pathText(value);
      if (text === '/' || text === '.') return null;
      var index = text.lastIndexOf('/');
      return index === -1 ? text : text.slice(index + 1);
    }

    fileSystem['/'] = { kind: 'dir' };
    fileSystem['/config'] = { kind: 'dir' };
    fileSystem['/mods'] = { kind: 'dir' };

    function ensureDirectory(path) {
      var text = normalizePath(path);
      if (text === '/' || text === '.') return;
      var parts = text.split('/').filter(function (part) { return part.length > 0; });
      var current = text.charAt(0) === '/' ? '' : '.';
      for (var i = 0; i < parts.length; i++) {
        current = current === '' ? '/' + parts[i] : (current === '.' ? parts[i] : current + '/' + parts[i]);
        if (!fileSystem[current]) fileSystem[current] = { kind: 'dir' };
      }
    }

    function writeFile(path, bytes) {
      var text = normalizePath(path);
      var parent = parentPath(text);
      if (parent) ensureDirectory(parent);
      fileSystem[text] = { kind: 'file', data: bytes };
    }

    function readFile(path) {
      var entry = fileSystem[normalizePath(path)];
      return entry && entry.kind === 'file' ? entry.data : null;
    }

    function byteArray(bytes) {
      var array = jr.newArray('[B', bytes.length);
      for (var i = 0; i < bytes.length; i++) array.data[i] = bytes[i] & 0xff;
      return array;
    }

    function bytesFromJavaArray(value) {
      if (!value || !value.__javaArray) return new Uint8Array(0);
      var result = new Uint8Array(value.data.length);
      for (var i = 0; i < value.data.length; i++) result[i] = value.data[i] & 0xff;
      return result;
    }

    /* -------------------------------------------------------------------
     * java.nio.file.Path / Paths / Files and java.io.File
     * ------------------------------------------------------------------- */

    var PATH = 'java/nio/file/Path';
    jr.registerHostClass(PATH, 'java/lang/Object');
    jr.registerHostInterfaces(PATH, ['java/lang/Comparable']);
    jr.registerHostMethod(PATH, 'toString', '()Ljava/lang/String;', function (receiver) {
      return pathText(receiver);
    });
    jr.registerHostMethod(PATH, 'getFileName', '()Ljava/nio/file/Path;', function (receiver) {
      var name = fileName(receiver);
      return name === null ? null : pathObject(name);
    });
    jr.registerHostMethod(PATH, 'getParent', '()Ljava/nio/file/Path;', function (receiver) {
      var parent = parentPath(receiver);
      return parent === null ? null : pathObject(parent);
    });
    jr.registerHostMethod(PATH, 'resolve', '(Ljava/lang/String;)Ljava/nio/file/Path;', function (receiver, args) {
      return pathObject(resolvePath(pathText(receiver), javaString(args[0])));
    });
    jr.registerHostMethod(PATH, 'resolve', '(Ljava/nio/file/Path;)Ljava/nio/file/Path;', function (receiver, args) {
      return pathObject(resolvePath(pathText(receiver), pathText(args[0])));
    });
    jr.registerHostMethod(PATH, 'resolveSibling', '(Ljava/lang/String;)Ljava/nio/file/Path;', function (receiver, args) {
      var parent = parentPath(receiver);
      return pathObject(resolvePath(parent === null ? '.' : parent, javaString(args[0])));
    });
    jr.registerHostMethod(PATH, 'toAbsolutePath', '()Ljava/nio/file/Path;', function (receiver) {
      return pathObject(pathText(receiver));
    });
    jr.registerHostMethod(PATH, 'normalize', '()Ljava/nio/file/Path;', function (receiver) {
      return pathObject(pathText(receiver));
    });
    jr.registerHostMethod(PATH, 'getNameCount', '()I', function (receiver) {
      var text = pathText(receiver);
      if (text === '/' || text === '.') return 0;
      return text.split('/').filter(function (part) { return part.length > 0; }).length;
    });
    jr.registerHostMethod(PATH, 'getName', '(I)Ljava/nio/file/Path;', function (receiver, args) {
      var text = pathText(receiver);
      var parts = text.split('/').filter(function (part) { return part.length > 0; });
      var index = runtime.javaTypes.toInt(args[0]);
      if (index < 0 || index >= parts.length) {
        jr.throwJava('java/lang/IndexOutOfBoundsException', String(index));
      }
      return pathObject(parts[index]);
    });
    jr.registerHostMethod(PATH, 'startsWith', '(Ljava/nio/file/Path;)Z', function (receiver, args) {
      var left = pathText(receiver);
      var right = pathText(args[0]);
      return bool(left === right || left.indexOf(right.replace(/\/$/, '') + '/') === 0);
    });
    jr.registerHostMethod(PATH, 'startsWith', '(Ljava/lang/String;)Z', function (receiver, args) {
      var left = pathText(receiver);
      var right = normalizePath(javaString(args[0]));
      return bool(left === right || left.indexOf(right.replace(/\/$/, '') + '/') === 0);
    });
    jr.registerHostMethod(PATH, 'endsWith', '(Ljava/nio/file/Path;)Z', function (receiver, args) {
      var left = pathText(receiver);
      var right = pathText(args[0]);
      return bool(left === right || left.slice(-(right.length + 1)) === '/' + right);
    });
    jr.registerHostMethod(PATH, 'equals', '(Ljava/lang/Object;)Z', function (receiver, args) {
      return bool(args[0] && typeof args[0].__path === 'string' && pathText(args[0]) === pathText(receiver));
    });
    jr.registerHostMethod(PATH, 'hashCode', '()I', function (receiver) {
      return jr.stringHash(pathText(receiver));
    });
    jr.registerHostMethod(PATH, 'toFile', '()Ljava/io/File;', function (receiver) {
      return fileObject(pathText(receiver));
    });

    jr.registerHostClass('java/nio/file/Paths', 'java/lang/Object');
    jr.registerHostMethod('java/nio/file/Paths', 'get',
      '(Ljava/lang/String;[Ljava/lang/String;)Ljava/nio/file/Path;', function (receiver, args) {
        var text = javaString(args[0]).replace(/\\/g, '/');
        var parts = args.length > 1 && args[1] && args[1].__javaArray ? args[1].data : [];
        for (var i = 0; i < parts.length; i++) {
          text = text.replace(/\/$/, '') + '/' + javaString(parts[i]);
        }
        return pathObject(text);
      });

    var FILES = 'java/nio/file/Files';
    jr.registerHostClass(FILES, 'java/lang/Object');
    jr.registerHostMethod(FILES, 'exists',
      '(Ljava/nio/file/Path;[Ljava/nio/file/LinkOption;)Z', function (receiver, args) {
        return bool(!!fileSystem[pathText(args[0])]);
      });
    jr.registerHostMethod(FILES, 'exists', '(Ljava/nio/file/Path;)Z', function (receiver, args) {
      return bool(!!fileSystem[pathText(args[0])]);
    });
    jr.registerHostMethod(FILES, 'notExists',
      '(Ljava/nio/file/Path;[Ljava/nio/file/LinkOption;)Z', function (receiver, args) {
        return bool(!fileSystem[pathText(args[0])]);
      });
    jr.registerHostMethod(FILES, 'isDirectory',
      '(Ljava/nio/file/Path;[Ljava/nio/file/LinkOption;)Z', function (receiver, args) {
        var entry = fileSystem[pathText(args[0])];
        return bool(!!entry && entry.kind === 'dir');
      });
    jr.registerHostMethod(FILES, 'isRegularFile',
      '(Ljava/nio/file/Path;[Ljava/nio/file/LinkOption;)Z', function (receiver, args) {
        var entry = fileSystem[pathText(args[0])];
        return bool(!!entry && entry.kind === 'file');
      });
    jr.registerHostMethod(FILES, 'createDirectory',
      '(Ljava/nio/file/Path;[Ljava/nio/file/attribute/FileAttribute;)Ljava/nio/file/Path;', function (receiver, args) {
        var text = pathText(args[0]);
        if (fileSystem[text]) {
          jr.throwJava('java/nio/file/FileAlreadyExistsException', text);
        }
        ensureDirectory(text);
        return pathObject(text);
      });
    jr.registerHostMethod(FILES, 'createDirectories',
      '(Ljava/nio/file/Path;[Ljava/nio/file/attribute/FileAttribute;)Ljava/nio/file/Path;', function (receiver, args) {
        ensureDirectory(pathText(args[0]));
        return pathObject(args[0]);
      });
    jr.registerHostMethod(FILES, 'deleteIfExists', '(Ljava/nio/file/Path;)Z', function (receiver, args) {
      var text = pathText(args[0]);
      if (!fileSystem[text]) return false;
      delete fileSystem[text];
      return true;
    });
    jr.registerHostMethod(FILES, 'delete', '(Ljava/nio/file/Path;)V', function (receiver, args) {
      var text = pathText(args[0]);
      if (!fileSystem[text]) jr.throwJava('java/nio/file/NoSuchFileException', text);
      delete fileSystem[text];
      return undefined;
    });
    jr.registerHostMethod(FILES, 'size', '(Ljava/nio/file/Path;)J', function (receiver, args) {
      var entry = fileSystem[pathText(args[0])];
      if (!entry || entry.kind !== 'file') jr.throwJava('java/nio/file/NoSuchFileException', pathText(args[0]));
      return BigInt(entry.data.length);
    });
    jr.registerHostMethod(FILES, 'readAllBytes', '(Ljava/nio/file/Path;)[B', function (receiver, args) {
      var data = readFile(pathText(args[0]));
      if (data === null) jr.throwJava('java/nio/file/NoSuchFileException', pathText(args[0]));
      return byteArray(data);
    });
    jr.registerHostMethod(FILES, 'readString', '(Ljava/nio/file/Path;)Ljava/lang/String;', function (receiver, args) {
      var data = readFile(pathText(args[0]));
      if (data === null) jr.throwJava('java/nio/file/NoSuchFileException', pathText(args[0]));
      return new TextDecoder('utf-8').decode(data);
    });
    jr.registerHostMethod(FILES, 'write',
      '(Ljava/nio/file/Path;[B[Ljava/nio/file/OpenOption;)Ljava/nio/file/Path;', function (receiver, args) {
        writeFile(pathText(args[0]), bytesFromJavaArray(args[1]));
        return pathObject(args[0]);
      });
    jr.registerHostMethod(FILES, 'writeString',
      '(Ljava/nio/file/Path;Ljava/lang/CharSequence;[Ljava/nio/file/OpenOption;)Ljava/nio/file/Path;', function (receiver, args) {
        writeFile(pathText(args[0]), new TextEncoder().encode(javaString(args[1])));
        return pathObject(args[0]);
      });

    var FILE = 'java/io/File';
    function fileObject(value) {
      return hostObject(FILE, { __path: pathText(value) });
    }
    jr.registerHostClass(FILE, 'java/lang/Object');
    jr.registerHostMethod(FILE, '<init>', '(Ljava/lang/String;)V', function (receiver, args) {
      receiver.__path = pathText(args[0]);
      return undefined;
    });
    jr.registerHostMethod(FILE, '<init>', '(Ljava/io/File;Ljava/lang/String;)V', function (receiver, args) {
      receiver.__path = resolvePath(pathText(args[0]), javaString(args[1]));
      return undefined;
    });
    jr.registerHostMethod(FILE, 'exists', '()Z', function (receiver) {
      return bool(!!fileSystem[pathText(receiver)]);
    });
    jr.registerHostMethod(FILE, 'isDirectory', '()Z', function (receiver) {
      var entry = fileSystem[pathText(receiver)];
      return bool(!!entry && entry.kind === 'dir');
    });
    jr.registerHostMethod(FILE, 'isFile', '()Z', function (receiver) {
      var entry = fileSystem[pathText(receiver)];
      return bool(!!entry && entry.kind === 'file');
    });
    jr.registerHostMethod(FILE, 'mkdir', '()Z', function (receiver) {
      var text = pathText(receiver);
      if (fileSystem[text]) return false;
      ensureDirectory(text);
      return true;
    });
    jr.registerHostMethod(FILE, 'mkdirs', '()Z', function (receiver) {
      ensureDirectory(pathText(receiver));
      return true;
    });
    jr.registerHostMethod(FILE, 'delete', '()Z', function (receiver) {
      var text = pathText(receiver);
      if (!fileSystem[text]) return false;
      delete fileSystem[text];
      return true;
    });
    jr.registerHostMethod(FILE, 'getName', '()Ljava/lang/String;', function (receiver) {
      return fileName(receiver) || '';
    });
    jr.registerHostMethod(FILE, 'getPath', '()Ljava/lang/String;', function (receiver) {
      return pathText(receiver);
    });
    jr.registerHostMethod(FILE, 'getAbsolutePath', '()Ljava/lang/String;', function (receiver) {
      return pathText(receiver);
    });
    jr.registerHostMethod(FILE, 'toString', '()Ljava/lang/String;', function (receiver) {
      return pathText(receiver);
    });
    jr.registerHostMethod(FILE, 'length', '()J', function (receiver) {
      var entry = fileSystem[pathText(receiver)];
      return entry && entry.kind === 'file' ? BigInt(entry.data.length) : 0n;
    });

    /* -------------------------------------------------------------------
     * java.util.Optional and functional interfaces
     * ------------------------------------------------------------------- */

    ['java/util/function/Supplier', 'java/util/function/Consumer',
      'java/util/function/Function', 'java/util/function/Predicate',
      'java/util/function/BiFunction', 'java/util/function/BiConsumer',
      'java/util/function/UnaryOperator', 'java/util/function/BinaryOperator',
      'java/util/function/BooleanSupplier', 'java/util/function/IntSupplier',
      'java/util/function/LongSupplier', 'java/util/function/DoubleSupplier',
      'java/util/function/IntFunction', 'java/util/function/ToIntFunction'
    ].forEach(function (name) {
      jr.registerHostClass(name, 'java/lang/Object');
    });

    var OPTIONAL = 'java/util/Optional';
    jr.registerHostClass(OPTIONAL, 'java/lang/Object');
    jr.registerHostMethod(OPTIONAL, 'isPresent', '()Z', function (receiver) {
      return bool(receiver.__present === true);
    });
    jr.registerHostMethod(OPTIONAL, 'isEmpty', '()Z', function (receiver) {
      return bool(receiver.__present !== true);
    });
    jr.registerHostMethod(OPTIONAL, 'get', '()Ljava/lang/Object;', function (receiver) {
      if (receiver.__present !== true) jr.throwJava('java/util/NoSuchElementException', 'No value present');
      return receiver.__value;
    });
    jr.registerHostMethod(OPTIONAL, 'orElse', '(Ljava/lang/Object;)Ljava/lang/Object;', function (receiver, args) {
      return receiver.__present === true ? receiver.__value : args[0];
    });
    jr.registerHostMethod(OPTIONAL, 'orElseGet', '(Ljava/util/function/Supplier;)Ljava/lang/Object;', function (receiver, args) {
      if (receiver.__present === true) return receiver.__value;
      return jr.invokeVirtualByName(args[0], 'get', '()Ljava/lang/Object;', []);
    });
    jr.registerHostMethod(OPTIONAL, 'orElseThrow', '()Ljava/lang/Object;', function (receiver) {
      if (receiver.__present !== true) jr.throwJava('java/util/NoSuchElementException', 'No value present');
      return receiver.__value;
    });
    jr.registerHostMethod(OPTIONAL, 'ifPresent', '(Ljava/util/function/Consumer;)V', function (receiver, args) {
      if (receiver.__present === true) {
        jr.invokeVirtualByName(args[0], 'accept', '(Ljava/lang/Object;)V', [receiver.__value]);
      }
      return undefined;
    });
    jr.registerHostMethod(OPTIONAL, 'map', '(Ljava/util/function/Function;)Ljava/util/Optional;', function (receiver, args) {
      if (receiver.__present !== true) return optionalEmpty();
      return optionalOfNullable(jr.invokeVirtualByName(args[0], 'apply', '(Ljava/lang/Object;)Ljava/lang/Object;', [receiver.__value]));
    });
    jr.registerHostMethod(OPTIONAL, 'filter', '(Ljava/util/function/Predicate;)Ljava/util/Optional;', function (receiver, args) {
      if (receiver.__present !== true) return receiver;
      var keep = jr.invokeVirtualByName(args[0], 'test', '(Ljava/lang/Object;)Z', [receiver.__value]);
      return keep ? receiver : optionalEmpty();
    });
    jr.registerHostMethod(OPTIONAL, 'toString', '()Ljava/lang/String;', function (receiver) {
      return receiver.__present === true ? 'Optional[' + jr.toJavaString(receiver.__value) + ']' : 'Optional.empty';
    });
    function optionalEmpty() {
      return hostObject(OPTIONAL, { __present: false, __value: null });
    }
    function optionalOf(value) {
      if (value === null || value === undefined) jr.throwJava('java/lang/NullPointerException', 'Optional.of(null)');
      return hostObject(OPTIONAL, { __present: true, __value: value });
    }
    function optionalOfNullable(value) {
      return value === null || value === undefined ? optionalEmpty() : optionalOf(value);
    }
    jr.registerHostMethod(OPTIONAL, 'empty', '()Ljava/util/Optional;', function () { return optionalEmpty(); });
    jr.registerHostMethod(OPTIONAL, 'of', '(Ljava/lang/Object;)Ljava/util/Optional;', function (receiver, args) {
      return optionalOf(args[0]);
    });
    jr.registerHostMethod(OPTIONAL, 'ofNullable', '(Ljava/lang/Object;)Ljava/util/Optional;', function (receiver, args) {
      return optionalOfNullable(args[0]);
    });

    /* -------------------------------------------------------------------
     * Identifier
     * ------------------------------------------------------------------- */

    var IDENTIFIER = 'net/minecraft/util/Identifier';
    jr.registerHostClass(IDENTIFIER, 'java/lang/Object');
    jr.registerHostInterfaces(IDENTIFIER, ['java/lang/Comparable']);
    function identifierObject(namespace, path) {
      return hostObject(IDENTIFIER, { __namespace: namespace, __path: path });
    }
    function parseIdentifier(value) {
      var text = javaString(value);
      if (text === null || text.length === 0) return null;
      var colon = text.indexOf(':');
      var namespace = colon === -1 ? 'minecraft' : text.slice(0, colon);
      var path = colon === -1 ? text : text.slice(colon + 1);
      if (!namespace || !path) return null;
      return identifierObject(namespace, path);
    }
    jr.registerHostMethod(IDENTIFIER, '<init>', '(Ljava/lang/String;)V', function (receiver, args) {
      var parsed = parseIdentifier(args[0]);
      if (!parsed) jr.throwJava('java/lang/IllegalArgumentException', 'Invalid identifier: ' + javaString(args[0]));
      receiver.__namespace = parsed.__namespace;
      receiver.__path = parsed.__path;
      return undefined;
    });
    jr.registerHostMethod(IDENTIFIER, '<init>', '(Ljava/lang/String;Ljava/lang/String;)V', function (receiver, args) {
      var namespace = javaString(args[0]);
      var path = javaString(args[1]);
      if (!namespace || !path) jr.throwJava('java/lang/IllegalArgumentException', 'Invalid identifier');
      receiver.__namespace = namespace;
      receiver.__path = path;
      return undefined;
    });
    jr.registerHostMethod(IDENTIFIER, 'toString', '()Ljava/lang/String;', function (receiver) {
      return receiver.__namespace + ':' + receiver.__path;
    });
    jr.registerHostMethod(IDENTIFIER, 'getNamespace', '()Ljava/lang/String;', function (receiver) {
      return receiver.__namespace;
    });
    jr.registerHostMethod(IDENTIFIER, 'getPath', '()Ljava/lang/String;', function (receiver) {
      return receiver.__path;
    });
    jr.registerHostMethod(IDENTIFIER, 'equals', '(Ljava/lang/Object;)Z', function (receiver, args) {
      var other = args[0];
      return bool(!!other && other.__hostClass === IDENTIFIER &&
        other.__namespace === receiver.__namespace && other.__path === receiver.__path);
    });
    jr.registerHostMethod(IDENTIFIER, 'hashCode', '()I', function (receiver) {
      return jr.stringHash(receiver.__namespace + ':' + receiver.__path);
    });
    jr.registerHostMethod(IDENTIFIER, 'compareTo', '(Lnet/minecraft/util/Identifier;)I', function (receiver, args) {
      var left = receiver.__namespace + ':' + receiver.__path;
      var right = args[0].__namespace + ':' + args[0].__path;
      return left < right ? -1 : (left > right ? 1 : 0);
    });
    jr.registerHostMethod(IDENTIFIER, 'compareTo', '(Ljava/lang/Object;)I', function (receiver, args) {
      var left = receiver.__namespace + ':' + receiver.__path;
      var right = args[0] && args[0].__path !== undefined ? args[0].__namespace + ':' + args[0].__path : jr.toJavaString(args[0]);
      return left < right ? -1 : (left > right ? 1 : 0);
    });
    jr.registerHostMethod(IDENTIFIER, 'tryParse', '(Ljava/lang/String;)Lnet/minecraft/util/Identifier;', function (receiver, args) {
      return parseIdentifier(args[0]);
    });
    jr.registerHostMethod(IDENTIFIER, 'of', '(Ljava/lang/String;Ljava/lang/String;)Lnet/minecraft/util/Identifier;', function (receiver, args) {
      var namespace = javaString(args[0]);
      var path = javaString(args[1]);
      if (!namespace || !path) jr.throwJava('java/lang/IllegalArgumentException', 'Invalid identifier');
      return identifierObject(namespace, path);
    });

    /* -------------------------------------------------------------------
     * Registry and common game entry types
     * ------------------------------------------------------------------- */

    var REGISTRY = 'net/minecraft/util/registry/Registry';
    jr.registerHostClass(REGISTRY, 'java/lang/Object');
    function registryObject(name) {
      return hostObject(REGISTRY, { __registryName: name, __entries: new Map() });
    }
    [
      'ITEM', 'BLOCK', 'SOUND_EVENT', 'PARTICLE_TYPE', 'STATUS_EFFECT',
      'ENCHANTMENT', 'RECIPE_SERIALIZER', 'SCREEN_HANDLER', 'ENTITY_TYPE',
      'BIOME', 'DIMENSION_TYPE', 'CHUNK_GENERATOR_TYPE', 'FEATURE',
      'SURFACE_BUILDER', 'CARVER', 'DECORATOR', 'BLOCK_ENTITY_TYPE',
      'POTION', 'PAINTING_VARIANT', 'CUSTOM_STAT', 'RULE_TEST', 'CONTAINER',
      'VILLAGER_PROFESSION', 'MEMORY_MODULE_TYPE', 'SCHEDULE', 'ACTIVITY',
      'LOOT_CONDITION_TYPE', 'LOOT_FUNCTION_TYPE', 'LOOT_NUMBER_PROVIDER_TYPE',
      'LOOT_NBT_PROVIDER_TYPE', 'LOOT_SCORE_PROVIDER_TYPE', 'FOLIAGE_PLACER_TYPE',
      'TREE_DECORATOR_TYPE', 'GIFT_TYPE', 'GAME_EVENT', 'FLUID', 'DATA_FIXER'
    ].forEach(function (name) {
      jr.registerHostStaticField(REGISTRY, name, 'Lnet/minecraft/util/registry/Registry;', registryObject(name));
    });
    function registryKey(id) {
      if (id && typeof id === 'object' && id.__path !== undefined) {
        return id.__namespace + ':' + id.__path;
      }
      return javaString(id);
    }
    jr.registerHostMethod(REGISTRY, 'register',
      '(Lnet/minecraft/util/registry/Registry;Lnet/minecraft/util/Identifier;Ljava/lang/Object;)Ljava/lang/Object;',
      function (receiver, args) {
        var registry = args[0];
        if (!registry || !registry.__entries) jr.throwJava('java/lang/IllegalArgumentException', 'Invalid registry');
        registry.__entries.set(registryKey(args[1]), args[2]);
        return args[2];
      });
    jr.registerHostMethod(REGISTRY, 'get',
      '(Lnet/minecraft/util/Identifier;)Ljava/lang/Object;', function (receiver, args) {
        return receiver.__entries.get(registryKey(args[0])) || null;
      });
    jr.registerHostMethod(REGISTRY, 'containsId',
      '(Lnet/minecraft/util/Identifier;)Z', function (receiver, args) {
        return bool(receiver.__entries.has(registryKey(args[0])));
      });
    jr.registerHostMethod(REGISTRY, 'getId',
      '(Ljava/lang/Object;)Lnet/minecraft/util/Identifier;', function (receiver, args) {
        var found = null;
        receiver.__entries.forEach(function (value, key) {
          if (value === args[0]) found = key;
        });
        if (!found) return null;
        var colon = found.indexOf(':');
        return identifierObject(found.slice(0, colon), found.slice(colon + 1));
      });

    var ITEM = 'net/minecraft/item/Item';
    var ITEM_SETTINGS = 'net/minecraft/item/Item$Settings';
    var ITEM_RARITY = 'net/minecraft/item/Item$Rarity';
    jr.registerHostClass(ITEM, 'java/lang/Object');
    jr.registerHostMethod(ITEM, '<init>', '(Lnet/minecraft/item/Item$Settings;)V', function () {
      return undefined;
    });
    jr.registerHostClass(ITEM_SETTINGS, 'java/lang/Object');
    jr.registerHostMethod(ITEM_SETTINGS, '<init>', '()V', function () {
      return undefined;
    });
    jr.registerHostMethod(ITEM_SETTINGS, 'group',
      '(Lnet/minecraft/item/ItemGroup;)Lnet/minecraft/item/Item$Settings;', function (receiver) {
        return receiver;
      });
    jr.registerHostMethod(ITEM_SETTINGS, 'maxCount',
      '(I)Lnet/minecraft/item/Item$Settings;', function (receiver) {
        return receiver;
      });
    jr.registerHostMethod(ITEM_SETTINGS, 'maxDamage',
      '(I)Lnet/minecraft/item/Item$Settings;', function (receiver) {
        return receiver;
      });
    jr.registerHostMethod(ITEM_SETTINGS, 'maxDamageIfAbsent',
      '(I)Lnet/minecraft/item/Item$Settings;', function (receiver) {
        return receiver;
      });
    jr.registerHostMethod(ITEM_SETTINGS, 'rarity',
      '(Lnet/minecraft/item/Item$Rarity;)Lnet/minecraft/item/Item$Settings;', function (receiver) {
        return receiver;
      });
    jr.registerHostMethod(ITEM_SETTINGS, 'recipeRemainder',
      '(Lnet/minecraft/item/Item;)Lnet/minecraft/item/Item$Settings;', function (receiver) {
        return receiver;
      });
    jr.registerHostClass(ITEM_RARITY, 'java/lang/Object');
    ['COMMON', 'UNCOMMON', 'RARE', 'EPIC'].forEach(function (name) {
      jr.registerHostStaticField(ITEM_RARITY, name, 'Lnet/minecraft/item/Item$Rarity;',
        hostObject(ITEM_RARITY, { __name: name }));
    });

    var ITEM_GROUP = 'net/minecraft/item/ItemGroup';
    jr.registerHostClass(ITEM_GROUP, 'java/lang/Object');
    function itemGroupObject(index, label) {
      return hostObject(ITEM_GROUP, { __index: index, __label: label });
    }
    jr.registerHostMethod(ITEM_GROUP, '<init>', '(ILjava/lang/String;)V', function (receiver, args) {
      receiver.__index = runtime.javaTypes.toInt(args[0]);
      receiver.__label = javaString(args[1]);
      return undefined;
    });
    jr.registerHostMethod(ITEM_GROUP, '<init>', '(Ljava/lang/String;)V', function (receiver, args) {
      receiver.__index = -1;
      receiver.__label = javaString(args[0]);
      return undefined;
    });
    jr.registerHostMethod(ITEM_GROUP, 'getIndex', '()I', function (receiver) {
      return receiver.__index || 0;
    });
    jr.registerHostMethod(ITEM_GROUP, 'getTranslationKey', '()Ljava/lang/String;', function (receiver) {
      return 'itemGroup.' + (receiver.__label || 'unknown');
    });
    ['BUILDING_BLOCKS', 'DECORATIONS', 'REDSTONE', 'TRANSPORTATION', 'MISC',
      'SEARCH', 'FOOD', 'TOOLS', 'COMBAT', 'BREWING', 'MATERIALS', 'HOTBAR'
    ].forEach(function (name, index) {
      jr.registerHostStaticField(ITEM_GROUP, name, 'Lnet/minecraft/item/ItemGroup;',
        itemGroupObject(index, name.toLowerCase()));
    });

    var BLOCK = 'net/minecraft/block/Block';
    var BLOCK_SETTINGS = 'net/minecraft/block/Block$Settings';
    var ABSTRACT_BLOCK_SETTINGS = 'net/minecraft/block/AbstractBlock$Settings';
    jr.registerHostClass(BLOCK, 'java/lang/Object');
    jr.registerHostMethod(BLOCK, '<init>', '(Lnet/minecraft/block/Block$Settings;)V', function () {
      return undefined;
    });
    jr.registerHostClass('net/minecraft/block/Material', 'java/lang/Object');
    ['AIR', 'STRUCTURE_VOID', 'PORTAL', 'CARPET', 'PLANTS', 'OCEAN_PLANT',
      'TALL_PLANTS', 'SEA_GRASS', 'WATER', 'BUBBLE_COLUMN', 'LAVA', 'SNOW',
      'FIRE', 'MISCELLANEOUS', 'DECORATION', 'CLAY', 'EARTH', 'ORGANIC',
      'PISTON', 'GLASS', 'ICE', 'SAND', 'CACTUS', 'ROCK', 'IRON', 'ANVIL'
    ].forEach(function (name) {
      jr.registerHostStaticField('net/minecraft/block/Material', name,
        'Lnet/minecraft/block/Material;',
        hostObject('net/minecraft/block/Material', { __name: name }));
    });
    jr.registerHostClass(ABSTRACT_BLOCK_SETTINGS, 'java/lang/Object');
    jr.registerHostMethod(ABSTRACT_BLOCK_SETTINGS, '<init>', '()V', function () { return undefined; });
    jr.registerHostMethod(ABSTRACT_BLOCK_SETTINGS, 'strength',
      '(FF)Lnet/minecraft/block/AbstractBlock$Settings;', function (receiver) { return receiver; });
    jr.registerHostMethod(ABSTRACT_BLOCK_SETTINGS, 'hardness',
      '(F)Lnet/minecraft/block/AbstractBlock$Settings;', function (receiver) { return receiver; });
    jr.registerHostMethod(ABSTRACT_BLOCK_SETTINGS, 'resistance',
      '(F)Lnet/minecraft/block/AbstractBlock$Settings;', function (receiver) { return receiver; });
    jr.registerHostClass(BLOCK_SETTINGS, ABSTRACT_BLOCK_SETTINGS);
    jr.registerHostMethod(BLOCK_SETTINGS, '<init>', '()V', function () { return undefined; });
    jr.registerHostMethod(BLOCK_SETTINGS, 'sounds',
      '(Lnet/minecraft/sound/BlockSoundGroup;)Lnet/minecraft/block/Block$Settings;', function (receiver) { return receiver; });
    jr.registerHostMethod(BLOCK_SETTINGS, 'noCollision',
      '()Lnet/minecraft/block/Block$Settings;', function (receiver) { return receiver; });
    jr.registerHostMethod(BLOCK_SETTINGS, 'nonOpaque',
      '()Lnet/minecraft/block/Block$Settings;', function (receiver) { return receiver; });

    jr.registerHostClass('net/minecraft/sound/SoundEvent', 'java/lang/Object');
    jr.registerHostMethod('net/minecraft/sound/SoundEvent', '<init>',
      '(Lnet/minecraft/util/Identifier;)V', function (receiver, args) {
        receiver.__id = args[0];
        return undefined;
      });
    jr.registerHostMethod('net/minecraft/sound/SoundEvent', 'getId',
      '()Lnet/minecraft/util/Identifier;', function (receiver) {
        return receiver.__id || null;
      });
    jr.registerHostClass('net/minecraft/sound/BlockSoundGroup', 'java/lang/Object');

    /* -------------------------------------------------------------------
     * Rendering stubs and HudRenderCallback
     * ------------------------------------------------------------------- */

    var MATRIX_STACK = 'net/minecraft/client/util/math/MatrixStack';
    jr.registerHostClass(MATRIX_STACK, 'java/lang/Object');
    ['<init>'].forEach(function (name) {
      jr.registerHostMethod(MATRIX_STACK, name, '()V', function () { return undefined; });
    });
    jr.registerHostMethod(MATRIX_STACK, 'push', '()V', function () { return undefined; });
    jr.registerHostMethod(MATRIX_STACK, 'pop', '()V', function () { return undefined; });
    jr.registerHostMethod(MATRIX_STACK, 'translate', '(DDD)V', function () { return undefined; });
    jr.registerHostMethod(MATRIX_STACK, 'scale', '(FFF)V', function () { return undefined; });
    jr.registerHostMethod(MATRIX_STACK, 'rotate', '(Lnet/minecraft/util/Direction;F)V', function () { return undefined; });

    var HUD_CALLBACK = 'net/fabricmc/fabric/api/client/rendering/v1/HudRenderCallback';
    var fabricEventClass = 'net/fabricmc/fabric/api/event/Event';
    var hudRenderEvent = createEvent(fabricEventClass);
    jr.registerHostClass(HUD_CALLBACK, 'java/lang/Object');
    jr.registerHostStaticField(HUD_CALLBACK, 'EVENT', 'Lnet/fabricmc/fabric/api/event/Event;', hudRenderEvent);

    function dispatchHudRender(partialTicks) {
      if (loader.lifecycle !== 'initialized') return 0;
      var listeners = hudRenderEvent.__listeners.slice();
      var stack = hostObject(MATRIX_STACK);
      var invoked = 0;
      for (var i = 0; i < listeners.length; i++) {
        var registration = listeners[i];
        if (!registration.mod || registration.mod.status !== 'initialized') continue;
        try {
          jr.invokeVirtualByName(registration.listener, 'onHudRender',
            '(Lnet/minecraft/client/util/math/MatrixStack;F)V', [stack, partialTicks]);
          invoked++;
        } catch (error) {
          recordCrash(registration.mod, error);
        }
      }
      return invoked;
    }

    /* -------------------------------------------------------------------
     * FabricLoader / ModContainer / ModMetadata / Version
     * ------------------------------------------------------------------- */

    var FABRIC_LOADER = 'net/fabricmc/loader/api/FabricLoader';
    var MOD_CONTAINER = 'net/fabricmc/loader/api/ModContainer';
    var MOD_METADATA = 'net/fabricmc/loader/api/metadata/ModMetadata';
    var VERSION = 'net/fabricmc/loader/api/Version';
    var ENV_TYPE = 'net/fabricmc/loader/api/EnvType';
    var MOD_TYPE = 'net/fabricmc/loader/api/metadata/ModType';

    jr.registerHostClass(ENV_TYPE, 'java/lang/Object');
    jr.registerHostStaticField(ENV_TYPE, 'CLIENT', 'Lnet/fabricmc/loader/api/EnvType;',
      hostObject(ENV_TYPE, { __name: 'CLIENT' }));
    jr.registerHostStaticField(ENV_TYPE, 'SERVER', 'Lnet/fabricmc/loader/api/EnvType;',
      hostObject(ENV_TYPE, { __name: 'SERVER' }));

    jr.registerHostClass(MOD_TYPE, 'java/lang/Object');
    ['MOD', 'BUILTIN_MOD', 'RESOURCE_PACK'].forEach(function (name) {
      jr.registerHostStaticField(MOD_TYPE, name, 'Lnet/fabricmc/loader/api/metadata/ModType;',
        hostObject(MOD_TYPE, { __name: name }));
    });

    jr.registerHostClass(VERSION, 'java/lang/Object');
    function versionObject(value) {
      return hostObject(VERSION, { __version: String(value === null || value === undefined ? '' : value) });
    }
    jr.registerHostMethod(VERSION, 'getFriendlyString', '()Ljava/lang/String;', function (receiver) {
      return receiver.__version;
    });
    jr.registerHostMethod(VERSION, 'toString', '()Ljava/lang/String;', function (receiver) {
      return receiver.__version;
    });

    jr.registerHostClass(MOD_METADATA, 'java/lang/Object');
    function metadataObject(metadata) {
      return hostObject(MOD_METADATA, { __metadata: metadata });
    }
    jr.registerHostMethod(MOD_METADATA, 'getId', '()Ljava/lang/String;', function (receiver) {
      return receiver.__metadata.id;
    });
    jr.registerHostMethod(MOD_METADATA, 'getName', '()Ljava/lang/String;', function (receiver) {
      return receiver.__metadata.name || receiver.__metadata.id;
    });
    jr.registerHostMethod(MOD_METADATA, 'getVersion', '()Lnet/fabricmc/loader/api/Version;', function (receiver) {
      return versionObject(receiver.__metadata.version);
    });
    jr.registerHostMethod(MOD_METADATA, 'getDescription', '()Ljava/lang/String;', function (receiver) {
      return receiver.__metadata.description || '';
    });
    jr.registerHostMethod(MOD_METADATA, 'getAuthors', '()Ljava/util/Collection;', function (receiver) {
      var list = jr.construct('java/util/ArrayList', '()V', []);
      var authors = receiver.__metadata.authors || [];
      for (var i = 0; i < authors.length; i++) {
        jr.invokeVirtualByName(list, 'add', '(Ljava/lang/Object;)Z', [authors[i]]);
      }
      return list;
    });
    jr.registerHostMethod(MOD_METADATA, 'getType', '()Lnet/fabricmc/loader/api/metadata/ModType;', function () {
      return hostObject(MOD_TYPE, { __name: 'MOD' });
    });
    jr.registerHostMethod(MOD_METADATA, 'containsCustomValue', '(Ljava/lang/String;)Z', function (receiver, args) {
      var custom = receiver.__metadata.custom || {};
      return !!args && Object.prototype.hasOwnProperty.call(custom, String(args[0]));
    });
    jr.registerHostMethod(MOD_METADATA, 'getCustomValue', '(Ljava/lang/String;)Ljava/lang/Object;', function (receiver, args) {
      var custom = receiver.__metadata.custom || {};
      return args ? custom[String(args[0])] : null;
    });
    jr.registerHostMethod(MOD_METADATA, 'getIconPath', '()Ljava/util/Optional;', function () {
      return hostObject('java/util/Optional', {});
    });

    jr.registerHostClass(MOD_CONTAINER, 'java/lang/Object');
    function modContainerObject(metadata) {
      return hostObject(MOD_CONTAINER, { __metadata: metadata });
    }
    jr.registerHostMethod(MOD_CONTAINER, 'getMetadata',
      '()Lnet/fabricmc/loader/api/metadata/ModMetadata;', function (receiver) {
        return metadataObject(receiver.__metadata);
      });
    jr.registerHostMethod(MOD_CONTAINER, 'getId', '()Ljava/lang/String;', function (receiver) {
      return receiver.__metadata.id;
    });
    jr.registerHostMethod(MOD_CONTAINER, 'getName', '()Ljava/lang/String;', function (receiver) {
      return receiver.__metadata.name || receiver.__metadata.id;
    });
    jr.registerHostMethod(MOD_CONTAINER, 'getVersion', '()Lnet/fabricmc/loader/api/Version;', function (receiver) {
      return versionObject(receiver.__metadata.version);
    });

    function syntheticMetadata(id) {
      if (id === 'minecraft') {
        return { id: 'minecraft', name: 'Minecraft', version: loader.minecraftVersion, description: 'Minecraft client' };
      }
      if (id === 'fabricloader') {
        return { id: 'fabricloader', name: 'Fabric Loader', version: loader.loaderVersion, description: 'Fabric compatibility layer' };
      }
      if (id === 'java') {
        return { id: 'java', name: 'Java', version: loader.javaVersion, description: 'JavaScript JVM sandbox' };
      }
      if (id === 'fabric' || id === 'fabric-api') {
        return { id: id, name: 'Fabric API', version: loader.fabricApiVersion, description: 'Fabric API compatibility layer' };
      }
      return null;
    }
    function metadataFor(id) {
      var mod = loader.byId[id];
      if (mod && mod.metadata) return mod.metadata;
      return syntheticMetadata(id);
    }
    function containerFor(id) {
      var metadata = metadataFor(id);
      return metadata ? modContainerObject(metadata) : null;
    }

    jr.registerHostClass(FABRIC_LOADER, 'java/lang/Object');
    var fabricLoaderObject = hostObject(FABRIC_LOADER);
    jr.registerHostMethod(FABRIC_LOADER, 'getInstance',
      '()Lnet/fabricmc/loader/api/FabricLoader;', function () { return fabricLoaderObject; });
    jr.registerHostMethod(FABRIC_LOADER, 'isModLoaded', '(Ljava/lang/String;)Z', function (receiver, args) {
      return bool(!!metadataFor(javaString(args[0])));
    });
    jr.registerHostMethod(FABRIC_LOADER, 'getModContainer',
      '(Ljava/lang/String;)Ljava/util/Optional;', function (receiver, args) {
        var container = containerFor(javaString(args[0]));
        return container ? optionalOf(container) : optionalEmpty();
      });
    jr.registerHostMethod(FABRIC_LOADER, 'getAllMods',
      '()Ljava/util/Collection;', function () {
        var list = jr.construct('java/util/ArrayList', '()V', []);
        var seen = Object.create(null);
        function add(metadata) {
          if (!metadata || seen[metadata.id]) return;
          seen[metadata.id] = true;
          jr.invokeVirtualByName(list, 'add', '(Ljava/lang/Object;)Z', [modContainerObject(metadata)]);
        }
        add(syntheticMetadata('minecraft'));
        add(syntheticMetadata('fabricloader'));
        loader.mods.forEach(function (mod) { add(mod.metadata); });
        return list;
      });
    jr.registerHostMethod(FABRIC_LOADER, 'getEnvironmentType',
      '()Lnet/fabricmc/loader/api/EnvType;', function () {
        return hostObject(ENV_TYPE, { __name: loader.environment === 'server' ? 'SERVER' : 'CLIENT' });
      });
    jr.registerHostMethod(FABRIC_LOADER, 'getGameVersion', '()Ljava/lang/String;', function () {
      return loader.minecraftVersion;
    });
    jr.registerHostMethod(FABRIC_LOADER, 'getConfigDir', '()Ljava/nio/file/Path;', function () {
      ensureDirectory('/config');
      return pathObject('/config');
    });
    jr.registerHostMethod(FABRIC_LOADER, 'getGameDir', '()Ljava/nio/file/Path;', function () {
      return pathObject('/');
    });
    jr.registerHostMethod(FABRIC_LOADER, 'getModsDir', '()Ljava/nio/file/Path;', function () {
      ensureDirectory('/mods');
      return pathObject('/mods');
    });
    jr.registerHostMethod(FABRIC_LOADER, 'isDevelopmentEnvironment', '()Z', function () {
      return false;
    });

    return {
      dispatchHudRender: dispatchHudRender,
      fileSystem: fileSystem,
      getFileSystem: function () { return fileSystem; }
    };
  };
})();

(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  // Small host bindings for common library calls in mod initializers.
  // Host methods receive (receiver, argsArray).
  runtime.installCommonLibBindings = function (jr) {
    function hostClass(name, superName, init) {
      jr.registerHostClass(name, superName || 'java/lang/Object', function (rt) {
        var object = { __javaObject: rt.ensureHostClass(name), __hostClass: name };
        return init ? init(object) : object;
      });
    }
    function def(owner, name, descriptor, fn) {
      jr.registerHostMethod(owner, name, descriptor, fn);
    }
    function arg(args, index) { return args && args.length > index ? args[index] : null; }
    function str(value) { return value === null || value === undefined ? '' : String(value); }
    function obj(className, fields) {
      var object = { __javaObject: jr.ensureHostClass(className), __hostClass: className };
      if (fields) Object.keys(fields).forEach(function (key) { object[key] = fields[key]; });
      return object;
    }

    /* java.util.Random */
    hostClass('java/util/Random', 'java/lang/Object', function (object) { return object; });
    def('java/util/Random', 'nextInt', '()I', function () { return (Math.random() * 0x7fffffff) | 0; });
    def('java/util/Random', 'nextInt', '(I)I', function (receiver, args) {
      var bound = arg(args, 0) | 0;
      return bound <= 0 ? 0 : (Math.random() * bound) | 0;
    });
    def('java/util/Random', 'nextLong', '()J', function () { return BigInt(Math.floor(Math.random() * 9007199254740992)); });
    def('java/util/Random', 'nextDouble', '()D', function () { return Math.random(); });
    def('java/util/Random', 'nextFloat', '()F', function () { return Math.random(); });
    def('java/util/Random', 'nextBoolean', '()Z', function () { return Math.random() < 0.5; });
    def('java/util/Random', 'nextGaussian', '()D', function () { return 0; });
    def('java/util/Random', 'setSeed', '(J)V', function () {});

    /* java.text.DecimalFormat */
    hostClass('java/text/NumberFormat', 'java/lang/Object');
    hostClass('java/text/DecimalFormat', 'java/text/NumberFormat', function (object) {
      object.__pattern = '';
      return object;
    });
    def('java/text/DecimalFormat', '<init>', '()V', function () {});
    def('java/text/DecimalFormat', '<init>', '(Ljava/lang/String;)V', function (receiver, args) {
      if (receiver) receiver.__pattern = str(arg(args, 0));
    });
    def('java/text/DecimalFormat', '<init>', '(Ljava/lang/String;Ljava/text/DecimalFormatSymbols;)V', function (receiver, args) {
      if (receiver) receiver.__pattern = str(arg(args, 0));
    });
    def('java/text/DecimalFormat', 'applyPattern', '(Ljava/lang/String;)V', function (receiver, args) {
      if (receiver) receiver.__pattern = str(arg(args, 0));
    });
    def('java/text/DecimalFormat', 'format', '(D)Ljava/lang/String;', function (receiver, args) { return String(arg(args, 0)); });
    def('java/text/DecimalFormat', 'format', '(J)Ljava/lang/String;', function (receiver, args) { return String(arg(args, 0)); });
    def('java/text/DecimalFormat', 'format', '(Ljava/lang/Object;)Ljava/lang/String;', function (receiver, args) { return String(arg(args, 0)); });
    def('java/text/DecimalFormat', 'setMaximumFractionDigits', '(I)V', function () {});
    def('java/text/DecimalFormat', 'setMinimumFractionDigits', '(I)V', function () {});
    def('java/text/DecimalFormat', 'setGroupingUsed', '(Z)V', function () {});

    /* com.google.gson */
    hostClass('com/google/gson/JsonElement', 'java/lang/Object', function (object) { object.__json = null; return object; });
    hostClass('com/google/gson/JsonObject', 'com/google/gson/JsonElement', function (object) { object.__json = {}; return object; });
    hostClass('com/google/gson/JsonArray', 'com/google/gson/JsonElement', function (object) { object.__json = []; return object; });
    hostClass('com/google/gson/JsonPrimitive', 'com/google/gson/JsonElement');
    hostClass('com/google/gson/JsonNull', 'com/google/gson/JsonElement');
    hostClass('com/google/gson/JsonParser', 'java/lang/Object');
    hostClass('com/google/gson/Gson', 'java/lang/Object');
    hostClass('com/google/gson/GsonBuilder', 'java/lang/Object');

    def('com/google/gson/JsonElement', 'isJsonObject', '()Z', function (receiver) { return !!(receiver && receiver.__json && typeof receiver.__json === 'object' && !Array.isArray(receiver.__json)); });
    def('com/google/gson/JsonElement', 'isJsonArray', '()Z', function (receiver) { return !!(receiver && Array.isArray(receiver.__json)); });
    def('com/google/gson/JsonElement', 'isJsonPrimitive', '()Z', function (receiver) { return !!(receiver && (typeof receiver.__json !== 'object' || receiver.__json === null)); });
    def('com/google/gson/JsonElement', 'isJsonNull', '()Z', function (receiver) { return !receiver || receiver.__json === null || receiver.__json === undefined; });
    def('com/google/gson/JsonElement', 'getAsJsonObject', '()Lcom/google/gson/JsonObject;', function (receiver) {
      return obj('com/google/gson/JsonObject', { __json: receiver && receiver.__json ? receiver.__json : {} });
    });
    def('com/google/gson/JsonElement', 'getAsJsonArray', '()Lcom/google/gson/JsonArray;', function (receiver) {
      return obj('com/google/gson/JsonArray', { __json: receiver && Array.isArray(receiver.__json) ? receiver.__json : [] });
    });
    def('com/google/gson/JsonElement', 'getAsJsonPrimitive', '()Lcom/google/gson/JsonPrimitive;', function (receiver) {
      return obj('com/google/gson/JsonPrimitive', { __json: receiver ? receiver.__json : null });
    });
    def('com/google/gson/JsonElement', 'getAsString', '()Ljava/lang/String;', function (receiver) { return str(receiver ? receiver.__json : ''); });
    def('com/google/gson/JsonElement', 'getAsInt', '()I', function (receiver) { return (receiver && receiver.__json) | 0; });
    def('com/google/gson/JsonElement', 'getAsBoolean', '()Z', function (receiver) { return !!(receiver && receiver.__json); });
    def('com/google/gson/JsonElement', 'toString', '()Ljava/lang/String;', function (receiver) {
      try { return JSON.stringify(receiver ? receiver.__json : null); } catch (error) { return 'null'; }
    });
    def('com/google/gson/JsonObject', 'addProperty', '(Ljava/lang/String;Ljava/lang/String;)V', function (receiver, args) {
      if (receiver) receiver.__json[str(arg(args, 0))] = arg(args, 1);
    });
    def('com/google/gson/JsonObject', 'addProperty', '(Ljava/lang/String;Ljava/lang/Number;)V', function (receiver, args) {
      if (receiver) receiver.__json[str(arg(args, 0))] = arg(args, 1);
    });
    def('com/google/gson/JsonObject', 'addProperty', '(Ljava/lang/String;Ljava/lang/Boolean;)V', function (receiver, args) {
      if (receiver) receiver.__json[str(arg(args, 0))] = arg(args, 1);
    });
    def('com/google/gson/JsonObject', 'add', '(Ljava/lang/String;Lcom/google/gson/JsonElement;)V', function (receiver, args) {
      var value = arg(args, 1);
      if (receiver) receiver.__json[str(arg(args, 0))] = value && value.__json !== undefined ? value.__json : null;
    });
    def('com/google/gson/JsonObject', 'has', '(Ljava/lang/String;)Z', function (receiver, args) {
      return !!(receiver && Object.prototype.hasOwnProperty.call(receiver.__json, str(arg(args, 0))));
    });
    def('com/google/gson/JsonObject', 'toString', '()Ljava/lang/String;', function (receiver) {
      return JSON.stringify(receiver && receiver.__json ? receiver.__json : {});
    });
    def('com/google/gson/JsonArray', 'add', '(Lcom/google/gson/JsonElement;)V', function (receiver, args) {
      var value = arg(args, 0);
      if (receiver) receiver.__json.push(value && value.__json !== undefined ? value.__json : null);
    });
    def('com/google/gson/JsonArray', 'toString', '()Ljava/lang/String;', function (receiver) {
      return JSON.stringify(receiver && receiver.__json ? receiver.__json : []);
    });

    ['setPrettyPrinting', 'disableHtmlEscaping', 'serializeNulls', 'setLenient'].forEach(function (name) {
      def('com/google/gson/GsonBuilder', name, '()Lcom/google/gson/GsonBuilder;', function (receiver) { return receiver; });
    });
    def('com/google/gson/GsonBuilder', 'excludeFieldsWithModifiers', '([I)Lcom/google/gson/GsonBuilder;', function (receiver) { return receiver; });
    def('com/google/gson/GsonBuilder', 'registerTypeAdapter', '(Ljava/lang/reflect/Type;Ljava/lang/Object;)Lcom/google/gson/GsonBuilder;', function (receiver) { return receiver; });
    def('com/google/gson/GsonBuilder', 'setFieldNamingPolicy', '(Lcom/google/gson/FieldNamingPolicy;)Lcom/google/gson/GsonBuilder;', function (receiver) { return receiver; });
    def('com/google/gson/GsonBuilder', 'enableComplexMapKeySerialization', '()Lcom/google/gson/GsonBuilder;', function (receiver) { return receiver; });
    def('com/google/gson/GsonBuilder', 'setDateFormat', '(Ljava/lang/String;)Lcom/google/gson/GsonBuilder;', function (receiver) { return receiver; });
    def('com/google/gson/GsonBuilder', 'create', '()Lcom/google/gson/Gson;', function () { return obj('com/google/gson/Gson'); });
    def('com/google/gson/Gson', 'toJson', '(Ljava/lang/Object;)Ljava/lang/String;', function (receiver, args) {
      var value = arg(args, 0);
      if (value && value.__json !== undefined) return JSON.stringify(value.__json);
      try { return JSON.stringify(value); } catch (error) { return 'null'; }
    });
    def('com/google/gson/Gson', 'fromJson', '(Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/Object;', function () { return null; });
    def('com/google/gson/JsonParser', 'parse', '(Ljava/lang/String;)Lcom/google/gson/JsonElement;', function (receiver, args) {
      var parsed = null;
      try { parsed = JSON.parse(str(arg(args, 0))); } catch (error) { parsed = null; }
      return obj('com/google/gson/JsonElement', { __json: parsed });
    });
    def('com/google/gson/JsonParser', 'parseReader', '(Ljava/io/Reader;)Lcom/google/gson/JsonElement;', function () {
      return obj('com/google/gson/JsonElement', { __json: null });
    });
    def('com/google/gson/JsonParser', 'parse', '(Ljava/io/Reader;)Lcom/google/gson/JsonElement;', function () {
      return obj('com/google/gson/JsonElement', { __json: null });
    });

    /* java.lang.Enum */
    hostClass('java/lang/Enum', 'java/lang/Object', function (object) {
      object.__enumName = '';
      object.__ordinal = 0;
      return object;
    });
    def('java/lang/Enum', '<init>', '(Ljava/lang/String;I)V', function (receiver, args) {
      if (receiver) { receiver.__enumName = str(arg(args, 0)); receiver.__ordinal = arg(args, 1) | 0; }
    });
    def('java/lang/Enum', 'name', '()Ljava/lang/String;', function (receiver) {
      return receiver && receiver.__enumName ? receiver.__enumName : '';
    });
    def('java/lang/Enum', 'ordinal', '()I', function (receiver) {
      return receiver && typeof receiver.__ordinal === 'number' ? receiver.__ordinal : 0;
    });
    def('java/lang/Enum', 'toString', '()Ljava/lang/String;', function (receiver) {
      return receiver && receiver.__enumName ? receiver.__enumName : '';
    });

    /* java.util.Locale */
    hostClass('java/util/Locale', 'java/lang/Object', function (object) { object.__locale = 'en'; return object; });
    ['ENGLISH', 'US', 'ROOT', 'UK', 'CANADA', 'GERMANY', 'FRANCE', 'JAPAN'].forEach(function (name) {
      jr.registerHostStaticField('java/util/Locale', name, 'Ljava/util/Locale;', obj('java/util/Locale', { __locale: name }));
    });
    def('java/util/Locale', 'getDefault', '()Ljava/util/Locale;', function () { return obj('java/util/Locale', { __locale: 'en' }); });
    def('java/util/Locale', 'toString', '()Ljava/lang/String;', function (receiver) {
      return receiver && receiver.__locale ? receiver.__locale : 'en';
    });

    /* java.util.concurrent.ConcurrentHashMap */
    hostClass('java/util/concurrent/ConcurrentHashMap', 'java/util/AbstractMap', function (object) {
      object.__map = new Map();
      return object;
    });
    def('java/util/concurrent/ConcurrentHashMap', 'put', '(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;', function (receiver, args) {
      var map = receiver.__map; var key = str(arg(args, 0)); var previous = map.get(key); map.set(key, arg(args, 1)); return previous === undefined ? null : previous;
    });
    def('java/util/concurrent/ConcurrentHashMap', 'get', '(Ljava/lang/Object;)Ljava/lang/Object;', function (receiver, args) {
      var value = receiver.__map.get(str(arg(args, 0))); return value === undefined ? null : value;
    });
    def('java/util/concurrent/ConcurrentHashMap', 'putIfAbsent', '(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;', function (receiver, args) {
      var map = receiver.__map; var key = str(arg(args, 0)); if (map.has(key)) return map.get(key); map.set(key, arg(args, 1)); return null;
    });
    def('java/util/concurrent/ConcurrentHashMap', 'remove', '(Ljava/lang/Object;)Ljava/lang/Object;', function (receiver, args) {
      var map = receiver.__map; var key = str(arg(args, 0)); var value = map.get(key); map.delete(key); return value === undefined ? null : value;
    });
    def('java/util/concurrent/ConcurrentHashMap', 'containsKey', '(Ljava/lang/Object;)Z', function (receiver, args) {
      return receiver.__map.has(str(arg(args, 0)));
    });
    def('java/util/concurrent/ConcurrentHashMap', 'size', '()I', function (receiver) { return receiver.__map.size; });
    def('java/util/concurrent/ConcurrentHashMap', 'isEmpty', '()Z', function (receiver) { return receiver.__map.size === 0; });
    def('java/util/concurrent/ConcurrentHashMap', 'clear', '()V', function (receiver) { receiver.__map.clear(); });
    def('java/util/concurrent/ConcurrentHashMap', 'values', '()Ljava/util/Collection;', function (receiver) {
      var list = []; receiver.__map.forEach(function (value) { list.push(value); });
      return obj('java/util/ArrayList', { __list: list });
    });
    def('java/util/concurrent/ConcurrentHashMap', 'keySet', '()Ljava/util/Set;', function (receiver) {
      var list = []; receiver.__map.forEach(function (value, key) { list.push(key); });
      return obj('java/util/LinkedHashSet', { __list: list });
    });
    def('java/util/concurrent/ConcurrentHashMap', 'entrySet', '()Ljava/util/Set;', function (receiver) {
      var list = []; receiver.__map.forEach(function (value, key) { list.push([key, value]); });
      return obj('java/util/LinkedHashSet', { __list: list });
    });
    def('java/util/concurrent/ConcurrentHashMap', 'computeIfAbsent', '(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;', function () { return null; });
    def('java/util/concurrent/ConcurrentHashMap', 'newKeySet', '()Ljava/util/concurrent/ConcurrentHashMap$KeySetView;', function () {
      return obj('java/util/concurrent/ConcurrentHashMap$KeySetView', { __map: new Map() });
    });
    hostClass('java/util/concurrent/ConcurrentMap', 'java/util/Map');
    hostClass('java/util/Map', 'java/lang/Object');
    hostClass('java/util/Queue', 'java/util/Collection');
    hostClass('java/util/Deque', 'java/util/Queue');
    hostClass('java/util/SortedMap', 'java/util/Map');
    hostClass('java/util/NavigableMap', 'java/util/SortedMap');
    jr.registerHostInterfaces('java/util/concurrent/ConcurrentHashMap', ['java/util/concurrent/ConcurrentMap']);
    hostClass('java/util/concurrent/ConcurrentHashMap$KeySetView', 'java/util/AbstractSet');
    hostClass('java/util/AbstractSet', 'java/util/AbstractCollection');

    /* com.google.gson.FieldNamingPolicy */
    hostClass('com/google/gson/FieldNamingPolicy', 'java/lang/Enum');
    ['IDENTITY', 'UPPER_CAMEL_CASE', 'UPPER_CAMEL_CASE_WITH_SPACES', 'LOWER_CASE_WITH_UNDERSCORES', 'LOWER_CASE_WITH_DASHES'].forEach(function (name, index) {
      jr.registerHostStaticField('com/google/gson/FieldNamingPolicy', name,
        'Lcom/google/gson/FieldNamingPolicy;',
        obj('com/google/gson/FieldNamingPolicy', { __enumName: name, __ordinal: index }));
    });

    /* Fabric API surfaces used during init */
    var eventClass = 'net/fabricmc/fabric/api/event/Event';
    ['net/fabricmc/fabric/api/client/event/lifecycle/v1/ClientLifecycleEvents',
     'net/fabricmc/fabric/api/network/ClientSidePacketRegistry'].forEach(function (name) {
      if (!jr.classes[name] && !jr.hostFactories[name]) jr.registerHostClass(name, 'java/lang/Object');
    });
    jr.registerHostStaticField('net/fabricmc/fabric/api/client/event/lifecycle/v1/ClientLifecycleEvents',
      'CLIENT_STARTED', 'L' + eventClass + ';', obj(eventClass, { __listeners: [] }));
    jr.registerHostStaticField('net/fabricmc/fabric/api/client/event/lifecycle/v1/ClientLifecycleEvents',
      'CLIENT_STOPPING', 'L' + eventClass + ';', obj(eventClass, { __listeners: [] }));
    jr.registerHostStaticField('net/fabricmc/fabric/api/network/ClientSidePacketRegistry', 'INSTANCE',
      'Lnet/fabricmc/fabric/api/network/ClientSidePacketRegistry;', obj('net/fabricmc/fabric/api/network/ClientSidePacketRegistry'));
    def('net/fabricmc/fabric/api/network/ClientSidePacketRegistry', 'canSend',
      '(Lnet/minecraft/util/Identifier;)Z', function () { return false; });
    def('net/fabricmc/fabric/api/network/ClientSidePacketRegistry', 'register',
      '(Lnet/minecraft/util/Identifier;Lnet/fabricmc/fabric/api/network/PacketConsumer;)V', function () {});

    /* java.io.File and FileWriter */
    hostClass('java/io/File', 'java/lang/Object', function (object) { object.__path = ''; return object; });
    jr.registerHostStaticField('java/io/File', 'separator', 'Ljava/lang/String;', '/');
    jr.registerHostStaticField('java/io/File', 'separatorChar', 'C', 47);
    jr.registerHostStaticField('java/io/File', 'pathSeparator', 'Ljava/lang/String;', ':');
    jr.registerHostStaticField('java/io/File', 'pathSeparatorChar', 'C', 58);
    def('java/io/File', 'getParentFile', '()Ljava/io/File;', function (receiver) {
      var text = receiver && receiver.__path ? receiver.__path : '';
      var index = text.lastIndexOf('/');
      return obj('java/io/File', { __path: index > 0 ? text.slice(0, index) : '/' });
    });
    def('java/io/File', 'getAbsolutePath', '()Ljava/lang/String;', function (receiver) { return receiver && receiver.__path ? receiver.__path : ''; });
    def('java/io/File', 'getPath', '()Ljava/lang/String;', function (receiver) { return receiver && receiver.__path ? receiver.__path : ''; });
    def('java/io/File', 'getName', '()Ljava/lang/String;', function (receiver) {
      var text = receiver && receiver.__path ? receiver.__path : '';
      return text.slice(text.lastIndexOf('/') + 1);
    });
    def('java/io/File', 'toString', '()Ljava/lang/String;', function (receiver) { return receiver && receiver.__path ? receiver.__path : ''; });
    def('java/io/File', 'exists', '()Z', function (receiver) { return !!(receiver && receiver.__path && receiver.__path.indexOf('/config') === 0); });
    def('java/io/File', 'mkdirs', '()Z', function () { return true; });
    def('java/io/File', 'isDirectory', '()Z', function (receiver) { return !!(receiver && receiver.__path && receiver.__path !== '/config/settings.json'); });
    def('java/io/File', 'listFiles', '()[Ljava/io/File;', function () { return null; });

    hostClass('java/io/Writer', 'java/lang/Object');
    hostClass('java/io/FileWriter', 'java/io/Writer', function (object) { object.__buffer = ''; return object; });
    def('java/io/FileWriter', '<init>', '(Ljava/io/File;Z)V', function (receiver) { if (receiver) receiver.__buffer = ''; });
    def('java/io/FileWriter', '<init>', '(Ljava/io/File;)V', function (receiver) { if (receiver) receiver.__buffer = ''; });
    def('java/io/FileWriter', 'write', '(Ljava/lang/String;)V', function (receiver, args) { if (receiver) receiver.__buffer += str(arg(args, 0)); });
    def('java/io/FileWriter', 'close', '()V', function () {});
    def('java/io/FileWriter', 'flush', '()V', function () {});

    hostClass('java/io/Reader', 'java/lang/Object');
    hostClass('java/io/InputStreamReader', 'java/io/Reader');
    hostClass('java/io/StringReader', 'java/io/Reader');
    hostClass('java/io/BufferedReader', 'java/io/Reader', function (object) { object.__lines = []; return object; });
    def('java/io/InputStreamReader', '<init>', '(Ljava/io/InputStream;)V', function () {});
    def('java/io/InputStreamReader', '<init>', '(Ljava/io/InputStream;Ljava/nio/charset/Charset;)V', function () {});
    def('java/io/BufferedReader', '<init>', '(Ljava/io/Reader;)V', function (receiver) { if (receiver) receiver.__lines = []; });
    def('java/io/StringReader', '<init>', '(Ljava/lang/String;)V', function () {});
    def('java/io/BufferedReader', 'readLine', '()Ljava/lang/String;', function () { return null; });
    def('java/io/BufferedReader', 'read', '()I', function () { return -1; });
    def('java/io/BufferedReader', 'close', '()V', function () {});
    def('java/io/InputStreamReader', 'read', '()I', function () { return -1; });
    def('java/io/InputStreamReader', 'close', '()V', function () {});
    def('java/io/StringReader', 'read', '()I', function () { return -1; });
    def('java/io/StringReader', 'close', '()V', function () {});

    hostClass('java/io/InputStream', 'java/lang/Object');
    def('java/io/InputStream', 'close', '()V', function () {});
    def('java/io/InputStream', 'read', '()I', function () { return -1; });
    def('java/io/InputStream', 'read', '([B)I', function () { return -1; });
    hostClass('java/io/FileInputStream', 'java/io/InputStream', function (object) { object.__bytes = []; return object; });
    def('java/io/FileInputStream', '<init>', '(Ljava/io/File;)V', function () {});
    def('java/io/FileInputStream', '<init>', '(Ljava/lang/String;)V', function () {});
    def('java/io/FileInputStream', 'read', '()I', function () { return -1; });
    def('java/io/FileInputStream', 'read', '([B)I', function () { return -1; });
    def('java/io/FileInputStream', 'close', '()V', function () {});

    hostClass('java/util/ServiceLoader', 'java/lang/Object', function (object) { object.__services = []; return object; });
    def('java/util/ServiceLoader', 'load', '(Ljava/lang/Class;)Ljava/util/ServiceLoader;', function () {
      return obj('java/util/ServiceLoader', { __services: [] });
    });
    def('java/util/ServiceLoader', 'load', '(Ljava/lang/Class;Ljava/lang/ClassLoader;)Ljava/util/ServiceLoader;', function () {
      return obj('java/util/ServiceLoader', { __services: [] });
    });
    def('java/util/ServiceLoader', 'iterator', '()Ljava/util/Iterator;', function () {
      return obj('java/util/Iterator', { __iter: { items: [], index: 0 } });
    });

    def('net/fabricmc/loader/api/FabricLoader', 'getConfigDirectory', '()Ljava/io/File;', function () {
      return obj('java/io/File', { __path: '/config' });
    });
    def('net/fabricmc/loader/api/FabricLoader', 'getEntrypoints',
      '(Ljava/lang/String;Ljava/lang/Class;)Ljava/util/List;', function () {
      return obj('java/util/ArrayList', { __list: [] });
    });

    def('java/util/HashMap', '<init>', '()V', function () {});
    def('java/util/HashMap', 'forEach', '(Ljava/util/function/BiConsumer;)V', function (receiver, args) {
      var consumer = arg(args, 0);
      var entries = [];
      if (receiver && receiver.__map) receiver.__map.forEach(function (value, key) { entries.push([key, value]); });
      entries.forEach(function (entry) {
        jr.invokeVirtualByName(consumer, 'accept', '(Ljava/lang/Object;Ljava/lang/Object;)V', [entry[0], entry[1]]);
      });
    });
    def('java/util/HashMap', '<init>', '(Ljava/util/Map;)V', function (receiver, args) {
      if (!receiver) return;
      if (!receiver.__map) receiver.__map = new Map();
      var source = arg(args, 0);
      if (source && source.__map) source.__map.forEach(function (value, key) { receiver.__map.set(key, value); });
    });
    hostClass('java/util/Hashtable', 'java/util/HashMap');
    hostClass('java/util/WeakHashMap', 'java/util/HashMap', function (object) { object.__map = new Map(); return object; });
    hostClass('java/util/IdentityHashMap', 'java/util/HashMap', function (object) { object.__map = new Map(); return object; });
    hostClass('java/util/Properties', 'java/util/Hashtable', function (object) {
      if (!object.__map) object.__map = new Map();
      return object;
    });
    def('java/util/Properties', 'setProperty', '(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/Object;', function (receiver, args) {
      var key = str(arg(args, 0)); var previous = receiver.__map.get(key); receiver.__map.set(key, arg(args, 1)); return previous === undefined ? null : previous;
    });
    def('java/util/Properties', 'getProperty', '(Ljava/lang/String;)Ljava/lang/String;', function (receiver, args) {
      var value = receiver.__map.get(str(arg(args, 0))); return value === undefined ? null : String(value);
    });
    def('java/util/Properties', 'getProperty', '(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;', function (receiver, args) {
      var value = receiver.__map.get(str(arg(args, 0))); return value === undefined ? String(arg(args, 1)) : String(value);
    });
    def('java/util/Properties', 'load', '(Ljava/io/InputStream;)V', function () {});
    def('java/util/Properties', 'store', '(Ljava/io/OutputStream;Ljava/lang/String;)V', function () {});
    def('java/util/Properties', 'store', '(Ljava/io/Writer;Ljava/lang/String;)V', function () {});

    hostClass('java/nio/charset/Charset', 'java/lang/Object', function (object) { if (!object.__charset) object.__charset = 'UTF-8'; return object; });
    ['UTF_8', 'UTF_16', 'US_ASCII', 'ISO_8859_1'].forEach(function (name) {
      jr.registerHostStaticField('java/nio/charset/Charset', name, 'Ljava/nio/charset/Charset;',
        obj('java/nio/charset/Charset', { __charset: name }));
    });
    def('java/nio/charset/Charset', 'forName', '(Ljava/lang/String;)Ljava/nio/charset/Charset;', function (receiver, args) {
      return obj('java/nio/charset/Charset', { __charset: str(arg(args, 0)) });
    });
    def('java/nio/charset/Charset', 'name', '()Ljava/lang/String;', function (receiver) { return receiver && receiver.__charset ? receiver.__charset : 'UTF-8'; });
    def('java/nio/charset/Charset', 'defaultCharset', '()Ljava/nio/charset/Charset;', function () {
      return obj('java/nio/charset/Charset', { __charset: 'UTF-8' });
    });
    hostClass('java/nio/charset/StandardCharsets', 'java/lang/Object');
    ['UTF_8', 'UTF_16', 'US_ASCII', 'ISO_8859_1'].forEach(function (name) {
      jr.registerHostStaticField('java/nio/charset/StandardCharsets', name, 'Ljava/nio/charset/Charset;',
        obj('java/nio/charset/Charset', { __charset: name }));
    });

    hostClass('java/nio/file/Path', 'java/lang/Object', function (object) { if (!object.__path) object.__path = ''; return object; });
    def('java/io/File', 'toPath', '()Ljava/nio/file/Path;', function (receiver) {
      return obj('java/nio/file/Path', { __path: receiver && receiver.__path ? receiver.__path : '' });
    });

    def('java/util/ArrayList', 'addAll', '(Ljava/util/Collection;)Z', function (receiver, args) {
      var source = arg(args, 0);
      var sourceList = source && source.__list ? source.__list : [];
      var before = receiver.__list.length;
      for (var i = 0; i < sourceList.length; i++) receiver.__list.push(sourceList[i]);
      return receiver.__list.length !== before;
    });
    def('java/util/ArrayList', 'addAll', '(ILjava/util/Collection;)Z', function (receiver, args) {
      var source = arg(args, 1);
      var sourceList = source && source.__list ? source.__list : [];
      var index = arg(args, 0) | 0;
      receiver.__list.splice.apply(receiver.__list, [index, 0].concat(sourceList));
      return sourceList.length > 0;
    });

    def('java/lang/Throwable', 'printStackTrace', '()V', function () {});
    def('java/lang/Throwable', 'getMessage', '()Ljava/lang/String;', function () { return ''; });
    def('java/lang/Throwable', 'getLocalizedMessage', '()Ljava/lang/String;', function () { return ''; });

    hostClass('java/lang/Thread', 'java/lang/Object', function (object) { object.__threadName = ''; return object; });
    def('java/lang/Thread', 'currentThread', '()Ljava/lang/Thread;', function () {
      return obj('java/lang/Thread', { __threadName: 'main' });
    });
    def('java/lang/Thread', 'getName', '()Ljava/lang/String;', function (receiver) { return receiver && receiver.__threadName ? receiver.__threadName : 'main'; });
    def('java/lang/Thread', 'setName', '(Ljava/lang/String;)V', function (receiver, args) { if (receiver) receiver.__threadName = str(arg(args, 0)); });
    def('java/lang/Thread', 'sleep', '(J)V', function () {});
    def('java/lang/Thread', 'start', '()V', function () {});
    def('java/lang/Thread', 'run', '()V', function () {});
    def('java/lang/Thread', 'interrupt', '()V', function () {});
    def('java/lang/Thread', 'isAlive', '()Z', function () { return false; });
    def('java/lang/Thread', 'getId', '()J', function () { return 1n; });
    def('java/lang/Thread', 'getContextClassLoader', '()Ljava/lang/ClassLoader;', function () {
      return obj('java/lang/ClassLoader');
    });
    hostClass('java/lang/ClassLoader', 'java/lang/Object');
    def('java/lang/ClassLoader', 'getResourceAsStream', '(Ljava/lang/String;)Ljava/io/InputStream;', function () {
      return obj('java/io/InputStream');
    });
    def('java/lang/ClassLoader', 'getResource', '(Ljava/lang/String;)Ljava/net/URL;', function () { return null; });
    def('java/lang/ClassLoader', 'loadClass', '(Ljava/lang/String;)Ljava/lang/Class;', function () { return null; });
    hostClass('java/util/Enumeration', 'java/lang/Object', function (object) { object.__items = []; object.__index = 0; return object; });
    def('java/util/Enumeration', 'hasMoreElements', '()Z', function (receiver) { return receiver.__index < receiver.__items.length; });
    def('java/util/Enumeration', 'nextElement', '()Ljava/lang/Object;', function (receiver) {
      return receiver.__items[receiver.__index++] || null;
    });
    def('java/lang/ClassLoader', 'getResources', '(Ljava/lang/String;)Ljava/util/Enumeration;', function () {
      return obj('java/util/Enumeration', { __items: [], __index: 0 });
    });

    hostClass('java/util/function/Predicate', 'java/lang/Object');
    def('java/util/function/Predicate', 'test', '(Ljava/lang/Object;)Z', function () { return false; });
    def('java/util/function/Predicate', 'negate', '()Ljava/util/function/Predicate;', function () { return obj('java/util/function/Predicate'); });
    def('java/util/function/Predicate', 'and', '(Ljava/util/function/Predicate;)Ljava/util/function/Predicate;', function (receiver) { return receiver; });
    def('java/util/function/Predicate', 'or', '(Ljava/util/function/Predicate;)Ljava/util/function/Predicate;', function (receiver) { return receiver; });

    hostClass('java/util/Comparator', 'java/lang/Object');
    def('java/util/Comparator', 'compare', '(Ljava/lang/Object;Ljava/lang/Object;)I', function () { return 0; });
    def('java/util/Comparator', 'naturalOrder', '()Ljava/util/Comparator;', function () { return obj('java/util/Comparator'); });
    def('java/util/Comparator', 'reverseOrder', '()Ljava/util/Comparator;', function () { return obj('java/util/Comparator'); });
    def('java/util/Comparator', 'comparing', '(Ljava/util/function/Function;)Ljava/util/Comparator;', function () { return obj('java/util/Comparator'); });
    def('java/util/Comparator', 'thenComparing', '(Ljava/util/Comparator;)Ljava/util/Comparator;', function (receiver) { return receiver; });
    def('java/util/Comparator', 'reversed', '()Ljava/util/Comparator;', function () { return obj('java/util/Comparator'); });

    hostClass('java/lang/reflect/Constructor', 'java/lang/Object');
    def('java/lang/reflect/Constructor', 'newInstance', '([Ljava/lang/Object;)Ljava/lang/Object;', function () { return null; });
    def('java/lang/reflect/Constructor', 'setAccessible', '(Z)V', function () {});
    def('java/lang/Class', 'getConstructor', '([Ljava/lang/Class;)Ljava/lang/reflect/Constructor;', function (receiver) {
      return obj('java/lang/reflect/Constructor');
    });
    def('java/lang/Class', 'getDeclaredConstructor', '([Ljava/lang/Class;)Ljava/lang/reflect/Constructor;', function () {
      return obj('java/lang/reflect/Constructor');
    });
    def('java/lang/Class', 'getClassLoader', '()Ljava/lang/ClassLoader;', function () { return obj('java/lang/ClassLoader'); });
    def('java/lang/Class', 'forName', '(Ljava/lang/String;)Ljava/lang/Class;', function (receiver, args) { return obj('java/lang/Class', { __hostClass: str(arg(args, 0)).split('.').join('/') }); });
    def('java/lang/ClassLoader', 'getSystemClassLoader', '()Ljava/lang/ClassLoader;', function () { return obj('java/lang/ClassLoader'); });
    def('java/lang/Thread', 'getThreadGroup', '()Ljava/lang/ThreadGroup;', function () { return obj('java/lang/ThreadGroup'); });
    hostClass('java/lang/ThreadGroup', 'java/lang/Object');
    def('java/lang/ThreadGroup', 'getName', '()Ljava/lang/String;', function () { return 'main'; });
    def('java/lang/Class', 'getSimpleName', '()Ljava/lang/String;', function (receiver) {
      var name = receiver && receiver.__hostClass ? receiver.__hostClass : '';
      return name.slice(name.lastIndexOf('/') + 1);
    });
    def('java/lang/Class', 'getName', '()Ljava/lang/String;', function (receiver) {
      var name = receiver && receiver.__hostClass ? receiver.__hostClass : '';
      return name.split('/').join('.');
    });

    hostClass('java/util/regex/Pattern', 'java/lang/Object', function (object) { object.__pattern = ''; return object; });
    hostClass('java/util/regex/Matcher', 'java/lang/Object', function (object) { object.__text = ''; return object; });
    def('java/util/regex/Pattern', 'compile', '(Ljava/lang/String;)Ljava/util/regex/Pattern;', function (receiver, args) {
      return obj('java/util/regex/Pattern', { __pattern: str(arg(args, 0)) });
    });
    def('java/util/regex/Pattern', 'pattern', '()Ljava/lang/String;', function (receiver) { return receiver && receiver.__pattern ? receiver.__pattern : ''; });
    def('java/util/regex/Pattern', 'matcher', '(Ljava/lang/CharSequence;)Ljava/util/regex/Matcher;', function (receiver, args) {
      return obj('java/util/regex/Matcher', { __text: str(arg(args, 0)), __pattern: receiver.__pattern });
    });
    def('java/util/regex/Matcher', 'matches', '()Z', function (receiver) {
      try { return new RegExp('^(?:' + receiver.__pattern + ')$').test(receiver.__text); } catch (error) { return false; }
    });
    def('java/util/regex/Matcher', 'find', '()Z', function (receiver) {
      try { return new RegExp(receiver.__pattern).test(receiver.__text); } catch (error) { return false; }
    });
    def('java/util/regex/Matcher', 'replaceAll', '(Ljava/lang/String;)Ljava/lang/String;', function (receiver, args) {
      try { return receiver.__text.replace(new RegExp(receiver.__pattern, 'g'), str(arg(args, 0))); } catch (error) { return receiver.__text; }
    });

    hostClass('java/util/LinkedHashSet', 'java/util/AbstractSet', function (object) { object.__list = []; return object; });
    def('java/util/LinkedHashSet', 'add', '(Ljava/lang/Object;)Z', function (receiver, args) {
      if (receiver.__list.indexOf(arg(args, 0)) !== -1) return false;
      receiver.__list.push(arg(args, 0)); return true;
    });
    def('java/util/LinkedHashSet', 'contains', '(Ljava/lang/Object;)Z', function (receiver, args) { return receiver.__list.indexOf(arg(args, 0)) !== -1; });
    def('java/util/LinkedHashSet', 'size', '()I', function (receiver) { return receiver.__list.length; });
    def('java/util/LinkedHashSet', 'isEmpty', '()Z', function (receiver) { return receiver.__list.length === 0; });
    def('java/util/LinkedHashSet', 'clear', '()V', function (receiver) { receiver.__list.length = 0; });
    def('java/util/LinkedHashSet', 'iterator', '()Ljava/util/Iterator;', function (receiver) {
      return obj('java/util/Iterator', { __iter: { items: receiver.__list.slice(), index: 0 } });
    });

    /* java.util.HashSet */
    hostClass('java/util/HashSet', 'java/util/AbstractSet', function (object) { object.__set = new Set(); return object; });
    def('java/util/HashSet', 'add', '(Ljava/lang/Object;)Z', function (receiver, args) {
      var before = receiver.__set.size; receiver.__set.add(arg(args, 0)); return receiver.__set.size !== before;
    });
    def('java/util/HashSet', 'contains', '(Ljava/lang/Object;)Z', function (receiver, args) { return receiver.__set.has(arg(args, 0)); });
    def('java/util/HashSet', 'remove', '(Ljava/lang/Object;)Z', function (receiver, args) { return receiver.__set.delete(arg(args, 0)); });
    def('java/util/HashSet', 'size', '()I', function (receiver) { return receiver.__set.size; });
    def('java/util/HashSet', 'isEmpty', '()Z', function (receiver) { return receiver.__set.size === 0; });
    def('java/util/HashSet', 'clear', '()V', function (receiver) { receiver.__set.clear(); });

    /* com.google.common.collect */
    hostClass('com/google/common/collect/ImmutableMap', 'java/lang/Object', function (object) {
      object.__map = new Map();
      return object;
    });
    function immutableMap(pairs) {
      var object = obj('com/google/common/collect/ImmutableMap', { __map: new Map() });
      pairs.forEach(function (pair) { object.__map.set(str(pair[0]), pair[1]); });
      return object;
    }
    def('com/google/common/collect/ImmutableMap', 'of', '()Lcom/google/common/collect/ImmutableMap;', function () { return immutableMap([]); });
    def('com/google/common/collect/ImmutableMap', 'of', '(Ljava/lang/Object;Ljava/lang/Object;)Lcom/google/common/collect/ImmutableMap;', function (receiver, args) {
      return immutableMap([[arg(args, 0), arg(args, 1)]]);
    });
    def('com/google/common/collect/ImmutableMap', 'copyOf', '(Ljava/util/Map;)Lcom/google/common/collect/ImmutableMap;', function (receiver, args) {
      var source = arg(args, 0); var pairs = [];
      if (source && source.__map) source.__map.forEach(function (value, key) { pairs.push([key, value]); });
      return immutableMap(pairs);
    });

    hostClass('com/google/common/collect/ImmutableMap$Builder', 'java/lang/Object', function (object) {
      object.__pairs = [];
      return object;
    });
    def('com/google/common/collect/ImmutableMap', 'builder', '()Lcom/google/common/collect/ImmutableMap$Builder;', function () {
      return obj('com/google/common/collect/ImmutableMap$Builder', { __pairs: [] });
    });
    def('com/google/common/collect/ImmutableMap$Builder', 'put', '(Ljava/lang/Object;Ljava/lang/Object;)Lcom/google/common/collect/ImmutableMap$Builder;', function (receiver, args) {
      receiver.__pairs.push([arg(args, 0), arg(args, 1)]); return receiver;
    });
    def('com/google/common/collect/ImmutableMap$Builder', 'build', '()Lcom/google/common/collect/ImmutableMap;', function (receiver) {
      var object = obj('com/google/common/collect/ImmutableMap', { __map: new Map() });
      receiver.__pairs.forEach(function (pair) { object.__map.set(str(pair[0]), pair[1]); });
      return object;
    });

    hostClass('com/google/common/collect/LinkedListMultimap', 'java/lang/Object', function (object) {
      object.__multimap = new Map();
      return object;
    });
    def('com/google/common/collect/LinkedListMultimap', 'create', '()Lcom/google/common/collect/LinkedListMultimap;', function () {
      return obj('com/google/common/collect/LinkedListMultimap', { __multimap: new Map() });
    });
    def('com/google/common/collect/LinkedListMultimap', 'put', '(Ljava/lang/Object;Ljava/lang/Object;)Z', function (receiver, args) {
      var key = str(arg(args, 0)); var list = receiver.__multimap.get(key) || []; list.push(arg(args, 1)); receiver.__multimap.set(key, list); return true;
    });
    def('com/google/common/collect/LinkedListMultimap', 'size', '()I', function (receiver) {
      var total = 0; receiver.__multimap.forEach(function (list) { total += list.length; }); return total;
    });

    /* net.minecraft.client.ClientBrandRetriever */
    hostClass('net/minecraft/client/ClientBrandRetriever', 'java/lang/Object');
    def('net/minecraft/client/ClientBrandRetriever', 'getClientModName', '()Ljava/lang/String;', function () { return 'updraft'; });

    /* net.minecraft.SharedConstants */
    hostClass('net/minecraft/SharedConstants', 'java/lang/Object');
    jr.registerHostStaticField('net/minecraft/SharedConstants', 'IS_DEVELOPMENT_VERSION', 'Z', false);
    jr.registerHostStaticField('net/minecraft/SharedConstants', 'VERSION_NAME', 'Ljava/lang/String;', '1.14.4');
    def('net/minecraft/SharedConstants', 'getGameVersion', '()Lnet/minecraft/GameVersion;', function () {
      return obj('net/minecraft/GameVersion', { __name: '1.14.4' });
    });
    def('net/minecraft/SharedConstants', 'method_16673', '()Lnet/minecraft/GameVersion;', function () {
      return obj('net/minecraft/GameVersion', { __name: '1.14.4' });
    });
    def('net/minecraft/SharedConstants', 'isValidChar', '(C)Z', function () { return true; });
    def('net/minecraft/SharedConstants', 'stripInvalidChars', '(Ljava/lang/String;)Ljava/lang/String;', function (receiver, args) { return str(arg(args, 0)); });
    hostClass('net/minecraft/GameVersion', 'java/lang/Object', function (object) { object.__name = '1.14.4'; return object; });
    def('net/minecraft/GameVersion', 'getName', '()Ljava/lang/String;', function (receiver) { return receiver && receiver.__name ? receiver.__name : '1.14.4'; });
    def('net/minecraft/GameVersion', 'getReleaseTarget', '()Ljava/lang/String;', function () { return '1.14.4'; });
    def('net/minecraft/GameVersion', 'getProtocolVersion', '()I', function () { return 498; });
    def('net/minecraft/GameVersion', 'getWorldVersion', '()I', function () { return 1976; });
    def('net/minecraft/GameVersion', 'getBuildTime', '()Ljava/util/Date;', function () { return obj('java/util/Date'); });

    /* java.text.DecimalFormatSymbols */
    hostClass('java/text/DecimalFormatSymbols', 'java/lang/Object');
    def('java/text/DecimalFormatSymbols', 'getInstance', '(Ljava/util/Locale;)Ljava/text/DecimalFormatSymbols;', function () {
      return obj('java/text/DecimalFormatSymbols');
    });
    def('java/text/DecimalFormatSymbols', 'getDecimalSeparator', '()C', function () { return 46; });
    def('java/text/DecimalFormatSymbols', 'getGroupingSeparator', '()C', function () { return 44; });
    def('java/text/DecimalFormatSymbols', 'getZeroDigit', '()C', function () { return 48; });
  };
})();

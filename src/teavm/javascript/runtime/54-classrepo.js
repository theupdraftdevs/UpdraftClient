(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;
  var types = runtime.javaTypes;

  var HOST_SUPERS = {
    'java/lang/Object': null,
    'java/lang/Throwable': 'java/lang/Object',
    'java/lang/Exception': 'java/lang/Throwable',
    'java/lang/RuntimeException': 'java/lang/Exception',
    'java/lang/Error': 'java/lang/Throwable',
    'java/lang/NullPointerException': 'java/lang/RuntimeException',
    'java/lang/ArithmeticException': 'java/lang/RuntimeException',
    'java/lang/NegativeArraySizeException': 'java/lang/RuntimeException',
    'java/lang/ArrayIndexOutOfBoundsException': 'java/lang/IndexOutOfBoundsException',
    'java/lang/IndexOutOfBoundsException': 'java/lang/RuntimeException',
    'java/lang/ClassCastException': 'java/lang/RuntimeException',
    'java/lang/IllegalArgumentException': 'java/lang/RuntimeException',
    'java/lang/NumberFormatException': 'java/lang/IllegalArgumentException',
    'java/lang/IllegalStateException': 'java/lang/RuntimeException',
    'java/lang/UnsupportedOperationException': 'java/lang/RuntimeException',
    'java/lang/ClassNotFoundException': 'java/lang/ReflectiveOperationException',
    'java/lang/NoSuchFieldError': 'java/lang/IncompatibleClassChangeError',
    'java/lang/NoSuchMethodError': 'java/lang/IncompatibleClassChangeError',
    'java/lang/IncompatibleClassChangeError': 'java/lang/LinkageError',
    'java/lang/ReflectiveOperationException': 'java/lang/Exception',
    'java/lang/NoClassDefFoundError': 'java/lang/LinkageError',
    'java/lang/LinkageError': 'java/lang/Error',
    'java/lang/ExceptionInInitializerError': 'java/lang/LinkageError',
    'java/lang/StackOverflowError': 'java/lang/VirtualMachineError',
    'java/lang/OutOfMemoryError': 'java/lang/VirtualMachineError',
    'java/lang/VirtualMachineError': 'java/lang/Error',
    'java/lang/AssertionError': 'java/lang/Error',
    'java/lang/InterruptedException': 'java/lang/Exception',
    'java/lang/StringBuilder': 'java/lang/Object',
    'java/lang/StringBuffer': 'java/lang/StringBuilder',
    'java/lang/Number': 'java/lang/Object',
    'java/lang/Integer': 'java/lang/Number',
    'java/lang/Long': 'java/lang/Number',
    'java/lang/Short': 'java/lang/Number',
    'java/lang/Byte': 'java/lang/Number',
    'java/lang/Float': 'java/lang/Number',
    'java/lang/Double': 'java/lang/Number',
    'java/lang/Boolean': 'java/lang/Object',
    'java/lang/Character': 'java/lang/Object',
    'java/lang/Math': 'java/lang/Object',
    'java/lang/System': 'java/lang/Object',
    'java/lang/Class': 'java/lang/Object',
    'java/io/PrintStream': 'java/lang/Object',
    'java/util/List': 'java/util/Collection',
    'java/util/Collection': 'java/lang/Object',
    'java/util/ArrayList': 'java/util/AbstractList',
    'java/util/AbstractList': 'java/util/AbstractCollection',
    'java/util/AbstractCollection': 'java/lang/Object',
    'java/util/Map': 'java/lang/Object',
    'java/util/HashMap': 'java/util/AbstractMap',
    'java/util/AbstractMap': 'java/lang/Object',
    'java/util/Set': 'java/util/Collection',
    'java/util/Iterator': 'java/lang/Object',
    'java/util/Map$Entry': 'java/lang/Object',
    'java/util/Objects': 'java/lang/Object',
    'java/util/Arrays': 'java/lang/Object',
    'java/util/Collections': 'java/lang/Object'
  };

  var HOST_INTERFACES = {
    'java/lang/String': ['java/lang/CharSequence', 'java/lang/Comparable', 'java/io/Serializable'],
    'java/lang/StringBuilder': ['java/lang/CharSequence', 'java/lang/Appendable'],
    'java/util/ArrayList': ['java/util/List', 'java/util/Collection', 'java/lang/Iterable', 'java/io/Serializable', 'java/lang/Cloneable'],
    'java/util/AbstractList': ['java/util/List', 'java/util/Collection', 'java/lang/Iterable'],
    'java/util/HashMap': ['java/util/Map'],
    'java/util/AbstractMap': ['java/util/Map'],
    'java/util/Iterator': ['java/util/Iterator']
  };

  function JavaThrowable(value) {
    this.javaException = value;
    this.name = 'JavaThrowable';
    var className = value && (value.__hostClass ||
      (value.__javaObject && value.__javaObject.name)) || 'java/lang/Throwable';
    var message = value && typeof value === 'object' && value.message ? String(value.message) : '';
    this.javaClass = className;
    this.message = message ? className + ': ' + message : className;
  }
  JavaThrowable.prototype = Object.create(Error.prototype);
  JavaThrowable.prototype.constructor = JavaThrowable;

  function JavaRuntime(options) {
    options = options || {};
    this.classes = Object.create(null);
    this.hostClasses = Object.create(null);
    this.hostMethods = Object.create(null);
    this.hostStaticFields = Object.create(null);
    this.hostInstanceFields = Object.create(null);
    this.hostFactories = Object.create(null);
    this.sourceByClass = Object.create(null);
    this.log = typeof options.log === 'function' ? options.log : function (message) {
      if (typeof console !== 'undefined' && console.log) console.log(message);
    };
    this.callDepth = 0;
    this.instructionCount = 0;
    this.limits = Object.assign({
      maxInstructions: 2000000,
      maxCallDepth: 512,
      maxArrayLength: 1000000,
      maxStringLength: 1 << 20,
      maxObjects: 200000
    }, options.limits || {});
    this.objectCount = 0;
    // Host bindings are plain callbacks that receive this runtime instance and
    // commonly need the descriptor helpers (e.g. StringBuilder.append(J) uses
    // javaTypes.toLong). Expose them here so `jr.javaTypes` always resolves.
    this.javaTypes = runtime.javaTypes;
    if (typeof runtime.installDefaultHostBindings === 'function') {
      runtime.installDefaultHostBindings(this);
    }
    if (typeof runtime.installLog4jBindings === 'function') {
      runtime.installLog4jBindings(this);
    }
    if (typeof runtime.installCommonLibBindings === 'function') {
      runtime.installCommonLibBindings(this);
    }
  }

  JavaRuntime.prototype.registerHostMethod = function (owner, name, descriptor, fn) {
    this.hostMethods[owner + '#' + name + descriptor] = fn;
  };

  JavaRuntime.prototype.registerHostStaticField = function (owner, name, descriptor, value) {
    this.hostStaticFields[owner + '#' + name + ':' + descriptor] = { value: value };
  };

  JavaRuntime.prototype.registerHostField = function (owner, name, descriptor, getter) {
    if (typeof getter !== 'function') throw new TypeError('Host field getter must be a function');
    this.hostInstanceFields[owner + '#' + name + ':' + descriptor] = getter;
  };

  JavaRuntime.prototype.registerHostClass = function (name, superName, factory) {
    if (superName) HOST_SUPERS[name] = superName;
    this.hostFactories[name] = factory || function (runtimeInstance) {
      return { __javaObject: runtimeInstance.ensureHostClass(name), __hostClass: name };
    };
  };

  JavaRuntime.prototype.registerHostInterfaces = function (name, interfaces) {
    HOST_INTERFACES[name] = interfaces || [];
  };

  JavaRuntime.prototype.ensureHostClass = function (name) {
    var cached = this.hostClasses[name];
    if (cached) return cached;
    var superName = Object.prototype.hasOwnProperty.call(HOST_SUPERS, name) ? HOST_SUPERS[name] : 'java/lang/Object';
    var info = {
      name: name,
      superName: superName,
      interfaces: (HOST_INTERFACES[name] || []).slice(),
      classFile: null,
      source: 'host',
      host: true,
      statics: Object.create(null),
      initialized: true,
      initializing: false,
      erroneous: null
    };
    this.hostClasses[name] = info;
    return info;
  };

  JavaRuntime.prototype.addClassBuffer = function (buffer, source) {
    return this.addParsedClass(runtime.parseClassFile(buffer), source);
  };

  JavaRuntime.prototype.addParsedClass = function (classFile, source) {
    if (this.classes[classFile.name]) {
      throw new Error('Duplicate class definition: ' + classFile.name);
    }
    var info = {
      name: classFile.name,
      superName: classFile.superName,
      interfaces: classFile.interfaces.slice(),
      classFile: classFile,
      source: source || null,
      host: false,
      statics: Object.create(null),
      initialized: false,
      initializing: false,
      erroneous: null
    };
    this.classes[classFile.name] = info;
    if (source) this.sourceByClass[classFile.name] = source;
    return info;
  };

  JavaRuntime.prototype.findClass = function (name) {
    if (this.classes[name]) return this.classes[name];
    if (this.hostClasses[name]) return this.hostClasses[name];
    if (this.hostFactories[name]) return this.ensureHostClass(name);
    return null;
  };

  JavaRuntime.prototype.classInfo = function (name) {
    var info = this.findClass(name);
    if (!info) this.throwJava('java/lang/NoClassDefFoundError', name);
    return info;
  };

  JavaRuntime.prototype.superInfo = function (info) {
    if (!info || !info.superName) return null;
    return this.findClass(info.superName);
  };

  JavaRuntime.prototype.walkHierarchy = function (info, visit) {
    var seen = Object.create(null);
    var queue = [info];
    while (queue.length) {
      var current = queue.shift();
      if (!current || seen[current.name]) continue;
      seen[current.name] = true;
      if (visit(current) === false) return;
      if (current.superName) {
        var parent = this.findClass(current.superName);
        if (parent) queue.push(parent);
      }
      for (var i = 0; i < current.interfaces.length; i++) {
        var iface = this.findClass(current.interfaces[i]);
        if (iface) queue.push(iface);
      }
    }
  };

  JavaRuntime.prototype.findField = function (startInfo, name, descriptor) {
    var found = null;
    this.walkHierarchy(startInfo, function (info) {
      if (!info.classFile) return;
      for (var i = 0; i < info.classFile.fields.length; i++) {
        var field = info.classFile.fields[i];
        if (field.name === name && field.descriptor === descriptor) {
          found = { owner: info, field: field };
          return false;
        }
      }
    });
    return found;
  };

  JavaRuntime.prototype.findMethod = function (startInfo, name, descriptor) {
    var found = null;
    this.walkHierarchy(startInfo, function (info) {
      if (!info.classFile) return;
      for (var i = 0; i < info.classFile.methods.length; i++) {
        var method = info.classFile.methods[i];
        if (method.name === name && method.descriptor === descriptor) {
          found = { owner: info, method: method };
          return false;
        }
      }
    });
    return found;
  };

  JavaRuntime.prototype.initializeClass = function (info) {
    if (!info || info.host || info.initialized) return;
    if (info.erroneous) throw info.erroneous;
    if (info.initializing) return;
    info.initializing = true;
    try {
      if (info.superName) {
        var parent = this.findClass(info.superName);
        if (parent) this.initializeClass(parent);
      }
      var clinit = this.findDeclaredMethod(info, '<clinit>', '()V');
      if (clinit) this.execute(clinit.owner, clinit.method, [], false);
      info.initialized = true;
    } catch (error) {
      info.erroneous = error;
      throw error;
    } finally {
      info.initializing = false;
    }
  };

  JavaRuntime.prototype.findDeclaredMethod = function (info, name, descriptor) {
    if (!info.classFile) return null;
    for (var i = 0; i < info.classFile.methods.length; i++) {
      var method = info.classFile.methods[i];
      if (method.name === name && method.descriptor === descriptor) {
        return { owner: info, method: method };
      }
    }
    return null;
  };

  JavaRuntime.prototype.allocateObject = function (info) {
    if (this.objectCount++ > this.limits.maxObjects) {
      this.throwJava('java/lang/OutOfMemoryError', 'Object allocation limit exceeded');
    }
    var factory = this.hostFactories[info.name];
    if (factory) return factory(this);
    return { __javaObject: info, __fields: Object.create(null) };
  };

  JavaRuntime.prototype.newArray = function (arrayDescriptor, length) {
    if (!Number.isInteger(length) || length < 0) {
      this.throwJava('java/lang/NegativeArraySizeException', String(length));
    }
    if (length > this.limits.maxArrayLength) {
      this.throwJava('java/lang/OutOfMemoryError', 'Array length limit exceeded');
    }
    if (this.objectCount++ > this.limits.maxObjects) {
      this.throwJava('java/lang/OutOfMemoryError', 'Object allocation limit exceeded');
    }
    var component = arrayDescriptor.slice(1);
    var data = new Array(length);
    var initial = types.defaultValue(component);
    for (var i = 0; i < length; i++) data[i] = initial;
    return { __javaArray: true, type: arrayDescriptor, data: data };
  };

  JavaRuntime.prototype.multiArray = function (arrayDescriptor, dimensions, index) {
    var length = types.toInt(dimensions[index]);
    var array = this.newArray(arrayDescriptor, length);
    if (index + 1 < dimensions.length) {
      var component = arrayDescriptor.slice(1);
      for (var i = 0; i < array.data.length; i++) {
        array.data[i] = this.multiArray(component, dimensions, index + 1);
      }
    }
    return array;
  };

  JavaRuntime.prototype.defaultFieldValue = function (descriptor) {
    return types.defaultValue(descriptor);
  };

  JavaRuntime.prototype.instanceFieldKey = function (ownerInfo, name, descriptor) {
    return ownerInfo.name + '#' + name + ':' + descriptor;
  };

  JavaRuntime.prototype.getInstanceField = function (object, name, descriptor, refOwner) {
    if (object === null || object === undefined) this.throwJava('java/lang/NullPointerException', name);
    var objectInfo = this.objectClassInfo(object);
    var field = this.findField(objectInfo, name, descriptor) ||
      (refOwner ? this.findField(refOwner, name, descriptor) : null);
    if (!field) {
      var hostOwner = refOwner || objectInfo;
      var hostGetter = this.hostInstanceFields[hostOwner.name + '#' + name + ':' + descriptor];
      if (hostGetter) return hostGetter.call(this, object);
      this.throwJava('java/lang/NoSuchFieldError', name);
    }
    var key = this.instanceFieldKey(field.owner, name, descriptor);
    if (object.__fields && Object.prototype.hasOwnProperty.call(object.__fields, key)) {
      return object.__fields[key];
    }
    return this.defaultFieldValue(descriptor);
  };

  JavaRuntime.prototype.putInstanceField = function (object, name, descriptor, value, refOwner) {
    if (object === null || object === undefined) this.throwJava('java/lang/NullPointerException', name);
    var objectInfo = this.objectClassInfo(object);
    var field = this.findField(objectInfo, name, descriptor) ||
      (refOwner ? this.findField(refOwner, name, descriptor) : null);
    if (!field) {
      var hostOwner = refOwner || objectInfo;
      if (this.hostInstanceFields[hostOwner.name + '#' + name + ':' + descriptor]) {
        this.throwJava('java/lang/IllegalAccessError', 'Cannot write host field ' + name);
      }
      this.throwJava('java/lang/NoSuchFieldError', name);
    }
    if (!object.__fields) {
      if (object.__hostClass) return;
      this.throwJava('java/lang/IllegalStateException', 'Object has no fields: ' + this.objectClassName(object));
    }
    object.__fields[this.instanceFieldKey(field.owner, name, descriptor)] = value;
  };

  JavaRuntime.prototype.getStaticField = function (refOwner, name, descriptor) {
    var field = this.findField(refOwner, name, descriptor);
    if (!field) {
      var hostKey = refOwner.name + '#' + name + ':' + descriptor;
      var stored = this.hostStaticFields[hostKey];
      if (stored) return stored.value;
      this.throwJava('java/lang/NoSuchFieldError', refOwner.name + '.' + name);
    }
    this.initializeClass(field.owner);
    var key = name + ':' + descriptor;
    if (Object.prototype.hasOwnProperty.call(field.owner.statics, key)) return field.owner.statics[key];
    return this.defaultFieldValue(descriptor);
  };

  JavaRuntime.prototype.putStaticField = function (refOwner, name, descriptor, value) {
    var field = this.findField(refOwner, name, descriptor);
    if (!field) {
      var hostKey = refOwner.name + '#' + name + ':' + descriptor;
      if (this.hostStaticFields[hostKey]) {
        this.hostStaticFields[hostKey].value = value;
        return;
      }
      this.throwJava('java/lang/NoSuchFieldError', refOwner.name + '.' + name);
    }
    this.initializeClass(field.owner);
    field.owner.statics[name + ':' + descriptor] = value;
  };

  JavaRuntime.prototype.objectClassInfo = function (value) {
    if (value && value.__javaObject) return value.__javaObject;
    if (typeof value === 'string') return this.ensureHostClass('java/lang/String');
    if (value && value.__javaArray) return this.ensureHostClass('java/lang/Object');
    if (value && value.__javaClassObject) return this.ensureHostClass('java/lang/Class');
    return this.ensureHostClass('java/lang/Object');
  };

  JavaRuntime.prototype.objectClassName = function (value) {
    if (value === null || value === undefined) return 'null';
    if (typeof value === 'string') return 'java/lang/String';
    if (value.__javaArray) return value.type;
    if (value.__javaClassObject) return 'java/lang/Class';
    if (value.__javaObject) return value.__javaObject.name;
    return 'java/lang/Object';
  };

  JavaRuntime.prototype.isInstance = function (value, className) {
    if (value === null || value === undefined) return false;
    if (className === 'java/lang/Object') return true;
    if (typeof value === 'string') {
      return className === 'java/lang/String' || className === 'java/lang/CharSequence' ||
        className === 'java/lang/Comparable' || className === 'java/io/Serializable';
    }
    if (value.__javaArray) {
      if (className === 'java/lang/Cloneable' || className === 'java/io/Serializable') return true;
      if (className.charAt(0) !== '[') return false;
      return this.isArrayAssignable(value.type, className);
    }
    if (value.__javaClassObject) return className === 'java/lang/Class' || className === 'java/lang/Object';
    if (!value.__javaObject) return false;
    var self = this;
    var matched = false;
    this.walkHierarchy(value.__javaObject, function (info) {
      if (info.name === className) {
        matched = true;
        return false;
      }
    });
    return matched;
  };

  JavaRuntime.prototype.isArrayAssignable = function (fromType, toType) {
    if (fromType === toType) return true;
    if (toType.charAt(0) !== '[') return false;
    if (fromType.charAt(0) !== '[') return false;
    var fromComponent = fromType.slice(1);
    var toComponent = toType.slice(1);
    if (fromComponent === toComponent) return true;
    if (fromComponent.charAt(0) === 'L' && toComponent.charAt(0) === 'L') {
      return this.isAssignable(fromComponent, toComponent);
    }
    if (fromComponent.charAt(0) === '[' && toComponent.charAt(0) === '[') {
      return this.isArrayAssignable(fromComponent, toComponent);
    }
    return false;
  };

  JavaRuntime.prototype.isAssignable = function (fromDescriptor, toDescriptor) {
    if (fromDescriptor === toDescriptor) return true;
    if (toDescriptor === 'Ljava/lang/Object;') return true;
    if (fromDescriptor.charAt(0) === '[') {
      if (toDescriptor === 'Ljava/lang/Cloneable;' || toDescriptor === 'Ljava/io/Serializable;') return true;
      if (toDescriptor.charAt(0) === '[') return this.isArrayAssignable(fromDescriptor, toDescriptor);
      return false;
    }
    if (fromDescriptor.charAt(0) !== 'L' || toDescriptor.charAt(0) !== 'L') return false;
    var info = this.findClass(types.classNameOf(fromDescriptor));
    if (!info) return false;
    var target = types.classNameOf(toDescriptor);
    var self = this;
    var matched = false;
    this.walkHierarchy(info, function (current) {
      if (current.name === target) {
        matched = true;
        return false;
      }
    });
    return matched;
  };

  JavaRuntime.prototype.makeException = function (className, message) {
    var info = this.ensureHostClass(className);
    return { __javaObject: info, __hostClass: className, __exception: true, message: message || '' };
  };

  JavaRuntime.prototype.throwJava = function (className, message) {
    throw new JavaThrowable(this.makeException(className, message));
  };

  JavaRuntime.prototype.throwValue = function (value) {
    if (value === null || value === undefined) {
      this.throwJava('java/lang/NullPointerException', 'athrow with null');
    }
    throw new JavaThrowable(value);
  };

  JavaRuntime.prototype.toJavaString = function (value) {
    if (value === null || value === undefined) return 'null';
    if (typeof value === 'string') return value;
    if (typeof value === 'boolean') return value ? 'true' : 'false';
    if (typeof value === 'bigint') return value.toString();
    if (typeof value === 'number') return String(value);
    if (value.__boxed !== undefined) return this.toJavaString(value.__boxed);
    if (value.__javaClassObject) return 'class ' + value.name;
    if (value.__javaArray) return this.objectClassName(value);
    if (value.__exception) return value.__hostClass + (value.message ? ': ' + value.message : '');
    return this.objectClassName(value) + '@' + (this.identityHash(value) >>> 0).toString(16);
  };

  JavaRuntime.prototype.formatForType = function (value, descriptor) {
    if (!descriptor) return this.toJavaString(value);
    var ch = descriptor.charAt(0);
    if (ch === 'Z') return value ? 'true' : 'false';
    if (ch === 'C') return String.fromCharCode(types.toInt(value) & 0xffff);
    if (ch === 'J') return types.toLong(value).toString();
    if (ch === 'D' || ch === 'F') {
      var number = types.toNumber(value);
      if (!isFinite(number)) return String(number);
      if (Number.isInteger(number)) return number.toFixed(1);
      return String(number);
    }
    if (ch === 'B' || ch === 'S' || ch === 'I') return String(types.toInt(value));
    return this.toJavaString(value);
  };

  JavaRuntime.prototype.identityHash = function (value) {
    if (value === null || value === undefined) return 0;
    if (typeof value === 'string') return this.stringHash(value);
    if (typeof value !== 'object') return 0;
    if (!value.__identityHash) {
      value.__identityHash = (Math.floor(Math.random() * 0x7fffffff) | 0) || 1;
    }
    return value.__identityHash;
  };

  JavaRuntime.prototype.stringHash = function (value) {
    var hash = 0;
    for (var i = 0; i < value.length; i++) {
      hash = (Math.imul(hash, 31) + value.charCodeAt(i)) | 0;
    }
    return hash;
  };

  runtime.JavaThrowable = JavaThrowable;
  runtime.JavaRuntime = JavaRuntime;
  runtime.createJavaRuntime = function (options) {
    return new JavaRuntime(options);
  };
  runtime.hostExceptionSuper = function (name) {
    return Object.prototype.hasOwnProperty.call(HOST_SUPERS, name) ? HOST_SUPERS[name] : 'java/lang/Object';
  };
})();

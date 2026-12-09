(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  /**
   * Installs the host Java library bindings used by the interpreter. This is
   * intentionally a constrained subset of the JDK: the classes reachable from
   * typical client mods are implemented in plain JavaScript, while unrelated
   * APIs (reflection, threads, file I/O, networking) are deliberately absent.
   * Calling an unimplemented method raises NoSuchMethodError instead of
   * silently doing nothing.
   */
  runtime.installDefaultHostBindings = function (jr) {
    var HOST_CLASSES = [
      ['java/lang/Object', null],
      ['java/lang/Number', 'java/lang/Object'],
      ['java/lang/CharSequence', 'java/lang/Object'],
      ['java/lang/Comparable', 'java/lang/Object'],
      ['java/lang/Iterable', 'java/lang/Object'],
      ['java/lang/Appendable', 'java/lang/Object'],
      ['java/lang/Cloneable', 'java/lang/Object'],
      ['java/io/Serializable', 'java/lang/Object'],
      ['java/lang/String', 'java/lang/Object'],
      ['java/lang/Class', 'java/lang/Object'],
      ['java/lang/Math', 'java/lang/Object'],
      ['java/lang/System', 'java/lang/Object'],
      ['java/lang/Throwable', 'java/lang/Object'],
      ['java/lang/Exception', 'java/lang/Throwable'],
      ['java/lang/RuntimeException', 'java/lang/Exception'],
      ['java/lang/Error', 'java/lang/Throwable'],
      ['java/lang/NullPointerException', 'java/lang/RuntimeException'],
      ['java/lang/ArithmeticException', 'java/lang/RuntimeException'],
      ['java/lang/NegativeArraySizeException', 'java/lang/RuntimeException'],
      ['java/lang/IndexOutOfBoundsException', 'java/lang/RuntimeException'],
      ['java/lang/ArrayIndexOutOfBoundsException', 'java/lang/IndexOutOfBoundsException'],
      ['java/lang/StringIndexOutOfBoundsException', 'java/lang/IndexOutOfBoundsException'],
      ['java/util/NoSuchElementException', 'java/lang/RuntimeException'],
      ['java/lang/ClassCastException', 'java/lang/RuntimeException'],
      ['java/lang/IllegalArgumentException', 'java/lang/RuntimeException'],
      ['java/lang/NumberFormatException', 'java/lang/IllegalArgumentException'],
      ['java/lang/IllegalStateException', 'java/lang/RuntimeException'],
      ['java/lang/UnsupportedOperationException', 'java/lang/RuntimeException'],
      ['java/lang/LinkageError', 'java/lang/Error'],
      ['java/lang/IncompatibleClassChangeError', 'java/lang/LinkageError'],
      ['java/lang/NoSuchFieldError', 'java/lang/IncompatibleClassChangeError'],
      ['java/lang/NoSuchMethodError', 'java/lang/IncompatibleClassChangeError'],
      ['java/lang/NoClassDefFoundError', 'java/lang/LinkageError'],
      ['java/lang/ExceptionInInitializerError', 'java/lang/LinkageError'],
      ['java/lang/VirtualMachineError', 'java/lang/Error'],
      ['java/lang/StackOverflowError', 'java/lang/VirtualMachineError'],
      ['java/lang/OutOfMemoryError', 'java/lang/VirtualMachineError'],
      ['java/lang/AssertionError', 'java/lang/Error'],
      ['java/io/PrintStream', 'java/lang/Object'],
      ['java/util/Collection', 'java/lang/Object'],
      ['java/util/List', 'java/util/Collection'],
      ['java/util/AbstractCollection', 'java/lang/Object'],
      ['java/util/AbstractList', 'java/util/AbstractCollection'],
      ['java/util/Map', 'java/lang/Object'],
      ['java/util/AbstractMap', 'java/lang/Object'],
      ['java/util/Set', 'java/util/Collection'],
      ['java/util/Iterator', 'java/lang/Object'],
      ['java/util/Map$Entry', 'java/lang/Object'],
      ['java/util/Objects', 'java/lang/Object'],
      ['java/util/Arrays', 'java/lang/Object'],
      ['java/util/Collections', 'java/lang/Object']
    ];
    for (var hc = 0; hc < HOST_CLASSES.length; hc++) {
      jr.registerHostClass(HOST_CLASSES[hc][0], HOST_CLASSES[hc][1]);
    }

    function def(owner, name, descriptor, fn) {
      jr.registerHostMethod(owner, name, descriptor, fn);
    }
    function defStatic(owner, name, descriptor, fn) {
      jr.registerHostMethod(owner, name, descriptor, fn);
    }
    function isNull(value) {
      return value === null || value === undefined;
    }
    function unbox(value) {
      if (value && typeof value === 'object' && Object.prototype.hasOwnProperty.call(value, '__boxed')) {
        return value.__boxed;
      }
      return value;
    }
    function str(value) {
      return jr.toJavaString(unbox(value));
    }
    function asArray(value) {
      if (!value || !value.__javaArray) {
        jr.throwJava('java/lang/NullPointerException', 'array operation');
      }
      return value;
    }
    function arrayFrom(type, items) {
      return { __javaArray: true, type: type, data: items };
    }
    function boxed(name, value) {
      return { __javaObject: jr.ensureHostClass(name), __hostClass: name, __boxed: value };
    }
    function listOf(name, items) {
      return { __javaObject: jr.ensureHostClass(name), __hostClass: name, __list: items };
    }
    function mapOf(name) {
      return { __javaObject: jr.ensureHostClass(name), __hostClass: name, __map: new Map() };
    }
    function iteratorOf(items) {
      return { __javaObject: jr.ensureHostClass('java/util/Iterator'), __hostClass: 'java/util/Iterator', __iter: { items: items, index: 0 } };
    }
    function entryOf(key, value, map) {
      var entry = { __javaObject: jr.ensureHostClass('java/util/Map$Entry'), __hostClass: 'java/util/Map$Entry', __entry: { key: key, value: value, map: map } };
      return entry;
    }
    function requireList(value) {
      if (!value || !value.__list) jr.throwJava('java/lang/ClassCastException', 'not a List');
      return value.__list;
    }
    function requireMap(value) {
      if (!value || !value.__map) jr.throwJava('java/lang/ClassCastException', 'not a Map');
      return value.__map;
    }
    function parseInteger(text, radix) {
      var value = parseInt(String(text), radix || 10);
      if (isNaN(value) || String(text).trim() !== String(text)) {
        jr.throwJava('java/lang/NumberFormatException', String(text));
      }
      return value | 0;
    }

    // --- java.lang.Object -------------------------------------------------
    def('java/lang/Object', '<init>', '()V', function () { return undefined; });
    def('java/lang/Object', 'toString', '()Ljava/lang/String;', function (receiver) { return jr.toJavaString(receiver); });
    def('java/lang/Object', 'equals', '(Ljava/lang/Object;)Z', function (receiver, args) {
      if (typeof receiver === 'string') return receiver === args[0] ? 1 : 0;
      return receiver === args[0] ? 1 : 0;
    });
    def('java/lang/Object', 'hashCode', '()I', function (receiver) { return jr.identityHash(receiver); });
    def('java/lang/Object', 'getClass', '()Ljava/lang/Class;', function (receiver) {
      return { __javaClassObject: true, name: jr.objectClassName(receiver) };
    });

    // --- java.lang.String -------------------------------------------------
    var S = 'java/lang/String';
    def(S, '<init>', '()V', function () { return undefined; });
    def(S, 'length', '()I', function (receiver) { return receiver.length; });
    def(S, 'isEmpty', '()Z', function (receiver) { return receiver.length === 0 ? 1 : 0; });
    def(S, 'charAt', '(I)C', function (receiver, args) {
      var i = args[0] | 0;
      if (i < 0 || i >= receiver.length) jr.throwJava('java/lang/StringIndexOutOfBoundsException', String(i));
      return receiver.charCodeAt(i);
    });
    def(S, 'equals', '(Ljava/lang/Object;)Z', function (receiver, args) {
      return (typeof args[0] === 'string' && receiver === args[0]) ? 1 : 0;
    });
    def(S, 'equalsIgnoreCase', '(Ljava/lang/String;)Z', function (receiver, args) {
      return typeof args[0] === 'string' && receiver.toLowerCase() === args[0].toLowerCase() ? 1 : 0;
    });
    def(S, 'hashCode', '()I', function (receiver) { return jr.stringHash(receiver); });
    def(S, 'toString', '()Ljava/lang/String;', function (receiver) { return receiver; });
    def(S, 'substring', '(I)Ljava/lang/String;', function (receiver, args) { return receiver.substring(args[0] | 0); });
    def(S, 'substring', '(II)Ljava/lang/String;', function (receiver, args) { return receiver.substring(args[0] | 0, args[1] | 0); });
    def(S, 'concat', '(Ljava/lang/String;)Ljava/lang/String;', function (receiver, args) { return receiver + str(args[0]); });
    def(S, 'indexOf', '(Ljava/lang/String;)I', function (receiver, args) { return receiver.indexOf(str(args[0])); });
    def(S, 'indexOf', '(Ljava/lang/String;I)I', function (receiver, args) { return receiver.indexOf(str(args[0]), args[1] | 0); });
    def(S, 'indexOf', '(I)I', function (receiver, args) { return receiver.indexOf(String.fromCharCode(args[0] & 0xffff)); });
    def(S, 'lastIndexOf', '(Ljava/lang/String;)I', function (receiver, args) { return receiver.lastIndexOf(str(args[0])); });
    def(S, 'contains', '(Ljava/lang/CharSequence;)Z', function (receiver, args) { return receiver.indexOf(str(args[0])) !== -1 ? 1 : 0; });
    def(S, 'startsWith', '(Ljava/lang/String;)Z', function (receiver, args) { return receiver.startsWith(str(args[0])) ? 1 : 0; });
    def(S, 'endsWith', '(Ljava/lang/String;)Z', function (receiver, args) { return receiver.endsWith(str(args[0])) ? 1 : 0; });
    def(S, 'toLowerCase', '()Ljava/lang/String;', function (receiver) { return receiver.toLowerCase(); });
    def(S, 'toUpperCase', '()Ljava/lang/String;', function (receiver) { return receiver.toUpperCase(); });
    def(S, 'trim', '()Ljava/lang/String;', function (receiver) { return receiver.trim(); });
    def(S, 'replace', '(CC)Ljava/lang/String;', function (receiver, args) {
      return receiver.split(String.fromCharCode(args[0] & 0xffff)).join(String.fromCharCode(args[1] & 0xffff));
    });
    def(S, 'replace', '(Ljava/lang/CharSequence;Ljava/lang/CharSequence;)Ljava/lang/String;', function (receiver, args) {
      return receiver.split(str(args[0])).join(str(args[1]));
    });
    def(S, 'split', '(Ljava/lang/String;)[Ljava/lang/String;', function (receiver, args) {
      var parts = receiver.split(str(args[0]));
      return arrayFrom('[Ljava/lang/String;', parts);
    });
    def(S, 'toCharArray', '()[C', function (receiver) {
      var data = new Array(receiver.length);
      for (var i = 0; i < receiver.length; i++) data[i] = receiver.charCodeAt(i);
      return arrayFrom('[C', data);
    });
    def(S, 'compareTo', '(Ljava/lang/String;)I', function (receiver, args) {
      var a = receiver; var b = str(args[0]);
      return a < b ? -1 : (a > b ? 1 : 0);
    });
    defStatic(S, 'valueOf', '(I)Ljava/lang/String;', function (receiver, args) { return String(args[0] | 0); });
    defStatic(S, 'valueOf', '(J)Ljava/lang/String;', function (receiver, args) { return jr.javaTypes.toLong(args[0]).toString(); });
    defStatic(S, 'valueOf', '(F)Ljava/lang/String;', function (receiver, args) { return jr.formatForType(args[0], 'F'); });
    defStatic(S, 'valueOf', '(D)Ljava/lang/String;', function (receiver, args) { return jr.formatForType(args[0], 'D'); });
    defStatic(S, 'valueOf', '(Z)Ljava/lang/String;', function (receiver, args) { return args[0] ? 'true' : 'false'; });
    defStatic(S, 'valueOf', '(C)Ljava/lang/String;', function (receiver, args) { return String.fromCharCode(args[0] & 0xffff); });
    defStatic(S, 'valueOf', '(Ljava/lang/Object;)Ljava/lang/String;', function (receiver, args) { return str(args[0]); });
    defStatic(S, 'format', '(Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;', function (receiver, args) {
      var format = str(args[0]);
      var values = asArray(args[1]).data;
      var index = 0;
      return format.replace(/%([%sdfxcb])/g, function (match, kind) {
        if (kind === '%') return '%';
        var value = values[index++];
        if (kind === 's') return str(value);
        if (kind === 'd') return String(jr.javaTypes.toInt(unbox(value)));
        if (kind === 'f') return Number(unbox(value)).toFixed(6);
        if (kind === 'x') return (jr.javaTypes.toInt(unbox(value)) >>> 0).toString(16);
        if (kind === 'c') return String.fromCharCode(jr.javaTypes.toInt(unbox(value)) & 0xffff);
        return unbox(value) ? 'true' : 'false';
      });
    });

    // --- java.lang.StringBuilder / StringBuffer ---------------------------
    function registerBuilder(name, superName) {
      jr.registerHostClass(name, superName, function (runtimeInstance) {
        return { __javaObject: runtimeInstance.ensureHostClass(name), __hostClass: name, __sb: '' };
      });
      def(name, '<init>', '()V', function (receiver) { receiver.__sb = ''; return undefined; });
      def(name, '<init>', '(I)V', function (receiver) { receiver.__sb = ''; return undefined; });
      def(name, '<init>', '(Ljava/lang/String;)V', function (receiver, args) { receiver.__sb = str(args[0]); return undefined; });
      def(name, '<init>', '(Ljava/lang/CharSequence;)V', function (receiver, args) { receiver.__sb = str(args[0]); return undefined; });
      var appendDescriptors = {
        '(Ljava/lang/String;)': function (v) { return str(v); },
        '(Ljava/lang/Object;)': function (v) { return str(v); },
        '(Ljava/lang/CharSequence;)': function (v) { return str(v); },
        '(I)': function (v) { return String(v | 0); },
        '(J)': function (v) { return jr.javaTypes.toLong(v).toString(); },
        '(F)': function (v) { return jr.formatForType(v, 'F'); },
        '(D)': function (v) { return jr.formatForType(v, 'D'); },
        '(Z)': function (v) { return v ? 'true' : 'false'; },
        '(C)': function (v) { return String.fromCharCode(v & 0xffff); }
      };
      Object.keys(appendDescriptors).forEach(function (prefix) {
        var descriptor = prefix + 'L' + name + ';';
        def(name, 'append', descriptor, function (receiver, args) {
          receiver.__sb += appendDescriptors[prefix](args[0]);
          return receiver;
        });
      });
      def(name, 'toString', '()Ljava/lang/String;', function (receiver) { return receiver.__sb; });
      def(name, 'length', '()I', function (receiver) { return receiver.__sb.length; });
      def(name, 'charAt', '(I)C', function (receiver, args) {
        var i = args[0] | 0;
        if (i < 0 || i >= receiver.__sb.length) jr.throwJava('java/lang/StringIndexOutOfBoundsException', String(i));
        return receiver.__sb.charCodeAt(i);
      });
      def(name, 'setLength', '(I)V', function (receiver, args) {
        var length = args[0] | 0;
        if (length < receiver.__sb.length) receiver.__sb = receiver.__sb.substring(0, length);
        else while (receiver.__sb.length < length) receiver.__sb += '\u0000';
        return undefined;
      });
      def(name, 'reverse', '()L' + name + ';', function (receiver) {
        receiver.__sb = receiver.__sb.split('').reverse().join('');
        return receiver;
      });
    }
    registerBuilder('java/lang/StringBuilder', 'java/lang/Object');
    registerBuilder('java/lang/StringBuffer', 'java/lang/StringBuilder');

    // --- Boxed primitives -------------------------------------------------
    function registerBox(name, superName, sample, fromArg) {
      jr.registerHostClass(name, superName, function (runtimeInstance) {
        return { __javaObject: runtimeInstance.ensureHostClass(name), __hostClass: name, __boxed: sample };
      });
      def(name, '<init>', '(Ljava/lang/String;)V', function (receiver, args) { receiver.__boxed = fromArg(args[0]); return undefined; });
      def(name, 'toString', '()Ljava/lang/String;', function (receiver) { return jr.toJavaString(receiver.__boxed); });
      def(name, 'equals', '(Ljava/lang/Object;)Z', function (receiver, args) {
        return unbox(args[0]) === receiver.__boxed ? 1 : 0;
      });
      def(name, 'hashCode', '()I', function (receiver) { return jr.identityHash(receiver.__boxed); });
    }
    registerBox('java/lang/Integer', 'java/lang/Number', 0, function (v) { return parseInteger(v, 10); });
    registerBox('java/lang/Long', 'java/lang/Number', 0n, function (v) { return BigInt(String(v)); });
    registerBox('java/lang/Short', 'java/lang/Number', 0, function (v) { return parseInteger(v, 10); });
    registerBox('java/lang/Byte', 'java/lang/Number', 0, function (v) { return parseInteger(v, 10); });
    registerBox('java/lang/Float', 'java/lang/Number', 0, function (v) { return parseFloat(String(v)); });
    registerBox('java/lang/Double', 'java/lang/Number', 0, function (v) { return parseFloat(String(v)); });
    registerBox('java/lang/Boolean', 'java/lang/Object', 'false', function (v) { return String(v) === 'true' ? 'true' : 'false'; });
    registerBox('java/lang/Character', 'java/lang/Object', '\u0000', function (v) { return String(v).charAt(0); });

    def('java/lang/Integer', 'intValue', '()I', function (receiver) { return receiver.__boxed | 0; });
    def('java/lang/Integer', 'longValue', '()J', function (receiver) { return BigInt(receiver.__boxed | 0); });
    def('java/lang/Long', 'intValue', '()I', function (receiver) { return Number(BigInt.asIntN(32, receiver.__boxed)) | 0; });
    def('java/lang/Long', 'longValue', '()J', function (receiver) { return receiver.__boxed; });
    def('java/lang/Short', 'shortValue', '()S', function (receiver) { return receiver.__boxed | 0; });
    def('java/lang/Byte', 'byteValue', '()B', function (receiver) { return receiver.__boxed | 0; });
    def('java/lang/Float', 'floatValue', '()F', function (receiver) { return Math.fround(receiver.__boxed); });
    def('java/lang/Float', 'doubleValue', '()D', function (receiver) { return receiver.__boxed; });
    def('java/lang/Double', 'doubleValue', '()D', function (receiver) { return receiver.__boxed; });
    def('java/lang/Double', 'floatValue', '()F', function (receiver) { return Math.fround(receiver.__boxed); });
    def('java/lang/Boolean', 'booleanValue', '()Z', function (receiver) { return receiver.__boxed ? 1 : 0; });
    def('java/lang/Character', 'charValue', '()C', function (receiver) { return receiver.__boxed.charCodeAt(0); });

    defStatic('java/lang/Integer', 'parseInt', '(Ljava/lang/String;)I', function (r, a) { return parseInteger(a[0], 10); });
    defStatic('java/lang/Integer', 'parseInt', '(Ljava/lang/String;I)I', function (r, a) { return parseInteger(a[0], a[1] | 0); });
    defStatic('java/lang/Integer', 'valueOf', '(I)Ljava/lang/Integer;', function (r, a) { return boxed('java/lang/Integer', a[0] | 0); });
    defStatic('java/lang/Integer', 'toString', '(I)Ljava/lang/String;', function (r, a) { return String(a[0] | 0); });
    defStatic('java/lang/Integer', 'toHexString', '(I)Ljava/lang/String;', function (r, a) { return (a[0] >>> 0).toString(16); });
    defStatic('java/lang/Integer', 'compare', '(II)I', function (r, a) { return (a[0] | 0) - (a[1] | 0); });
    defStatic('java/lang/Long', 'parseLong', '(Ljava/lang/String;)J', function (r, a) {
      try { return BigInt(String(a[0])); } catch (error) { jr.throwJava('java/lang/NumberFormatException', String(a[0])); }
    });
    defStatic('java/lang/Long', 'valueOf', '(J)Ljava/lang/Long;', function (r, a) { return boxed('java/lang/Long', jr.javaTypes.toLong(a[0])); });
    defStatic('java/lang/Long', 'toString', '(J)Ljava/lang/String;', function (r, a) { return jr.javaTypes.toLong(a[0]).toString(); });
    defStatic('java/lang/Double', 'parseDouble', '(Ljava/lang/String;)D', function (r, a) { return parseFloat(String(a[0])); });
    defStatic('java/lang/Double', 'valueOf', '(D)Ljava/lang/Double;', function (r, a) { return boxed('java/lang/Double', Number(a[0])); });
    defStatic('java/lang/Double', 'toString', '(D)Ljava/lang/String;', function (r, a) { return jr.formatForType(a[0], 'D'); });
    defStatic('java/lang/Float', 'parseFloat', '(Ljava/lang/String;)F', function (r, a) { return Math.fround(parseFloat(String(a[0]))); });
    defStatic('java/lang/Float', 'valueOf', '(F)Ljava/lang/Float;', function (r, a) { return boxed('java/lang/Float', Math.fround(a[0])); });
    defStatic('java/lang/Boolean', 'parseBoolean', '(Ljava/lang/String;)Z', function (r, a) { return String(a[0]).toLowerCase() === 'true' ? 1 : 0; });
    defStatic('java/lang/Boolean', 'valueOf', '(Z)Ljava/lang/Boolean;', function (r, a) { return boxed('java/lang/Boolean', a[0] ? 'true' : 'false'); });
    defStatic('java/lang/Character', 'isDigit', '(C)Z', function (r, a) { return /[0-9]/.test(String.fromCharCode(a[0] & 0xffff)) ? 1 : 0; });
    defStatic('java/lang/Character', 'isLetter', '(C)Z', function (r, a) { return /[A-Za-z]/.test(String.fromCharCode(a[0] & 0xffff)) ? 1 : 0; });
    defStatic('java/lang/Character', 'isLetterOrDigit', '(C)Z', function (r, a) { return /[A-Za-z0-9]/.test(String.fromCharCode(a[0] & 0xffff)) ? 1 : 0; });
    defStatic('java/lang/Character', 'isWhitespace', '(C)Z', function (r, a) { return /\s/.test(String.fromCharCode(a[0] & 0xffff)) ? 1 : 0; });
    defStatic('java/lang/Character', 'toLowerCase', '(C)C', function (r, a) { return String.fromCharCode(a[0] & 0xffff).toLowerCase().charCodeAt(0); });
    defStatic('java/lang/Character', 'toUpperCase', '(C)C', function (r, a) { return String.fromCharCode(a[0] & 0xffff).toUpperCase().charCodeAt(0); });
    defStatic('java/lang/Character', 'valueOf', '(C)Ljava/lang/Character;', function (r, a) { return boxed('java/lang/Character', String.fromCharCode(a[0] & 0xffff)); });
    defStatic('java/lang/Character', 'charValue', '(C)C', function (r, a) { return a[0]; });

    jr.registerHostStaticField('java/lang/Integer', 'MAX_VALUE', 'I', 0x7fffffff);
    jr.registerHostStaticField('java/lang/Integer', 'MIN_VALUE', 'I', -0x80000000);
    jr.registerHostStaticField('java/lang/Long', 'MAX_VALUE', 'J', 0x7fffffffffffffffn);
    jr.registerHostStaticField('java/lang/Long', 'MIN_VALUE', 'J', -0x8000000000000000n);
    jr.registerHostStaticField('java/lang/Boolean', 'TRUE', 'Ljava/lang/Boolean;', boxed('java/lang/Boolean', 'true'));
    jr.registerHostStaticField('java/lang/Boolean', 'FALSE', 'Ljava/lang/Boolean;', boxed('java/lang/Boolean', 'false'));

    // --- java.lang.Math ---------------------------------------------------
    var M = 'java/lang/Math';
    defStatic(M, 'abs', '(I)I', function (r, a) { return Math.abs(a[0] | 0); });
    defStatic(M, 'abs', '(J)J', function (r, a) { var v = jr.javaTypes.toLong(a[0]); return v < 0n ? -v : v; });
    defStatic(M, 'abs', '(F)F', function (r, a) { return Math.fround(Math.abs(a[0])); });
    defStatic(M, 'abs', '(D)D', function (r, a) { return Math.abs(a[0]); });
    defStatic(M, 'max', '(II)I', function (r, a) { return Math.max(a[0] | 0, a[1] | 0); });
    defStatic(M, 'max', '(JJ)J', function (r, a) { var x = jr.javaTypes.toLong(a[0]); var y = jr.javaTypes.toLong(a[1]); return x > y ? x : y; });
    defStatic(M, 'max', '(FF)F', function (r, a) { return Math.fround(Math.max(a[0], a[1])); });
    defStatic(M, 'max', '(DD)D', function (r, a) { return Math.max(a[0], a[1]); });
    defStatic(M, 'min', '(II)I', function (r, a) { return Math.min(a[0] | 0, a[1] | 0); });
    defStatic(M, 'min', '(JJ)J', function (r, a) { var x = jr.javaTypes.toLong(a[0]); var y = jr.javaTypes.toLong(a[1]); return x < y ? x : y; });
    defStatic(M, 'min', '(FF)F', function (r, a) { return Math.fround(Math.min(a[0], a[1])); });
    defStatic(M, 'min', '(DD)D', function (r, a) { return Math.min(a[0], a[1]); });
    defStatic(M, 'round', '(D)J', function (r, a) { return BigInt(Math.round(a[0])); });
    defStatic(M, 'round', '(F)I', function (r, a) { return Math.round(a[0]) | 0; });
    defStatic(M, 'floor', '(D)D', function (r, a) { return Math.floor(a[0]); });
    defStatic(M, 'ceil', '(D)D', function (r, a) { return Math.ceil(a[0]); });
    defStatic(M, 'sqrt', '(D)D', function (r, a) { return Math.sqrt(a[0]); });
    defStatic(M, 'cbrt', '(D)D', function (r, a) { return Math.cbrt(a[0]); });
    defStatic(M, 'pow', '(DD)D', function (r, a) { return Math.pow(a[0], a[1]); });
    defStatic(M, 'sin', '(D)D', function (r, a) { return Math.sin(a[0]); });
    defStatic(M, 'cos', '(D)D', function (r, a) { return Math.cos(a[0]); });
    defStatic(M, 'tan', '(D)D', function (r, a) { return Math.tan(a[0]); });
    defStatic(M, 'atan2', '(DD)D', function (r, a) { return Math.atan2(a[0], a[1]); });
    defStatic(M, 'toRadians', '(D)D', function (r, a) { return a[0] * Math.PI / 180; });
    defStatic(M, 'toDegrees', '(D)D', function (r, a) { return a[0] * 180 / Math.PI; });
    defStatic(M, 'random', '()D', function () { return Math.random(); });
    defStatic(M, 'signum', '(D)D', function (r, a) { return a[0] > 0 ? 1 : (a[0] < 0 ? -1 : 0); });
    jr.registerHostStaticField(M, 'PI', 'D', Math.PI);
    jr.registerHostStaticField(M, 'E', 'D', Math.E);

    // --- java.lang.System and java.io.PrintStream -------------------------
    var outStream = {
      __javaObject: jr.ensureHostClass('java/io/PrintStream'),
      __hostClass: 'java/io/PrintStream',
      __stream: []
    };
    jr.registerHostStaticField('java/lang/System', 'out', 'Ljava/io/PrintStream;', outStream);
    jr.registerHostStaticField('java/lang/System', 'err', 'Ljava/io/PrintStream;', {
      __javaObject: jr.ensureHostClass('java/io/PrintStream'),
      __hostClass: 'java/io/PrintStream',
      __stream: []
    });
    defStatic('java/lang/System', 'currentTimeMillis', '()J', function () { return BigInt(Date.now()); });
    defStatic('java/lang/System', 'nanoTime', '()J', function () {
      if (typeof process !== 'undefined' && process.hrtime && process.hrtime.bigint) return process.hrtime.bigint();
      return BigInt(Date.now()) * 1000000n;
    });
    defStatic('java/lang/System', 'arraycopy', '(Ljava/lang/Object;ILjava/lang/Object;II)V', function (r, a) {
      var src = asArray(a[0]);
      var srcPos = a[1] | 0;
      var dst = asArray(a[2]);
      var dstPos = a[3] | 0;
      var length = a[4] | 0;
      if (srcPos < 0 || dstPos < 0 || length < 0 || srcPos + length > src.data.length || dstPos + length > dst.data.length) {
        jr.throwJava('java/lang/IndexOutOfBoundsException', 'arraycopy');
      }
      var copy = src.data.slice(srcPos, srcPos + length);
      for (var i = 0; i < length; i++) dst.data[dstPos + i] = copy[i];
      return undefined;
    });
    defStatic('java/lang/System', 'getProperty', '(Ljava/lang/String;)Ljava/lang/String;', function (receiver, args) {
      var key = args && args.length ? String(args[0]) : '';
      if (key === 'os.name') return 'linux';
      if (key === 'os.arch') return 'wasm';
      if (key === 'file.separator') return '/';
      if (key === 'path.separator') return ':';
      if (key === 'line.separator') return '\n';
      if (key === 'user.dir') return '/';
      if (key === 'java.version') return '17';
      if (key === 'file.encoding' || key.indexOf('encoding') !== -1) return 'UTF-8';
      return '';
    });
    defStatic('java/lang/System', 'getenv', '(Ljava/lang/String;)Ljava/lang/String;', function () { return ''; });
    defStatic('java/lang/System', 'lineSeparator', '()Ljava/lang/String;', function () { return '\n'; });
    defStatic('java/lang/System', 'exit', '(I)V', function () { return undefined; });
    defStatic('java/lang/System', 'gc', '()V', function () { return undefined; });

    function printStreamWrite(receiver, text, newline) {
      if (!receiver || !receiver.__stream) return;
      receiver.__stream.push(text);
      jr.log(text + (newline ? '\n' : ''));
    }
    var streamDescriptors = {
      '()V': function () { return ['', true]; },
      '(Ljava/lang/String;)V': function (a) { return [str(a[0]), true]; },
      '(Ljava/lang/Object;)V': function (a) { return [str(a[0]), true]; },
      '(I)V': function (a) { return [String(a[0] | 0), true]; },
      '(J)V': function (a) { return [jr.javaTypes.toLong(a[0]).toString(), true]; },
      '(F)V': function (a) { return [jr.formatForType(a[0], 'F'), true]; },
      '(D)V': function (a) { return [jr.formatForType(a[0], 'D'), true]; },
      '(Z)V': function (a) { return [a[0] ? 'true' : 'false', true]; },
      '(C)V': function (a) { return [String.fromCharCode(a[0] & 0xffff), true]; }
    };
    Object.keys(streamDescriptors).forEach(function (descriptor) {
      var toText = streamDescriptors[descriptor];
      def('java/io/PrintStream', 'println', descriptor, function (receiver, args) {
        var result = toText(args);
        printStreamWrite(receiver, result[0], true);
        return undefined;
      });
      def('java/io/PrintStream', 'print', descriptor, function (receiver, args) {
        var result = toText(args);
        printStreamWrite(receiver, result[0], false);
        return undefined;
      });
    });

    // --- java.util.Objects ------------------------------------------------
    var O = 'java/util/Objects';
    defStatic(O, 'requireNonNull', '(Ljava/lang/Object;)Ljava/lang/Object;', function (r, a) {
      if (isNull(a[0])) jr.throwJava('java/lang/NullPointerException', 'required');
      return a[0];
    });
    defStatic(O, 'requireNonNull', '(Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/Object;', function (r, a) {
      if (isNull(a[0])) jr.throwJava('java/lang/NullPointerException', str(a[1]));
      return a[0];
    });
    defStatic(O, 'equals', '(Ljava/lang/Object;Ljava/lang/Object;)Z', function (r, a) {
      return (a[0] === a[1] || (typeof a[0] === 'string' && a[0] === a[1])) ? 1 : 0;
    });
    defStatic(O, 'hashCode', '(Ljava/lang/Object;)I', function (r, a) { return isNull(a[0]) ? 0 : jr.identityHash(a[0]); });
    defStatic(O, 'toString', '(Ljava/lang/Object;)Ljava/lang/String;', function (r, a) { return str(a[0]); });
    defStatic(O, 'toString', '(Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/String;', function (r, a) {
      return isNull(a[0]) ? str(a[1]) : str(a[0]);
    });

    // --- java.util.Arrays -------------------------------------------------
    var AR = 'java/util/Arrays';
    defStatic(AR, 'toString', '([I)Ljava/lang/String;', function (r, a) { return '[' + asArray(a[0]).data.join(', ') + ']'; });
    defStatic(AR, 'toString', '([J)Ljava/lang/String;', function (r, a) { return '[' + asArray(a[0]).data.map(function (v) { return v.toString(); }).join(', ') + ']'; });
    defStatic(AR, 'toString', '([Ljava/lang/Object;)Ljava/lang/String;', function (r, a) {
      return '[' + asArray(a[0]).data.map(function (v) { return str(v); }).join(', ') + ']';
    });
    defStatic(AR, 'equals', '([I[I)Z', function (r, a) {
      var x = asArray(a[0]).data; var y = asArray(a[1]).data;
      if (x.length !== y.length) return 0;
      for (var i = 0; i < x.length; i++) if (x[i] !== y[i]) return 0;
      return 1;
    });
    defStatic(AR, 'fill', '([II)V', function (r, a) {
      var data = asArray(a[0]).data;
      for (var i = 0; i < data.length; i++) data[i] = a[1] | 0;
      return undefined;
    });
    defStatic(AR, 'fill', '([Ljava/lang/Object;Ljava/lang/Object;)V', function (r, a) {
      var data = asArray(a[0]).data;
      for (var i = 0; i < data.length; i++) data[i] = a[1];
      return undefined;
    });
    defStatic(AR, 'copyOf', '([II)[I', function (r, a) {
      var src = asArray(a[0]).data; var length = a[1] | 0;
      var out = new Array(length);
      for (var i = 0; i < length; i++) out[i] = i < src.length ? src[i] : 0;
      return arrayFrom('[I', out);
    });
    defStatic(AR, 'copyOf', '([Ljava/lang/Object;I)[Ljava/lang/Object;', function (r, a) {
      var src = asArray(a[0]).data; var length = a[1] | 0;
      var out = new Array(length);
      for (var i = 0; i < length; i++) out[i] = i < src.length ? src[i] : null;
      return arrayFrom('[Ljava/lang/Object;', out);
    });
    defStatic(AR, 'sort', '([I)V', function (r, a) {
      asArray(a[0]).data.sort(function (x, y) { return x - y; });
      return undefined;
    });
    defStatic(AR, 'sort', '([J)V', function (r, a) {
      asArray(a[0]).data.sort(function (x, y) { return x < y ? -1 : (x > y ? 1 : 0); });
      return undefined;
    });
    defStatic(AR, 'sort', '([Ljava/lang/Object;)V', function (r, a) {
      asArray(a[0]).data.sort(function (x, y) {
        if (typeof x === 'string' && typeof y === 'string') return x < y ? -1 : (x > y ? 1 : 0);
        return (unbox(x) > unbox(y)) ? 1 : (unbox(x) < unbox(y) ? -1 : 0);
      });
      return undefined;
    });
    defStatic(AR, 'asList', '([Ljava/lang/Object;)Ljava/util/List;', function (r, a) {
      return listOf('java/util/ArrayList', asArray(a[0]).data.slice());
    });

    // --- java.util.ArrayList / List / Iterator ---------------------------
    jr.registerHostClass('java/util/ArrayList', 'java/util/AbstractList', function (runtimeInstance) {
      return { __javaObject: runtimeInstance.ensureHostClass('java/util/ArrayList'), __hostClass: 'java/util/ArrayList', __list: [] };
    });
    var L = 'java/util/ArrayList';
    def(L, '<init>', '()V', function (receiver) { receiver.__list = []; return undefined; });
    def(L, '<init>', '(I)V', function (receiver) { receiver.__list = []; return undefined; });
    def(L, '<init>', '(Ljava/util/Collection;)V', function (receiver, args) {
      receiver.__list = requireList(args[0]).slice();
      return undefined;
    });
    def(L, 'add', '(Ljava/lang/Object;)Z', function (receiver, args) { receiver.__list.push(args[0]); return 1; });
    def(L, 'add', '(ILjava/lang/Object;)V', function (receiver, args) {
      receiver.__list.splice(args[0] | 0, 0, args[1]);
      return undefined;
    });
    def(L, 'get', '(I)Ljava/lang/Object;', function (receiver, args) {
      var list = receiver.__list; var i = args[0] | 0;
      if (i < 0 || i >= list.length) jr.throwJava('java/lang/IndexOutOfBoundsException', String(i));
      return list[i];
    });
    def(L, 'set', '(ILjava/lang/Object;)Ljava/lang/Object;', function (receiver, args) {
      var list = receiver.__list; var i = args[0] | 0;
      if (i < 0 || i >= list.length) jr.throwJava('java/lang/IndexOutOfBoundsException', String(i));
      var old = list[i]; list[i] = args[1]; return old;
    });
    def(L, 'size', '()I', function (receiver) { return receiver.__list.length; });
    def(L, 'isEmpty', '()Z', function (receiver) { return receiver.__list.length === 0 ? 1 : 0; });
    def(L, 'contains', '(Ljava/lang/Object;)Z', function (receiver, args) { return receiver.__list.indexOf(args[0]) !== -1 ? 1 : 0; });
    def(L, 'indexOf', '(Ljava/lang/Object;)I', function (receiver, args) { return receiver.__list.indexOf(args[0]); });
    def(L, 'remove', '(I)Ljava/lang/Object;', function (receiver, args) {
      var list = receiver.__list; var i = args[0] | 0;
      if (i < 0 || i >= list.length) jr.throwJava('java/lang/IndexOutOfBoundsException', String(i));
      return list.splice(i, 1)[0];
    });
    def(L, 'remove', '(Ljava/lang/Object;)Z', function (receiver, args) {
      var index = receiver.__list.indexOf(args[0]);
      if (index === -1) return 0;
      receiver.__list.splice(index, 1);
      return 1;
    });
    def(L, 'clear', '()V', function (receiver) { receiver.__list.length = 0; return undefined; });
    def(L, 'toArray', '()[Ljava/lang/Object;', function (receiver) { return arrayFrom('[Ljava/lang/Object;', receiver.__list.slice()); });
    def(L, 'iterator', '()Ljava/util/Iterator;', function (receiver) { return iteratorOf(receiver.__list); });
    def(L, 'toString', '()Ljava/lang/String;', function (receiver) {
      return '[' + receiver.__list.map(function (v) { return str(v); }).join(', ') + ']';
    });
    def(L, 'forEach', '(Ljava/util/function/Consumer;)V', function (receiver, args) {
      var consumer = args[0];
      var list = receiver.__list;
      for (var i = 0; i < list.length; i++) {
        jr.invokeVirtualByName(consumer, 'accept', '(Ljava/lang/Object;)V', [list[i]]);
      }
    });

    def('java/util/Iterator', 'hasNext', '()Z', function (receiver) {
      return receiver.__iter.index < receiver.__iter.items.length ? 1 : 0;
    });
    def('java/util/Iterator', 'next', '()Ljava/lang/Object;', function (receiver) {
      var iter = receiver.__iter;
      if (iter.index >= iter.items.length) jr.throwJava('java/util/NoSuchElementException', 'iterator');
      return iter.items[iter.index++];
    });
    def('java/util/Iterator', 'remove', '()V', function () { jr.throwJava('java/lang/UnsupportedOperationException', 'remove'); });

    // --- java.util.HashMap / Map -----------------------------------------
    jr.registerHostClass('java/util/HashMap', 'java/util/AbstractMap', function (runtimeInstance) {
      return { __javaObject: runtimeInstance.ensureHostClass('java/util/HashMap'), __hostClass: 'java/util/HashMap', __map: new Map() };
    });
    var MP = 'java/util/HashMap';
    def(MP, '<init>', '()V', function (receiver) { receiver.__map = new Map(); return undefined; });
    def(MP, '<init>', '(I)V', function (receiver) { receiver.__map = new Map(); return undefined; });
    def(MP, 'put', '(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;', function (receiver, args) {
      var map = receiver.__map; var key = args[0];
      var had = map.has(key); var old = map.get(key);
      map.set(key, args[1]);
      return had ? old : null;
    });
    def(MP, 'get', '(Ljava/lang/Object;)Ljava/lang/Object;', function (receiver, args) {
      var map = receiver.__map; return map.has(args[0]) ? map.get(args[0]) : null;
    });
    def(MP, 'getOrDefault', '(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;', function (receiver, args) {
      var map = receiver.__map; return map.has(args[0]) ? map.get(args[0]) : args[1];
    });
    def(MP, 'putIfAbsent', '(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;', function (receiver, args) {
      var map = receiver.__map;
      if (map.has(args[0])) return map.get(args[0]);
      map.set(args[0], args[1]); return null;
    });
    def(MP, 'containsKey', '(Ljava/lang/Object;)Z', function (receiver, args) { return receiver.__map.has(args[0]) ? 1 : 0; });
    def(MP, 'containsValue', '(Ljava/lang/Object;)Z', function (receiver, args) {
      var found = false;
      receiver.__map.forEach(function (value) { if (value === args[0]) found = true; });
      return found ? 1 : 0;
    });
    def(MP, 'remove', '(Ljava/lang/Object;)Ljava/lang/Object;', function (receiver, args) {
      var map = receiver.__map; var had = map.has(args[0]); var old = map.get(args[0]);
      map.delete(args[0]); return had ? old : null;
    });
    def(MP, 'size', '()I', function (receiver) { return receiver.__map.size; });
    def(MP, 'isEmpty', '()Z', function (receiver) { return receiver.__map.size === 0 ? 1 : 0; });
    def(MP, 'clear', '()V', function (receiver) { receiver.__map.clear(); return undefined; });
    def(MP, 'keySet', '()Ljava/util/Set;', function (receiver) {
      return listOf('java/util/ArrayList', Array.from(receiver.__map.keys()));
    });
    def(MP, 'values', '()Ljava/util/Collection;', function (receiver) {
      return listOf('java/util/ArrayList', Array.from(receiver.__map.values()));
    });
    def(MP, 'entrySet', '()Ljava/util/Set;', function (receiver) {
      var entries = [];
      receiver.__map.forEach(function (value, key) { entries.push(entryOf(key, value, receiver.__map)); });
      return listOf('java/util/ArrayList', entries);
    });
    def(MP, 'toString', '()Ljava/lang/String;', function (receiver) {
      var parts = [];
      receiver.__map.forEach(function (value, key) { parts.push(str(key) + '=' + str(value)); });
      return '{' + parts.join(', ') + '}';
    });
    def('java/util/Map$Entry', 'getKey', '()Ljava/lang/Object;', function (receiver) { return receiver.__entry.key; });
    def('java/util/Map$Entry', 'getValue', '()Ljava/lang/Object;', function (receiver) { return receiver.__entry.value; });
    def('java/util/Map$Entry', 'setValue', '(Ljava/lang/Object;)Ljava/lang/Object;', function (receiver, args) {
      var entry = receiver.__entry; var old = entry.value;
      entry.value = args[0];
      if (entry.map) entry.map.set(entry.key, args[0]);
      return old;
    });
    def('java/util/Map$Entry', 'toString', '()Ljava/lang/String;', function (receiver) {
      return str(receiver.__entry.key) + '=' + str(receiver.__entry.value);
    });

    // --- java.util.Collections -------------------------------------------
    var C = 'java/util/Collections';
    defStatic(C, 'emptyList', '()Ljava/util/List;', function () { return listOf('java/util/ArrayList', []); });
    defStatic(C, 'singletonList', '(Ljava/lang/Object;)Ljava/util/List;', function (r, a) { return listOf('java/util/ArrayList', [a[0]]); });
    defStatic(C, 'unmodifiableList', '(Ljava/util/List;)Ljava/util/List;', function (r, a) { return a[0]; });
    defStatic(C, 'emptyMap', '()Ljava/util/Map;', function () { return mapOf('java/util/HashMap'); });
    defStatic(C, 'singletonMap', '(Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;', function (r, a) {
      var map = mapOf('java/util/HashMap'); map.__map.set(a[0], a[1]); return map;
    });
    defStatic(C, 'sort', '(Ljava/util/List;)V', function (r, a) {
      if (a[0] && a[0].__list) a[0].__list.sort();
      return undefined;
    });

    // --- Throwable constructors -----------------------------------------
    var throwableTypes = [
      'java/lang/Throwable', 'java/lang/Exception', 'java/lang/RuntimeException', 'java/lang/Error',
      'java/lang/NullPointerException', 'java/lang/ArithmeticException', 'java/lang/IllegalArgumentException',
      'java/lang/NumberFormatException', 'java/lang/IllegalStateException', 'java/lang/IndexOutOfBoundsException',
      'java/lang/ArrayIndexOutOfBoundsException', 'java/lang/ClassCastException',
      'java/lang/UnsupportedOperationException', 'java/lang/NegativeArraySizeException'
    ];
    throwableTypes.forEach(function (name) {
      def(name, '<init>', '()V', function (receiver) {
        receiver.__exception = true;
        receiver.message = '';
        return undefined;
      });
      def(name, '<init>', '(Ljava/lang/String;)V', function (receiver, args) {
        receiver.__exception = true;
        receiver.message = str(args[0]);
        return undefined;
      });
      def(name, 'getMessage', '()Ljava/lang/String;', function (receiver) {
        return receiver.message === undefined ? null : receiver.message;
      });
      def(name, 'toString', '()Ljava/lang/String;', function (receiver) {
        var message = receiver.message;
        return message ? jr.objectClassName(receiver) + ': ' + message : jr.objectClassName(receiver);
      });
      def(name, 'getStackTrace', '()[Ljava/lang/StackTraceElement;', function () {
        return arrayFrom('[Ljava/lang/StackTraceElement;', []);
      });
    });

    jr.getStdout = function () { return outStream.__stream.join(''); };
  };
})();

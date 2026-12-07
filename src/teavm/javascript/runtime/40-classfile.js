(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  var MAX_CLASS_BYTES = 16777216;
  var MIN_CLASS_MAJOR = 45;
  var MAX_CLASS_MAJOR = 69;

  /**
   * Decodes the "modified UTF-8" used by class-file CONSTANT_Utf8 entries.
   * Unlike standard UTF-8 it encodes NUL as C0 80 and supplementary characters
   * as a pair of three-byte surrogate code units (CESU-8).
   */
  runtime.decodeModifiedUtf8 = function (input, start, length) {
    var bytes;
    var offset = 0;
    var count;
    if (input instanceof ArrayBuffer) {
      bytes = new Uint8Array(input);
      count = bytes.length;
    } else if (ArrayBuffer.isView(input)) {
      bytes = new Uint8Array(input.buffer, input.byteOffset, input.byteLength);
      count = bytes.length;
    } else {
      throw new TypeError('Expected an ArrayBuffer or typed array');
    }
    if (start !== undefined) offset = start;
    if (length !== undefined) count = offset + length;
    if (offset < 0 || count < offset || count > bytes.length) {
      throw new Error('Invalid modified UTF-8 range');
    }

    var out = '';
    var i = offset;
    while (i < count) {
      var b = bytes[i++];
      if (b < 0x80) {
        out += String.fromCharCode(b);
      } else if ((b & 0xe0) === 0xc0) {
        if (i >= count) throw new Error('Truncated modified UTF-8 sequence');
        var b2 = bytes[i++];
        if ((b2 & 0xc0) !== 0x80) throw new Error('Invalid modified UTF-8 continuation byte');
        var two = ((b & 0x1f) << 6) | (b2 & 0x3f);
        if (two < 0x80 && two !== 0) throw new Error('Overlong modified UTF-8 sequence');
        out += String.fromCharCode(two);
      } else if ((b & 0xf0) === 0xe0) {
        if (i + 1 >= count) throw new Error('Truncated modified UTF-8 sequence');
        var b3 = bytes[i++];
        var b4 = bytes[i++];
        if ((b3 & 0xc0) !== 0x80 || (b4 & 0xc0) !== 0x80) {
          throw new Error('Invalid modified UTF-8 continuation byte');
        }
        var three = ((b & 0x0f) << 12) | ((b3 & 0x3f) << 6) | (b4 & 0x3f);
        if (three < 0x800) throw new Error('Overlong modified UTF-8 sequence');
        out += String.fromCharCode(three);
      } else {
        throw new Error('Unsupported modified UTF-8 lead byte 0x' + b.toString(16));
      }
    }
    return out;
  };

  runtime.parseClassFile = function (input) {
    var bytes;
    if (input instanceof ArrayBuffer) bytes = new Uint8Array(input);
    else if (ArrayBuffer.isView(input)) bytes = new Uint8Array(input.buffer, input.byteOffset, input.byteLength);
    else throw new TypeError('Expected an ArrayBuffer or typed array');
    if (bytes.length < 10 || bytes.length > MAX_CLASS_BYTES) {
      throw new Error('Invalid class file size');
    }
    var view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
    var offset = 0;

    function need(count) {
      if (count < 0 || offset + count > bytes.length) {
        throw new Error('Truncated class file at byte ' + offset);
      }
    }
    function u1() { need(1); return view.getUint8(offset++); }
    function u2() { need(2); var value = view.getUint16(offset, false); offset += 2; return value; }
    function u4() { need(4); var value = view.getUint32(offset, false); offset += 4; return value; }
    function skip(count) { need(count); offset += count; }

    if (u4() !== 0xCAFEBABE) throw new Error('Invalid class file magic');
    var minorVersion = u2();
    var majorVersion = u2();
    if (majorVersion < MIN_CLASS_MAJOR || majorVersion > MAX_CLASS_MAJOR) {
      throw new Error('Unsupported class file version ' + majorVersion + '.' + minorVersion);
    }
    var cpCount = u2();
    if (cpCount < 1 || cpCount > 65535) throw new Error('Invalid constant pool size');

    var cp = new Array(cpCount);
    for (var i = 1; i < cpCount; ++i) {
      var tag = u1();
      var entry;
      switch (tag) {
        case 1: {
          var length = u2();
          need(length);
          entry = {
            tag: tag,
            value: runtime.decodeModifiedUtf8(bytes, offset, length)
          };
          offset += length;
          break;
        }
        case 3:
        case 4:
          entry = { tag: tag, value: u4() };
          break;
        case 5:
        case 6:
          need(8);
          entry = { tag: tag, high: u4(), low: u4() };
          cp[i] = entry;
          ++i; // long/double occupy two constant-pool slots
          continue;
        case 7:
        case 8:
        case 16:
        case 19:
        case 20:
          entry = { tag: tag, index: u2() };
          break;
        case 9:
        case 10:
        case 11:
        case 12:
        case 17:
        case 18:
          entry = { tag: tag, first: u2(), second: u2() };
          break;
        case 15:
          entry = { tag: tag, kind: u1(), index: u2() };
          break;
        default:
          throw new Error('Unsupported constant pool tag ' + tag + ' at index ' + i);
      }
      cp[i] = entry;
    }

    function requireEntry(index, tags, what) {
      if (!Number.isInteger(index) || index <= 0 || index >= cpCount || !cp[index]) {
        throw new Error('Invalid ' + what + ' constant pool reference ' + index);
      }
      if (tags && tags.indexOf(cp[index].tag) === -1) {
        throw new Error('Invalid ' + what + ' constant pool tag ' + cp[index].tag + ' at ' + index);
      }
      return cp[index];
    }
    function utf(index) {
      var entry = requireEntry(index, [1], 'UTF-8');
      return entry.value;
    }
    function className(index) {
      var entry = requireEntry(index, [7], 'class');
      return utf(entry.index);
    }

    var access = u2();
    var thisClassIndex = u2();
    var thisClass = className(thisClassIndex);
    var superIndex = u2();
    var superClass = superIndex ? className(superIndex) : null;
    var interfaceCount = u2();
    var interfaces = [];
    for (var j = 0; j < interfaceCount; ++j) interfaces.push(className(u2()));

    function readAnnotationValue() {
      var valueTag = String.fromCharCode(u1());
      if ('BCDFIJSZsc'.indexOf(valueTag) !== -1) {
        return { tag: valueTag, constantIndex: u2() };
      }
      if (valueTag === 'e') return { tag: valueTag, typeName: utf(u2()), constantName: utf(u2()) };
      if (valueTag === '@') return { tag: valueTag, annotation: readAnnotation() };
      if (valueTag === '[') {
        var count = u2();
        var values = [];
        for (var k = 0; k < count; ++k) values.push(readAnnotationValue());
        return { tag: valueTag, values: values };
      }
      throw new Error('Invalid annotation element tag: ' + valueTag);
    }
    function readAnnotation() {
      var descriptor = utf(u2());
      var count = u2();
      var values = [];
      for (var k = 0; k < count; ++k) values.push({ name: utf(u2()), value: readAnnotationValue() });
      return { descriptor: descriptor, values: values };
    }
    function readAnnotations(end) {
      var count = u2();
      var values = [];
      for (var k = 0; k < count; ++k) values.push(readAnnotation());
      if (offset !== end) throw new Error('Malformed annotation attribute');
      return values;
    }

    function readCode(attributeEnd) {
      var maxStack = u2();
      var maxLocals = u2();
      var codeLength = u4();
      if (codeLength === 0 || codeLength > 65535 || codeLength > attributeEnd - offset) {
        throw new Error('Invalid Code attribute length');
      }
      need(codeLength);
      var codeBytes = Array.prototype.slice.call(bytes.subarray(offset, offset + codeLength));
      offset += codeLength;
      var exceptionCount = u2();
      var exceptions = [];
      for (var e = 0; e < exceptionCount; ++e) {
        var start = u2();
        var end = u2();
        var handler = u2();
        var catchType = u2();
        if (start >= end || end > codeLength || handler >= codeLength) {
          throw new Error('Invalid exception table range');
        }
        if (catchType !== 0) className(catchType);
        exceptions.push({ start: start, end: end, handler: handler, catchType: catchType });
      }
      var nestedCount = u2();
      var nested = [];
      for (var n = 0; n < nestedCount; ++n) {
        var nestedName = utf(u2());
        var nestedLength = u4();
        if (nestedLength > attributeEnd - offset) throw new Error('Truncated Code attribute');
        nested.push(nestedName);
        skip(nestedLength);
      }
      if (offset !== attributeEnd) throw new Error('Malformed Code attribute length');
      return {
        maxStack: maxStack,
        maxLocals: maxLocals,
        bytes: codeBytes,
        exceptions: exceptions,
        attributes: nested
      };
    }

    function readMembers() {
      var count = u2();
      var members = [];
      for (var k = 0; k < count; ++k) {
        var memberAccess = u2();
        var name = utf(u2());
        var descriptor = utf(u2());
        var attrCount = u2();
        var attributes = [];
        var annotations = [];
        var code = null;
        var constantValue = -1;
        for (var a = 0; a < attrCount; ++a) {
          var attrName = utf(u2());
          var attrLength = u4();
          var end = offset + attrLength;
          if (end < offset || end > bytes.length) throw new Error('Attribute is out of bounds');
          attributes.push(attrName);
          if (attrName === 'Code') {
            if (code !== null) throw new Error('Duplicate Code attribute');
            code = readCode(end);
          } else if (attrName === 'ConstantValue') {
            constantValue = u2();
            requireEntry(constantValue, [3, 4, 5, 6, 8], 'ConstantValue');
          } else if (attrName === 'RuntimeVisibleAnnotations' || attrName === 'RuntimeInvisibleAnnotations') {
            annotations = annotations.concat(readAnnotations(end));
          } else {
            skip(attrLength);
          }
          if (offset !== end) throw new Error('Malformed ' + attrName + ' attribute');
        }
        members.push({
          access: memberAccess,
          name: name,
          descriptor: descriptor,
          attributes: attributes,
          annotations: annotations,
          constantValue: constantValue,
          code: code
        });
      }
      return members;
    }

    var fields = readMembers();
    var methods = readMembers();
    var classAttributeCount = u2();
    var classAttributes = [];
    var classAnnotations = [];
    var bootstrapMethods = [];
    for (var c = 0; c < classAttributeCount; ++c) {
      var attributeName = utf(u2());
      var attributeLength = u4();
      var attributeEnd = offset + attributeLength;
      if (attributeEnd < offset || attributeEnd > bytes.length) {
        throw new Error('Class attribute is out of bounds');
      }
      classAttributes.push(attributeName);
      if (attributeName === 'RuntimeVisibleAnnotations' || attributeName === 'RuntimeInvisibleAnnotations') {
        classAnnotations = classAnnotations.concat(readAnnotations(attributeEnd));
      } else if (attributeName === 'BootstrapMethods') {
        var bootstrapCount = u2();
        for (var bm = 0; bm < bootstrapCount; ++bm) {
          var methodRef = u2();
          requireEntry(methodRef, [15], 'BootstrapMethods handle');
          var argumentCount = u2();
          var args = [];
          for (var arg = 0; arg < argumentCount; ++arg) {
            var argumentIndex = u2();
            requireEntry(argumentIndex, null, 'BootstrapMethods argument');
            args.push(argumentIndex);
          }
          bootstrapMethods.push({ methodRef: methodRef, arguments: args });
        }
      } else {
        skip(attributeLength);
      }
      if (offset !== attributeEnd) throw new Error('Malformed ' + attributeName + ' attribute');
    }
    if (offset !== bytes.length) throw new Error('Unexpected trailing bytes in class file');

    return Object.freeze({
      minorVersion: minorVersion,
      majorVersion: majorVersion,
      access: access,
      name: thisClass,
      superName: superClass,
      interfaces: Object.freeze(interfaces),
      thisClassIndex: thisClassIndex,
      superClassIndex: superIndex,
      annotations: Object.freeze(classAnnotations),
      constantPool: cp,
      fields: Object.freeze(fields),
      methods: Object.freeze(methods),
      attributes: Object.freeze(classAttributes),
      bootstrapMethods: Object.freeze(bootstrapMethods)
    });
  };
})();

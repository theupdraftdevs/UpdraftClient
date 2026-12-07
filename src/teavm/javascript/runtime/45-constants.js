(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  var FLOAT_SCRATCH = new DataView(new ArrayBuffer(4));
  var DOUBLE_SCRATCH = new DataView(new ArrayBuffer(8));
  var LONG_SIGN = 1n << 63n;
  var LONG_RANGE = 1n << 64n;

  function intFromBits(bits) {
    return bits | 0;
  }
  function floatFromBits(bits) {
    FLOAT_SCRATCH.setUint32(0, bits >>> 0, false);
    return FLOAT_SCRATCH.getFloat32(0, false);
  }
  function longFromBits(high, low) {
    var value = (BigInt(high >>> 0) << 32n) | BigInt(low >>> 0);
    return value >= LONG_SIGN ? value - LONG_RANGE : value;
  }
  function doubleFromBits(high, low) {
    DOUBLE_SCRATCH.setUint32(0, high >>> 0, false);
    DOUBLE_SCRATCH.setUint32(4, low >>> 0, false);
    return DOUBLE_SCRATCH.getFloat64(0, false);
  }

  function poolEntry(classFile, index) {
    if (!classFile || !classFile.constantPool) throw new TypeError('Expected a parsed class file');
    var cp = classFile.constantPool;
    if (!Number.isInteger(index) || index <= 0 || index >= cp.length || !cp[index]) {
      throw new Error('Invalid constant pool reference ' + index);
    }
    return cp[index];
  }

  function utf(classFile, index) {
    var entry = poolEntry(classFile, index);
    if (entry.tag !== 1) throw new Error('Constant ' + index + ' is not UTF-8');
    return entry.value;
  }

  function className(classFile, index) {
    var entry = poolEntry(classFile, index);
    if (entry.tag !== 7) throw new Error('Constant ' + index + ' is not a class');
    return utf(classFile, entry.index);
  }

  function nameAndType(classFile, index) {
    var entry = poolEntry(classFile, index);
    if (entry.tag !== 12) throw new Error('Constant ' + index + ' is not a NameAndType');
    return { name: utf(classFile, entry.first), descriptor: utf(classFile, entry.second) };
  }

  function memberKind(tag) {
    if (tag === 9) return 'field';
    if (tag === 10) return 'method';
    if (tag === 11) return 'interfaceMethod';
    throw new Error('Constant tag ' + tag + ' is not a member reference');
  }

  function memberReference(classFile, index) {
    var entry = poolEntry(classFile, index);
    var kind = memberKind(entry.tag);
    var owner = className(classFile, entry.first);
    var nat = nameAndType(classFile, entry.second);
    return { kind: kind, owner: owner, name: nat.name, descriptor: nat.descriptor };
  }

  /**
   * Resolves a constant-pool entry into a plain JavaScript value. Primitive
   * constants use their natural JS types; 64-bit longs use BigInt so the full
   * range survives, and reference constants become descriptive objects.
   */
  runtime.resolveConstant = function (classFile, index) {
    var entry = poolEntry(classFile, index);
    switch (entry.tag) {
      case 1:
        return entry.value;
      case 3:
        return intFromBits(entry.value);
      case 4:
        return floatFromBits(entry.value);
      case 5:
        return longFromBits(entry.high, entry.low);
      case 6:
        return doubleFromBits(entry.high, entry.low);
      case 7:
        return { kind: 'class', name: className(classFile, index) };
      case 8:
        return { kind: 'string', value: utf(classFile, entry.index) };
      case 9:
      case 10:
      case 11:
        return memberReference(classFile, index);
      case 12:
        return Object.assign({ kind: 'nameAndType' }, nameAndType(classFile, index));
      case 15:
        return {
          kind: 'methodHandle',
          referenceKind: entry.kind,
          reference: runtime.resolveConstant(classFile, entry.index)
        };
      case 16:
        return { kind: 'methodType', descriptor: utf(classFile, entry.index) };
      case 17:
      case 18: {
        var dynamic = nameAndType(classFile, entry.second);
        return {
          kind: entry.tag === 17 ? 'dynamic' : 'invokeDynamic',
          bootstrapIndex: entry.first,
          name: dynamic.name,
          descriptor: dynamic.descriptor
        };
      }
      case 19:
        return { kind: 'module', name: utf(classFile, entry.index) };
      case 20:
        return { kind: 'package', name: utf(classFile, entry.index) };
      default:
        throw new Error('Unsupported constant pool tag ' + entry.tag);
    }
  };

  /** Convenience helpers used by the interpreter and by inspection tools. */
  runtime.constantClassName = function (classFile, index) { return className(classFile, index); };
  runtime.constantUtf8 = function (classFile, index) { return utf(classFile, index); };
  runtime.constantMember = function (classFile, index) { return memberReference(classFile, index); };
  runtime.constantNameAndType = function (classFile, index) { return nameAndType(classFile, index); };
})();

(function () {
  'use strict';
  var root = (typeof window !== 'undefined') ? window : self;
  var state = root.__updraftModState;
  if (!state) return;
  var runtime = state.runtime;

  function readFieldType(desc, index) {
    var ch = desc.charAt(index);
    if (ch === '[') {
      var component = readFieldType(desc, index + 1);
      return { descriptor: desc.slice(index, component.end), end: component.end };
    }
    if (ch === 'L') {
      var semicolon = desc.indexOf(';', index);
      if (semicolon < 0) throw new Error('Invalid field descriptor: ' + desc);
      return { descriptor: desc.slice(index, semicolon + 1), end: semicolon + 1 };
    }
    if ('BCDFIJSZ'.indexOf(ch) !== -1) return { descriptor: ch, end: index + 1 };
    throw new Error('Invalid field descriptor: ' + desc);
  }

  function parseFieldDescriptor(desc) {
    if (typeof desc !== 'string') throw new TypeError('Field descriptor must be a string');
    var parsed = readFieldType(desc, 0);
    if (parsed.end !== desc.length) throw new Error('Invalid field descriptor: ' + desc);
    return { descriptor: parsed.descriptor, slotSize: slotSize(parsed.descriptor) };
  }

  function parseMethodDescriptor(desc) {
    if (typeof desc !== 'string' || desc.charAt(0) !== '(') {
      throw new Error('Invalid method descriptor: ' + desc);
    }
    var index = 1;
    var params = [];
    var slots = 0;
    while (desc.charAt(index) !== ')') {
      if (index >= desc.length) throw new Error('Invalid method descriptor: ' + desc);
      var param = readFieldType(desc, index);
      params.push(param.descriptor);
      slots += slotSize(param.descriptor);
      index = param.end;
    }
    index++;
    var returnType;
    if (desc.charAt(index) === 'V') {
      returnType = 'V';
      index++;
    } else {
      var result = readFieldType(desc, index);
      returnType = result.descriptor;
      index = result.end;
    }
    if (index !== desc.length) throw new Error('Invalid method descriptor: ' + desc);
    return { params: params, returnType: returnType, paramSlots: slots };
  }

  function slotSize(desc) {
    if (!desc) return 0;
    if (desc === 'V') return 0;
    if (desc === 'J' || desc === 'D') return 2;
    return 1;
  }

  function stackType(desc) {
    var ch = desc.charAt(0);
    if (ch === '[') return 'L';
    if (ch === 'L') return 'L';
    if (ch === 'B' || ch === 'C' || ch === 'I' || ch === 'S' || ch === 'Z') return 'I';
    if (ch === 'F') return 'F';
    if (ch === 'J') return 'J';
    if (ch === 'D') return 'D';
    throw new Error('Invalid descriptor: ' + desc);
  }

  function defaultValue(desc) {
    if (desc === 'J') return 0n;
    if (desc === 'D' || desc === 'F') return 0;
    if (desc === 'V') return undefined;
    if (desc.charAt(0) === 'L' || desc.charAt(0) === '[') return null;
    return 0;
  }

  function classNameOf(desc) {
    if (desc.charAt(0) === 'L') return desc.slice(1, -1);
    return desc;
  }

  function int32(value) {
    return value | 0;
  }

  function toInt(value) {
    if (typeof value === 'bigint') return Number(BigInt.asIntN(32, value));
    if (typeof value === 'boolean') return value ? 1 : 0;
    return value | 0;
  }

  function toLong(value) {
    if (typeof value === 'bigint') return BigInt.asIntN(64, value);
    return BigInt(Math.trunc(value) | 0);
  }

  function toNumber(value) {
    if (typeof value === 'bigint') return Number(value);
    return Number(value);
  }

  runtime.javaTypes = {
    parseFieldDescriptor: parseFieldDescriptor,
    parseMethodDescriptor: parseMethodDescriptor,
    readFieldType: readFieldType,
    slotSize: slotSize,
    stackType: stackType,
    defaultValue: defaultValue,
    classNameOf: classNameOf,
    int32: int32,
    toInt: toInt,
    toLong: toLong,
    toNumber: toNumber
  };
})();
